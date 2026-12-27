package com.skillpilot.service.matching;

import com.skillpilot.entity.Career;
import lombok.Builder;
import lombok.Getter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Synthesizes transparent, evidence-grounded recommendations, labels, and explanations.
 *
 * Distinguishes:
 * - Matching Strengths (why this path fits)
 * - Development Gaps (what needs to be learned/developed)
 * - Recommendation Levels (STRONG_MATCH, GOOD_MATCH, POSSIBLE_MATCH, LOW_MATCH, INSUFFICIENT_EVIDENCE)
 */
@Component
public class CareerRecommendationExplainer {

    @Getter
    @Builder
    public static class RecommendationExplanation {
        private final String fitLabel;
        private final String recommendationLevel;
        private final String fitReason;
        private final List<String> synthesizedStrengths;
        private final List<String> synthesizedGaps;
    }

    public RecommendationExplanation explain(
            Career career,
            int fitScore,
            boolean isExcluded,
            String confidence,
            int activeDimensions,
            SkillFitCalculator.SkillFitEvaluation skillEval,
            InterestAlignmentCalculator.InterestEvaluation interestEval,
            OrientationFitCalculator.OrientationEvaluation orientationEval,
            ExperienceRelevanceCalculator.ExperienceEvaluation experienceEval,
            EducationAlignmentCalculator.EducationEvaluation educationEval
    ) {
        String fitLabel = determineFitLabel(fitScore);
        String recommendationLevel = determineRecommendationLevel(fitScore, confidence, isExcluded, activeDimensions);

        List<String> strengths = new ArrayList<>();
        if (skillEval != null && skillEval.getStrengths() != null) {
            strengths.addAll(skillEval.getStrengths());
        }

        List<String> gaps = new ArrayList<>();
        if (skillEval != null && skillEval.getGaps() != null) {
            gaps.addAll(skillEval.getGaps());
        }

        String fitReason = buildFitReason(
                career,
                fitScore,
                isExcluded,
                confidence,
                activeDimensions,
                skillEval,
                interestEval,
                orientationEval,
                experienceEval,
                educationEval,
                strengths,
                gaps
        );

        return RecommendationExplanation.builder()
                .fitLabel(fitLabel)
                .recommendationLevel(recommendationLevel)
                .fitReason(fitReason)
                .synthesizedStrengths(strengths)
                .synthesizedGaps(gaps)
                .build();
    }

    private String determineFitLabel(int fitScore) {
        if (fitScore >= CareerMatchingEngineV5.THRESHOLD_STRONG_FIT) return "STRONG FIT";
        if (fitScore >= CareerMatchingEngineV5.THRESHOLD_GOOD_FIT) return "GOOD FIT";
        if (fitScore >= CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT) return "POSSIBLE FIT";
        return "LOW FIT";
    }

    private String determineRecommendationLevel(int fitScore, String confidence, boolean isExcluded, int activeDimensions) {
        if (isExcluded) {
            return "NOT_FOR_ME";
        }
        if ("INSUFFICIENT_EVIDENCE".equalsIgnoreCase(confidence) || activeDimensions == 0) {
            return "INSUFFICIENT_EVIDENCE";
        }
        if (fitScore >= CareerMatchingEngineV5.THRESHOLD_STRONG_FIT && ("HIGH".equalsIgnoreCase(confidence) || "MEDIUM".equalsIgnoreCase(confidence))) {
            return "STRONG_MATCH";
        }
        if (fitScore >= CareerMatchingEngineV5.THRESHOLD_GOOD_FIT && ("HIGH".equalsIgnoreCase(confidence) || "MEDIUM".equalsIgnoreCase(confidence))) {
            return "GOOD_MATCH";
        }
        if (fitScore >= CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT || (fitScore >= CareerMatchingEngineV5.THRESHOLD_GOOD_FIT && "LOW".equalsIgnoreCase(confidence))) {
            return "POSSIBLE_MATCH";
        }
        return "LOW_MATCH";
    }

    private String buildFitReason(
            Career career,
            int fitScore,
            boolean isExcluded,
            String confidence,
            int activeDimensions,
            SkillFitCalculator.SkillFitEvaluation skill,
            InterestAlignmentCalculator.InterestEvaluation interest,
            OrientationFitCalculator.OrientationEvaluation orientation,
            ExperienceRelevanceCalculator.ExperienceEvaluation experience,
            EducationAlignmentCalculator.EducationEvaluation education,
            List<String> strengths,
            List<String> gaps
    ) {
        if (isExcluded) {
            return "Excluded from recommendation ranking based on your explicit preference (Not For Me).";
        }

        if (activeDimensions == 0 || "INSUFFICIENT_EVIDENCE".equalsIgnoreCase(confidence)) {
            return "Insufficient profile evidence recorded to establish a reliable career match. Complete skill self-assessments or the career questionnaire to reveal tailored recommendations.";
        }

        StringBuilder sb = new StringBuilder();

        // 1. Primary Alignment Factor
        if (!strengths.isEmpty()) {
            sb.append("Demonstrated proficiency in ").append(strengths.get(0));
            if (strengths.size() > 1) {
                sb.append(" and ").append(strengths.get(1));
            }
            sb.append(" aligns directly with this path. ");
        } else if (skill != null && skill.getAssessedCount() > 0) {
            sb.append("Your assessed skills provide a starting baseline, though required proficiencies are still developing. ");
        } else if (interest != null && interest.isHasEvidence()) {
            sb.append("High alignment with your selected interest domain in ").append(career.getCategory()).append(". ");
        } else {
            sb.append("Catalogue alignment based on foundational profile attributes. ");
        }

        // 2. Secondary Supporting Evidence
        if (orientation != null && orientation.isHasEvidence() && orientation.getScore() >= 65.0) {
            sb.append(orientation.getExplanation()).append(" ");
        }
        if (experience != null && experience.isHasEvidence() && experience.getScore() >= 65.0) {
            sb.append(experience.getExplanation()).append(" ");
        }
        if (education != null && education.isHasEvidence() && education.getScore() >= 75.0) {
            sb.append(education.getExplanation()).append(" ");
        }

        // 3. Transparent Development Focus (distinct from matching strengths)
        if (!gaps.isEmpty()) {
            sb.append("Primary development focus: ").append(gaps.get(0)).append(".");
        } else {
            sb.append("All primary skills currently meet the career requirement baseline.");
        }

        return sb.toString().trim();
    }
}
