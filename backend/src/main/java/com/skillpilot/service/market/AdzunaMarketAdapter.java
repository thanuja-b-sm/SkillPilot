package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.MarketObservation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Live market adapter for Adzuna Labor Market API.
 * Connects to https://api.adzuna.com/v1/api for job vacancy counts and hiring analytics.
 *
 * CRITICAL ARCHITECTURAL CONSTRAINTS:
 * 1. Strict Sri Lanka realism: Adzuna does NOT support country code "lk" (HTTP 404).
 *    Never fabricate Sri Lanka vacancies or scrape job sites. Return zero observations for LK.
 * 2. 12-Hour Cache-First architecture: Respects provider rate limits and quotas.
 *    Student career views must NEVER trigger repeated live Adzuna queries.
 * 3. Never let live vacancy counts overwrite official government employment data.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdzunaMarketAdapter {

    public static final String SOURCE_NAME = "ADZUNA";
    public static final String CURRENT_SERIES = "v1.0 Live API";

    private static final Set<String> SUPPORTED_COUNTRIES = Set.of(
            "US", "GB", "CA", "AU", "IN", "DE", "FR", "NL", "PL", "BR", "ZA", "SG", "IT", "RU", "AT", "CH", "BE"
    );

    private final ObjectMapper objectMapper;

    @Value("${adzuna.app-id:${adzuna.app.id:}}")
    private String appId;

    @Value("${adzuna.app-key:${adzuna.app.key:}}")
    private String appKey;

    @Value("${adzuna.base-url:${adzuna.base.url:https://api.adzuna.com/v1/api}}")
    private String baseUrl;

    @Value("${adzuna.cache-ttl-hours:${adzuna.cache.ttl.hours:12}}")
    private int cacheTtlHours;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // Cache to protect Adzuna API limits
    private final Map<String, List<MarketObservation>> queryCache = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> cacheExpiry = new ConcurrentHashMap<>();

    public boolean isConfigured() {
        return appId != null && !appId.isBlank() && appKey != null && !appKey.isBlank();
    }

    /**
     * Checks if a geography has verified live vacancy coverage from Adzuna.
     * Sri Lanka (LK) returns false unconditionally.
     */
    public boolean isGeographyCovered(String geography) {
        if (geography == null || "LK".equalsIgnoreCase(geography)) {
            return false;
        }
        return SUPPORTED_COUNTRIES.contains(geography.toUpperCase());
    }

    /**
     * Tests live connectivity against Adzuna categories endpoint.
     */
    public boolean testConnection() {
        if (!isConfigured()) {
            log.warn("Adzuna testConnection called but credentials are not configured.");
            return false;
        }

        try {
            String url = String.format("%s/jobs/us/categories?app_id=%s&app_key=%s",
                    baseUrl, appId, appKey);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                log.info("Adzuna live API connection verified successfully (HTTP 200)");
                return true;
            } else {
                log.warn("Adzuna testConnection failed with HTTP {}", response.statusCode());
                return false;
            }
        } catch (Exception e) {
            log.warn("Adzuna testConnection failed with exception: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Retrieves live job postings and vacancy demand signals for a career title.
     * Cache-first: Reuses observations within cacheTtlHours.
     */
    public List<MarketObservation> fetchVacancyObservations(String careerId, String careerTitle, String geography) {
        if (geography == null || !isGeographyCovered(geography)) {
            log.debug("Adzuna: Geography [{}] is not supported or is LK. Returning zero synthetic observations.", geography);
            return Collections.emptyList();
        }

        if (!isConfigured()) {
            log.info("Adzuna: Credentials not configured. Returning zero live observations.");
            return Collections.emptyList();
        }

        String searchTitle = (careerTitle != null && !careerTitle.isBlank()) ? careerTitle : careerId;
        String cacheKey = (careerId + "_" + geography).toLowerCase();

        // 1. Check in-memory cache
        LocalDateTime expiry = cacheExpiry.get(cacheKey);
        if (expiry != null && expiry.isAfter(LocalDateTime.now()) && queryCache.containsKey(cacheKey)) {
            log.debug("Adzuna: Returning cached vacancy observations for [{}] in [{}] (valid until {})",
                    searchTitle, geography, expiry);
            return queryCache.get(cacheKey);
        }

        // 2. Query Adzuna live search
        String countryCode = geography.toLowerCase();
        try {
            String encodedWhat = URLEncoder.encode(searchTitle, StandardCharsets.UTF_8);
            String url = String.format("%s/jobs/%s/search/1?app_id=%s&app_key=%s&what=%s&results_per_page=5",
                    baseUrl, countryCode, appId, appKey, encodedWhat);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Adzuna API search for [{}] in [{}] failed with HTTP {}", searchTitle, countryCode, response.statusCode());
                return Collections.emptyList();
            }

            JsonNode root = objectMapper.readTree(response.body());
            List<MarketObservation> observations = new ArrayList<>();

            if (root.has("count")) {
                double totalVacancies = root.path("count").asDouble();
                LocalDate now = LocalDate.now();
                LocalDate periodStart = now.minusDays(30);

                String demandLevel = totalVacancies > 20000 ? "HIGH" : (totalVacancies > 5000 ? "MODERATE" : "LOW");

                MarketObservation postingObs = MarketObservation.builder()
                        .id(UUID.randomUUID().toString())
                        .source(SOURCE_NAME)
                        .sourceVersion(CURRENT_SERIES)
                        .metricType("CURRENT_JOB_POSTINGS")
                        .numericValue(totalVacancies)
                        .textValue(demandLevel)
                        .unit("VACANCIES")
                        .geography(geography.toUpperCase())
                        .periodStart(periodStart)
                        .periodEnd(now)
                        .sampleSize((long) totalVacancies)
                        .coverage("NATIONAL")
                        .methodology("LIVE_JOB_FEED_INDEX")
                        .confidence("HIGH")
                        .isProjection(false)
                        .retrievedAt(LocalDateTime.now())
                        .build();

                observations.add(postingObs);
            }

            // Cache the result
            int ttl = cacheTtlHours > 0 ? cacheTtlHours : 12;
            queryCache.put(cacheKey, observations);
            cacheExpiry.put(cacheKey, LocalDateTime.now().plusHours(ttl));

            log.info("Adzuna: Successfully retrieved and cached {} vacancy observations for [{}] in [{}]",
                    observations.size(), searchTitle, geography);
            return observations;

        } catch (Exception e) {
            log.warn("Adzuna: Error fetching vacancy observations for [{}] in [{}]: {}", searchTitle, geography, e.getMessage());
            return Collections.emptyList();
        }
    }
}
