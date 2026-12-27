package com.skillpilot.service.matching;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.CareerPreference;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Career Matching Engine v5.0.
 *
 * Replaces deterministic v4 with a multi-dimensional, evidence-aware, explainable engine.
 * Reasons across:
 * 1. Career Intent (controls eligibility and recommendation filtering)
 * 2. Interest Alignment (Weight: 0.20)
 * 3. Skill Fit (Weight: 0.35)
 * 4. Education Alignment (Weight: 0.15)
 * 5. Experience Relevance (Weight: 0.15)
 * 6. Work Orientation Fit (Weight: 0.15)
 * 7. Evidence Confidence & Coverage (Independent confidence model)
 *
 * Sum of weights = 1.0 (100%).
 * Strictly deterministic: same evidence + same version = identical ranking.
 * No machine learning, embeddings, or arbitrary bonus points.
 */
@Service
@RequiredArgsConstructor
public class CareerMatchingEngineV5 {

    public static final String ALGORITHM_VERSION = "Deterministic Algorithm v5.0";

    public static final double WEIGHT_SKILL = 0.35;
    public static final double WEIGHT_INTEREST = 0.20;
    public static final double WEIGHT_ORIENTATION = 0.15;
    public static final double WEIGHT_EXPERIENCE = 0.15;
    public static final double WEIGHT_EDUCATION = 0.15;

    /**
     * Authoritative fit score and recommendation level thresholds for Deterministic Algorithm v5.0:
     * - STRONG FIT / STRONG_MATCH: fitScore >= 80 (with HIGH or MEDIUM confidence)
     * - GOOD FIT / GOOD_MATCH: fitScore >= 65 (with HIGH or MEDIUM confidence)
     * - POSSIBLE FIT / POSSIBLE_MATCH: fitScore >= 50 (or fitScore >= 65 with LOW confidence)
     * - LOW FIT / LOW_MATCH: fitScore < 50
     * - isRecommended: fitScore >= 50 and not excluded
     */
    public static final int THRESHOLD_STRONG_FIT = 80;
    public static final int THRESHOLD_GOOD_FIT = 65;
    public static final int THRESHOLD_POSSIBLE_FIT = 50;

    private final SkillFitCalculator skillFitCalculator;
    private final InterestAlignmentCalculator interestAlignmentCalculator;
    private final OrientationFitCalculator orientationFitCalculator;
    private final EducationAlignmentCalculator educationAlignmentCalculator;
    private final ExperienceRelevanceCalculator experienceRelevanceCalculator;
    private final ConfidenceCalculator confidenceCalculator;
    private final CareerRecommendationExplainer recommendationExplainer;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.skillpilot.service.MatchingConfigGovernanceService matchingConfigGovernanceService;

    public void setMatchingConfigGovernanceService(com.skillpilot.service.MatchingConfigGovernanceService service) {
        this.matchingConfigGovernanceService = service;
    }

    @Getter
    @Builder
    public static class CareerFitResultV5 {
        private final String careerId;
        private final String careerTitle;
        private final int fitScore;
        private final String fitLabel;
        private final String confidence;
        private final String confidenceLabel;
        private final String recommendationLevel;
        private final Map<String, Double> dimensionScores;
        private final Map<String, String> dimensionExplanations;
        private final List<String> confidenceReasons;
        private final List<String> strengths;
        private final List<String> gaps;
        private final double evidenceCoverage;
        private final double skillCoverage;
        private final int assessedSkillsCount;
        private final int totalRequiredSkillsCount;
        private final String algorithmVersion;
        private final boolean isExcluded;
        private final String userPreference;
        private final String fitReason;

        // Backward compatibility helpers
        public int getMatchScore() { return fitScore; }
        public int getReadinessScore() { return (int) Math.round(skillCoverage); }
        public boolean isRecommended() { return !isExcluded && fitScore >= THRESHOLD_POSSIBLE_FIT; }
        public String getConfidenceLevel() { return confidence; }
        public String getSystemCalculatedBadge() { return algorithmVersion; }
        public List<String> getKeyStrengths() { return strengths; }
        public List<String> getKeyGaps() { return gaps; }
    }

    /**
     * Scores a single career against user evidence.
     */
    public CareerFitResultV5 matchCareer(
            CareerMatchingProfile careerProfile,
            UserCareerEvidence userEvidence
    ) {
        Objects.requireNonNull(careerProfile, "CareerMatchingProfile must not be null");
        Objects.requireNonNull(userEvidence, "UserCareerEvidence must not be null");

        Career career = careerProfile.getCareer();
        String careerId = career.getId();

        CareerPreference preference = userEvidence.getCareerPreferences().get(careerId);

        // 1. Evaluate Skill Fit (Weight: 0.35)
        SkillFitCalculator.SkillFitEvaluation skillEval = skillFitCalculator.evaluate(
                career.getRequiredSkills(),
                userEvidence.getUserSkillMap()
        );

        // 2. Evaluate Interest Alignment (Weight: 0.20)
        InterestAlignmentCalculator.InterestEvaluation interestEval = interestAlignmentCalculator.evaluate(
                career,
                userEvidence.getInterestDomains(),
                preference
        );

        // 3. Evaluate Orientation Fit (Weight: 0.15)
        OrientationFitCalculator.OrientationEvaluation orientationEval = orientationFitCalculator.evaluate(
                careerProfile.getOrientationProfiles(),
                userEvidence.getOrientationScores()
        );

        // 4. Evaluate Experience Relevance (Weight: 0.15)
        ExperienceRelevanceCalculator.ExperienceEvaluation experienceEval = experienceRelevanceCalculator.evaluate(
                career,
                careerProfile.getTransferableRoles(),
                userEvidence.getUser()
        );

        // 5. Evaluate Education Alignment (Weight: 0.15)
        EducationAlignmentCalculator.EducationEvaluation educationEval = educationAlignmentCalculator.evaluate(
                careerProfile.getEducationProfiles(),
                userEvidence.getUser()
        );

        // 6. Independent Confidence Evaluation
        ConfidenceCalculator.ConfidenceEvaluation confidenceEval = confidenceCalculator.evaluate(
                skillEval.isHasEvidence(),
                skillEval.getSkillCoverage(),
                skillEval.getAssessedCount(),
                skillEval.getTotalRequirements(),
                interestEval.isHasEvidence(),
                orientationEval.isHasEvidence(),
                experienceEval.isHasEvidence(),
                educationEval.isHasEvidence()
        );

        // 7. Dynamic Evidence Normalization across active dimensions
        double wSkill = WEIGHT_SKILL;
        double wInterest = WEIGHT_INTEREST;
        double wOrientation = WEIGHT_ORIENTATION;
        double wExperience = WEIGHT_EXPERIENCE;
        double wEducation = WEIGHT_EDUCATION;

        if (matchingConfigGovernanceService != null) {
            com.skillpilot.entity.MatchingConfiguration active = matchingConfigGovernanceService.getActiveConfiguration();
            if (active != null) {
                wSkill = active.getSkillWeight().doubleValue();
                wInterest = active.getInterestWeight().doubleValue();
                wOrientation = active.getOrientationWeight().doubleValue();
                wExperience = active.getExperienceWeight().doubleValue();
                wEducation = active.getEducationWeight().doubleValue();
            }
        }

        double activeWeightSum = 0.0;
        double weightedScoreSum = 0.0;

        if (skillEval.isHasEvidence()) {
            activeWeightSum += wSkill;
            weightedScoreSum += skillEval.getScore() * wSkill;
        }
        if (interestEval.isHasEvidence()) {
            activeWeightSum += wInterest;
            weightedScoreSum += interestEval.getScore() * wInterest;
        }
        if (orientationEval.isHasEvidence()) {
            activeWeightSum += wOrientation;
            weightedScoreSum += orientationEval.getScore() * wOrientation;
        }
        if (experienceEval.isHasEvidence()) {
            activeWeightSum += wExperience;
            weightedScoreSum += experienceEval.getScore() * wExperience;
        }
        if (educationEval.isHasEvidence()) {
            activeWeightSum += wEducation;
            weightedScoreSum += educationEval.getScore() * wEducation;
        }

        int fitScore = 0;
        if (activeWeightSum > 0.0 && !interestEval.isExcluded()) {
            double normalized = weightedScoreSum / activeWeightSum;
            fitScore = clamp((int) Math.round(normalized), 0, 100);
        }

        // 8. Explainability Synthesis
        CareerRecommendationExplainer.RecommendationExplanation explainer = recommendationExplainer.explain(
                career,
                fitScore,
                interestEval.isExcluded(),
                confidenceEval.getConfidence(),
                confidenceEval.getActiveDimensionsCount(),
                skillEval,
                interestEval,
                orientationEval,
                experienceEval,
                educationEval
        );

        // Structured dimension scores map
        Map<String, Double> dimensionScores = new LinkedHashMap<>();
        dimensionScores.put("Skill Fit", skillEval.getScore());
        dimensionScores.put("Interest Alignment", interestEval.getScore());
        dimensionScores.put("Work Orientation Fit", orientationEval.getScore());
        dimensionScores.put("Experience Relevance", experienceEval.getScore());
        dimensionScores.put("Education Alignment", educationEval.getScore());

        // Structured explanations map
        Map<String, String> dimensionExplanations = new LinkedHashMap<>();
        dimensionExplanations.put("Skill Fit", skillEval.getExplanation());
        dimensionExplanations.put("Interest Alignment", interestEval.getExplanation());
        dimensionExplanations.put("Work Orientation Fit", orientationEval.getExplanation());
        dimensionExplanations.put("Experience Relevance", experienceEval.getExplanation());
        dimensionExplanations.put("Education Alignment", educationEval.getExplanation());

        return CareerFitResultV5.builder()
                .careerId(careerId)
                .careerTitle(career.getTitle())
                .fitScore(fitScore)
                .fitLabel(explainer.getFitLabel())
                .confidence(confidenceEval.getConfidence())
                .confidenceLabel(confidenceEval.getConfidenceLabel())
                .recommendationLevel(explainer.getRecommendationLevel())
                .dimensionScores(dimensionScores)
                .dimensionExplanations(dimensionExplanations)
                .confidenceReasons(confidenceEval.getConfidenceReasons())
                .strengths(explainer.getSynthesizedStrengths())
                .gaps(explainer.getSynthesizedGaps())
                .evidenceCoverage(confidenceEval.getEvidenceCoverage())
                .skillCoverage(skillEval.getSkillCoverage())
                .assessedSkillsCount(skillEval.getAssessedCount())
                .totalRequiredSkillsCount(skillEval.getTotalRequirements())
                .algorithmVersion(ALGORITHM_VERSION)
                .isExcluded(interestEval.isExcluded())
                .userPreference(preference != null ? preference.name() : null)
                .fitReason(explainer.getFitReason())
                .build();
    }

    /**
     * Deterministically ranks match results:
     * 1. Non-excluded before excluded (NOT_FOR_ME)
     * 2. Fit score descending
     * 3. Confidence descending (HIGH > MEDIUM > LOW > INSUFFICIENT_EVIDENCE)
     * 4. Interest alignment score descending
     * 5. Career ID ascending
     */
    public List<CareerFitResultV5> rank(List<CareerFitResultV5> results) {
        if (results == null) return Collections.emptyList();
        List<CareerFitResultV5> sorted = new ArrayList<>(results);

        sorted.sort((a, b) -> {
            // 1. Exclusion (NOT_FOR_ME)
            if (a.isExcluded() != b.isExcluded()) {
                return Boolean.compare(a.isExcluded(), b.isExcluded());
            }

            // 2. Fit score desc
            int scoreCompare = Integer.compare(b.getFitScore(), a.getFitScore());
            if (scoreCompare != 0) return scoreCompare;

            // 3. Confidence desc
            int confCompare = Integer.compare(getConfidencePriority(b.getConfidence()), getConfidencePriority(a.getConfidence()));
            if (confCompare != 0) return confCompare;

            // 4. Interest score desc
            Double interestA = a.getDimensionScores() != null ? a.getDimensionScores().getOrDefault("Interest Alignment", 0.0) : 0.0;
            Double interestB = b.getDimensionScores() != null ? b.getDimensionScores().getOrDefault("Interest Alignment", 0.0) : 0.0;
            int interestCompare = Double.compare(interestB, interestA);
            if (interestCompare != 0) return interestCompare;

            // 5. Stable Career ID asc
            return a.getCareerId().compareTo(b.getCareerId());
        });

        return sorted;
    }

    private static int getConfidencePriority(String confidence) {
        if ("HIGH".equalsIgnoreCase(confidence)) return 4;
        if ("MEDIUM".equalsIgnoreCase(confidence)) return 3;
        if ("LOW".equalsIgnoreCase(confidence)) return 2;
        return 1;
    }

    private static int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }
}
