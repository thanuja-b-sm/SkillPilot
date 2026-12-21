package com.skillpilot.service.matching;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerTransferableRole;
import com.skillpilot.entity.User;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Evaluates work experience relevance, recognizing direct matches, transferable roles,
 * industry alignment, and professional tenure.
 */
@Component
public class ExperienceRelevanceCalculator {

    @Getter
    @Builder
    public static class ExperienceEvaluation {
        private final double score;             // 0.0 - 100.0
        private final boolean hasEvidence;
        private final String matchType;         // DIRECT, TRANSFERABLE, INDUSTRY, GENERAL, NONE
        private final String explanation;
    }

    public ExperienceEvaluation evaluate(
            Career career,
            List<CareerTransferableRole> transferableRoles,
            User user
    ) {
        if (user == null) {
            return ExperienceEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(false)
                    .matchType("NONE")
                    .explanation("No work experience details recorded in profile (optional).")
                    .build();
        }

        boolean hasYears = user.getExperienceYears() != null && user.getExperienceYears() > 0;
        boolean hasTitle = user.getCurrentJobTitle() != null && !user.getCurrentJobTitle().isBlank();
        boolean hasIndustry = user.getCurrentIndustry() != null && !user.getCurrentIndustry().isBlank();

        if (!hasYears && !hasTitle && !hasIndustry) {
            return ExperienceEvaluation.builder()
                    .score(0.0)
                    .hasEvidence(false)
                    .matchType("NONE")
                    .explanation("No work experience details recorded in profile (optional).")
                    .build();
        }

        double roleScore = 40.0;
        String matchType = "GENERAL";
        String rationale = null;

        if (hasTitle) {
            String titleLower = user.getCurrentJobTitle().trim().toLowerCase();
            String careerTitleLower = career.getTitle() != null ? career.getTitle().trim().toLowerCase() : "";

            // 1. Direct title match with career title
            boolean directCareerTitleMatch = !careerTitleLower.isEmpty() && (
                    careerTitleLower.contains(titleLower) || titleLower.contains(careerTitleLower)
            );

            // 2. Direct match with typical roles
            boolean typicalRoleMatch = false;
            if (career.getTypicalRoles() != null) {
                typicalRoleMatch = career.getTypicalRoles().stream().anyMatch(role -> {
                    if (role == null) return false;
                    String rLower = role.trim().toLowerCase();
                    return rLower.contains(titleLower) || titleLower.contains(rLower);
                });
            }

            if (directCareerTitleMatch || typicalRoleMatch) {
                roleScore = 100.0;
                matchType = "DIRECT";
                rationale = "Current role aligns directly with target career profile.";
            } else {
                // 3. Transferable role lookup
                CareerTransferableRole bestTransfer = null;
                if (transferableRoles != null) {
                    for (CareerTransferableRole tr : transferableRoles) {
                        if (tr == null || tr.getRoleTitle() == null) continue;
                        String trLower = tr.getRoleTitle().trim().toLowerCase();
                        if (titleLower.contains(trLower) || trLower.contains(titleLower)) {
                            if (bestTransfer == null || (tr.getRelevanceScore() != null && tr.getRelevanceScore() > (bestTransfer.getRelevanceScore() != null ? bestTransfer.getRelevanceScore() : 0.0))) {
                                bestTransfer = tr;
                            }
                        }
                    }
                }

                if (bestTransfer != null) {
                    double rel = bestTransfer.getRelevanceScore() != null ? bestTransfer.getRelevanceScore() : 0.8;
                    roleScore = rel * 100.0;
                    matchType = "TRANSFERABLE";
                    rationale = bestTransfer.getTransferRationale() != null
                            ? bestTransfer.getTransferRationale()
                            : "Transferable functional skills and domain experience.";
                } else if (hasIndustry && career.getCategory() != null && user.getCurrentIndustry().trim().equalsIgnoreCase(career.getCategory().trim())) {
                    roleScore = 75.0;
                    matchType = "INDUSTRY";
                    rationale = "Direct industry background in " + career.getCategory() + ".";
                }
            }
        } else if (hasIndustry && career.getCategory() != null && user.getCurrentIndustry().trim().equalsIgnoreCase(career.getCategory().trim())) {
            roleScore = 75.0;
            matchType = "INDUSTRY";
            rationale = "Direct industry background in " + career.getCategory() + ".";
        }

        // Years score
        int relYears = user.getRelevantExperienceYears() != null ? user.getRelevantExperienceYears() : 0;
        int totalYears = user.getExperienceYears() != null ? user.getExperienceYears() : 0;

        double relScore = relYears >= 5 ? 100.0 : (relYears >= 3 ? 85.0 : (relYears >= 1 ? 70.0 : 0.0));
        double totScore = totalYears >= 5 ? 80.0 : (totalYears >= 3 ? 65.0 : (totalYears >= 1 ? 50.0 : 30.0));
        double yearsScore = Math.max(relScore, totScore);

        double compositeScore = (roleScore * 0.65) + (yearsScore * 0.35);

        int effectiveYears = relYears > 0 ? relYears : totalYears;
        String explanation;
        if ("DIRECT".equals(matchType)) {
            explanation = "Job title (" + user.getCurrentJobTitle() + ") directly matches typical roles with "
                    + effectiveYears + " years experience.";
        } else if ("TRANSFERABLE".equals(matchType)) {
            explanation = "Role transition from " + user.getCurrentJobTitle() + " (" + effectiveYears + " yrs): "
                    + (rationale != null ? rationale : "transferable skills align with this track.");
        } else if ("INDUSTRY".equals(matchType)) {
            explanation = "Industry experience in " + user.getCurrentIndustry() + " (" + effectiveYears + " yrs) provides relevant business context.";
        } else {
            explanation = "Profile records " + totalYears + " years professional experience; transferable workplace capabilities.";
        }

        return ExperienceEvaluation.builder()
                .score(roundOneDecimal(Math.min(100.0, Math.max(0.0, compositeScore))))
                .hasEvidence(true)
                .matchType(matchType)
                .explanation(explanation)
                .build();
    }

    private static double roundOneDecimal(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
