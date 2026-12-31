package com.skillpilot.service.market;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.PublishStagedCareersRequest;
import com.skillpilot.entity.*;
import com.skillpilot.entity.okb.CareerRiasecProfile;
import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.repository.okb.CareerRiasecProfileRepository;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.DatasetIntegrityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CareerMarketPublishingService {

    private final StagedCareerRecordRepository stagedRecordRepository;
    private final CareerRepository careerRepository;
    private final CareerExternalMappingRepository externalMappingRepository;
    private final CareerAliasRepository aliasRepository;
    private final CareerDatasetVersionRepository datasetVersionRepository;
    private final SkillRepository skillRepository;
    private final CareerSkillRequirementRepository requirementRepository;
    private final CareerRiasecProfileRepository careerRiasecProfileRepository;
    private final AdminAuditService auditService;
    private final DatasetIntegrityService integrityService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Map<String, Object> buildPublishPreview(List<String> requestedRecordIds) {
        List<StagedCareerRecord> allApproved = stagedRecordRepository.findByReviewStatus("APPROVED");
        Set<String> selectedSet = new LinkedHashSet<>();
        if (requestedRecordIds != null) {
            for (String raw : requestedRecordIds) {
                if (raw != null && !raw.isBlank()) {
                    selectedSet.add(raw.trim());
                }
            }
        }
        boolean explicitSelection = !selectedSet.isEmpty();

        Optional<CareerDatasetVersion> currentOpt = datasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE");
        String currentVersion = currentOpt.map(CareerDatasetVersion::getVersion).orElse("golden-2026.10");
        String proposedVersion = incrementVersion(currentVersion);
        long currentActiveCareers = careerRepository.countByIsActiveTrue();

        List<Map<String, Object>> recordPreviews = new ArrayList<>();
        List<String> validationWarnings = new ArrayList<>();

        int readyCount = 0;
        int incompleteCount = 0;
        int newCareers = 0;
        int updatedCareers = 0;
        int newRiasec = 0;
        int missingRiasec = 0;
        int excludedSourceSkills = 0;

        for (StagedCareerRecord rec : allApproved) {
            boolean isSelected = !explicitSelection || selectedSet.contains(rec.getId());
            List<String> issues = new ArrayList<>();

            String careerId = rec.getProposedCareerId();
            boolean existsInCareers = (careerId != null && !careerId.isBlank() && careerRepository.existsById(careerId))
                    || (rec.getProposedTitle() != null && !rec.getProposedTitle().isBlank() && careerRepository.findByTitle(rec.getProposedTitle()).isPresent());

            if (rec.getProposedTitle() == null || rec.getProposedTitle().isBlank()) issues.add("Missing proposedTitle");
            if (rec.getProposedCategory() == null || rec.getProposedCategory().isBlank()) issues.add("Missing proposedCategory");
            if (rec.getProposedDescription() == null || rec.getProposedDescription().isBlank()) issues.add("Missing proposedDescription");

            boolean hasPhase4Riasec = false;
            boolean riasecComplete = false;
            Map<String, Object> riasecNormalized = null;
            int pendingSkills = 0;
            boolean hasOverlap = false;

            if (rec.getDiffSummaryJson() != null && !rec.getDiffSummaryJson().isBlank()) {
                try {
                    JsonNode diff = objectMapper.readTree(rec.getDiffSummaryJson());
                    if (Phase4CandidateStagingService.BUNDLE_TYPE.equals(diff.path("bundleType").asText(""))) {
                        hasPhase4Riasec = true;
                        JsonNode raw = diff.path("riasecRaw1to7");
                        JsonNode norm = diff.path("riasecNormalized0to100");
                        boolean allPresent = true;
                        for (String d : List.of("R", "I", "A", "S", "E", "C")) {
                            if (!raw.has(d) || !raw.get(d).isNumber() || !norm.has(d) || !norm.get(d).isNumber()) {
                                allPresent = false;
                                break;
                            }
                        }
                        riasecComplete = allPresent;
                        if (allPresent) {
                            riasecNormalized = objectMapper.convertValue(norm, new TypeReference<Map<String, Object>>() {});
                        } else {
                            issues.add("Incomplete Phase 4 RIASEC profile (requires 6/6 R,I,A,S,E,C)");
                        }
                        if (diff.path("sourceSkillsPendingReview").isArray()) {
                            pendingSkills = diff.path("sourceSkillsPendingReview").size();
                        }
                        hasOverlap = diff.path("overlapNotice").path("warning").asBoolean(false);
                    }
                } catch (Exception e) {
                    issues.add("Unparseable diff_summary_json");
                }
            }

            boolean ready = issues.isEmpty();
            if (ready) readyCount++;
            else incompleteCount++;

            if (isSelected) {
                if (existsInCareers) updatedCareers++;
                else if (ready) newCareers++;
                if (hasPhase4Riasec && riasecComplete) newRiasec++;
                else missingRiasec++;
                excludedSourceSkills += pendingSkills;
                if (hasOverlap) {
                    validationWarnings.add("[" + rec.getSourceExternalId() + "] " + rec.getProposedTitle()
                            + " overlaps with historical staged record(s) or existing career mapping(s).");
                }
                if (!ready) {
                    validationWarnings.add("[" + rec.getSourceExternalId() + "] " + String.join("; ", issues));
                }
            }

            List<CareerExternalMapping> existingMappings = externalMappingRepository.findBySourceAndExternalId(rec.getSource(), rec.getSourceExternalId());

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", rec.getId());
            item.put("source", rec.getSource());
            item.put("sourceVersion", rec.getIngestionRun() != null ? rec.getIngestionRun().getSourceVersion() : null);
            item.put("triggerType", rec.getIngestionRun() != null ? rec.getIngestionRun().getTriggerType() : null);
            item.put("sourceExternalId", rec.getSourceExternalId());
            item.put("proposedCareerId", rec.getProposedCareerId());
            item.put("proposedTitle", rec.getProposedTitle());
            item.put("proposedCategory", rec.getProposedCategory());
            item.put("reviewedBy", rec.getReviewedBy());
            item.put("reviewedAt", rec.getReviewedAt());
            item.put("changeType", existsInCareers ? "UPDATE" : "NEW");
            item.put("readyForPublication", ready);
            item.put("validationIssues", issues);
            item.put("hasPhase4Riasec", hasPhase4Riasec);
            item.put("riasecComplete", riasecComplete);
            item.put("riasecNormalized", riasecNormalized);
            item.put("pendingSourceSkillsCount", pendingSkills);
            item.put("hasOverlapWarning", hasOverlap);
            item.put("existingCareerMappingsCount", existingMappings.size());
            item.put("selected", isSelected);
            recordPreviews.add(item);
        }

        Map<String, Object> preview = new LinkedHashMap<>();
        preview.put("currentActiveVersion", currentVersion);
        preview.put("proposedVersion", proposedVersion);
        preview.put("currentActiveCareerCount", currentActiveCareers);
        preview.put("projectedActiveCareerCount", currentActiveCareers + newCareers);
        preview.put("approvedTotalCount", allApproved.size());
        preview.put("approvedReadyCount", readyCount);
        preview.put("approvedIncompleteCount", incompleteCount);
        preview.put("pendingReviewCount", stagedRecordRepository.countByReviewStatus("PENDING_REVIEW"));
        preview.put("rejectedCount", stagedRecordRepository.countByReviewStatus("REJECTED"));
        preview.put("publishedCount", stagedRecordRepository.countByReviewStatus("PUBLISHED"));
        preview.put("newCareersCount", newCareers);
        preview.put("updatedCareersCount", updatedCareers);
        preview.put("newRiasecProfilesCount", newRiasec);
        preview.put("missingRiasecProfilesCount", missingRiasec);
        preview.put("excludedSourceSkillsCount", excludedSourceSkills);
        preview.put("validationWarnings", validationWarnings);
        preview.put("approvedRecords", recordPreviews);
        return preview;
    }

    @Transactional
    public Map<String, Object> publishApprovedRecords(PublishStagedCareersRequest req, String adminId, String adminEmail, String clientIp) {
        List<StagedCareerRecord> approvedRecords;
        if (req.getRecordIds() != null && !req.getRecordIds().isEmpty()) {
            Set<String> requestedIds = new LinkedHashSet<>();
            for (String rawId : req.getRecordIds()) {
                if (rawId != null && !rawId.isBlank()) {
                    requestedIds.add(rawId.trim());
                }
            }
            if (requestedIds.isEmpty()) {
                throw new BadRequestException("Provided recordIds list contains no valid staged record IDs.");
            }
            List<StagedCareerRecord> selected = stagedRecordRepository.findAllById(requestedIds);
            if (selected.size() != requestedIds.size()) {
                throw new BadRequestException("One or more requested staged record IDs do not exist.");
            }
            for (StagedCareerRecord r : selected) {
                if (!"APPROVED".equalsIgnoreCase(r.getReviewStatus())) {
                    throw new BadRequestException("Staged record [" + r.getId()
                            + "] is not APPROVED (current status: " + r.getReviewStatus() + ").");
                }
            }
            approvedRecords = selected;
        } else {
            approvedRecords = stagedRecordRepository.findByReviewStatus("APPROVED");
        }
        if (approvedRecords.isEmpty()) {
            throw new BadRequestException("No approved staged records found to publish. Please review and approve staged records first.");
        }

        log.info("Publishing {} approved staged career records under dataset version: {}",
                approvedRecords.size(), req.getVersionName());

        int createdCareers = 0;
        int updatedCareers = 0;
        int createdMappings = 0;
        int updatedMappings = 0;
        int preservedMappings = 0;
        int createdSkillRequirements = 0;
        int preservedSkillRequirements = 0;

        for (StagedCareerRecord rec : approvedRecords) {
            String careerId = rec.getProposedCareerId();
            Optional<Career> existingOpt = (careerId != null && !careerId.isBlank())
                    ? careerRepository.findById(careerId)
                    : Optional.empty();
            if (existingOpt.isEmpty() && rec.getProposedTitle() != null && !rec.getProposedTitle().isBlank()) {
                existingOpt = careerRepository.findByTitle(rec.getProposedTitle());
            }
            Career career;

            if (existingOpt.isPresent()) {
                career = existingOpt.get();
                // P4-D3: Never overwrite valid existing values with null or blank staged values
                boolean changed = false;
                if (rec.getProposedDescription() != null && !rec.getProposedDescription().isBlank()) {
                    career.setDescription(rec.getProposedDescription().trim());
                    changed = true;
                }
                if (rec.getProposedCategory() != null && !rec.getProposedCategory().isBlank()) {
                    career.setCategory(rec.getProposedCategory().trim());
                    changed = true;
                }
                if (changed) {
                    career.setUpdatedAt(LocalDateTime.now());
                }
                updatedCareers++;
            } else {
                if (rec.getProposedTitle() == null || rec.getProposedTitle().isBlank()) {
                    throw new BadRequestException("Cannot publish new career for staged record [" + rec.getSourceExternalId()
                            + "]: proposedTitle is required.");
                }
                if (rec.getProposedCategory() == null || rec.getProposedCategory().isBlank()) {
                    throw new BadRequestException("Cannot publish new career [" + rec.getProposedTitle()
                            + "]: proposedCategory is required.");
                }
                if (rec.getProposedDescription() == null || rec.getProposedDescription().isBlank()) {
                    throw new BadRequestException("Cannot publish new career [" + rec.getProposedTitle()
                            + "]: proposedDescription is required.");
                }
                String safeId = careerId != null && !careerId.isBlank() ? careerId :
                        "career-" + rec.getProposedTitle().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
                if (safeId.length() > 64) {
                    safeId = safeId.substring(0, 64);
                }
                // P4-D3: New ingested careers never self-promote to PRIMARY_DEMO; explicit safe default is SECONDARY
                career = Career.builder()
                        .id(safeId)
                        .title(rec.getProposedTitle().trim())
                        .category(rec.getProposedCategory().trim())
                        .description(rec.getProposedDescription().trim())
                        .isActive(true)
                        .demoScope("SECONDARY")
                        .typicalRoles(new ArrayList<>(Collections.singletonList(rec.getProposedTitle().trim())))
                        .recommendedPrerequisites(new ArrayList<>())
                        .requiredSkills(new ArrayList<>())
                        .externalMappings(new ArrayList<>())
                        .aliases(new ArrayList<>())
                        .build();
                createdCareers++;
            }
            career = careerRepository.save(career);

            // 1. P4-D1: External Mapping with faithful confidence, sourceVersion, reviewStatus, and rationale
            String normalizedConfidence = normalizeAndValidateConfidence(rec);
            String sourceVersion = (rec.getIngestionRun() != null
                    && rec.getIngestionRun().getSourceVersion() != null
                    && !rec.getIngestionRun().getSourceVersion().isBlank())
                    ? rec.getIngestionRun().getSourceVersion().trim()
                    : null;
            String targetReviewStatus = determinePublishedMappingReviewStatus(rec);
            String rationale = buildMappingRationale(rec);

            Optional<CareerExternalMapping> existingMappingOpt = externalMappingRepository
                    .findByCareerIdAndSourceAndExternalId(career.getId(), rec.getSource(), rec.getSourceExternalId());

            if (existingMappingOpt.isEmpty()) {
                CareerExternalMapping mapping = CareerExternalMapping.builder()
                        .id(UUID.randomUUID().toString())
                        .career(career)
                        .source(rec.getSource())
                        .externalId(rec.getSourceExternalId())
                        .sourceVersion(sourceVersion)
                        .mappingConfidence(normalizedConfidence)
                        .reviewStatus(targetReviewStatus)
                        .mappingRationale(rationale)
                        .build();
                externalMappingRepository.save(mapping);
                createdMappings++;
            } else {
                CareerExternalMapping existingMapping = existingMappingOpt.get();
                boolean mappingUpdated = false;
                // Only update mappings still in PENDING_REVIEW; preserve curated/historical/superseded statuses
                if ("PENDING_REVIEW".equalsIgnoreCase(existingMapping.getReviewStatus())) {
                    existingMapping.setMappingConfidence(normalizedConfidence);
                    existingMapping.setReviewStatus(targetReviewStatus);
                    if (rationale != null && !rationale.isBlank()) {
                        existingMapping.setMappingRationale(rationale);
                    }
                    mappingUpdated = true;
                }
                if ((existingMapping.getSourceVersion() == null || existingMapping.getSourceVersion().isBlank())
                        && sourceVersion != null) {
                    existingMapping.setSourceVersion(sourceVersion);
                    mappingUpdated = true;
                }
                if (mappingUpdated) {
                    externalMappingRepository.save(existingMapping);
                    updatedMappings++;
                } else {
                    preservedMappings++;
                }
            }

            // 2. P4-D2: Parse, validate, and idempotently publish staged_skills_json
            int[] skillCounts = publishStagedSkills(career, rec);
            createdSkillRequirements += skillCounts[0];
            preservedSkillRequirements += skillCounts[1];

            // 2b. Phase 4 ICT Expansion: atomically publish linked APPROVED CareerRiasecProfile when present
            publishPhase4RiasecProfileIfPresent(career, rec, adminId);

            // 3. Aliases
            if (rec.getStagedAliasesJson() != null && !rec.getStagedAliasesJson().isBlank()) {
                try {
                    List<String> aliases = objectMapper.readValue(rec.getStagedAliasesJson(), new TypeReference<List<String>>() {});
                    for (String alias : aliases) {
                        if (alias != null && !alias.isBlank()
                                && !aliasRepository.existsByCareerIdAndAliasTitleIgnoreCase(career.getId(), alias)) {
                            aliasRepository.save(CareerAlias.builder()
                                    .id(UUID.randomUUID().toString())
                                    .career(career)
                                    .aliasTitle(alias.trim())
                                    .source(rec.getSource() + "_IMPORT")
                                    .build());
                        }
                    }
                } catch (Exception e) {
                    log.warn("Failed to parse staged aliases JSON for {}: {}", career.getId(), e.getMessage());
                }
            }

            rec.setReviewStatus("PUBLISHED");
            stagedRecordRepository.save(rec);
        }

        // 3. Increment Dataset Version
        Optional<CareerDatasetVersion> currentOpt = datasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE");
        currentOpt.ifPresent(curr -> {
            curr.setStatus("ARCHIVED");
            datasetVersionRepository.save(curr);
        });

        String targetVersion = req.getVersionName();
        if (targetVersion == null || targetVersion.isBlank()) {
            if (currentOpt.isPresent()) {
                targetVersion = incrementVersion(currentOpt.get().getVersion());
            } else {
                targetVersion = "golden-2026.11";
            }
        }

        long totalActiveCareers = careerRepository.countByIsActiveTrue();
        String desc = req.getDescription();
        if (desc == null || desc.isBlank()) {
            desc = req.getNotes() != null && !req.getNotes().isBlank() ? req.getNotes() :
                    "Published from automated ingestion and admin review.";
        }

        CareerDatasetVersion newVersion = CareerDatasetVersion.builder()
                .id(targetVersion)
                .version(targetVersion)
                .name("SkillPilot Golden Catalog " + targetVersion)
                .status("ACTIVE")
                .careerCount((int) totalActiveCareers)
                .description(desc)
                .publishedAt(LocalDateTime.now())
                .build();
        datasetVersionRepository.save(newVersion);

        // 4. Audit Trail
        auditService.record(
                adminId != null ? adminId : "system",
                adminEmail != null ? adminEmail : "admin@skillpilot.io",
                "DATASET_VERSION_PUBLISH",
                "DATASET_VERSION",
                newVersion.getVersion(),
                "Active Careers: " + (totalActiveCareers - createdCareers),
                "Active Careers: " + totalActiveCareers + " [Created: " + createdCareers + ", Updated: " + updatedCareers + "]",
                "SUCCESS",
                clientIp
        );

        // 5. Integrity Verification
        DatasetIntegrityService.DatasetIntegrityReport report = integrityService.runIntegrityChecks();

        Map<String, Object> result = new HashMap<>();
        result.put("status", "SUCCESS");
        result.put("newVersion", newVersion.getVersion());
        result.put("versionNumber", newVersion.getVersion());
        result.put("publishedCount", approvedRecords.size());
        result.put("publishedRecordsCount", approvedRecords.size());
        result.put("totalActiveCareers", totalActiveCareers);
        result.put("createdCareers", createdCareers);
        result.put("updatedCareers", updatedCareers);
        result.put("createdMappings", createdMappings);
        result.put("updatedMappings", updatedMappings);
        result.put("preservedMappings", preservedMappings);
        result.put("createdSkillRequirements", createdSkillRequirements);
        result.put("preservedSkillRequirements", preservedSkillRequirements);
        result.put("integrityStatus", report.getOverallStatus());
        result.put("integrityScore", report.getIntegrityScore());

        log.info("Dataset version [{}] published successfully with integrity score {}/100",
                newVersion.getVersion(), report.getIntegrityScore());

        return result;
    }

    private void publishPhase4RiasecProfileIfPresent(Career career, StagedCareerRecord rec, String adminId) {
        if (rec.getDiffSummaryJson() == null || rec.getDiffSummaryJson().isBlank()) {
            return;
        }
        JsonNode diff;
        try {
            diff = objectMapper.readTree(rec.getDiffSummaryJson());
        } catch (Exception e) {
            return;
        }
        if (!Phase4CandidateStagingService.BUNDLE_TYPE.equals(diff.path("bundleType").asText(""))) {
            return;
        }

        JsonNode norm = diff.path("riasecNormalized0to100");
        JsonNode raw = diff.path("riasecRaw1to7");
        for (String d : List.of("R", "I", "A", "S", "E", "C")) {
            if (!norm.has(d) || !norm.get(d).isNumber() || !raw.has(d) || !raw.get(d).isNumber()) {
                throw new BadRequestException("Cannot publish Phase 4 candidate [" + rec.getSourceExternalId()
                        + "]: missing RIASEC dimension " + d + " in staging metadata.");
            }
        }

        List<CareerRiasecProfile> existing = careerRiasecProfileRepository.findByCareerIdOrderByRevisionNumberDesc(career.getId());
        int nextRev = existing.isEmpty() ? 1 : existing.get(0).getRevisionNumber() + 1;
        for (CareerRiasecProfile prev : existing) {
            if (Boolean.TRUE.equals(prev.getIsCurrent())) {
                prev.setIsCurrent(false);
                if (prev.getReviewStatus() == OkbEnums.ReviewStatus.APPROVED) {
                    prev.setReviewStatus(OkbEnums.ReviewStatus.SUPERSEDED);
                }
                careerRiasecProfileRepository.saveAndFlush(prev);
            }
        }

        Map<String, Object> refs = new LinkedHashMap<>();
        refs.put("provider", "ONET");
        refs.put("sourceRelease", diff.path("sourceRelease").asText("31.1"));
        refs.put("sourceExternalId", rec.getSourceExternalId());
        refs.put("sourceScale", diff.path("sourceScaleRiasec").asText("ONET_1_7"));
        refs.put("riasecRaw1to7", objectMapper.convertValue(raw, Map.class));
        refs.put("riasecNormalized0to100", objectMapper.convertValue(norm, Map.class));
        refs.put("bundleSha256", diff.path("bundleSha256").asText(""));
        refs.put("stagedRecordId", rec.getId());

        String refsJson;
        try {
            refsJson = objectMapper.writeValueAsString(refs);
        } catch (Exception e) {
            throw new BadRequestException("Failed to serialize RIASEC provenance refs for " + rec.getSourceExternalId());
        }

        careerRiasecProfileRepository.saveAndFlush(CareerRiasecProfile.builder()
                .id("crp-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .career(career)
                .revisionNumber(nextRev)
                .isCurrent(true)
                .rScore(BigDecimal.valueOf(norm.get("R").asDouble()))
                .iScore(BigDecimal.valueOf(norm.get("I").asDouble()))
                .aScore(BigDecimal.valueOf(norm.get("A").asDouble()))
                .sScore(BigDecimal.valueOf(norm.get("S").asDouble()))
                .eScore(BigDecimal.valueOf(norm.get("E").asDouble()))
                .cScore(BigDecimal.valueOf(norm.get("C").asDouble()))
                .derivationMethod(OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE)
                .sourceRiasecRefsJson(refsJson)
                .curatorRationale("Approved from Phase 4 O*NET 31.1 staged candidate [" + rec.getSourceExternalId() + "].")
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED)
                .approvedBy(adminId != null && !adminId.isBlank() ? adminId : "admin")
                .approvedAt(LocalDateTime.now())
                .build());
    }

    private String normalizeAndValidateConfidence(StagedCareerRecord rec) {
        String raw = rec.getConfidence();
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("Cannot publish staged record [" + rec.getSourceExternalId()
                    + "]: confidence is missing. Valid values are HIGH, MEDIUM, LOW.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!Set.of("HIGH", "MEDIUM", "LOW").contains(normalized)) {
            throw new BadRequestException("Cannot publish staged record [" + rec.getSourceExternalId()
                    + "]: invalid confidence '" + raw + "'. Valid values are HIGH, MEDIUM, LOW.");
        }
        return normalized;
    }

    private String determinePublishedMappingReviewStatus(StagedCareerRecord rec) {
        if ("CONFLICT".equalsIgnoreCase(rec.getChangeType())
                || "LOW_CONFIDENCE".equalsIgnoreCase(rec.getMappingStatus())) {
            return "PENDING_REVIEW";
        }
        return "VERIFIED";
    }

    private String buildMappingRationale(StagedCareerRecord rec) {
        List<String> parts = new ArrayList<>();
        if (rec.getMappingStatus() != null && !rec.getMappingStatus().isBlank()) {
            parts.add("mappingStatus=" + rec.getMappingStatus().trim());
        }
        if (rec.getIngestionRun() != null && rec.getIngestionRun().getId() != null && !rec.getIngestionRun().getId().isBlank()) {
            parts.add("runId=" + rec.getIngestionRun().getId().trim());
        }
        if (rec.getReviewedBy() != null && !rec.getReviewedBy().isBlank()) {
            parts.add("reviewedBy=" + rec.getReviewedBy().trim());
        }
        if (rec.getReviewedAt() != null) {
            parts.add("reviewedAt=" + rec.getReviewedAt());
        }
        if (parts.isEmpty()) {
            return null;
        }
        String joined = "Published from approved staged record (" + String.join("; ", parts) + ")";
        return joined.length() > 500 ? joined.substring(0, 500) : joined;
    }

    /**
     * Parses, validates, and idempotently publishes staged_skills_json into career_skill_requirements.
     * Existing manually curated requirements are preserved unchanged.
     * Invalid JSON, missing/out-of-range fields, or unresolved skill names throw BadRequestException
     * to roll back the entire publish transaction atomically.
     *
     * @return int[]{createdCount, preservedCount}
     */
    private int[] publishStagedSkills(Career career, StagedCareerRecord rec) {
        String rawJson = rec.getStagedSkillsJson();
        if (rawJson == null || rawJson.isBlank()) {
            return new int[]{0, 0};
        }

        List<Map<String, Object>> skillItems;
        try {
            skillItems = objectMapper.readValue(rawJson, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            throw new BadRequestException("Invalid staged_skills_json for staged record [" + rec.getSourceExternalId()
                    + "]: " + e.getMessage());
        }

        if (skillItems == null || skillItems.isEmpty()) {
            return new int[]{0, 0};
        }

        int created = 0;
        int preserved = 0;
        Set<String> seenSkillIds = new HashSet<>();

        for (int i = 0; i < skillItems.size(); i++) {
            Map<String, Object> item = skillItems.get(i);
            if (item == null) {
                throw new BadRequestException("Invalid staged skill at index " + i + " for staged record ["
                        + rec.getSourceExternalId() + "]: entry is null.");
            }

            Object nameObj = item.get("skillName");
            if (!(nameObj instanceof String nameStr) || nameStr.isBlank()) {
                throw new BadRequestException("Invalid staged skill at index " + i + " for staged record ["
                        + rec.getSourceExternalId() + "]: skillName is required and must be a non-blank string.");
            }
            String trimmedName = nameStr.trim();

            Object levelObj = item.get("requiredLevel");
            Integer requiredLevel = parseValidRequiredLevel(levelObj, i, rec.getSourceExternalId(), trimmedName);

            Object essentialObj = item.get("isEssential");
            if (!(essentialObj instanceof Boolean isEssential)) {
                throw new BadRequestException("Invalid staged skill '" + trimmedName + "' at index " + i
                        + " for staged record [" + rec.getSourceExternalId()
                        + "]: isEssential is required and must be a boolean.");
            }

            Skill resolvedSkill = skillRepository.findByNameIgnoreCase(trimmedName)
                    .orElseThrow(() -> new BadRequestException("Unresolved staged skill '" + trimmedName
                            + "' for staged record [" + rec.getSourceExternalId()
                            + "]. Register the skill in the Skills catalog before publishing."));

            if (!seenSkillIds.add(resolvedSkill.getId())) {
                // Skip duplicate entries for the same skill within the same staged payload
                continue;
            }

            Optional<CareerSkillRequirement> existingReq = requirementRepository
                    .findByCareerIdAndSkillId(career.getId(), resolvedSkill.getId());
            if (existingReq.isPresent()) {
                // Preserve existing manually curated requirement unchanged
                preserved++;
            } else {
                CareerSkillRequirement req = CareerSkillRequirement.builder()
                        .id(UUID.randomUUID().toString())
                        .career(career)
                        .skill(resolvedSkill)
                        .requiredLevel(requiredLevel)
                        .isEssential(isEssential)
                        .build();
                requirementRepository.save(req);
                created++;
            }
        }

        return new int[]{created, preserved};
    }

    private Integer parseValidRequiredLevel(Object levelObj, int index, String externalId, String skillName) {
        if (levelObj == null) {
            throw new BadRequestException("Invalid staged skill '" + skillName + "' at index " + index
                    + " for staged record [" + externalId + "]: requiredLevel is required (integer 1-5).");
        }
        int level;
        if (levelObj instanceof Integer intVal) {
            level = intVal;
        } else if (levelObj instanceof Long longVal) {
            level = Math.toIntExact(longVal);
        } else {
            throw new BadRequestException("Invalid staged skill '" + skillName + "' at index " + index
                    + " for staged record [" + externalId + "]: requiredLevel must be an integer between 1 and 5.");
        }
        if (level < 1 || level > 5) {
            throw new BadRequestException("Invalid staged skill '" + skillName + "' at index " + index
                    + " for staged record [" + externalId + "]: requiredLevel " + level
                    + " is out of range (must be 1-5).");
        }
        return level;
    }

    private String incrementVersion(String prev) {
        if (prev == null || prev.isBlank()) {
            return "golden-2026.11";
        }
        try {
            int lastDot = prev.lastIndexOf('.');
            if (lastDot != -1 && lastDot < prev.length() - 1) {
                String prefix = prev.substring(0, lastDot + 1);
                String numStr = prev.substring(lastDot + 1);
                int num = Integer.parseInt(numStr);
                return prefix + (num + 1);
            }
        } catch (Exception ignored) {}
        return prev + ".1";
    }
}
