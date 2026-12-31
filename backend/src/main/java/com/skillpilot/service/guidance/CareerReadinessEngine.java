package com.skillpilot.service.guidance;

import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.service.assessment.Phase3StudentProfileQueryService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Pure deterministic Career Readiness Engine (readiness-v1).
 *
 * - Missing evidence != explicit zero proficiency.
 * - Canonical selection NEVER inspects verificationStatus or evidenceSource:
 *     1. evidenceDate DESC (NULL/undated LAST)
 *     2. proficiencyLevel DESC
 *     3. id ASC
 * - Reports both readinessScore (assessed only) and conservativeFulfillmentScore (all reqs).
 * - Secondary verified counts (scored vs artifact) are independent and may overlap.
 */
@Component
public class CareerReadinessEngine {

    public static final String METHOD_VERSION = "readiness-v1";

    public record SkillRequirementInput(String skillId, String skillName, int requiredLevel, boolean isEssential) {}

    public record VerificationSummary(
            int verifiedAssessedCount,
            int partiallyVerifiedAssessedCount,
            int unverifiedAssessedCount,
            BigDecimal verificationRatePct,
            int anyVerifiedAssessedCount,
            int anyVerifiedScoredAssessedCount,
            int anyVerifiedArtifactAssessedCount,
            BigDecimal anyVerifiedRatePct
    ) {}

    public record MetSkillItem(
            String skillId,
            String skillName,
            int requiredLevel,
            int effectiveProficiency,
            boolean isEssential,
            String selectedEvidenceId,
            AssessmentEnums.SkillEvidenceSource selectedSource,
            AssessmentEnums.VerificationStatus selectedVerificationStatus,
            boolean anyVerifiedRecord,
            boolean hasMultipleHistoricalProficiencyLevels,
            List<Integer> proficiencyRange
    ) {}

    public record SkillGapItem(
            String skillId,
            String skillName,
            int requiredLevel,
            Integer effectiveProficiency,
            Integer levelDeficit,
            boolean isEssential,
            GuidanceEnums.SkillGapStatus status,
            boolean hasUnassessedEvidence,
            String selectedEvidenceId,
            AssessmentEnums.SkillEvidenceSource selectedSource,
            AssessmentEnums.VerificationStatus selectedVerificationStatus,
            boolean anyVerifiedRecord,
            boolean hasMultipleHistoricalProficiencyLevels,
            List<Integer> proficiencyRange
    ) {}

    public record ReadinessResult(
            BigDecimal readinessScore,
            BigDecimal conservativeFulfillmentScore,
            GuidanceEnums.ReadinessBand band,
            BigDecimal skillCoveragePct,
            int assessedSkillsCount,
            int totalRequiredSkillsCount,
            int metSkillsCount,
            int essentialMetCount,
            int essentialTotalCount,
            VerificationSummary verificationSummary,
            List<MetSkillItem> metSkills,
            List<SkillGapItem> gaps
    ) {}

    public ReadinessResult evaluate(
            BigDecimal essentialMultiplierDecimal,
            List<SkillRequirementInput> requirements,
            List<Phase3StudentProfileQueryService.EvidenceItemSnapshot> activeEvidence
    ) {
        if (requirements == null || requirements.isEmpty()) {
            return new ReadinessResult(
                    null, null,
                    GuidanceEnums.ReadinessBand.UNAVAILABLE_NO_REQUIREMENTS,
                    null, 0, 0, 0, 0, 0,
                    new VerificationSummary(0, 0, 0, null, 0, 0, 0, null),
                    List.of(), List.of()
            );
        }

        double essentialMultiplier = essentialMultiplierDecimal != null ? essentialMultiplierDecimal.doubleValue() : 1.50;
        Map<String, List<Phase3StudentProfileQueryService.EvidenceItemSnapshot>> evidenceBySkill = new HashMap<>();
        if (activeEvidence != null) {
            for (var ev : activeEvidence) {
                evidenceBySkill.computeIfAbsent(ev.skillId(), k -> new ArrayList<>()).add(ev);
            }
        }

        int totalReq = 0, assessedCount = 0, metCount = 0, essTotal = 0, essMet = 0;
        int selVerified = 0, selPartial = 0, selUnverified = 0;
        int anyVerified = 0, anyVerifiedScored = 0, anyVerifiedArtifact = 0;

        double totalWeight = 0.0, assessedWeight = 0.0, earnedWeight = 0.0;
        List<MetSkillItem> metSkills = new ArrayList<>();
        List<GapCandidate> gapCandidates = new ArrayList<>();

        for (SkillRequirementInput req : requirements) {
            int requiredLevel = Math.max(1, Math.min(5, req.requiredLevel()));
            boolean isEss = req.isEssential();
            double weight = requiredLevel * (isEss ? essentialMultiplier : 1.0);
            totalReq++;
            totalWeight += weight;
            if (isEss) essTotal++;

            List<Phase3StudentProfileQueryService.EvidenceItemSnapshot> records =
                    evidenceBySkill.getOrDefault(req.skillId(), List.of());

            // Scored records ONLY (proficiencyLevel != NULL)
            List<Phase3StudentProfileQueryService.EvidenceItemSnapshot> scored = records.stream()
                    .filter(r -> r.proficiencyLevel() != null)
                    .toList();

            boolean hasAnyVerified = records.stream()
                    .anyMatch(r -> r.verificationStatus() == AssessmentEnums.VerificationStatus.VERIFIED);
            boolean hasAnyVerifiedScored = scored.stream()
                    .anyMatch(r -> r.verificationStatus() == AssessmentEnums.VerificationStatus.VERIFIED);
            boolean hasAnyVerifiedArtifact = records.stream()
                    .anyMatch(r -> r.proficiencyLevel() == null
                            && r.verificationStatus() == AssessmentEnums.VerificationStatus.VERIFIED);

            if (scored.isEmpty()) {
                // UNASSESSED (missing evidence != zero; certified NULL remains UNASSESSED)
                gapCandidates.add(new GapCandidate(
                        new SkillGapItem(
                                req.skillId(), req.skillName(), requiredLevel,
                                null, null, isEss, GuidanceEnums.SkillGapStatus.UNASSESSED,
                                !records.isEmpty(), null, null, null,
                                hasAnyVerified, false, List.of()
                        ),
                        0.0
                ));
                continue;
            }

            // Historical proficiency variation check
            int minProf = scored.stream().mapToInt(Phase3StudentProfileQueryService.EvidenceItemSnapshot::proficiencyLevel).min().orElse(0);
            int maxProf = scored.stream().mapToInt(Phase3StudentProfileQueryService.EvidenceItemSnapshot::proficiencyLevel).max().orElse(0);
            boolean hasMultiple = minProf != maxProf;
            List<Integer> range = hasMultiple ? List.of(minProf, maxProf) : List.of();

            // STRICTLY verification- and source-independent canonical selection:
            //   1. evidenceDate DESC (NULL/undated LAST)
            //   2. proficiencyLevel DESC
            //   3. id ASC
            var selected = scored.stream()
                    .sorted(Comparator
                            .comparing(Phase3StudentProfileQueryService.EvidenceItemSnapshot::evidenceDate,
                                    Comparator.nullsLast(Comparator.reverseOrder()))
                            .thenComparing(Comparator.comparingInt(
                                    Phase3StudentProfileQueryService.EvidenceItemSnapshot::proficiencyLevel).reversed())
                            .thenComparing(Phase3StudentProfileQueryService.EvidenceItemSnapshot::id))
                    .findFirst()
                    .orElseThrow();

            int effProf = Math.max(0, Math.min(5, selected.proficiencyLevel()));
            double fulfillment = Math.min(effProf, requiredLevel) / (double) requiredLevel;

            assessedCount++;
            assessedWeight += weight;
            earnedWeight += weight * fulfillment;

            // Primary verification summary: selected canonical record
            switch (selected.verificationStatus()) {
                case VERIFIED -> selVerified++;
                case PARTIALLY_VERIFIED -> selPartial++;
                default -> selUnverified++;
            }
            // Secondary transparency summary: independently overlapping counts
            if (hasAnyVerified) anyVerified++;
            if (hasAnyVerifiedScored) anyVerifiedScored++;
            if (hasAnyVerifiedArtifact) anyVerifiedArtifact++;

            if (effProf >= requiredLevel) {
                metCount++;
                if (isEss) essMet++;
                metSkills.add(new MetSkillItem(
                        req.skillId(), req.skillName(), requiredLevel, effProf, isEss,
                        selected.id(), selected.evidenceSource(), selected.verificationStatus(),
                        hasAnyVerified, hasMultiple, range
                ));
            } else {
                double urgency = weight * (1.0 - fulfillment);
                gapCandidates.add(new GapCandidate(
                        new SkillGapItem(
                                req.skillId(), req.skillName(), requiredLevel,
                                effProf, requiredLevel - effProf, isEss, GuidanceEnums.SkillGapStatus.BELOW_REQUIRED,
                                false, selected.id(), selected.evidenceSource(), selected.verificationStatus(),
                                hasAnyVerified, hasMultiple, range
                        ),
                        urgency
                ));
            }
        }

        // Sort met skills (essential first, alphabetical)
        metSkills.sort(Comparator.comparing(MetSkillItem::isEssential).reversed()
                .thenComparing(MetSkillItem::skillName, String.CASE_INSENSITIVE_ORDER));

        // Deterministic gap prioritization:
        //   essential first -> BELOW_REQUIRED largest urgency -> UNASSESSED highest requiredLevel -> alphabetical
        List<SkillGapItem> sortedGaps = gapCandidates.stream()
                .sorted(Comparator
                        .<GapCandidate, Boolean>comparing(g -> g.item.isEssential()).reversed()
                        .thenComparing(g -> g.item.status() == GuidanceEnums.SkillGapStatus.BELOW_REQUIRED ? 0 : 1)
                        .thenComparing(Comparator.<GapCandidate>comparingDouble(g -> g.urgency).reversed())
                        .thenComparing(Comparator.<GapCandidate>comparingInt(g -> g.item.requiredLevel()).reversed())
                        .thenComparing(g -> g.item.skillName(), String.CASE_INSENSITIVE_ORDER))
                .map(GapCandidate::item)
                .toList();

        BigDecimal coveragePct = round2((assessedCount / (double) totalReq) * 100.0);
        BigDecimal readinessScore = assessedCount > 0 ? round2((earnedWeight / assessedWeight) * 100.0) : null;
        BigDecimal conservativeScore = round2((earnedWeight / totalWeight) * 100.0);
        BigDecimal verRate = assessedCount > 0 ? round2((selVerified / (double) assessedCount) * 100.0) : null;
        BigDecimal anyVerRate = assessedCount > 0 ? round2((anyVerified / (double) assessedCount) * 100.0) : null;

        // Strict top-to-bottom band evaluation precedence (|S| > 0 already guaranteed above)
        GuidanceEnums.ReadinessBand band;
        if (assessedCount == 0) {
            band = GuidanceEnums.ReadinessBand.NO_SKILL_EVIDENCE;
        } else if (conservativeScore.doubleValue() >= 85.0 && essMet == essTotal && coveragePct.doubleValue() >= 80.0) {
            band = GuidanceEnums.ReadinessBand.READY;
        } else if (conservativeScore.doubleValue() >= 65.0 && coveragePct.doubleValue() >= 70.0) {
            band = GuidanceEnums.ReadinessBand.APPROACHING_READY;
        } else if (conservativeScore.doubleValue() >= 35.0) {
            band = GuidanceEnums.ReadinessBand.DEVELOPING;
        } else {
            band = GuidanceEnums.ReadinessBand.EARLY_STAGE;
        }

        return new ReadinessResult(
                readinessScore,
                conservativeScore,
                band,
                coveragePct,
                assessedCount,
                totalReq,
                metCount,
                essMet,
                essTotal,
                new VerificationSummary(selVerified, selPartial, selUnverified, verRate,
                        anyVerified, anyVerifiedScored, anyVerifiedArtifact, anyVerRate),
                metSkills,
                sortedGaps
        );
    }

    private record GapCandidate(SkillGapItem item, double urgency) {}

    private static BigDecimal round2(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }
}
