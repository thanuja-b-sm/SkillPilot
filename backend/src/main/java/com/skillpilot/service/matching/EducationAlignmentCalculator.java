package com.skillpilot.service.matching;

import com.skillpilot.entity.CareerEducationProfile;
import com.skillpilot.entity.User;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Evaluates semantic education alignment between user's credentials and career expectations.
 *
 * Honors rules:
 * - A relevant degree strengthens alignment.
 * - An unrelated degree does not destroy fit (general higher education baseline).
 * - No education recorded reduces confidence rather than producing negative mismatch.
 */
@Component
public class EducationAlignmentCalculator {

    @Getter
    @Builder
    public static class EducationEvaluation {
        private final double score;             // 0.0 - 100.0
        private final boolean hasEvidence;
        private final String relevanceTier;     // PRIMARY, TRANSFERABLE, ADJACENT, GENERAL_HIGHER_ED, NONE
        private final String explanation;
    }

    public EducationEvaluation evaluate(
            List<CareerEducationProfile> educationProfiles,
            User user
    ) {
        if (user == null) {
            return EducationEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(false)
                    .relevanceTier("NONE")
                    .explanation("No education history recorded in profile (optional).")
                    .build();
        }

        boolean hasDegree = user.getDegreeLevel() != null && !user.getDegreeLevel().isBlank();
        boolean hasMajor = user.getMajorFieldOfStudy() != null && !user.getMajorFieldOfStudy().isBlank();
        boolean hasAnyEdu = hasDegree || hasMajor || (user.getEducation() != null && !user.getEducation().isBlank());

        if (!hasAnyEdu) {
            return EducationEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(false)
                    .relevanceTier("NONE")
                    .explanation("No education history recorded in profile (optional).")
                    .build();
        }

        double fieldScore = 55.0; // Base score for accredited higher education / learning completion
        String tier = "GENERAL_HIGHER_ED";

        if (hasMajor && educationProfiles != null && !educationProfiles.isEmpty()) {
            String userMajor = user.getMajorFieldOfStudy().trim().toLowerCase();
            CareerEducationProfile bestMatch = null;

            for (CareerEducationProfile profile : educationProfiles) {
                if (profile == null || profile.getFieldOfStudy() == null) continue;
                String profField = profile.getFieldOfStudy().trim().toLowerCase();

                if (userMajor.contains(profField) || profField.contains(userMajor)) {
                    if (bestMatch == null || (profile.getRelevanceScore() != null && profile.getRelevanceScore() > (bestMatch.getRelevanceScore() != null ? bestMatch.getRelevanceScore() : 0.0))) {
                        bestMatch = profile;
                    }
                }
            }

            if (bestMatch != null) {
                double relRatio = bestMatch.getRelevanceScore() != null ? bestMatch.getRelevanceScore() : 0.8;
                fieldScore = relRatio * 100.0;
                tier = bestMatch.getRelevanceTier() != null ? bestMatch.getRelevanceTier() : "PRIMARY";
            }
        }

        // Degree level modifier
        double degreeModifier = 0.0;
        if (hasDegree) {
            String degree = user.getDegreeLevel().toLowerCase();
            if (degree.contains("doctor") || degree.contains("ph.d")) {
                degreeModifier = 10.0;
            } else if (degree.contains("master")) {
                degreeModifier = 8.0;
            } else if (degree.contains("bachelor")) {
                degreeModifier = 5.0;
            } else if (degree.contains("associate") || degree.contains("bootcamp") || degree.contains("diploma")) {
                degreeModifier = 2.0;
            }
        }

        double score = Math.min(100.0, Math.max(0.0, fieldScore + degreeModifier));

        String explanation;
        String fieldDisplay = hasMajor ? user.getMajorFieldOfStudy() : "Academic";
        String degreeDisplay = hasDegree ? user.getDegreeLevel() : "degree credentials";

        if ("PRIMARY".equalsIgnoreCase(tier)) {
            explanation = fieldDisplay + " background (" + degreeDisplay + ") provides direct foundational qualifications.";
        } else if ("TRANSFERABLE".equalsIgnoreCase(tier)) {
            explanation = fieldDisplay + " background (" + degreeDisplay + ") provides strong transferable analytical and domain knowledge.";
        } else if ("ADJACENT".equalsIgnoreCase(tier)) {
            explanation = fieldDisplay + " background (" + degreeDisplay + ") provides related technical and problem-solving skills.";
        } else {
            explanation = fieldDisplay + " (" + degreeDisplay + ") demonstrates completed higher education and analytical problem-solving baseline.";
        }

        return EducationEvaluation.builder()
                .score(roundOneDecimal(score))
                .hasEvidence(true)
                .relevanceTier(tier)
                .explanation(explanation)
                .build();
    }

    private static double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
