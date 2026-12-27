package com.skillpilot.service.matching;

import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Calculates independent, deterministic confidence and evidence coverage.
 *
 * Confidence answers:
 * "How trustworthy is this conclusion given the volume and specificity of available evidence?"
 *
 * Rules:
 * - Does NOT multiply or alter fit score.
 * - Distinguishes HIGH, MEDIUM, LOW, and INSUFFICIENT_EVIDENCE.
 */
@Component
public class ConfidenceCalculator {

    public static final double WEIGHT_SKILL = 0.35;
    public static final double WEIGHT_INTEREST = 0.20;
    public static final double WEIGHT_ORIENTATION = 0.15;
    public static final double WEIGHT_EXPERIENCE = 0.15;
    public static final double WEIGHT_EDUCATION = 0.15;

    @Getter
    @Builder
    public static class ConfidenceEvaluation {
        private final double evidenceCoverage;  // 0.0 - 100.0
        private final String confidence;        // HIGH, MEDIUM, LOW, INSUFFICIENT_EVIDENCE
        private final String confidenceLabel;   // High Confidence, etc.
        private final List<String> confidenceReasons;
        private final int activeDimensionsCount;
    }

    public ConfidenceEvaluation evaluate(
            boolean skillHasEvidence,
            double skillCoverage,
            int assessedSkillsCount,
            int totalRequiredSkills,
            boolean interestHasEvidence,
            boolean orientationHasEvidence,
            boolean experienceHasEvidence,
            boolean educationHasEvidence
    ) {
        int activeDimensions = 0;
        double weightedCoverage = 0.0;
        List<String> reasons = new ArrayList<>();

        if (skillHasEvidence) {
            activeDimensions++;
            weightedCoverage += WEIGHT_SKILL * (skillCoverage / 100.0);
            reasons.add(assessedSkillsCount + " of " + totalRequiredSkills + " required skills assessed (" + Math.round(skillCoverage) + "% coverage)");
        } else {
            reasons.add("No required skills assessed for this career path yet");
        }

        if (interestHasEvidence) {
            activeDimensions++;
            weightedCoverage += WEIGHT_INTEREST;
            reasons.add("Interest preferences or domain selections configured");
        } else {
            reasons.add("Career interest preferences pending");
        }

        if (orientationHasEvidence) {
            activeDimensions++;
            weightedCoverage += WEIGHT_ORIENTATION;
            reasons.add("Work orientation questionnaire completed");
        } else {
            reasons.add("Work orientation questionnaire pending");
        }

        if (experienceHasEvidence) {
            activeDimensions++;
            weightedCoverage += WEIGHT_EXPERIENCE;
            reasons.add("Professional work experience recorded in profile");
        }

        if (educationHasEvidence) {
            activeDimensions++;
            weightedCoverage += WEIGHT_EDUCATION;
            reasons.add("Educational qualifications recorded in profile");
        }

        double finalCoverage = Math.min(100.0, Math.max(0.0, Math.round(weightedCoverage * 1000.0) / 10.0));

        String confidence;
        String confidenceLabel;

        if (activeDimensions == 0 || finalCoverage < 15.0) {
            confidence = "INSUFFICIENT_EVIDENCE";
            confidenceLabel = "Insufficient Evidence";
        } else if (activeDimensions >= 4 && (skillCoverage >= 50.0 || orientationHasEvidence) && finalCoverage >= 65.0) {
            confidence = "HIGH";
            confidenceLabel = "High Confidence";
        } else if (finalCoverage >= 40.0 && activeDimensions >= 2) {
            confidence = "MEDIUM";
            confidenceLabel = "Medium Confidence";
        } else {
            confidence = "LOW";
            confidenceLabel = "Low Confidence";
        }

        return ConfidenceEvaluation.builder()
                .evidenceCoverage(finalCoverage)
                .confidence(confidence)
                .confidenceLabel(confidenceLabel)
                .confidenceReasons(reasons)
                .activeDimensionsCount(activeDimensions)
                .build();
    }
}
