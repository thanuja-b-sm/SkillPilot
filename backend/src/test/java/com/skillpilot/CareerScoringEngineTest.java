package com.skillpilot;

import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import com.skillpilot.service.CareerEvidenceService;
import com.skillpilot.service.CareerScoringEngine;
import com.skillpilot.service.matching.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CareerScoringEngineTest {

    private CareerScoringEngine scoringEngine;
    private CareerMatchingEngineV5 matchingEngineV5;
    private CareerOrientationProfileRepository orientationRepo;
    private CareerEducationProfileRepository educationRepo;
    private CareerTransferableRoleRepository transferableRoleRepo;
    private CareerEvidenceService evidenceService;
    private SystemConfigRepository systemConfigRepository;

    @BeforeEach
    void setUp() {
        orientationRepo = mock(CareerOrientationProfileRepository.class);
        educationRepo = mock(CareerEducationProfileRepository.class);
        transferableRoleRepo = mock(CareerTransferableRoleRepository.class);
        evidenceService = mock(CareerEvidenceService.class);
        systemConfigRepository = mock(SystemConfigRepository.class);

        when(orientationRepo.findByCareerId(any())).thenReturn(Collections.emptyList());
        when(educationRepo.findByCareerId(any())).thenReturn(Collections.emptyList());
        when(transferableRoleRepo.findByCareerId(any())).thenReturn(Collections.emptyList());
        when(evidenceService.computeOrientationScores(any())).thenReturn(Collections.emptyMap());
        when(systemConfigRepository.findFirstByIsActiveTrueOrderByCreatedAtDesc()).thenReturn(Optional.empty());

        SkillFitCalculator skillCalc = new SkillFitCalculator();
        InterestAlignmentCalculator interestCalc = new InterestAlignmentCalculator();
        OrientationFitCalculator orientationCalc = new OrientationFitCalculator();
        EducationAlignmentCalculator educationCalc = new EducationAlignmentCalculator();
        ExperienceRelevanceCalculator experienceCalc = new ExperienceRelevanceCalculator();
        ConfidenceCalculator confidenceCalc = new ConfidenceCalculator();
        CareerRecommendationExplainer explainer = new CareerRecommendationExplainer();

        matchingEngineV5 = new CareerMatchingEngineV5(
                skillCalc, interestCalc, orientationCalc, educationCalc, experienceCalc, confidenceCalc, explainer
        );

        scoringEngine = new CareerScoringEngine(
                matchingEngineV5,
                orientationRepo,
                educationRepo,
                transferableRoleRepo,
                evidenceService,
                systemConfigRepository
        );
    }

    @Test
    @DisplayName("1. Same inputs produce exactly identical deterministic results")
    void sameInputsProduceIdenticalResult() {
        Career career = createBackendDeveloperCareer();
        Map<String, Integer> skills = Map.of("java", 3, "sql", 2, "rest-apis", 3);
        Set<String> domains = Set.of("Software Engineering");
        CareerPreference pref = CareerPreference.INTERESTED;

        CareerScoringEngine.CareerFitResult run1 = scoringEngine.calculateMatch(
                career, skills, domains, pref, List.of(), null, null
        );
        CareerScoringEngine.CareerFitResult run2 = scoringEngine.calculateMatch(
                career, skills, domains, pref, List.of(), null, null
        );

        assertThat(run1.getFitScore()).isEqualTo(run2.getFitScore());
        assertThat(run1.getConfidence()).isEqualTo(run2.getConfidence());
        assertThat(run1.getEvidenceCoverage()).isEqualTo(run2.getEvidenceCoverage());
        assertThat(run1.getStrengths()).isEqualTo(run2.getStrengths());
        assertThat(run1.getGaps()).isEqualTo(run2.getGaps());
        assertThat(run1.getDimensionScores()).isEqualTo(run2.getDimensionScores());
    }

    @Test
    @DisplayName("2. Score remains strictly within 0 and 100")
    void scoreStaysWithinZeroAndOneHundred() {
        Career career = createBackendDeveloperCareer();

        CareerScoringEngine.CareerFitResult minResult = scoringEngine.calculateMatch(
                career, Map.of(), Set.of(), null, List.of(), null, null
        );
        CareerScoringEngine.CareerFitResult maxResult = scoringEngine.calculateMatch(
                career, Map.of("java", 5, "sql", 5, "rest-apis", 5),
                Set.of("Software Engineering"), CareerPreference.INTERESTED,
                List.of(), null, null
        );

        assertThat(minResult.getFitScore()).isBetween(0, 100);
        assertThat(maxResult.getFitScore()).isBetween(0, 100);
        assertThat(minResult.getEvidenceCoverage()).isBetween(0.0, 100.0);
        assertThat(maxResult.getEvidenceCoverage()).isBetween(0.0, 100.0);
    }

    @Test
    @DisplayName("3. Configured dimension weights sum to exactly 1.0 (100%)")
    void weightsAreValidAndSumToOne() {
        double sum = CareerScoringEngine.DEFAULT_SKILL_WEIGHT
                + CareerScoringEngine.DEFAULT_INTEREST_WEIGHT
                + CareerScoringEngine.DEFAULT_ASSESSMENT_WEIGHT
                + CareerScoringEngine.DEFAULT_EXPERIENCE_WEIGHT
                + CareerScoringEngine.DEFAULT_EDUCATION_WEIGHT;

        assertThat(sum).isEqualTo(1.0);
    }

    @Test
    @DisplayName("4. Missing evidence does not become positive evidence")
    void missingEvidenceDoesNotBecomePositiveEvidence() {
        Career career = createBackendDeveloperCareer();

        // When user has zero skills, zero interests, zero assessment, zero profile evidence
        CareerScoringEngine.CareerFitResult emptyResult = scoringEngine.calculateMatch(
                career, Map.of(), Set.of(), null, List.of(), null, null
        );

        assertThat(emptyResult.getFitScore()).isEqualTo(0);
        assertThat(emptyResult.getEvidenceCoverage()).isEqualTo(0.0);
        assertThat(emptyResult.getConfidence()).isEqualTo("INSUFFICIENT_EVIDENCE");
        assertThat(emptyResult.getStrengths()).isEmpty();
        assertThat(emptyResult.getGaps()).isNotEmpty(); // All required skills listed as gaps
    }

    @Test
    @DisplayName("5. NOT_FOR_ME is marked excluded and gets zero fit score")
    void notForMeDoesNotBecomeTopRecommendation() {
        Career career = createBackendDeveloperCareer();

        CareerScoringEngine.CareerFitResult dismissedResult = scoringEngine.calculateMatch(
                career, Map.of("java", 4, "sql", 3, "rest-apis", 3),
                Set.of("Software Engineering"), CareerPreference.DISMISSED,
                List.of(), null, null
        );

        assertThat(dismissedResult.isExcluded()).isTrue();
        assertThat(dismissedResult.getFitScore()).isEqualTo(0);
        assertThat(dismissedResult.getDimensionScores().get("Interest Alignment")).isEqualTo(0.0);
        assertThat(dismissedResult.getFitReason()).contains("Not For Me");
    }

    @Test
    @DisplayName("6. Improved skill cannot reduce skill-fit score")
    void improvedSkillCannotReduceSkillFit() {
        Career career = createBackendDeveloperCareer();

        CareerScoringEngine.CareerFitResult lower = scoringEngine.calculateMatch(
                career, Map.of("java", 1, "sql", 1), List.of()
        );
        CareerScoringEngine.CareerFitResult higher = scoringEngine.calculateMatch(
                career, Map.of("java", 4, "sql", 3), List.of()
        );

        assertThat(higher.getFitScore()).isGreaterThan(lower.getFitScore());
        assertThat(higher.getDimensionScores().get("Skill Fit"))
                .isGreaterThan(lower.getDimensionScores().get("Skill Fit"));
    }

    @Test
    @DisplayName("7. Essential skills have proper influence compared to non-essential skills")
    void essentialSkillsHaveProperInfluence() {
        Career career = createBackendDeveloperCareer();

        CareerScoringEngine.CareerFitResult essentialSatisfied = scoringEngine.calculateMatch(
                career, Map.of("java", 4, "sql", 0, "rest-apis", 0), List.of()
        );
        CareerScoringEngine.CareerFitResult nonEssentialSatisfied = scoringEngine.calculateMatch(
                career, Map.of("java", 0, "sql", 3, "rest-apis", 0), List.of()
        );

        assertThat(essentialSatisfied.getDimensionScores().get("Skill Fit"))
                .isGreaterThan(nonEssentialSatisfied.getDimensionScores().get("Skill Fit"));
    }

    @Test
    @DisplayName("8. Interest preference affects interest alignment (INTERESTED > MAYBE > DISMISSED)")
    void interestPreferenceAffectsInterestAlignment() {
        Career career = createBackendDeveloperCareer();
        Set<String> domains = Set.of("Software Engineering");

        CareerScoringEngine.CareerFitResult interested = scoringEngine.calculateMatch(
                career, Map.of("java", 2), domains, CareerPreference.INTERESTED, List.of(), null, null
        );
        CareerScoringEngine.CareerFitResult maybe = scoringEngine.calculateMatch(
                career, Map.of("java", 2), domains, CareerPreference.MAYBE, List.of(), null, null
        );
        CareerScoringEngine.CareerFitResult dismissed = scoringEngine.calculateMatch(
                career, Map.of("java", 2), domains, CareerPreference.DISMISSED, List.of(), null, null
        );

        double scoreInterested = interested.getDimensionScores().get("Interest Alignment");
        double scoreMaybe = maybe.getDimensionScores().get("Interest Alignment");
        double scoreDismissed = dismissed.getDimensionScores().get("Interest Alignment");

        assertThat(scoreInterested).isGreaterThan(scoreMaybe);
        assertThat(scoreMaybe).isGreaterThan(scoreDismissed);
        assertThat(scoreDismissed).isEqualTo(0.0);
    }

    @Test
    @DisplayName("9. Algorithm version is Deterministic Algorithm v5.0 and fit labels are correct")
    void algorithmVersionAndFitLabels() {
        Career career = createBackendDeveloperCareer();

        CareerScoringEngine.CareerFitResult result = scoringEngine.calculateMatch(
                career, Map.of("java", 4, "sql", 3, "rest-apis", 3),
                Set.of("Software Engineering"), CareerPreference.INTERESTED,
                List.of(), null, null
        );

        assertThat(result.getAlgorithmVersion()).isEqualTo("Deterministic Algorithm v5.0");
        assertThat(result.getFitLabel()).isIn("STRONG FIT", "GOOD FIT", "POSSIBLE FIT", "LOW FIT");
        assertThat(result.getAssessedSkillsCount()).isEqualTo(3);
        assertThat(result.getTotalRequiredSkillsCount()).isEqualTo(3);
        assertThat(result.getDimensionScores()).containsKeys(
                "Skill Fit", "Interest Alignment", "Work Orientation Fit", "Experience Relevance", "Education Alignment"
        );
        assertThat(result.getDimensionExplanations()).containsKeys(
                "Skill Fit", "Interest Alignment", "Work Orientation Fit", "Experience Relevance", "Education Alignment"
        );
        assertThat(result.getConfidenceReasons()).isNotEmpty();
    }

    private Career createBackendDeveloperCareer() {
        Skill java = Skill.builder().id("java").name("Java").category("cat-prog-dev").build();
        Skill sql = Skill.builder().id("sql").name("SQL").category("cat-data-analytics").build();
        Skill apis = Skill.builder().id("rest-apis").name("REST APIs").category("cat-prog-dev").build();

        CareerSkillRequirement rJava = CareerSkillRequirement.builder()
                .id("r-java")
                .skill(java)
                .requiredLevel(4)
                .isEssential(true)
                .build();
        CareerSkillRequirement rSql = CareerSkillRequirement.builder()
                .id("r-sql")
                .skill(sql)
                .requiredLevel(3)
                .isEssential(false)
                .build();
        CareerSkillRequirement rApis = CareerSkillRequirement.builder()
                .id("r-apis")
                .skill(apis)
                .requiredLevel(3)
                .isEssential(true)
                .build();

        return Career.builder()
                .id("backend-developer")
                .title("Backend Developer")
                .category("Software Engineering")
                .description("Engineers enterprise backend services and RESTful APIs.")
                .requiredSkills(List.of(rJava, rSql, rApis))
                .build();
    }
}
