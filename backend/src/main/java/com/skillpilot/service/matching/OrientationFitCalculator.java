package com.skillpilot.service.matching;

import com.skillpilot.entity.CareerOrientationProfile;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Evaluates alignment between user's work orientation assessment signals
 * and the career's expected orientation requirements.
 */
@Component
public class OrientationFitCalculator {

    @Getter
    @Builder
    public static class OrientationEvaluation {
        private final double score;             // 0.0 - 100.0
        private final boolean hasEvidence;
        private final List<String> topAlignedDimensions;
        private final String explanation;
    }

    public OrientationEvaluation evaluate(
            List<CareerOrientationProfile> expectedProfiles,
            Map<String, Double> userOrientationScores
    ) {
        if (userOrientationScores == null || userOrientationScores.isEmpty()) {
            return OrientationEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(false)
                    .topAlignedDimensions(Collections.emptyList())
                    .explanation("Work orientation questionnaire pending completion.")
                    .build();
        }

        if (expectedProfiles == null || expectedProfiles.isEmpty()) {
            return OrientationEvaluation.builder()
                    .score(50.0)
                    .hasEvidence(true)
                    .topAlignedDimensions(Collections.emptyList())
                    .explanation("General work orientation baseline (no specific career profile mapped).")
                    .build();
        }

        double totalWeight = 0.0;
        double weightedSum = 0.0;
        List<AlignedDimEntry> alignedEntries = new ArrayList<>();

        for (CareerOrientationProfile profile : expectedProfiles) {
            String dim = profile.getDimension();
            double expected = profile.getExpectedScore() != null ? profile.getExpectedScore() : 50.0;
            double weight = profile.getImportanceWeight() != null ? profile.getImportanceWeight() : 1.0;

            Double userScore = userOrientationScores.get(dim);
            double actualUserScore = userScore != null ? userScore : 0.0;

            double alignmentRatio;
            if (actualUserScore >= expected) {
                alignmentRatio = 1.0;
            } else {
                alignmentRatio = Math.max(0.0, 1.0 - ((expected - actualUserScore) / 100.0));
            }

            weightedSum += alignmentRatio * 100.0 * weight;
            totalWeight += weight;

            if (actualUserScore >= 50.0 && alignmentRatio >= 0.75) {
                alignedEntries.add(new AlignedDimEntry(dim, alignmentRatio, weight));
            }
        }

        double score = totalWeight > 0.0 ? Math.min(100.0, Math.max(0.0, weightedSum / totalWeight)) : 0.0;

        // Order top aligned dimensions by weight desc, then alignment ratio desc
        alignedEntries.sort((a, b) -> {
            int wCompare = Double.compare(b.weight, a.weight);
            if (wCompare != 0) return wCompare;
            return Double.compare(b.ratio, a.ratio);
        });

        List<String> topDims = new ArrayList<>();
        for (int i = 0; i < Math.min(3, alignedEntries.size()); i++) {
            topDims.add(alignedEntries.get(i).dim);
        }

        String explanation;
        if (score >= 75.0 && !topDims.isEmpty()) {
            explanation = "Strong alignment with core working orientations in " + String.join(", ", topDims) + ".";
        } else if (score >= 50.0 && !topDims.isEmpty()) {
            explanation = "Moderate working orientation compatibility, particularly in " + String.join(", ", topDims) + ".";
        } else if (score >= 50.0) {
            explanation = "Balanced working orientation alignment across assessed dimensions.";
        } else {
            explanation = "Working style preferences differ from typical orientation profiles for this career path.";
        }

        return OrientationEvaluation.builder()
                .score(roundOneDecimal(score))
                .hasEvidence(true)
                .topAlignedDimensions(topDims)
                .explanation(explanation)
                .build();
    }

    private static double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    private record AlignedDimEntry(String dim, double ratio, double weight) {}
}
