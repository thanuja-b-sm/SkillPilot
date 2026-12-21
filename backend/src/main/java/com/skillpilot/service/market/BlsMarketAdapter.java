package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.MarketObservation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Live market adapter for U.S. Bureau of Labor Statistics (BLS) Public Data API v2.
 * Connects to https://api.bls.gov/publicAPI/v2/timeseries/data/ using registration key.
 * Retrieves real OEWS wage percentiles, mean/median compensation, and employment levels.
 * Rate-limit safe: In-memory cache with 12-hour TTL prevents unnecessary repeated queries.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BlsMarketAdapter {

    public static final String SOURCE_NAME = "BLS";
    public static final String CURRENT_SERIES = "OEWS 2025 Annual";

    private final ObjectMapper objectMapper;

    @Value("${bls.api-key:${bls.api.key:}}")
    private String blsApiKey;

    @Value("${bls.base-url:${bls.base.url:https://api.bls.gov/publicAPI/v2/timeseries/data/}}")
    private String blsBaseUrl;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // 12-Hour Cache for SOC observations to protect BLS rate limits
    private final Map<String, List<MarketObservation>> socCache = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> cacheExpiry = new ConcurrentHashMap<>();

    public boolean isConfigured() {
        return blsApiKey != null && !blsApiKey.isBlank();
    }

    /**
     * Tests live connectivity against the BLS Public Data API v2.
     * Uses standard CPI indicator (CUUR0000SA0) to verify key validity with zero risk.
     */
    public boolean testConnection() {
        if (!isConfigured()) {
            log.warn("BLS API testConnection called but blsApiKey is not configured.");
            return false;
        }

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("seriesid", List.of("CUUR0000SA0"));
            payload.put("registrationkey", blsApiKey);

            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(blsBaseUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("BLS testConnection returned HTTP {}", response.statusCode());
                return false;
            }

            JsonNode root = objectMapper.readTree(response.body());
            String status = root.path("status").asText();
            boolean success = "REQUEST_SUCCEEDED".equalsIgnoreCase(status);
            if (success) {
                log.info("BLS live API connection verified successfully (HTTP 200, status={})", status);
            } else {
                log.warn("BLS live API responded with non-success status: {}", status);
            }
            return success;
        } catch (Exception e) {
            log.warn("BLS testConnection failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Retrieves live BLS OEWS observations for an occupational SOC code.
     * Constructs valid 25-character OEWS series IDs for wage percentiles and employment.
     */
    public List<MarketObservation> fetchObservationsForSoc(String socCode, String internalCareerId) {
        if (socCode == null || socCode.isBlank()) {
            return Collections.emptyList();
        }

        // 1. Check in-memory cache
        LocalDateTime expiry = cacheExpiry.get(socCode);
        if (expiry != null && expiry.isAfter(LocalDateTime.now()) && socCache.containsKey(socCode)) {
            log.debug("Returning cached BLS observations for SOC [{}] (cache valid until {})", socCode, expiry);
            return socCache.get(socCode);
        }

        if (!isConfigured()) {
            log.info("BLS adapter not configured with API key. Returning zero live observations for SOC [{}]", socCode);
            return Collections.emptyList();
        }

        // 2. Normalize SOC to 6-digit OEWS occupation code
        String occ6 = normalizeSocToSixDigits(socCode);
        if (occ6 == null) {
            log.warn("Cannot extract 6-digit SOC code from: {}", socCode);
            return Collections.emptyList();
        }

        // 3. Construct official BLS OEWS series:
        // Format: OE + U + N + 0000000 (area) + 000000 (industry) + occ6 + datatype(2)
        String prefix = "OEUN0000000000000" + occ6;
        String medianWageSeries = prefix + "13"; // Annual median wage
        String meanWageSeries = prefix + "04";   // Annual mean wage
        String empSeries = prefix + "01";        // Employment count
        String lowWageSeries = prefix + "11";    // Annual 10th percentile
        String highWageSeries = prefix + "15";   // Annual 90th percentile

        List<String> seriesBatch = List.of(medianWageSeries, meanWageSeries, empSeries, lowWageSeries, highWageSeries);

        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("seriesid", seriesBatch);
            payload.put("catalog", true);
            payload.put("registrationkey", blsApiKey);

            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(blsBaseUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("BLS API call failed with HTTP status {}", response.statusCode());
                return Collections.emptyList();
            }

            JsonNode root = objectMapper.readTree(response.body());
            String status = root.path("status").asText();
            if (!"REQUEST_SUCCEEDED".equalsIgnoreCase(status)) {
                log.warn("BLS API request returned status: {}", status);
                return Collections.emptyList();
            }

            List<MarketObservation> results = new ArrayList<>();
            JsonNode seriesArray = root.path("Results").path("series");
            if (seriesArray.isArray()) {
                for (JsonNode sNode : seriesArray) {
                    String seriesId = sNode.path("seriesID").asText();
                    JsonNode dataArray = sNode.path("data");
                    if (dataArray.isArray() && !dataArray.isEmpty()) {
                        JsonNode latest = dataArray.get(0);
                        String yearStr = latest.path("year").asText();
                        String valStr = latest.path("value").asText();
                        if (valStr == null || valStr.isBlank() || "-".equals(valStr)) {
                            continue;
                        }

                        try {
                            double numVal = Double.parseDouble(valStr);
                            int year = Integer.parseInt(yearStr);
                            LocalDate pStart = LocalDate.of(year, 1, 1);
                            LocalDate pEnd = LocalDate.of(year, 12, 31);

                            if (seriesId.endsWith("13")) { // Annual median wage
                                results.add(createObservation(socCode, "MEDIAN_SALARY", numVal, "CURRENCY_ANNUAL", "USD", pStart, pEnd, false));
                            } else if (seriesId.endsWith("04")) { // Annual mean wage
                                results.add(createObservation(socCode, "MEAN_SALARY", numVal, "CURRENCY_ANNUAL", "USD", pStart, pEnd, false));
                            } else if (seriesId.endsWith("01")) { // Employment count
                                results.add(createObservation(socCode, "EMPLOYMENT_COUNT", numVal, "PERSONS", null, pStart, pEnd, false));
                            } else if (seriesId.endsWith("11")) { // 10th percentile
                                results.add(createObservation(socCode, "SALARY_RANGE_LOW", numVal, "CURRENCY_ANNUAL", "USD", pStart, pEnd, false));
                            } else if (seriesId.endsWith("15")) { // 90th percentile
                                results.add(createObservation(socCode, "SALARY_RANGE_HIGH", numVal, "CURRENCY_ANNUAL", "USD", pStart, pEnd, false));
                            }
                        } catch (NumberFormatException nfe) {
                            log.debug("Skipping non-numeric BLS value: {}", valStr);
                        }
                    }
                }
            }

            // Cache results for 12 hours
            socCache.put(socCode, results);
            cacheExpiry.put(socCode, LocalDateTime.now().plusHours(12));
            log.info("Successfully fetched {} live BLS observations for SOC [{}]", results.size(), socCode);
            return results;

        } catch (Exception e) {
            log.warn("Error retrieving live BLS data for SOC [{}]: {}", socCode, e.getMessage());
            return Collections.emptyList();
        }
    }

    private MarketObservation createObservation(
            String socCode, String metricType, double value, String unit, String currency,
            LocalDate pStart, LocalDate pEnd, boolean isProjection) {
        return MarketObservation.builder()
                .id(UUID.randomUUID().toString())
                .source(SOURCE_NAME)
                .sourceExternalId(socCode)
                .sourceVersion(CURRENT_SERIES)
                .metricType(metricType)
                .numericValue(value)
                .unit(unit)
                .currency(currency)
                .geography("US")
                .periodStart(pStart)
                .periodEnd(pEnd)
                .coverage("NATIONAL")
                .methodology("BLS_OEWS_SURVEY")
                .confidence("HIGH")
                .isProjection(isProjection)
                .retrievedAt(LocalDateTime.now())
                .build();
    }

    private String normalizeSocToSixDigits(String soc) {
        if (soc == null) return null;
        String cleaned = soc.replaceAll("[^0-9]", "");
        if (cleaned.length() >= 6) {
            return cleaned.substring(0, 6);
        }
        return null;
    }
}
