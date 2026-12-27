package com.skillpilot.service.market;

import com.skillpilot.dto.response.MarketSourceHealthResponse;
import com.skillpilot.entity.DataIngestionRun;
import com.skillpilot.entity.MarketSourceMetadata;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.DataIngestionRunRepository;
import com.skillpilot.repository.MarketObservationRepository;
import com.skillpilot.repository.MarketSourceMetadataRepository;
import com.skillpilot.repository.StagedCareerRecordRepository;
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
 * Active providers: ONET (taxonomy) and BLS (US reference market data via release-file import).
 * Deferred providers: DCS (Sri Lanka labour-market context; historical provenance preserved).
 * Retired providers: ESCO, ADZUNA, ILOSTAT (historical provenance preserved; no active calls).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MarketSourceHealthService {

    public static final Set<String> ACTIVE_SOURCES = Set.of("ONET", "BLS");
    public static final Set<String> DEFERRED_SOURCES = Set.of("DCS");
    public static final Set<String> RETIRED_SOURCES = Set.of("ESCO", "ADZUNA", "ILOSTAT");

    private final MarketSourceMetadataRepository metadataRepository;
    private final DataIngestionRunRepository ingestionRunRepository;
    private final StagedCareerRecordRepository stagedCareerRecordRepository;
    private final CareerExternalMappingRepository careerExternalMappingRepository;
    private final MarketObservationRepository marketObservationRepository;
    private final OnetIngestionAdapter onetIngestionAdapter;
    private final BlsMarketAdapter blsMarketAdapter;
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

        if ("BLS".equals(upperSource)) {
            metadataRepository.findBySource("BLS").ifPresent(meta -> {
                meta.setIsConfigured(true);
                meta.setLastAttemptAt(LocalDateTime.now());
                if (!"IMPORTED".equalsIgnoreCase(meta.getStatus()) && !"DATA_AVAILABLE".equalsIgnoreCase(meta.getStatus())) {
                    meta.setStatus("DATASET_NOT_IMPORTED");
                }
                meta.setLastError("BLS uses the reviewed OEWS/Employment Projections release-file import workflow (US geography only).");
                metadataRepository.save(meta);
            });
            return getSourceHealth("BLS");
        }

        if ("DCS".equals(upperSource)) {
            metadataRepository.findBySource("DCS").ifPresent(meta -> {
                meta.setIsConfigured(false);
                meta.setLastAttemptAt(LocalDateTime.now());
                meta.setStatus("DEFERRED");
                meta.setLastError("DCS is deferred from the Phase 1 ten-career demonstration. Historical provenance remains preserved.");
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
        if ("BLS".equalsIgnoreCase(source)) {
            return blsMarketAdapter.isConfigured();
        }
        if ("DCS".equalsIgnoreCase(source)) {
            return false; // Deferred for Phase 1 demonstration
        }
        return false;
    }

    public boolean isDeferredSource(String source) {
        return source != null && DEFERRED_SOURCES.contains(source.toUpperCase());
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
        String acquisitionMode;
        String freshnessStatus;
        String latestImportedRelease = null;
        LocalDateTime lastImportedAt = null;
        long publishedCount = 0L;
        long pendingCount = 0L;
        long failedRunCount = 0L;
        String recommendedAction;

        List<DataIngestionRun> runs = ingestionRunRepository.findAll().stream()
                .filter(r -> upper.equalsIgnoreCase(r.getSource()))
                .toList();
        failedRunCount = runs.stream().filter(r -> "FAILED".equalsIgnoreCase(r.getStatus())).count();
        DataIngestionRun lastCompletedRun = runs.stream()
                .filter(r -> "COMPLETED".equalsIgnoreCase(r.getStatus()) && r.getCompletedAt() != null)
                .max(java.util.Comparator.comparing(DataIngestionRun::getCompletedAt))
                .orElse(null);
        if (lastCompletedRun != null) {
            latestImportedRelease = lastCompletedRun.getSourceVersion();
            lastImportedAt = lastCompletedRun.getCompletedAt();
        }

        pendingCount = stagedCareerRecordRepository.findAll().stream()
                .filter(s -> upper.equalsIgnoreCase(s.getSource()) && "PENDING_REVIEW".equalsIgnoreCase(s.getReviewStatus()))
                .count();

        if ("ONET".equals(upper)) {
            publishedCount = careerExternalMappingRepository.findBySource("ONET").size();
            acquisitionMode = onetIngestionAdapter.acquisitionMode();
        } else if ("BLS".equals(upper)) {
            publishedCount = marketObservationRepository.findAll().stream()
                    .filter(o -> "BLS".equalsIgnoreCase(o.getSource())
                            && !Boolean.TRUE.equals(o.getIsSyntheticFixture())
                            && !"DEVELOPMENT_FIXTURE".equalsIgnoreCase(o.getDataClassification()))
                    .count();
            acquisitionMode = blsMarketAdapter.acquisitionMode();
        } else if ("DCS".equals(upper)) {
            publishedCount = marketObservationRepository.findAll().stream()
                    .filter(o -> "DCS".equalsIgnoreCase(o.getSource()))
                    .count();
            acquisitionMode = "DEFERRED";
        } else {
            publishedCount = marketObservationRepository.findAll().stream()
                    .filter(o -> upper.equalsIgnoreCase(o.getSource()))
                    .count();
            acquisitionMode = "RETIRED";
        }

        if (RETIRED_SOURCES.contains(upper)) {
            effectiveStatus = "RETIRED";
            configured = false;
            freshnessStatus = "RETIRED";
            recommendedAction = "No action required. Historical records remain attributed to " + upper + ".";
        } else if (DEFERRED_SOURCES.contains(upper)) {
            effectiveStatus = "DEFERRED";
            configured = false;
            freshnessStatus = "DEFERRED";
            recommendedAction = "Deferred from Phase 1 ten-career demonstration. Historical records remain preserved.";
        } else if ("BLS".equals(upper)) {
            if (lastImportedAt == null) {
                effectiveStatus = "DATASET_NOT_IMPORTED";
                freshnessStatus = "NOT_IMPORTED";
                recommendedAction = "Preview and stage an official BLS OEWS/Projections release CSV/TSV (US geography only).";
            } else if (lastImportedAt.isBefore(LocalDateTime.now().minusDays(365))) {
                freshnessStatus = "STALE";
                recommendedAction = "Import a newer BLS release file to refresh US market statistics.";
            } else {
                freshnessStatus = "CURRENT";
                recommendedAction = "US reference market data is up to date.";
            }
        } else if ("ONET".equals(upper)) {
            if (!configured && !"IMPORTED".equalsIgnoreCase(effectiveStatus)) {
                effectiveStatus = "NOT_CONFIGURED";
            }
            if (lastImportedAt == null) {
                freshnessStatus = publishedCount > 0 ? "UNKNOWN" : "NOT_IMPORTED";
                recommendedAction = "Preview and stage an official O*NET downloadable release TSV/CSV in Data Ingestion.";
            } else if (lastImportedAt.isBefore(LocalDateTime.now().minusDays(365))) {
                freshnessStatus = "STALE";
                recommendedAction = "Import a newer O*NET release to refresh occupation and skill taxonomy.";
            } else {
                freshnessStatus = "CURRENT";
                recommendedAction = pendingCount > 0
                        ? "Review " + pendingCount + " pending staged O*NET record(s)."
                        : "Taxonomy is up to date.";
            }
        } else {
            // DCS
            if ("HEALTHY".equalsIgnoreCase(effectiveStatus) || effectiveStatus == null) {
                effectiveStatus = "DATASET_NOT_IMPORTED";
            }
            if (lastImportedAt == null) {
                freshnessStatus = publishedCount > 0 ? "UNKNOWN" : "NOT_IMPORTED";
                recommendedAction = "Import an official Sri Lanka DCS Labour Force Survey release CSV/TSV.";
            } else if (lastImportedAt.isBefore(LocalDateTime.now().minusDays(180))) {
                freshnessStatus = "STALE";
                recommendedAction = "Check for a newer quarterly or annual DCS Labour Force Survey release.";
            } else {
                freshnessStatus = "CURRENT";
                recommendedAction = "Local Sri Lanka observations are imported and attributed to DCS.";
            }
        }

        return MarketSourceHealthResponse.builder()
                .source(meta.getSource())
                .displayName(meta.getDisplayName())
                .status(effectiveStatus)
                .acquisitionMode(acquisitionMode)
                .freshnessStatus(freshnessStatus)
                .currentRelease(meta.getCurrentRelease())
                .latestImportedRelease(latestImportedRelease)
                .lastImportedAt(lastImportedAt)
                .publishedRecordCount(publishedCount)
                .pendingReviewCount(pendingCount)
                .failedRunCount(failedRunCount)
                .recommendedAction(recommendedAction)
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
