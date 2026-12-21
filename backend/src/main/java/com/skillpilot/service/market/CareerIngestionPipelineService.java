package com.skillpilot.service.market;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CareerIngestionPipelineService {

    private final OnetIngestionAdapter onetAdapter;
    private final EscoIngestionAdapter escoAdapter;
    private final DataIngestionRunRepository runRepository;
    private final StagedCareerRecordRepository stagedRecordRepository;
    private final CareerRepository careerRepository;
    private final CareerExternalMappingRepository externalMappingRepository;
    private final CareerAliasRepository aliasRepository;
    private final MarketSourceHealthService healthService;
    private final ObjectMapper objectMapper;

    @Transactional
    public DataIngestionRun runOnetIngestion(String triggerType, String createdBy) {
        log.info("Starting O*NET bulk ingestion pipeline triggered by: {}", triggerType);

        DataIngestionRun run = DataIngestionRun.builder()
                .id(UUID.randomUUID().toString())
                .source(OnetIngestionAdapter.SOURCE_NAME)
                .sourceVersion(OnetIngestionAdapter.CURRENT_VERSION)
                .triggerType(triggerType != null ? triggerType : "MANUAL")
                .status("IN_PROGRESS")
                .startedAt(LocalDateTime.now())
                .createdBy(createdBy != null ? createdBy : "system")
                .build();
        run = runRepository.save(run);

        try {
            List<OnetIngestionAdapter.OnetOccupationRecord> records = onetAdapter.fetchOnetCatalog();
            int recordCount = records.size();
            int newCount = 0;
            int updatedCount = 0;
            int unchangedCount = 0;
            int reviewCount = 0;

            // Prefetch lookup caches for high-performance delta detection
            Map<String, Career> mappingCache = new HashMap<>();
            for (CareerExternalMapping m : externalMappingRepository.findBySource(OnetIngestionAdapter.SOURCE_NAME)) {
                mappingCache.put(m.getExternalId(), m.getCareer());
            }

            Map<String, Career> careerByTitleCache = new HashMap<>();
            for (Career c : careerRepository.findAll()) {
                careerByTitleCache.put(c.getTitle().toLowerCase().trim(), c);
            }

            Map<String, Career> aliasCache = new HashMap<>();
            for (CareerAlias a : aliasRepository.findAll()) {
                aliasCache.put(a.getAliasTitle().toLowerCase().trim(), a.getCareer());
            }

            List<StagedCareerRecord> stagedRecords = new ArrayList<>(recordCount);

            for (OnetIngestionAdapter.OnetOccupationRecord rec : records) {
                // 1. External ID Match
                Career matchedCareer = mappingCache.get(rec.getSocCode());
                String mappingStatus = "UNMAPPED";
                String confidence = "MEDIUM";

                if (matchedCareer != null) {
                    mappingStatus = "EXACT_MATCH";
                    confidence = "HIGH";
                } else {
                    // 2. Title & Alias Match
                    matchedCareer = careerByTitleCache.get(rec.getTitle().toLowerCase().trim());
                    if (matchedCareer != null) {
                        mappingStatus = "HIGH_CONFIDENCE";
                        confidence = "HIGH";
                    } else if (rec.getAlternateTitles() != null) {
                        for (String alt : rec.getAlternateTitles()) {
                            Career aliasMatch = aliasCache.get(alt.toLowerCase().trim());
                            if (aliasMatch != null) {
                                matchedCareer = aliasMatch;
                                mappingStatus = "HIGH_CONFIDENCE";
                                confidence = "HIGH";
                                break;
                            }
                        }
                    }
                }

                // 3. Delta Detection (NEW, UPDATED, UNCHANGED)
                String changeType;
                Map<String, Object> diffSummary = new HashMap<>();

                if (matchedCareer == null) {
                    changeType = "NEW";
                    newCount++;
                    reviewCount++;
                    diffSummary.put("status", "NEW_CAREER_DISCOVERED");
                    diffSummary.put("socCode", rec.getSocCode());
                } else {
                    boolean titleDiff = !matchedCareer.getTitle().equalsIgnoreCase(rec.getTitle());
                    boolean descDiff = matchedCareer.getDescription() != null && !matchedCareer.getDescription().equalsIgnoreCase(rec.getDescription());

                    if (titleDiff || descDiff) {
                        changeType = "UPDATED";
                        updatedCount++;
                        reviewCount++;
                        diffSummary.put("existingCareerId", matchedCareer.getId());
                        diffSummary.put("existingTitle", matchedCareer.getTitle());
                        diffSummary.put("incomingTitle", rec.getTitle());
                    } else {
                        changeType = "UNCHANGED";
                        unchangedCount++;
                    }
                }

                // 4. Staging
                String skillsJson = rec.getSkills() != null ? objectMapper.writeValueAsString(rec.getSkills()) : "[]";
                String aliasesJson = rec.getAlternateTitles() != null ? objectMapper.writeValueAsString(rec.getAlternateTitles()) : "[]";
                String diffJson = objectMapper.writeValueAsString(diffSummary);

                String derivedCareerId = matchedCareer != null ? matchedCareer.getId() :
                        "career-" + rec.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-");
                if (derivedCareerId.length() > 64) {
                    derivedCareerId = derivedCareerId.substring(0, 64);
                }

                LocalDateTime recordTime = "UPDATED".equals(changeType) ?
                        LocalDateTime.now().plusSeconds(10) : LocalDateTime.now();

                StagedCareerRecord staged = StagedCareerRecord.builder()
                        .id(UUID.randomUUID().toString())
                        .ingestionRun(run)
                        .source(OnetIngestionAdapter.SOURCE_NAME)
                        .sourceExternalId(rec.getSocCode())
                        .sourceTitle(rec.getTitle())
                        .proposedCareerId(derivedCareerId)
                        .proposedTitle(rec.getTitle())
                        .proposedCategory(rec.getCategory() != null ? rec.getCategory() : "Technology")
                        .proposedDescription(rec.getDescription())
                        .changeType(changeType)
                        .reviewStatus("PENDING_REVIEW")
                        .mappingStatus(mappingStatus)
                        .confidence(confidence)
                        .stagedSkillsJson(skillsJson)
                        .stagedAliasesJson(aliasesJson)
                        .diffSummaryJson(diffJson)
                        .validationIssues(null)
                        .createdAt(recordTime)
                        .build();

                stagedRecords.add(staged);
            }

            stagedRecordRepository.saveAll(stagedRecords);

            run.setRecordCount(recordCount);
            run.setNewCount(newCount);
            run.setUpdatedCount(updatedCount);
            run.setUnchangedCount(unchangedCount);
            run.setReviewCount(reviewCount);
            run.setStatus("COMPLETED");
            run.setCompletedAt(LocalDateTime.now());
            run = runRepository.save(run);

            healthService.recordSuccess(OnetIngestionAdapter.SOURCE_NAME, OnetIngestionAdapter.CURRENT_VERSION);
            log.info("O*NET bulk ingestion completed. Discovered: {}, New: {}, Updated: {}, Unchanged: {}",
                    recordCount, newCount, updatedCount, unchangedCount);

            return run;
        } catch (Exception e) {
            log.error("O*NET bulk ingestion pipeline failed: {}", e.getMessage(), e);
            run.setStatus("FAILED");
            run.setErrorLog(e.getMessage());
            run.setCompletedAt(LocalDateTime.now());
            healthService.recordFailure(OnetIngestionAdapter.SOURCE_NAME, e.getMessage());
            return runRepository.save(run);
        }
    }

    @Transactional
    public DataIngestionRun runEscoIngestion(String triggerType, String createdBy) {
        log.info("Starting ESCO enrichment ingestion pipeline...");

        DataIngestionRun run = DataIngestionRun.builder()
                .id(UUID.randomUUID().toString())
                .source(EscoIngestionAdapter.SOURCE_NAME)
                .sourceVersion(EscoIngestionAdapter.CURRENT_VERSION)
                .triggerType(triggerType != null ? triggerType : "MANUAL")
                .status("IN_PROGRESS")
                .startedAt(LocalDateTime.now())
                .createdBy(createdBy != null ? createdBy : "system")
                .build();
        run = runRepository.save(run);

        try {
            List<EscoIngestionAdapter.EscoOccupationRecord> records = escoAdapter.fetchEscoCatalog();
            int recordCount = records.size();
            int newCount = 0;
            int updatedCount = 0;
            int unchangedCount = 0;
            int reviewCount = 0;

            for (EscoIngestionAdapter.EscoOccupationRecord rec : records) {
                List<CareerExternalMapping> mappings = externalMappingRepository
                        .findBySourceAndExternalId(EscoIngestionAdapter.SOURCE_NAME, rec.getEscoUri());

                Career matchedCareer = null;
                String mappingStatus = "UNMAPPED";
                String confidence = "MEDIUM";

                if (!mappings.isEmpty()) {
                    matchedCareer = mappings.get(0).getCareer();
                    mappingStatus = "EXACT_MATCH";
                    confidence = "HIGH";
                } else {

                    Optional<Career> byTitle = careerRepository.findByTitle(rec.getPreferredLabel());
                    if (byTitle.isPresent()) {
                        matchedCareer = byTitle.get();
                        mappingStatus = "HIGH_CONFIDENCE";
                        confidence = "HIGH";
                    }
                }

                String changeType = (matchedCareer == null) ? "NEW" : "UPDATED";
                if ("NEW".equals(changeType)) newCount++; else updatedCount++;
                reviewCount++;

                Map<String, Object> diff = new HashMap<>();
                diff.put("escoUri", rec.getEscoUri());
                diff.put("iscoCode", rec.getIscoCode());
                if (matchedCareer != null) {
                    diff.put("existingCareerId", matchedCareer.getId());
                }

                String aliasesJson = rec.getAltLabels() != null ? objectMapper.writeValueAsString(rec.getAltLabels()) : "[]";

                StagedCareerRecord staged = StagedCareerRecord.builder()
                        .id(UUID.randomUUID().toString())
                        .ingestionRun(run)
                        .source(EscoIngestionAdapter.SOURCE_NAME)
                        .sourceExternalId(rec.getEscoUri())
                        .sourceTitle(rec.getPreferredLabel())
                        .proposedCareerId(matchedCareer != null ? matchedCareer.getId() : "career-esco-" + rec.getIscoCode())
                        .proposedTitle(rec.getPreferredLabel())
                        .proposedCategory("Technology")
                        .proposedDescription(rec.getDescription())
                        .changeType(changeType)
                        .reviewStatus("PENDING_REVIEW")
                        .mappingStatus(mappingStatus)
                        .confidence(confidence)
                        .stagedSkillsJson("[]")
                        .stagedAliasesJson(aliasesJson)
                        .diffSummaryJson(objectMapper.writeValueAsString(diff))
                        .createdAt(LocalDateTime.now())
                        .build();

                stagedRecordRepository.save(staged);
            }

            run.setRecordCount(recordCount);
            run.setNewCount(newCount);
            run.setUpdatedCount(updatedCount);
            run.setUnchangedCount(unchangedCount);
            run.setReviewCount(reviewCount);
            run.setStatus("COMPLETED");
            run.setCompletedAt(LocalDateTime.now());
            run = runRepository.save(run);

            healthService.recordSuccess(EscoIngestionAdapter.SOURCE_NAME, EscoIngestionAdapter.CURRENT_VERSION);
            return run;
        } catch (Exception e) {
            log.error("ESCO ingestion failed: {}", e.getMessage(), e);
            run.setStatus("FAILED");
            run.setErrorLog(e.getMessage());
            run.setCompletedAt(LocalDateTime.now());
            healthService.recordFailure(EscoIngestionAdapter.SOURCE_NAME, e.getMessage());
            return runRepository.save(run);
        }
    }
}
