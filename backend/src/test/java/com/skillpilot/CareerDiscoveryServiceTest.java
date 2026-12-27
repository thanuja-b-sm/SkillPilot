package com.skillpilot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.CareerMatchResponse;
import com.skillpilot.dto.response.CareerResponse;
import com.skillpilot.entity.*;
import com.skillpilot.repository.*;
import com.skillpilot.service.CareerDiscoveryService;
import com.skillpilot.service.CareerEvidenceService;
import com.skillpilot.service.CareerMapper;
import com.skillpilot.service.RecommendationHistoryService;
import com.skillpilot.service.matching.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CareerDiscoveryServiceTest {

    private UserRepository userRepository;
    private CareerRepository careerRepository;
    private UserSkillRepository userSkillRepository;
    private UserInterestDomainRepository userInterestDomainRepository;
    private UserCareerInterestRepository userCareerInterestRepository;
    private UserQuestionAnswerRepository userQuestionAnswerRepository;
    private CareerMatchResultRepository careerMatchResultRepository;
    private CareerOrientationProfileRepository careerOrientationProfileRepository;
    private CareerEducationProfileRepository careerEducationProfileRepository;
    private CareerTransferableRoleRepository careerTransferableRoleRepository;
    private CareerEvidenceService careerEvidenceService;
    private CareerMatchingEngineV5 careerMatchingEngineV5;
    private RecommendationRunRepository recommendationRunRepository;
    private RecommendationResultRepository recommendationResultRepository;
    private CareerDatasetVersionRepository careerDatasetVersionRepository;
    private AlgorithmVersionRepository algorithmVersionRepository;
    private RecommendationHistoryService recommendationHistoryService;
    private CareerMapper careerMapper;
    private ObjectMapper objectMapper;

    private CareerDiscoveryService careerDiscoveryService;
    private final List<RecommendationResult> inMemoryResults = new ArrayList<>();

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        careerRepository = mock(CareerRepository.class);
        userSkillRepository = mock(UserSkillRepository.class);
        userInterestDomainRepository = mock(UserInterestDomainRepository.class);
        userCareerInterestRepository = mock(UserCareerInterestRepository.class);
        userQuestionAnswerRepository = mock(UserQuestionAnswerRepository.class);
        careerMatchResultRepository = mock(CareerMatchResultRepository.class);
        careerOrientationProfileRepository = mock(CareerOrientationProfileRepository.class);
        careerEducationProfileRepository = mock(CareerEducationProfileRepository.class);
        careerTransferableRoleRepository = mock(CareerTransferableRoleRepository.class);
        careerEvidenceService = mock(CareerEvidenceService.class);
        recommendationRunRepository = mock(RecommendationRunRepository.class);
        recommendationResultRepository = mock(RecommendationResultRepository.class);
        careerDatasetVersionRepository = mock(CareerDatasetVersionRepository.class);
        algorithmVersionRepository = mock(AlgorithmVersionRepository.class);
        careerMapper = mock(CareerMapper.class);
        objectMapper = new ObjectMapper();

        when(careerOrientationProfileRepository.findByCareerIdIn(any())).thenReturn(Collections.emptyList());
        when(careerEducationProfileRepository.findByCareerIdIn(any())).thenReturn(Collections.emptyList());
        when(careerTransferableRoleRepository.findByCareerIdIn(any())).thenReturn(Collections.emptyList());
        when(careerEvidenceService.computeOrientationScores(any())).thenReturn(Collections.emptyMap());

        when(careerMapper.toCareerResponse(any())).thenAnswer(inv -> {
            Career c = inv.getArgument(0);
            return CareerResponse.builder().id(c.getId()).title(c.getTitle()).build();
        });

        inMemoryResults.clear();
        when(recommendationRunRepository.save(any(RecommendationRun.class))).thenAnswer(inv -> inv.getArgument(0));
        when(recommendationResultRepository.saveAll(any())).thenAnswer(inv -> {
            inMemoryResults.clear();
            inMemoryResults.addAll(inv.getArgument(0));
            return inMemoryResults;
        });
        when(recommendationResultRepository.findByRunIdAndIsExcludedFalseOrderByRankPositionAsc(any()))
                .thenAnswer(inv -> inMemoryResults.stream().filter(r -> !Boolean.TRUE.equals(r.getIsExcluded())).toList());

        SkillFitCalculator skillCalc = new SkillFitCalculator();
        InterestAlignmentCalculator interestCalc = new InterestAlignmentCalculator();
        OrientationFitCalculator orientationCalc = new OrientationFitCalculator();
        EducationAlignmentCalculator educationCalc = new EducationAlignmentCalculator();
        ExperienceRelevanceCalculator experienceCalc = new ExperienceRelevanceCalculator();
        ConfidenceCalculator confidenceCalc = new ConfidenceCalculator();
        CareerRecommendationExplainer explainer = new CareerRecommendationExplainer();
        careerMatchingEngineV5 = new CareerMatchingEngineV5(
                skillCalc, interestCalc, orientationCalc, educationCalc, experienceCalc, confidenceCalc, explainer
        );

        recommendationHistoryService = new RecommendationHistoryService(
                recommendationRunRepository,
                recommendationResultRepository,
                careerDatasetVersionRepository,
                algorithmVersionRepository,
                careerMatchResultRepository,
                careerMapper,
                objectMapper
        );

        careerDiscoveryService = new CareerDiscoveryService(
                userRepository,
                careerRepository,
                userSkillRepository,
                userInterestDomainRepository,
                userCareerInterestRepository,
                userQuestionAnswerRepository,
                careerMatchResultRepository,
                careerOrientationProfileRepository,
                careerEducationProfileRepository,
                careerTransferableRoleRepository,
                careerEvidenceService,
                careerMatchingEngineV5,
                recommendationHistoryService,
                careerMapper,
                objectMapper
        );
    }

    @Test
    @DisplayName("Recommendation response contains v5 evidence, algorithmVersion, and deterministic ranking")
    void recommendationResponseContainsEvidenceAndAlgorithmVersion() {
        String userId = "user-123";
        User user = User.builder().id(userId).name("Alice").email("alice@test.com").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        Skill java = Skill.builder().id("java").name("Java").build();
        Skill sql = Skill.builder().id("sql").name("SQL").build();

        Career backend = Career.builder()
                .id("backend-developer")
                .title("Backend Developer")
                .category("Software Engineering")
                .requiredSkills(List.of(
                        CareerSkillRequirement.builder().id("r1").skill(java).requiredLevel(3).isEssential(true).build(),
                        CareerSkillRequirement.builder().id("r2").skill(sql).requiredLevel(2).isEssential(false).build()
                ))
                .build();

        Career frontend = Career.builder()
                .id("frontend-developer")
                .title("Frontend Developer")
                .category("Software Engineering")
                .requiredSkills(List.of())
                .build();

        when(careerRepository.findByIsActiveTrue()).thenReturn(List.of(backend, frontend));

        // User skills: Java level 3, SQL level 2
        UserSkill usJava = UserSkill.builder().user(user).skill(java).level(3).build();
        UserSkill usSql = UserSkill.builder().user(user).skill(sql).level(2).build();
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of(usJava, usSql));

        // User interests: Software Engineering domain
        UserInterestDomain domain = UserInterestDomain.builder().user(user).domain("Software Engineering").build();
        when(userInterestDomainRepository.findByUserId(userId)).thenReturn(List.of(domain));

        // Frontend marked NOT_FOR_ME (DISMISSED)
        UserCareerInterest uciFrontend = UserCareerInterest.builder()
                .user(user).career(frontend).preference(CareerPreference.DISMISSED).build();
        when(userCareerInterestRepository.findByUserId(userId)).thenReturn(List.of(uciFrontend));

        when(userQuestionAnswerRepository.findByUserId(userId)).thenReturn(List.of());
        when(careerMatchResultRepository.findByUserIdAndCareerId(anyString(), anyString())).thenReturn(Optional.empty());

        List<CareerMatchResponse> matches = careerDiscoveryService.calculateAndPersistCareerMatches(userId);

        assertThat(matches).isNotEmpty();
        assertThat(matches.size()).isEqualTo(1);

        // Top match must be backend-developer (non-excluded)
        CareerMatchResponse topMatch = matches.get(0);
        assertThat(topMatch.getCareerId()).isEqualTo("backend-developer");
        assertThat(topMatch.getAlgorithmVersion()).isEqualTo(CareerMatchingEngineV5.ALGORITHM_VERSION);
        assertThat(topMatch.getConfidence()).isIn("LOW", "MEDIUM", "HIGH");
        assertThat(topMatch.getEvidenceCoverage()).isGreaterThan(0.0);
        assertThat(topMatch.getDimensionScores()).containsKey("Skill Fit");
        assertThat(topMatch.getDimensionScores()).containsKey("Interest Alignment");
        assertThat(topMatch.getDimensionExplanations()).containsKey("Skill Fit");
        assertThat(topMatch.getConfidenceReasons()).isNotEmpty();
        assertThat(topMatch.getAssessedSkillsCount()).isEqualTo(2);
        assertThat(topMatch.getTotalRequiredSkillsCount()).isEqualTo(2);
        assertThat(topMatch.getStrengths()).isNotEmpty();
        assertThat(topMatch.getIsExcluded()).isFalse();

        // frontend-developer was marked DISMISSED (NOT_FOR_ME) and is excluded from recommendations
        assertThat(matches.stream().noneMatch(m -> "frontend-developer".equals(m.getCareerId()))).isTrue();

        // Verify matches were persisted via RecommendationRun and projection
        verify(recommendationRunRepository, times(1)).save(any(RecommendationRun.class));
        verify(recommendationResultRepository, times(1)).saveAll(any());
        verify(careerMatchResultRepository, times(1)).saveAll(any());
    }

    @Test
    @DisplayName("getUserCareerMatches recalculates dynamically to prevent stale data")
    void getUserCareerMatchesAlwaysRecalculates() {
        String userId = "user-123";
        User user = User.builder().id(userId).name("Alice").email("alice@test.com").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        Career dummyCareer = Career.builder().id("dev").title("Developer").category("Eng").build();
        when(careerRepository.findByIsActiveTrue()).thenReturn(List.of(dummyCareer));
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of());
        when(userInterestDomainRepository.findByUserId(userId)).thenReturn(List.of());
        when(userCareerInterestRepository.findByUserId(userId)).thenReturn(List.of());
        when(userQuestionAnswerRepository.findByUserId(userId)).thenReturn(List.of());

        careerDiscoveryService.getUserCareerMatches(userId);

        verify(careerRepository, times(1)).findByIsActiveTrue();
        verify(userSkillRepository, times(1)).findByUserId(userId);
        verify(recommendationRunRepository, times(1)).save(any(RecommendationRun.class));
        verify(careerMatchResultRepository, times(1)).saveAll(any());
    }
}
