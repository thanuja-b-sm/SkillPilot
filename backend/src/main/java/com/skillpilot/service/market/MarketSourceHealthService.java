package com.skillpilot.service.market;

import com.skillpilot.dto.response.MarketSourceHealthResponse;
import com.skillpilot.entity.MarketSourceMetadata;
import com.skillpilot.repository.MarketSourceMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service managing external data provider metadata, truthful status evaluation, and connectivity checks.
 *
 * Active providers: ONET (taxonomy) and DCS (Sri Lanka labour-market context).
 * Retired providers: ESCO, BLS, ADZUNA, ILOSTAT (historical provenance preserved; no active calls).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MarketSourceHealthService {

    public static final Set<String> ACTIVE_SOURCES = Set.of("ONET", "DCS");
    public static final Set<String> RETIRED_SOURCES = Set.of("ESCO", "BLS", "ADZUNA", "ILOSTAT");

    private final MarketSourceMetadataRepository metadataRepository;
    private final OnetIngestionAdapter onetIngestionAdapter;
    private final SriLankaDcsMarketAdapter dcsMarketAdapter;

    @Value("${onet.api-key:${onet.api.key:}}")
    private String onetApiKey;

    @Transactional(readOnly = true)
    public List<MarketSourceHealthResponse> getAllSourceHealth() {
        return metadataRepository.findAll().stream()
                .map(this::toHealthResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MarketSourceHealthResponse> getActiveSourceHealth() {
        return metadataRepository.findAll().stream()
                .filter(meta -> ACTIVE_SOURCES.contains(meta.getSource().toUpperCase()))
                .map(this::toHealthResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MarketSourceHealthResponse getSourceHealth(String source) {
        if (source == null || source.isBlank()) return null;
        return metadataRepository.findBySource(source.toUpperCase())
                .map(this::toHealthResponse)
                .orElse(null);
    }

    /**
     * Executes a truthful connectivity check for active providers only.
     * Never calls retired providers and never leaks secret keys.
     */
    @Transactional
    public MarketSourceHealthResponse testSourceConnection(String source) {
        String upperSource = source == null ? "" : source.toUpperCase();
        log.info("Evaluating provider connectivity status for [{}]...", upperSource);

        if (RETIRED_SOURCES.contains(upperSource)) {
            metadataRepository.findBySource(upperSource).ifPresent(meta -> {
                meta.setStatus("RETIRED");
                meta.setIsConfigured(false);
                meta.setLastError("Provider is retired. Historical observations and provenance remain preserved.");
                metadataRepository.save(meta);
            });
            return getSourceHealth(upperSource);
        }

        if ("DCS".equals(upperSource)) {
            // DCS publishes downloadable official releases; no live JSON API exists.
            metadataRepository.findBySource("DCS").ifPresent(meta -> {
                meta.setIsConfigured(true);
                meta.setLastAttemptAt(LocalDateTime.now());
                if (!"IMPORTED".equalsIgnoreCase(meta.getStatus()) && !"DATA_AVAILABLE".equalsIgnoreCase(meta.getStatus())) {
                    meta.setStatus("DATASET_NOT_IMPORTED");
                }
                meta.setLastError("DCS has no live API adapter. Use the reviewed DCS release-file import workflow.");
                metadataRepository.save(meta);
            });
            return getSourceHealth("DCS");
        }

        if (!"ONET".equals(upperSource)) {
            recordFailure(upperSource, "Unknown provider source: " + upperSource, "UNAVAILABLE");
            return getSourceHealth(upperSource);
        }

        if (!isSourceConfigured("ONET")) {
            recordFailure("ONET", "ONET_API_KEY is not configured. Use the official downloadable O*NET release-file import workflow.", "NOT_CONFIGURED");
            return getSourceHealth("ONET");
        }

        try {
            boolean success = onetIngestionAdapter.testConnection();
            if (success) {
                metadataRepository.findBySource("ONET").ifPresent(meta -> {
                    meta.setStatus("CONNECTION_VERIFIED");
                    meta.setIsConfigured(true);
                    meta.setLastAttemptAt(LocalDateTime.now());
                    meta.setLastSuccessAt(LocalDateTime.now());
                    meta.setLastError(null);
                    meta.setFailureCount(0);
                    metadataRepository.save(meta);
                });
            } else {
                recordFailure("ONET", "O*NET Web Services authentication or endpoint check failed. Use downloadable release-file import instead.", "AUTHENTICATION_FAILED");
            }
        } catch (Exception e) {
            log.warn("Connection test exception for ONET: {}", e.getMessage());
            recordFailure("ONET", "Connection check failed: " + e.getMessage(), "IMPORT_FAILED");
        }

        return getSourceHealth("ONET");
    }

    @Transactional
    public void recordImportSuccess(String source, String currentRelease) {
        metadataRepository.findBySource(source.toUpperCase()).ifPresent(meta -> {
            meta.setStatus("IMPORTED");
            meta.setLastAttemptAt(LocalDateTime.now());
            meta.setLastSuccessAt(LocalDateTime.now());
            meta.setLastError(null);
            meta.setFailureCount(0);
            if (currentRelease != null && !currentRelease.isBlank()) {
                meta.setCurrentRelease(currentRelease);
            }
            metadataRepository.save(meta);
        });
    }

    @Transactional
    public void recordFailure(String source, String errorMessage) {
        recordFailure(source, errorMessage, "IMPORT_FAILED");
    }

    @Transactional
    public void recordFailure(String source, String errorMessage, String specificStatus) {
        metadataRepository.findBySource(source.toUpperCase()).ifPresent(meta -> {
            meta.setStatus(specificStatus != null ? specificStatus : "IMPORT_FAILED");
            meta.setLastAttemptAt(LocalDateTime.now());
            meta.setLastFailureAt(LocalDateTime.now());
            meta.setLastError(errorMessage);
            meta.setFailureCount(meta.getFailureCount() + 1);
            metadataRepository.save(meta);
        });
    }

    public boolean isSourceConfigured(String source) {
        if ("ONET".equalsIgnoreCase(source)) {
            return onetApiKey != null && !onetApiKey.isBlank();
        }
        if ("DCS".equalsIgnoreCase(source)) {
            return dcsMarketAdapter.isConfigured();
        }
        return false;
    }

    public boolean isActiveSource(String source) {
        return source != null && ACTIVE_SOURCES.contains(source.toUpperCase());
    }

    public boolean isRetiredSource(String source) {
        return source != null && RETIRED_SOURCES.contains(source.toUpperCase());
    }

    private MarketSourceHealthResponse toHealthResponse(MarketSourceMetadata meta) {
        String upper = meta.getSource().toUpperCase();
        boolean configured = isSourceConfigured(upper);
        String effectiveStatus = meta.getStatus();

        if (RETIRED_SOURCES.contains(upper)) {
            effectiveStatus = "RETIRED";
            configured = false;
        } else if ("ONET".equals(upper) && !configured && !"IMPORTED".equalsIgnoreCase(effectiveStatus)) {
            effectiveStatus = "NOT_CONFIGURED";
        } else if ("DCS".equals(upper) && ("HEALTHY".equalsIgnoreCase(effectiveStatus) || effectiveStatus == null)) {
            effectiveStatus = "DATASET_NOT_IMPORTED";
        }

        return MarketSourceHealthResponse.builder()
                .source(meta.getSource())
                .displayName(meta.getDisplayName())
                .status(effectiveStatus)
                .currentRelease(meta.getCurrentRelease())
                .licenseType(meta.getLicenseType())
                .termsUrl(meta.getTermsUrl())
                .attributionText(meta.getAttributionText())
                .coverageGeographies(meta.getCoverageGeographies())
                .lastAttemptAt(meta.getLastAttemptAt())
                .lastSuccessAt(meta.getLastSuccessAt())
                .lastFailureAt(meta.getLastFailureAt())
                .lastError(meta.getLastError())
                .failureCount(meta.getFailureCount())
                .nextScheduledRefresh(meta.getNextScheduledRefresh())
                .refreshCadence(meta.getRefreshCadence())
                .isConfigured(configured)
                .build();
    }
}
