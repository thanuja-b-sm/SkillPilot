package com.skillpilot.service.matching;

import com.skillpilot.entity.CareerSkillRequirement;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Evaluates skill alignment between user's demonstrated proficiencies and career requirements.
 *
 * Distinguishes:
 * - unassessed (null) -> does NOT penalize demonstrated score; reduces skill coverage and confidence.
 * - explicit novice (0) -> explicit zero proficiency (negative evidence).
 * - essential skills -> receive 1.25 weight multiplier.
 */
@Component
public class SkillFitCalculator {

    public static final double ESSENTIAL_SKILL_MULTIPLIER = 1.25;

    @Getter
    @Builder
    public static class SkillFitEvaluation {
        private final double score;             // 0.0 - 100.0 (demonstrated fit on assessed skills)
        private final double skillCoverage;      // 0.0 - 100.0 (% of required skills assessed)
        private final int assessedCount;
        private final int totalRequirements;
        private final boolean hasEvidence;
        private final List<String> strengths;    // matching strengths
        private final List<String> gaps;         // development gaps
        private final String explanation;
    }

    public SkillFitEvaluation evaluate(
            List<CareerSkillRequirement> requirements,
            Map<String, Integer> userSkillMap
    ) {
        if (requirements == null || requirements.isEmpty()) {
            return SkillFitEvaluation.builder()
                    .score(0.0)
                    .skillCoverage(0.0)
                    .assessedCount(0)
                    .totalRequirements(0)
                    .hasEvidence(false)
                    .strengths(Collections.emptyList())
                    .gaps(Collections.emptyList())
                    .explanation("No skill requirements defined for this career.")
                    .build();
        }

        Map<String, Integer> safeSkills = userSkillMap != null ? userSkillMap : Collections.emptyMap();

        int totalRequirements = 0;
        int assessedCount = 0;
        double totalAssessedRequiredWeight = 0.0;
        double earnedAssessedWeight = 0.0;

        List<SkillRequirementEntry> entries = new ArrayList<>();

        for (CareerSkillRequirement req : requirements) {
            if (req == null || req.getSkill() == null) continue;
            totalRequirements++;

            String skillId = req.getSkill().getId();
            String skillName = req.getSkill().getName() != null ? req.getSkill().getName() : skillId;
            int requiredLevel = clamp(req.getRequiredLevel() != null ? req.getRequiredLevel() : 1, 1, 5);
            boolean isEssential = Boolean.TRUE.equals(req.getIsEssential());
            double multiplier = isEssential ? ESSENTIAL_SKILL_MULTIPLIER : 1.0;

            boolean hasAssessed = safeSkills.containsKey(skillId) && safeSkills.get(skillId) != null;
            Integer currentLevel = hasAssessed ? clamp(safeSkills.get(skillId), 0, 5) : null;

            if (hasAssessed) {
                assessedCount++;
                double reqWeight = requiredLevel * multiplier;
                totalAssessedRequiredWeight += reqWeight;
                earnedAssessedWeight += Math.min(currentLevel, requiredLevel) * multiplier;
            }

            entries.add(new SkillRequirementEntry(
                    skillName,
                    currentLevel,
                    requiredLevel,
                    isEssential,
                    hasAssessed
            ));
        }

        if (totalRequirements == 0) {
            return SkillFitEvaluation.builder()
                    .score(0.0)
                    .skillCoverage(0.0)
                    .assessedCount(0)
                    .totalRequirements(0)
                    .hasEvidence(false)
                    .strengths(Collections.emptyList())
                    .gaps(Collections.emptyList())
                    .explanation("No valid skill requirements defined.")
                    .build();
        }

        double skillCoverage = ((double) assessedCount / (double) totalRequirements) * 100.0;
        boolean hasEvidence = assessedCount > 0;

        double demonstratedScore = 0.0;
        if (hasEvidence && totalAssessedRequiredWeight > 0.0) {
            demonstratedScore = Math.min(100.0, Math.max(0.0, (earnedAssessedWeight / totalAssessedRequiredWeight) * 100.0));
        }

        // Matching Strengths: assessed skills where currentLevel >= requiredLevel
        List<String> strengths = new ArrayList<>();
        entries.stream()
                .filter(e -> e.hasAssessed && e.currentLevel != null && e.currentLevel >= e.requiredLevel)
                .sorted((a, b) -> {
                    if (a.isEssential != b.isEssential) return Boolean.compare(b.isEssential, a.isEssential);
                    int diffCompare = Integer.compare(
                            (b.currentLevel != null ? b.currentLevel : 0) - b.requiredLevel,
                            (a.currentLevel != null ? a.currentLevel : 0) - a.requiredLevel
                    );
                    if (diffCompare != 0) return diffCompare;
                    return a.name.compareToIgnoreCase(b.name);
                })
                .forEach(e -> strengths.add(e.name + " (" + e.currentLevel + "/" + e.requiredLevel + ")"));

        // Development Gaps: skills where unassessed or currentLevel < requiredLevel
        List<String> gaps = new ArrayList<>();
        entries.stream()
                .filter(e -> !e.hasAssessed || (e.currentLevel != null && e.currentLevel < e.requiredLevel))
                .sorted((a, b) -> {
                    if (a.isEssential != b.isEssential) return Boolean.compare(b.isEssential, a.isEssential);
                    int deficitA = a.hasAssessed && a.currentLevel != null ? a.requiredLevel - a.currentLevel : a.requiredLevel;
                    int deficitB = b.hasAssessed && b.currentLevel != null ? b.requiredLevel - b.currentLevel : b.requiredLevel;
                    int diffCompare = Integer.compare(deficitB, deficitA);
                    if (diffCompare != 0) return diffCompare;
                    return a.name.compareToIgnoreCase(b.name);
                })
                .forEach(e -> {
                    if (e.hasAssessed && e.currentLevel != null) {
                        int deficit = e.requiredLevel - e.currentLevel;
                        gaps.add(e.name + " (" + e.currentLevel + "/" + e.requiredLevel + " - needs +" + deficit + ")");
                    } else {
                        gaps.add(e.name + " (Req. " + e.requiredLevel + " - unassessed)");
                    }
                });

        String explanation;
        if (!hasEvidence) {
            explanation = "No required skills assessed for this career yet (" + totalRequirements + " required).";
        } else {
            explanation = assessedCount + " of " + totalRequirements + " required skills assessed ("
                    + strengths.size() + " meet or exceed required proficiency).";
        }

        return SkillFitEvaluation.builder()
                .score(roundOneDecimal(demonstratedScore))
                .skillCoverage(roundOneDecimal(skillCoverage))
                .assessedCount(assessedCount)
                .totalRequirements(totalRequirements)
                .hasEvidence(hasEvidence)
                .strengths(strengths)
                .gaps(gaps)
                .explanation(explanation)
                .build();
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private record SkillRequirementEntry(
            String name,
            Integer currentLevel,
            int requiredLevel,
            boolean isEssential,
            boolean hasAssessed
    ) {}
}
