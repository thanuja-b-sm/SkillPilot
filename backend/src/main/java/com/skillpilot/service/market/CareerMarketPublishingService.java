package com.skillpilot.service.market;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.PublishStagedCareersRequest;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.service.AdminAuditService;
import com.skillpilot.service.DatasetIntegrityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final AdminAuditService auditService;
    private final DatasetIntegrityService integrityService;
    private final ObjectMapper objectMapper;

    @Transactional
    public Map<String, Object> publishApprovedRecords(PublishStagedCareersRequest req, String adminId, String adminEmail, String clientIp) {
        List<StagedCareerRecord> approvedRecords = stagedRecordRepository.findByReviewStatus("APPROVED");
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
