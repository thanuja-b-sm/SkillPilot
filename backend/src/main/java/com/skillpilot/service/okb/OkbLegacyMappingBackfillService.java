package com.skillpilot.service.okb;

import com.skillpilot.entity.CareerExternalMapping;
import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbOccupationMapping;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.okb.OkbOccupationMappingRepository;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Phase 2 Stage D.1: Controlled, idempotent, one-time backfill of eligible legacy
 * career_external_mappings (ONET 31.1 only) into okb_occupation_mappings as PENDING_REVIEW.
 *
 * - NEVER modifies or deletes career_external_mappings.
 * - Uses canonical OkbMappingKey (NOT legacy:<id>) so legacy and generated candidates share identity.
 * - Stores original row ID in legacy_mapping_id for provenance.
 * - NEVER auto-approves any mapping.
 */
@Service
@RequiredArgsConstructor
public class OkbLegacyMappingBackfillService {

    private final CareerExternalMappingRepository legacyRepo;
    private final OkbOccupationMappingRepository occMapRepo;
    private final OkbMappingCurationService curationService;

    @Data
    @Builder
    public static class BackfillReport {
        private boolean dryRun;
        private int totalLegacyRows;
        private int eligibleCount;
        private int excludedCount;
        private int insertedCount;
        private int alreadyExistingCount;
        private int duplicateIdentityCount;
        @Builder.Default private Map<String, Integer> exclusionReasons = new LinkedHashMap<>();
        @Builder.Default private List<String> insertedMappingKeys = new ArrayList<>();
        @Builder.Default private List<String> duplicateMappingKeys = new ArrayList<>();
    }

    @Transactional
    public BackfillReport runBackfill(boolean dryRun, String actorId) {
        List<CareerExternalMapping> allLegacy = legacyRepo.findAll();
        allLegacy.sort(Comparator.comparing(CareerExternalMapping::getId));

        BackfillReport report = BackfillReport.builder()
                .dryRun(dryRun)
                .totalLegacyRows(allLegacy.size())
                .build();

        Set<String> seenLogicalKeys = new HashSet<>();

        for (CareerExternalMapping legacy : allLegacy) {
            String exclusionReason = classifyExclusion(legacy);
            if (exclusionReason != null) {
                report.setExcludedCount(report.getExcludedCount() + 1);
                report.getExclusionReasons().merge(exclusionReason, 1, Integer::sum);
                continue;
            }

            report.setEligibleCount(report.getEligibleCount() + 1);
            String careerId = legacy.getCareer().getId();
            String canonicalKey = OkbMappingKey.forOccupation(careerId, legacy.getSource(), legacy.getExternalId());

            if (!seenLogicalKeys.add(canonicalKey)) {
                report.setDuplicateIdentityCount(report.getDuplicateIdentityCount() + 1);
                report.getDuplicateMappingKeys().add(canonicalKey + " (legacy_id=" + legacy.getId() + ")");
                continue;
            }

            List<OkbOccupationMapping> existing = occMapRepo.findByMappingKeyOrderByRevisionNumberDesc(canonicalKey);
            if (!existing.isEmpty()) {
                report.setAlreadyExistingCount(report.getAlreadyExistingCount() + 1);
                continue;
            }

            if (dryRun) {
                report.getInsertedMappingKeys().add(canonicalKey);
                continue;
            }

            curationService.createPendingOccupationMapping(
                    careerId,
                    null, // source_occ_id resolved separately once target release is linked
                    legacy.getSource(),
                    legacy.getExternalId(),
                    legacy.getSourceVersion(),
                    OkbEnums.MappingType.DIRECT,
                    parseConfidence(legacy.getMappingConfidence()),
                    legacy.getMappingRationale() != null
                            ? legacy.getMappingRationale()
                            : "Backfilled from career_external_mappings id=" + legacy.getId(),
                    legacy.getId(),
                    actorId != null ? actorId : "okb-legacy-backfill"
            );
            report.setInsertedCount(report.getInsertedCount() + 1);
            report.getInsertedMappingKeys().add(canonicalKey);
        }

        return report;
    }

    private static String classifyExclusion(CareerExternalMapping row) {
        String source = row.getSource() != null ? row.getSource().toUpperCase(Locale.ROOT) : "";
        String status = row.getReviewStatus() != null ? row.getReviewStatus().toUpperCase(Locale.ROOT) : "";

        if ("ESCO".equals(source)) {
            return "RETIRED_ESCO_STUB";
        }
        if ("BLS".equals(source)) {
            return "BLS_LABOUR_MARKET_SOC";
        }
        if ("SUPERSEDED_INCORRECT_CODE".equals(status)) {
            return "SUPERSEDED_INCORRECT_ONET";
        }
        if (!"ONET".equals(source)) {
            return "UNSUPPORTED_PROVIDER_" + source;
        }
        if (!"31.1".equals(row.getSourceVersion())) {
            return "NON_31_1_ONET_VERSION";
        }
        return null;
    }

    private static OkbEnums.MappingConfidence parseConfidence(String raw) {
        if (raw == null) return OkbEnums.MappingConfidence.MEDIUM;
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "HIGH" -> OkbEnums.MappingConfidence.HIGH;
            case "LOW" -> OkbEnums.MappingConfidence.LOW;
            default -> OkbEnums.MappingConfidence.MEDIUM;
        };
    }
}
