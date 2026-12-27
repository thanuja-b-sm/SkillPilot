package com.skillpilot.service;

import com.skillpilot.entity.*;
import com.skillpilot.repository.CareerEducationProfileRepository;
import com.skillpilot.repository.CareerOrientationProfileRepository;
import com.skillpilot.repository.CareerTransferableRoleRepository;
import com.skillpilot.repository.SystemConfigRepository;
import com.skillpilot.service.matching.CareerMatchingEngineV5;
import com.skillpilot.service.matching.CareerMatchingProfile;
import com.skillpilot.service.matching.SkillFitCalculator;
import com.skillpilot.service.matching.UserCareerEvidence;
import lombok.Builder;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * SkillPilot Career Scoring Engine.
 *
 * Authoritative v5 compatibility adapter.
 * Delegates all matching calculations to CareerMatchingEngineV5.
 */
@Component
@RequiredArgsConstructor
public class CareerScoringEngine {

    public static final String ALGORITHM_VERSION = CareerMatchingEngineV5.ALGORITHM_VERSION;

    public static final double DEFAULT_SKILL_WEIGHT = CareerMatchingEngineV5.WEIGHT_SKILL;
    public static final double DEFAULT_INTEREST_WEIGHT = CareerMatchingEngineV5.WEIGHT_INTEREST;
    public static final double DEFAULT_ASSESSMENT_WEIGHT = CareerMatchingEngineV5.WEIGHT_ORIENTATION;
    public static final double DEFAULT_EXPERIENCE_WEIGHT = CareerMatchingEngineV5.WEIGHT_EXPERIENCE;
    public static final double DEFAULT_EDUCATION_WEIGHT = CareerMatchingEngineV5.WEIGHT_EDUCATION;

    public static final double ESSENTIAL_SKILL_MULTIPLIER = SkillFitCalculator.ESSENTIAL_SKILL_MULTIPLIER;

    public static final int THRESHOLD_STRONG_FIT = CareerMatchingEngineV5.THRESHOLD_STRONG_FIT;
    public static final int THRESHOLD_GOOD_FIT = CareerMatchingEngineV5.THRESHOLD_GOOD_FIT;
    public static final int THRESHOLD_POSSIBLE_FIT = CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT;

    private final CareerMatchingEngineV5 careerMatchingEngineV5;
    private final CareerOrientationProfileRepository careerOrientationProfileRepository;
    private final CareerEducationProfileRepository careerEducationProfileRepository;
    private final CareerTransferableRoleRepository careerTransferableRoleRepository;
    private final CareerEvidenceService careerEvidenceService;
    private final SystemConfigRepository systemConfigRepository;

    public CareerFitResult calculateMatch(
            Career career,
            Map<String, Integer> userSkillMap,
            List<UserQuestionAnswer> answers
    ) {
        return calculateMatch(career, userSkillMap, Collections.emptySet(), null, answers, null, getCurrentSystemConfig());
    }

    public CareerFitResult calculateMatch(
            Career career,
            Map<String, Integer> userSkillMap,
            List<UserQuestionAnswer> answers,
            SystemConfig config
    ) {
        return calculateMatch(career, userSkillMap, Collections.emptySet(), null, answers, null, config);
    }

    public CareerFitResult calculateMatch(
            Career career,
            Map<String, Integer> userSkillMap,
            Set<String> userInterestDomains,
            CareerPreference careerPreference,
            List<UserQuestionAnswer> answers,
            User user,
            SystemConfig config
    ) {
        Objects.requireNonNull(career, "Career cannot be null");
        String careerId = career.getId();

        // Load metadata profiles for this career
        List<CareerOrientationProfile> orientationProfiles = careerOrientationProfileRepository != null && careerId != null
                ? careerOrientationProfileRepository.findByCareerId(careerId)
                : Collections.emptyList();

        List<CareerEducationProfile> educationProfiles = careerEducationProfileRepository != null && careerId != null
                ? careerEducationProfileRepository.findByCareerId(careerId)
                : Collections.emptyList();

        List<CareerTransferableRole> transferableRoles = careerTransferableRoleRepository != null && careerId != null
                ? careerTransferableRoleRepository.findByCareerId(careerId)
                : Collections.emptyList();

        CareerMatchingProfile profile = CareerMatchingProfile.builder()
                .career(career)
                .orientationProfiles(orientationProfiles != null ? orientationProfiles : Collections.emptyList())
                .educationProfiles(educationProfiles != null ? educationProfiles : Collections.emptyList())
                .transferableRoles(transferableRoles != null ? transferableRoles : Collections.emptyList())
                .build();

        // Orientation scores from canonical evidence service
        Map<String, Double> orientationScores = careerEvidenceService != null && answers != null
                ? careerEvidenceService.computeOrientationScores(answers)
                : Collections.emptyMap();

        Map<String, CareerPreference> prefMap = new HashMap<>();
        if (careerPreference != null && careerId != null) {
            prefMap.put(careerId, careerPreference);
        }

        UserCareerEvidence evidence = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(userSkillMap != null ? userSkillMap : Collections.emptyMap())
                .interestDomains(userInterestDomains != null ? userInterestDomains : Collections.emptySet())
                .careerPreferences(prefMap)
                .orientationScores(orientationScores)
                .build();

        CareerMatchingEngineV5.CareerFitResultV5 v5 = careerMatchingEngineV5.matchCareer(profile, evidence);

        return CareerFitResult.builder()
                .careerId(v5.getCareerId())
                .careerTitle(v5.getCareerTitle())
                .fitScore(v5.getFitScore())
                .fitLabel(v5.getFitLabel())
                .confidence(v5.getConfidence())
                .confidenceLabel(v5.getConfidenceLabel())
                .recommendationLevel(v5.getRecommendationLevel())
                .dimensionScores(v5.getDimensionScores())
                .dimensionExplanations(v5.getDimensionExplanations())
                .confidenceReasons(v5.getConfidenceReasons())
                .strengths(v5.getStrengths())
                .gaps(v5.getGaps())
                .evidenceCoverage(v5.getEvidenceCoverage())
                .skillCoverage(v5.getSkillCoverage())
                .assessedSkillsCount(v5.getAssessedSkillsCount())
                .totalRequiredSkillsCount(v5.getTotalRequiredSkillsCount())
                .algorithmVersion(v5.getAlgorithmVersion())
                .isExcluded(v5.isExcluded())
                .userPreference(v5.getUserPreference())
                .fitReason(v5.getFitReason())
                .build();
    }

    public SystemConfig getCurrentSystemConfig() {
        if (systemConfigRepository == null) return null;
        return systemConfigRepository.findFirstByIsActiveTrueOrderByCreatedAtDesc().orElse(null);
    }

    @Getter
    @Builder
    public static class CareerFitResult {
        protected String careerId;
        protected String careerTitle;
        protected int fitScore;
        protected String fitLabel;
        protected String confidence;
        protected String confidenceLabel;
        protected String recommendationLevel;
        protected Map<String, Double> dimensionScores;
        protected Map<String, String> dimensionExplanations;
        protected List<String> confidenceReasons;
        protected List<String> strengths;
        protected List<String> gaps;
        protected double evidenceCoverage;
        protected double skillCoverage;
        protected int assessedSkillsCount;
        protected int totalRequiredSkillsCount;
        protected String algorithmVersion;
        protected boolean isExcluded;
        protected String userPreference;
        protected String fitReason;

        public CareerFitResult() {}

        public CareerFitResult(
                String careerId,
                String careerTitle,
                int fitScore,
                String fitLabel,
                String confidence,
                String confidenceLabel,
                String recommendationLevel,
                Map<String, Double> dimensionScores,
                Map<String, String> dimensionExplanations,
                List<String> confidenceReasons,
                List<String> strengths,
                List<String> gaps,
                double evidenceCoverage,
                double skillCoverage,
                int assessedSkillsCount,
                int totalRequiredSkillsCount,
                String algorithmVersion,
                boolean isExcluded,
                String userPreference,
                String fitReason
        ) {
            this.careerId = careerId;
            this.careerTitle = careerTitle;
            this.fitScore = fitScore;
            this.fitLabel = fitLabel;
            this.confidence = confidence;
            this.confidenceLabel = confidenceLabel;
            this.recommendationLevel = recommendationLevel;
            this.dimensionScores = dimensionScores;
            this.dimensionExplanations = dimensionExplanations;
            this.confidenceReasons = confidenceReasons;
            this.strengths = strengths;
            this.gaps = gaps;
            this.evidenceCoverage = evidenceCoverage;
            this.skillCoverage = skillCoverage;
            this.assessedSkillsCount = assessedSkillsCount;
            this.totalRequiredSkillsCount = totalRequiredSkillsCount;
            this.algorithmVersion = algorithmVersion;
            this.isExcluded = isExcluded;
            this.userPreference = userPreference;
            this.fitReason = fitReason;
        }

        // Backward compatibility getters
        public int getMatchScore() { return fitScore; }
        public int getReadinessScore() { return (int) Math.round(skillCoverage); }
        public boolean isRecommended() { return !isExcluded && !"INSUFFICIENT_EVIDENCE".equalsIgnoreCase(recommendationLevel) && fitScore >= THRESHOLD_POSSIBLE_FIT; }
        public String getConfidenceLevel() { return confidence; }
        public String getSystemCalculatedBadge() { return algorithmVersion; }
        public List<String> getKeyStrengths() { return strengths; }
        public List<String> getKeyGaps() { return gaps; }
    }
}
