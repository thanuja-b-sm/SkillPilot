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
 * Phase 2 Stage D.1 / Stage G.1: Controlled, idempotent, one-time backfill of eligible
 * legacy career_external_mappings (ONET 31.1 only) into okb_occupation_mappings as PENDING_REVIEW.
 *
 * - NEVER modifies or deletes career_external_mappings.
 * - Uses canonical OkbMappingKey (NOT legacy:<id>) so legacy and generated candidates share identity.
 * - Stores original row ID in legacy_mapping_id for provenance.
 * - Assigns ONE_TO_MANY only to the seven approved V36 one-to-many legacy IDs; all others use DIRECT.
 * - NEVER auto-approves any mapping (all 17 remain PENDING_REVIEW, revision 1, is_current = true).
 * - dryRun() executes inside a genuinely read-only transaction and performs zero DB mutations or audit writes.
 * - execute(actorId) requires an explicit non-blank operator identity (no silent generic fallback).
 */
@Service
@RequiredArgsConstructor
public class OkbLegacyMappingBackfillService {

    public static final Set<String> ONE_TO_MANY_LEGACY_IDS = Set.of(
            "cem-mle-onet-1221",
            "cem-mle-onet-2051",
            "cem-cld-onet-129908",
            "cem-cld-onet-1244",
            "cem-deng-onet-124301",
            "cem-dan-onet-2041",
            "cem-ais-onet-1252"
    );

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
        private int plannedInsertCount;
        private int insertedCount;
        private int alreadyExistingCount;
        private int duplicateIdentityCount;
        private int directCount;
        private int oneToManyCount;
        @Builder.Default private Map<String, Integer> exclusionReasons = new LinkedHashMap<>();
        @Builder.Default private List<String> plannedMappingKeys = new ArrayList<>();
        @Builder.Default private List<String> insertedMappingKeys = new ArrayList<>();
        @Builder.Default private List<String> duplicateMappingKeys = new ArrayList<>();
    }

    /**
     * Read-only reconciliation preview. Executes inside @Transactional(readOnly = true)
     * and guarantees zero inserts and zero audit events.
     */
    @Transactional(readOnly = true)
    public BackfillReport dryRun() {
        return processBackfill(true, null);
    }

    /**
     * Live transactional execution. Rolls back atomically on any failure.
     * Requires an explicit, non-blank operator identity for audit attribution.
     */
    @Transactional
    public BackfillReport execute(String actorId) {
        if (actorId == null || actorId.trim().isEmpty()) {
            throw new IllegalArgumentException("Explicit non-blank operator actorId is required for live backfill execution.");
        }
        return processBackfill(false, actorId.trim());
    }

    /**
     * Legacy-compatible convenience entrypoint retained for Stage D callers.
     */
    @Transactional
    public BackfillReport runBackfill(boolean dryRun, String actorId) {
        if (!dryRun && (actorId == null || actorId.trim().isEmpty())) {
            throw new IllegalArgumentException("Explicit non-blank operator actorId is required for live backfill execution.");
        }
        return processBackfill(dryRun, actorId != null ? actorId.trim() : null);
    }

    private BackfillReport processBackfill(boolean dryRun, String actorId) {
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
            OkbEnums.MappingType initialType = resolveInitialMappingType(legacy.getId());
            if (initialType == OkbEnums.MappingType.ONE_TO_MANY) {
                report.setOneToManyCount(report.getOneToManyCount() + 1);
            } else {
                report.setDirectCount(report.getDirectCount() + 1);
            }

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

            report.setPlannedInsertCount(report.getPlannedInsertCount() + 1);
            report.getPlannedMappingKeys().add(canonicalKey);

            if (dryRun) {
                continue;
            }

            curationService.createPendingOccupationMapping(
                    careerId,
                    null, // source_occ_id resolved separately once target release is linked
                    legacy.getSource(),
                    legacy.getExternalId(),
                    legacy.getSourceVersion(),
                    initialType,
                    parseConfidence(legacy.getMappingConfidence()),
                    legacy.getMappingRationale() != null
                            ? legacy.getMappingRationale()
                            : "Backfilled from career_external_mappings id=" + legacy.getId(),
                    legacy.getId(),
                    actorId
            );
            report.setInsertedCount(report.getInsertedCount() + 1);
            report.getInsertedMappingKeys().add(canonicalKey);
        }

        return report;
    }

    public static OkbEnums.MappingType resolveInitialMappingType(String legacyMappingId) {
        if (legacyMappingId != null && ONE_TO_MANY_LEGACY_IDS.contains(legacyMappingId)) {
            return OkbEnums.MappingType.ONE_TO_MANY;
        }
        return OkbEnums.MappingType.DIRECT;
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
