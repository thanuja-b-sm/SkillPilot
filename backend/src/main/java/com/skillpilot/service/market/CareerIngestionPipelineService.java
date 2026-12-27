package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.DatasetImportPreviewResponse;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.service.AdminAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Unified, review-gated ingestion workflow for SkillPilot's active Phase 1 external providers:
 * - ONET: Occupation and skills taxonomy (staged into staged_career_records -> review -> publish)
 * - BLS: U.S. reference market statistics (OEWS & Employment Projections, US geography only)
 *
 * DCS is deferred from the Phase 1 ten-career demonstration; ESCO, Adzuna, and ILOSTAT remain retired.
 * Previews are strictly read-only and never mutate published or staged data.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CareerIngestionPipelineService {

    private final OnetIngestionAdapter onetAdapter;
    private final BlsMarketAdapter blsAdapter;
    private final SriLankaDcsMarketAdapter dcsAdapter;
    private final DataIngestionRunRepository runRepository;
    private final StagedCareerRecordRepository stagedRecordRepository;
    private final CareerRepository careerRepository;
    private final CareerExternalMappingRepository externalMappingRepository;
    private final CareerAliasRepository aliasRepository;
    private final MarketObservationRepository observationRepository;
    private final MarketSourceHealthService healthService;
    private final AdminAuditService auditService;
    private final ObjectMapper objectMapper;

    /**
     * Strictly read-only preview: validates, parses, detects duplicates/changes, and returns diff counts
     * without writing to any database table.
     */
    @Transactional(readOnly = true)
    public DatasetImportPreviewResponse previewDatasetImport(String provider, byte[] payload, String sourceVersion, boolean developmentFixture) {
        String upper = normalizeActiveProvider(provider);
        String checksum = sha256Hex(payload);

        if ("ONET".equals(upper)) {
            OnetIngestionAdapter.ParseResult parsed = onetAdapter.parseReleaseStream(
                    new ByteArrayInputStream(payload), sourceVersion, developmentFixture);
            DatasetImportPreviewResponse preview = parsed.preview();
            preview.setPayloadSha256(checksum);

            Map<String, Career> mappingCache = loadOnetMappingCache();
            Map<String, Career> titleCache = loadCareerTitleCache();
            Map<String, Career> aliasCache = loadAliasCache();

            int newCount = 0;
            int updatedCount = 0;
            int unchangedCount = 0;
            for (OnetIngestionAdapter.OnetOccupationRecord rec : parsed.records()) {
                Career matched = matchCareer(rec, mappingCache, titleCache, aliasCache);
                if (matched == null) {
                    newCount++;
                } else if (isChanged(matched, rec)) {
                    updatedCount++;
                } else {
                    unchangedCount++;
                }
            }
            preview.setNewCount(newCount);
            preview.setUpdatedCount(updatedCount);
            preview.setUnchangedCount(unchangedCount);
            return preview;
        }

        // BLS (US geography only)
        BlsMarketAdapter.ParseResult parsed = blsAdapter.parseReleaseStream(
                new ByteArrayInputStream(payload), sourceVersion, developmentFixture);
        DatasetImportPreviewResponse preview = parsed.preview();
        preview.setPayloadSha256(checksum);

        int newCount = 0;
        int unchangedCount = 0;
        List<DatasetImportPreviewResponse.ValidationIssue> errors = new ArrayList<>(preview.getErrors());
        for (BlsMarketAdapter.BlsObservationRecord rec : parsed.records()) {
            if (!careerRepository.existsById(rec.getCareerId())) {
                errors.add(DatasetImportPreviewResponse.ValidationIssue.builder()
                        .rowNumber(0)
                        .field("career_id")
                        .message("Referenced career_id does not exist in active catalog: " + rec.getCareerId())
                        .rawValue(rec.getCareerId())
                        .build());
                preview.setRejectedCount(preview.getRejectedCount() + 1);
                continue;
            }
            boolean exists = observationRepository.findByCareerIdAndGeographyOrderByRetrievedAtDesc(rec.getCareerId(), "US")
                    .stream().anyMatch(o ->
                            "BLS".equalsIgnoreCase(o.getSource())
                                    && rec.getMetricType().equalsIgnoreCase(o.getMetricType())
                                    && Objects.equals(rec.getNumericValue(), o.getNumericValue())
                                    && Objects.equals(rec.getPeriodStart(), o.getPeriodStart())
                                    && Objects.equals(rec.getPeriodEnd(), o.getPeriodEnd()));
            if (exists) {
                unchangedCount++;
            } else {
                newCount++;
            }
        }
        preview.setErrors(errors);
        preview.setNewCount(newCount);
        preview.setUnchangedCount(unchangedCount);
        preview.setValid(errors.isEmpty() && newCount + unchangedCount > 0);
        return preview;
    }

    /**
     * Stages validated O*NET or DCS release records for explicit admin review and approval.
     * Never publishes directly to active catalog without review.
     */
    @Transactional
    public DataIngestionRun stageDatasetImport(String provider, byte[] payload, String sourceVersion,
                                               boolean developmentFixture, String adminId, String adminEmail, String clientIp) {
        String upper = normalizeActiveProvider(provider);
        String checksum = sha256Hex(payload);
        String effectiveVersion = (sourceVersion != null && !sourceVersion.isBlank())
                ? sourceVersion
                : ("ONET".equals(upper) ? OnetIngestionAdapter.CURRENT_VERSION : BlsMarketAdapter.DEFAULT_RELEASE);
        String labelVersion = developmentFixture ? effectiveVersion + " [DEVELOPMENT_FIXTURE]" : effectiveVersion;

        DataIngestionRun run = DataIngestionRun.builder()
                .id(UUID.randomUUID().toString())
                .source(upper)
                .sourceVersion(labelVersion)
                .triggerType(developmentFixture ? "DEVELOPMENT_FIXTURE_IMPORT" : "RELEASE_FILE_IMPORT")
                .status("IN_PROGRESS")
                .checksum(checksum)
                .startedAt(LocalDateTime.now())
                .createdBy(adminEmail != null ? adminEmail : "system")
                .build();
        run = runRepository.save(run);

        try {
            if ("ONET".equals(upper)) {
                return stageOnetRelease(run, payload, effectiveVersion, developmentFixture, adminId, adminEmail, clientIp);
            }
            return stageBlsRelease(run, payload, effectiveVersion, developmentFixture, adminId, adminEmail, clientIp);
        } catch (Exception e) {
            log.error("Dataset import staging failed for [{}]: {}", upper, e.getMessage());
            run.setStatus("FAILED");
            run.setErrorCount(1);
            run.setErrorLog(e.getMessage());
            run.setCompletedAt(LocalDateTime.now());
            healthService.recordFailure(upper, "Staging import failed: " + e.getMessage(), "IMPORT_FAILED");
            auditService.record(adminId, adminEmail, "DATA_IMPORT_STAGE", "DATA_INGESTION_RUN", run.getId(),
                    "NONE", "Staging failed for " + upper + ": " + e.getMessage(), "FAILED", clientIp);
            return runRepository.save(run);
        }
    }

    private DataIngestionRun stageOnetRelease(DataIngestionRun run, byte[] payload, String sourceVersion,
                                              boolean developmentFixture, String adminId, String adminEmail, String clientIp) throws Exception {
        OnetIngestionAdapter.ParseResult parsed = onetAdapter.parseReleaseStream(
                new ByteArrayInputStream(payload), sourceVersion, developmentFixture);
        if (!parsed.preview().isValid()) {
            throw new BadRequestException("O*NET import validation failed with " + parsed.preview().getErrors().size() + " issue(s).");
        }

        Map<String, Career> mappingCache = loadOnetMappingCache();
        Map<String, Career> titleCache = loadCareerTitleCache();
        Map<String, Career> aliasCache = loadAliasCache();

        int newCount = 0;
        int updatedCount = 0;
        int unchangedCount = 0;
        int reviewCount = 0;
        List<StagedCareerRecord> stagedRecords = new ArrayList<>(parsed.records().size());

        for (OnetIngestionAdapter.OnetOccupationRecord rec : parsed.records()) {
            Career matched = matchCareer(rec, mappingCache, titleCache, aliasCache);
            String mappingStatus = matched == null ? "UNMAPPED"
                    : (mappingCache.containsKey(rec.getSocCode()) ? "EXACT_MATCH" : "HIGH_CONFIDENCE");
            String confidence = matched == null ? "MEDIUM" : "HIGH";
            String changeType;
            Map<String, Object> diffSummary = new LinkedHashMap<>();
            diffSummary.put("classification", developmentFixture ? "DEVELOPMENT_FIXTURE" : "OFFICIAL_RELEASE");
            diffSummary.put("socCode", rec.getSocCode());
            diffSummary.put("sourceVersion", sourceVersion);

            if (matched == null) {
                changeType = "NEW";
                newCount++;
                reviewCount++;
            } else if (isChanged(matched, rec)) {
                changeType = "UPDATED";
                updatedCount++;
                reviewCount++;
                diffSummary.put("existingCareerId", matched.getId());
                diffSummary.put("existingTitle", matched.getTitle());
                diffSummary.put("incomingTitle", rec.getTitle());
            } else {
                changeType = "UNCHANGED";
                unchangedCount++;
            }

            String derivedCareerId = matched != null
                    ? matched.getId()
                    : "career-" + rec.getTitle().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
            if (derivedCareerId.length() > 64) derivedCareerId = derivedCareerId.substring(0, 64);

            stagedRecords.add(StagedCareerRecord.builder()
                    .id(UUID.randomUUID().toString())
                    .ingestionRun(run)
                    .source(OnetIngestionAdapter.SOURCE_NAME)
                    .sourceExternalId(rec.getSocCode())
                    .sourceTitle(rec.getTitle())
                    .proposedCareerId(derivedCareerId)
                    .proposedTitle(rec.getTitle())
                    .proposedCategory(rec.getCategory() != null ? rec.getCategory() : "General")
                    .proposedDescription(rec.getDescription())
                    .changeType(changeType)
                    .reviewStatus("PENDING_REVIEW")
                    .mappingStatus(mappingStatus)
                    .confidence(confidence)
                    .stagedSkillsJson(objectMapper.writeValueAsString(rec.getSkills() != null ? rec.getSkills() : List.of()))
                    .stagedAliasesJson(objectMapper.writeValueAsString(rec.getAlternateTitles() != null ? rec.getAlternateTitles() : List.of()))
                    .diffSummaryJson(objectMapper.writeValueAsString(diffSummary))
                    .createdAt(LocalDateTime.now())
                    .build());
        }

        stagedRecordRepository.saveAll(stagedRecords);
        run.setRecordCount(parsed.records().size());
        run.setNewCount(newCount);
        run.setUpdatedCount(updatedCount);
        run.setUnchangedCount(unchangedCount);
        run.setRejectedCount(parsed.preview().getRejectedCount());
        run.setReviewCount(reviewCount);
        run.setStatus("COMPLETED");
        run.setCompletedAt(LocalDateTime.now());
        run = runRepository.save(run);

        if (!developmentFixture) {
            healthService.recordImportSuccess(OnetIngestionAdapter.SOURCE_NAME, sourceVersion);
        }
        auditService.record(adminId, adminEmail, "DATA_IMPORT_STAGE", "DATA_INGESTION_RUN", run.getId(),
                "NONE", "Staged " + stagedRecords.size() + " O*NET records (fixture=" + developmentFixture + ").", "SUCCESS", clientIp);
        return run;
    }

    private DataIngestionRun stageBlsRelease(DataIngestionRun run, byte[] payload, String sourceVersion,
                                             boolean developmentFixture, String adminId, String adminEmail, String clientIp) {
        BlsMarketAdapter.ParseResult parsed = blsAdapter.parseReleaseStream(
                new ByteArrayInputStream(payload), sourceVersion, developmentFixture);
        if (!parsed.preview().isValid()) {
            throw new BadRequestException("BLS import validation failed with " + parsed.preview().getErrors().size() + " issue(s).");
        }

        int newCount = 0;
        int unchangedCount = 0;
        int rejectedCount = parsed.preview().getRejectedCount();

        for (BlsMarketAdapter.BlsObservationRecord rec : parsed.records()) {
            Optional<Career> careerOpt = careerRepository.findById(rec.getCareerId());
            if (careerOpt.isEmpty()) {
                rejectedCount++;
                continue;
            }
            boolean duplicate = observationRepository.findByCareerIdAndGeographyOrderByRetrievedAtDesc(rec.getCareerId(), "US")
                    .stream().anyMatch(o ->
                            "BLS".equalsIgnoreCase(o.getSource())
                                    && rec.getMetricType().equalsIgnoreCase(o.getMetricType())
                                    && Objects.equals(rec.getNumericValue(), o.getNumericValue())
                                    && Objects.equals(rec.getPeriodStart(), o.getPeriodStart())
                                    && Objects.equals(rec.getPeriodEnd(), o.getPeriodEnd()));
            if (duplicate) {
                unchangedCount++;
                continue;
            }

            MarketObservation obs = MarketObservation.builder()
                    .id(UUID.randomUUID().toString())
                    .career(careerOpt.get())
                    .source(BlsMarketAdapter.SOURCE_NAME)
                    .sourceExternalId(rec.getSocCode())
                    .sourceVersion(developmentFixture ? sourceVersion + " [DEVELOPMENT_FIXTURE]" : sourceVersion)
                    .metricType(rec.getMetricType())
                    .numericValue(rec.getNumericValue())
                    .textValue(rec.getTextValue())
                    .unit(rec.getUnit())
                    .currency(rec.getCurrency())
                    .geography("US")
                    .periodStart(rec.getPeriodStart())
                    .periodEnd(rec.getPeriodEnd())
                    .sampleSize(rec.getSampleSize())
                    .coverage(rec.getCoverage())
                    .methodology(developmentFixture ? "DEVELOPMENT_FIXTURE" : rec.getMethodology())
                    .confidence(developmentFixture ? "INSUFFICIENT_DATA" : rec.getConfidence())
                    .isProjection(Boolean.TRUE.equals(rec.getIsProjection()))
                    .dataClassification(developmentFixture ? "DEVELOPMENT_FIXTURE" : "OFFICIAL_RELEASE")
                    .isSyntheticFixture(developmentFixture)
                    .retrievedAt(LocalDateTime.now())
                    .build();
            observationRepository.save(obs);
            newCount++;
        }

        run.setRecordCount(parsed.records().size());
        run.setNewCount(newCount);
        run.setUnchangedCount(unchangedCount);
        run.setRejectedCount(rejectedCount);
        run.setPublishedCount(newCount);
        run.setStatus("COMPLETED");
        run.setCompletedAt(LocalDateTime.now());
        run = runRepository.save(run);

        if (!developmentFixture && newCount > 0) {
            healthService.recordImportSuccess(BlsMarketAdapter.SOURCE_NAME, sourceVersion);
        }
        auditService.record(adminId, adminEmail, "DATA_IMPORT_STAGE", "DATA_INGESTION_RUN", run.getId(),
                "NONE", "Imported " + newCount + " BLS US observations (fixture=" + developmentFixture + ").", "SUCCESS", clientIp);
        return run;
    }

    private String normalizeActiveProvider(String provider) {
        String upper = provider == null ? "" : provider.trim().toUpperCase(Locale.ROOT);
        if (healthService.isRetiredSource(upper)) {
            throw new BadRequestException("Provider " + upper + " is retired. Only ONET and BLS are active Phase 1 external data sources.");
        }
        if (healthService.isDeferredSource(upper)) {
            throw new BadRequestException("Provider " + upper + " is deferred from the Phase 1 ten-career demonstration. Only ONET and BLS are active.");
        }
        if (!healthService.isActiveSource(upper)) {
            throw new BadRequestException("Unsupported provider: " + upper + ". Allowed active providers: ONET, BLS.");
        }
        return upper;
    }

    private Map<String, Career> loadOnetMappingCache() {
        Map<String, Career> cache = new HashMap<>();
        for (CareerExternalMapping m : externalMappingRepository.findBySource(OnetIngestionAdapter.SOURCE_NAME)) {
            cache.put(m.getExternalId(), m.getCareer());
        }
        return cache;
    }

    private Map<String, Career> loadCareerTitleCache() {
        Map<String, Career> cache = new HashMap<>();
        for (Career c : careerRepository.findAll()) {
            cache.put(c.getTitle().toLowerCase(Locale.ROOT).trim(), c);
        }
        return cache;
    }

    private Map<String, Career> loadAliasCache() {
        Map<String, Career> cache = new HashMap<>();
        for (CareerAlias a : aliasRepository.findAll()) {
            cache.put(a.getAliasTitle().toLowerCase(Locale.ROOT).trim(), a.getCareer());
        }
        return cache;
    }

    private Career matchCareer(OnetIngestionAdapter.OnetOccupationRecord rec, Map<String, Career> mappingCache,
                               Map<String, Career> titleCache, Map<String, Career> aliasCache) {
        Career matched = mappingCache.get(rec.getSocCode());
        if (matched != null) return matched;
        matched = titleCache.get(rec.getTitle().toLowerCase(Locale.ROOT).trim());
        if (matched != null) return matched;
        if (rec.getAlternateTitles() != null) {
            for (String alt : rec.getAlternateTitles()) {
                Career byAlias = aliasCache.get(alt.toLowerCase(Locale.ROOT).trim());
                if (byAlias != null) return byAlias;
            }
        }
        return null;
    }

    private boolean isChanged(Career existing, OnetIngestionAdapter.OnetOccupationRecord incoming) {
        boolean titleDiff = !existing.getTitle().equalsIgnoreCase(incoming.getTitle());
        boolean descDiff = existing.getDescription() != null && !existing.getDescription().equalsIgnoreCase(incoming.getDescription());
        return titleDiff || descDiff;
    }

    private String sha256Hex(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception e) {
            return "unknown";
        }
    }
}
