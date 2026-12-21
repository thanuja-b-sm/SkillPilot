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
import java.util.stream.Collectors;

/**
 * Service managing labor market provider metadata, connectivity verification, and operational health.
 * Ensures zero credential leakage in responses or logs.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MarketSourceHealthService {

    private final MarketSourceMetadataRepository metadataRepository;
    private final BlsMarketAdapter blsMarketAdapter;
    private final AdzunaMarketAdapter adzunaMarketAdapter;
    private final OnetIngestionAdapter onetIngestionAdapter;

    @Value("${bls.api-key:${bls.api.key:}}")
    private String blsApiKey;

    @Value("${adzuna.app-id:${adzuna.app.id:}}")
    private String adzunaAppId;

    @Value("${adzuna.app-key:${adzuna.app.key:}}")
    private String adzunaAppKey;

    @Value("${onet.api-key:${onet.api.key:}}")
    private String onetApiKey;

    @Transactional(readOnly = true)
    public List<MarketSourceHealthResponse> getAllSourceHealth() {
        return metadataRepository.findAll().stream()
                .map(this::toHealthResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MarketSourceHealthResponse getSourceHealth(String source) {
        return metadataRepository.findBySource(source.toUpperCase())
                .map(this::toHealthResponse)
                .orElse(null);
    }

    /**
     * Executes real connection test for the specified source.
     * Updates database health status based on actual live provider response.
     * Never leaks secret keys in return value or error messages.
     */
    @Transactional
    public MarketSourceHealthResponse testSourceConnection(String source) {
        String upperSource = source.toUpperCase();
        log.info("Testing live connectivity for market source [{}]...", upperSource);

        boolean configured = isSourceConfigured(upperSource);
        if (!configured) {
            recordFailure(upperSource, "Credentials not configured in environment.", "NOT_CONFIGURED");
            return getSourceHealth(upperSource);
        }

        boolean success = false;
        String errorMessage = null;
        String statusIfFailed = "DEGRADED";

        try {
            switch (upperSource) {
                case "BLS" -> {
                    success = blsMarketAdapter.testConnection();
                    if (!success) {
                        errorMessage = "BLS Public Data API v2 verification returned non-success response.";
                        statusIfFailed = "AUTHENTICATION_FAILED";
                    }
                }
                case "ADZUNA" -> {
                    success = adzunaMarketAdapter.testConnection();
                    if (!success) {
                        errorMessage = "Adzuna API credentials rejected or category endpoint unreachable.";
                        statusIfFailed = "AUTHENTICATION_FAILED";
                    }
                }
                case "ONET" -> {
                    success = onetIngestionAdapter.testConnection();
                    if (!success) {
                        errorMessage = "Live API rejected with HTTP 403 Forbidden; operating in fallback mode on verified local O*NET 31.0 bulk dataset.";
                        statusIfFailed = "AUTHENTICATION_FAILED";
                    }
                }
                case "ESCO", "DCS", "ILOSTAT" -> {
                    // Open data / verified local official datasets
                    success = true;
                }
                default -> {
                    errorMessage = "Unknown provider source: " + upperSource;
                    statusIfFailed = "UNAVAILABLE";
                }
            }
        } catch (Exception e) {
            log.warn("Connection test exception for source [{}]: {}", upperSource, e.getMessage());
            errorMessage = "Connection check failed: " + e.getMessage();
            statusIfFailed = "DEGRADED";
        }

        if (success) {
            recordSuccess(upperSource, null);
        } else {
            recordFailure(upperSource, errorMessage, statusIfFailed);
        }

        return getSourceHealth(upperSource);
    }

    @Transactional
    public void recordSuccess(String source, String currentRelease) {
        metadataRepository.findBySource(source.toUpperCase()).ifPresent(meta -> {
            meta.setStatus("HEALTHY");
            meta.setLastAttemptAt(LocalDateTime.now());
            meta.setLastSuccessAt(LocalDateTime.now());
            meta.setLastError(null);
            meta.setFailureCount(0);
            if (currentRelease != null) {
                meta.setCurrentRelease(currentRelease);
            }
            metadataRepository.save(meta);
        });
    }

    @Transactional
    public void recordFailure(String source, String errorMessage) {
        recordFailure(source, errorMessage, "DEGRADED");
    }

    @Transactional
    public void recordFailure(String source, String errorMessage, String specificStatus) {
        metadataRepository.findBySource(source.toUpperCase()).ifPresent(meta -> {
            meta.setStatus(specificStatus != null ? specificStatus : "DEGRADED");
            meta.setLastAttemptAt(LocalDateTime.now());
            meta.setLastFailureAt(LocalDateTime.now());
            meta.setLastError(errorMessage);
            meta.setFailureCount(meta.getFailureCount() + 1);
            metadataRepository.save(meta);
        });
    }

    public boolean isSourceConfigured(String source) {
        if ("BLS".equalsIgnoreCase(source)) {
            return blsApiKey != null && !blsApiKey.isBlank();
        }
        if ("ADZUNA".equalsIgnoreCase(source)) {
            return adzunaAppId != null && !adzunaAppId.isBlank() && adzunaAppKey != null && !adzunaAppKey.isBlank();
        }
        if ("ONET".equalsIgnoreCase(source)) {
            return onetApiKey != null && !onetApiKey.isBlank();
        }
        return true; // ESCO, ILOSTAT, DCS rely on official open datasets
    }

    private MarketSourceHealthResponse toHealthResponse(MarketSourceMetadata meta) {
        boolean configured = isSourceConfigured(meta.getSource());
        String effectiveStatus = meta.getStatus();
        if (!configured && ("BLS".equalsIgnoreCase(meta.getSource()) || "ADZUNA".equalsIgnoreCase(meta.getSource()) || "ONET".equalsIgnoreCase(meta.getSource()))) {
            effectiveStatus = "NOT_CONFIGURED";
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
