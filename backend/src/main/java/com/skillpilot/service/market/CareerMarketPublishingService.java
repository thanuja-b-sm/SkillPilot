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

        for (StagedCareerRecord rec : approvedRecords) {
            String careerId = rec.getProposedCareerId();
            Optional<Career> existingOpt = careerRepository.findById(careerId);
            if (existingOpt.isEmpty()) {
                existingOpt = careerRepository.findByTitle(rec.getProposedTitle());
            }
            Career career;

            if (existingOpt.isPresent()) {
                career = existingOpt.get();
                career.setDescription(rec.getProposedDescription());
                career.setCategory(rec.getProposedCategory());
                career.setUpdatedAt(LocalDateTime.now());
                updatedCareers++;
            } else {
                String safeId = careerId != null && !careerId.isBlank() ? careerId :
                        "career-" + rec.getProposedTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-");
                if (safeId.length() > 64) {
                    safeId = safeId.substring(0, 64);
                }
                career = Career.builder()
                        .id(safeId)
                        .title(rec.getProposedTitle())
                        .category(rec.getProposedCategory())
                        .description(rec.getProposedDescription())
                        .isActive(true)
                        .typicalRoles(new ArrayList<>(Collections.singletonList(rec.getProposedTitle())))
                        .recommendedPrerequisites(new ArrayList<>())
                        .requiredSkills(new ArrayList<>())
                        .externalMappings(new ArrayList<>())
                        .aliases(new ArrayList<>())
                        .build();
                createdCareers++;
            }
            career = careerRepository.save(career);

            // 1. External Mapping
            if (!externalMappingRepository.existsByCareerIdAndSourceAndExternalId(career.getId(), rec.getSource(), rec.getSourceExternalId())) {
                CareerExternalMapping mapping = CareerExternalMapping.builder()
                        .id(UUID.randomUUID().toString())
                        .career(career)
                        .source(rec.getSource())
                        .externalId(rec.getSourceExternalId())
                        .mappingConfidence("HIGH")
                        .build();
                externalMappingRepository.save(mapping);
            }

            // 2. Aliases
            if (rec.getStagedAliasesJson() != null && !rec.getStagedAliasesJson().isBlank()) {
                try {
                    List<String> aliases = objectMapper.readValue(rec.getStagedAliasesJson(), new TypeReference<List<String>>() {});
                    for (String alias : aliases) {
                        if (!aliasRepository.existsByCareerIdAndAliasTitleIgnoreCase(career.getId(), alias)) {
                            aliasRepository.save(CareerAlias.builder()
                                    .id(UUID.randomUUID().toString())
                                    .career(career)
                                    .aliasTitle(alias)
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
        result.put("integrityStatus", report.getOverallStatus());
        result.put("integrityScore", report.getIntegrityScore());

        log.info("Dataset version [{}] published successfully with integrity score {}/100",
                newVersion.getVersion(), report.getIntegrityScore());

        return result;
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
