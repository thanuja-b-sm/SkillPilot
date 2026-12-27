package com.skillpilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.*;
import com.skillpilot.service.CareerDiscoveryService;
import com.skillpilot.service.CareerEvidenceService;
import com.skillpilot.service.CareerMapper;
import com.skillpilot.service.CareerScoringEngine;
import com.skillpilot.service.RecommendationHistoryService;
import com.skillpilot.service.matching.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RecommendationHistoryTest {

    private RecommendationRunRepository recommendationRunRepository;
    private RecommendationResultRepository recommendationResultRepository;
    private CareerDatasetVersionRepository careerDatasetVersionRepository;
    private AlgorithmVersionRepository algorithmVersionRepository;
    private CareerMatchResultRepository careerMatchResultRepository;
    private CareerMapper careerMapper;
    private ObjectMapper objectMapper;

    private UserRepository userRepository;
    private CareerRepository careerRepository;
    private UserSkillRepository userSkillRepository;
    private UserInterestDomainRepository userInterestDomainRepository;
    private UserCareerInterestRepository userCareerInterestRepository;
    private UserQuestionAnswerRepository userQuestionAnswerRepository;
    private CareerOrientationProfileRepository careerOrientationProfileRepository;
    private CareerEducationProfileRepository careerEducationProfileRepository;
    private CareerTransferableRoleRepository careerTransferableRoleRepository;
    private CareerEvidenceService careerEvidenceService;
    private CareerMatchingEngineV5 careerMatchingEngineV5;

    private RecommendationHistoryService recommendationHistoryService;
    private CareerDiscoveryService careerDiscoveryService;

    private final Map<String, RecommendationRun> runsDb = new HashMap<>();
    private final Map<String, List<RecommendationResult>> resultsDb = new HashMap<>();

    @BeforeEach
    void setUp() {
        recommendationRunRepository = mock(RecommendationRunRepository.class);
        recommendationResultRepository = mock(RecommendationResultRepository.class);
        careerDatasetVersionRepository = mock(CareerDatasetVersionRepository.class);
        algorithmVersionRepository = mock(AlgorithmVersionRepository.class);
        careerMatchResultRepository = mock(CareerMatchResultRepository.class);
        careerMapper = mock(CareerMapper.class);
        objectMapper = new ObjectMapper();

        userRepository = mock(UserRepository.class);
        careerRepository = mock(CareerRepository.class);
        userSkillRepository = mock(UserSkillRepository.class);
        userInterestDomainRepository = mock(UserInterestDomainRepository.class);
        userCareerInterestRepository = mock(UserCareerInterestRepository.class);
        userQuestionAnswerRepository = mock(UserQuestionAnswerRepository.class);
        careerOrientationProfileRepository = mock(CareerOrientationProfileRepository.class);
        careerEducationProfileRepository = mock(CareerEducationProfileRepository.class);
        careerTransferableRoleRepository = mock(CareerTransferableRoleRepository.class);
        careerEvidenceService = mock(CareerEvidenceService.class);

        runsDb.clear();
        resultsDb.clear();

        when(recommendationRunRepository.save(any(RecommendationRun.class))).thenAnswer(inv -> {
            RecommendationRun r = inv.getArgument(0);
            runsDb.put(r.getId(), r);
            return r;
        });

        when(recommendationRunRepository.findById(anyString())).thenAnswer(inv -> {
            String id = inv.getArgument(0);
            return Optional.ofNullable(runsDb.get(id));
        });

        when(recommendationRunRepository.findFirstByUserIdAndStatusOrderByGeneratedAtDesc(anyString(), eq(RecommendationHistoryService.STATUS_CURRENT)))
                .thenAnswer(inv -> {
                    String uid = inv.getArgument(0);
                    return runsDb.values().stream()
                            .filter(r -> r.getUser().getId().equals(uid) && RecommendationHistoryService.STATUS_CURRENT.equals(r.getStatus()))
                            .max(Comparator.comparing(RecommendationRun::getGeneratedAt));
                });

        when(recommendationRunRepository.findByUserIdAndStatus(anyString(), eq(RecommendationHistoryService.STATUS_CURRENT)))
                .thenAnswer(inv -> {
                    String uid = inv.getArgument(0);
                    return runsDb.values().stream()
                            .filter(r -> r.getUser().getId().equals(uid) && RecommendationHistoryService.STATUS_CURRENT.equals(r.getStatus()))
                            .toList();
                });

        when(recommendationResultRepository.saveAll(any())).thenAnswer(inv -> {
            List<RecommendationResult> list = inv.getArgument(0);
            if (!list.isEmpty()) {
                String runId = list.get(0).getRun().getId();
                resultsDb.put(runId, new ArrayList<>(list));
            }
            return list;
        });

        when(recommendationResultRepository.findByRunId(anyString())).thenAnswer(inv -> {
            String runId = inv.getArgument(0);
            return resultsDb.getOrDefault(runId, Collections.emptyList());
        });

        when(recommendationResultRepository.findByRunIdAndIsExcludedFalseOrderByRankPositionAsc(anyString())).thenAnswer(inv -> {
            String runId = inv.getArgument(0);
            return resultsDb.getOrDefault(runId, Collections.emptyList()).stream()
                    .filter(r -> !Boolean.TRUE.equals(r.getIsExcluded()))
                    .sorted(Comparator.comparingInt(RecommendationResult::getRankPosition))
                    .toList();
        });

        when(careerDatasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE"))
                .thenReturn(Optional.of(CareerDatasetVersion.builder().version("golden-2026.10").status("ACTIVE").build()));

        when(algorithmVersionRepository.findFirstByStatusOrderByReleasedAtDesc("ACTIVE"))
                .thenReturn(Optional.of(AlgorithmVersion.builder().version("Deterministic Algorithm v5.0").status("ACTIVE").build()));

        when(careerMapper.toCareerResponse(any())).thenAnswer(inv -> {
            Career c = inv.getArgument(0);
            return CareerResponse.builder().id(c.getId()).title(c.getTitle()).build();
        });

        when(careerOrientationProfileRepository.findByCareerIdIn(any())).thenReturn(Collections.emptyList());
        when(careerEducationProfileRepository.findByCareerIdIn(any())).thenReturn(Collections.emptyList());
        when(careerTransferableRoleRepository.findByCareerIdIn(any())).thenReturn(Collections.emptyList());
        when(careerEvidenceService.computeOrientationScores(any())).thenReturn(Collections.emptyMap());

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
    @DisplayName("Matrix 12-16: Deterministic Input Fingerprinting prevents duplicates and detects changes")
    void deterministicFingerprintingTest() {
        User user = User.builder().id("u1").name("User 1").degreeLevel("Bachelor").majorFieldOfStudy("Computer Science").experienceYears(2).build();
        Map<String, Integer> skills = new HashMap<>();
        skills.put("python", 3);
        skills.put("sql", 2);

        UserCareerEvidence evidenceA = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(skills)
                .interestDomains(Set.of("Data & Analytics"))
                .careerPreferences(Map.of("data-analyst", CareerPreference.INTERESTED))
                .orientationScores(Map.of("ANALYTICAL", 0.85))
                .build();

        Map<String, Object> config = recommendationHistoryService.captureConfigMap();
        String fp1 = recommendationHistoryService.computeInputFingerprint(evidenceA, "Deterministic Algorithm v5.0", "golden-2026.10", config);
        String fp2 = recommendationHistoryService.computeInputFingerprint(evidenceA, "Deterministic Algorithm v5.0", "golden-2026.10", config);

        // 12 & 13: Deterministic & Identical
        assertThat(fp1).isNotNull().hasSize(64);
        assertThat(fp1).isEqualTo(fp2);

        // 14: Skill evidence change changes fingerprint
        Map<String, Integer> changedSkills = new HashMap<>(skills);
        changedSkills.put("python", 4);
        UserCareerEvidence evidenceB = UserCareerEvidence.builder()
                .user(user)
                .userSkillMap(changedSkills)
                .interestDomains(Set.of("Data & Analytics"))
                .careerPreferences(Map.of("data-analyst", CareerPreference.INTERESTED))
                .orientationScores(Map.of("ANALYTICAL", 0.85))
                .build();
        String fp3 = recommendationHistoryService.computeInputFingerprint(evidenceB, "Deterministic Algorithm v5.0", "golden-2026.10", config);
        assertThat(fp3).isNotEqualTo(fp1);

        // 15: Algorithm version change changes fingerprint
        String fpAlgo = recommendationHistoryService.computeInputFingerprint(evidenceA, "Deterministic Algorithm v5.1-test", "golden-2026.10", config);
        assertThat(fpAlgo).isNotEqualTo(fp1);

        // 16: Dataset version change changes fingerprint
        String fpData = recommendationHistoryService.computeInputFingerprint(evidenceA, "Deterministic Algorithm v5.0", "golden-2026.11", config);
        assertThat(fpData).isNotEqualTo(fp1);
    }

    @Test
    @DisplayName("Matrix 1, 2, 4, 5, 20: Run Creation, Idempotency, and Lifecycle Transitions")
    void runCreationAndLifecycleTransitions() {
        String userId = "user-alice";
        User user = User.builder().id(userId).name("Alice").email("alice@test.com").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        Career c1 = Career.builder().id("c1").title("Data Scientist").category("Data").requiredSkills(List.of()).build();
        when(careerRepository.findByIsActiveTrue()).thenReturn(List.of(c1));
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of());
        when(userInterestDomainRepository.findByUserId(userId)).thenReturn(List.of());
        when(userCareerInterestRepository.findByUserId(userId)).thenReturn(List.of());
        when(userQuestionAnswerRepository.findByUserId(userId)).thenReturn(List.of());

        // 1: First request generates exactly 1 run with status CURRENT
        List<CareerMatchResponse> res1 = careerDiscoveryService.getOrCalculateCurrentMatches(userId);
        assertThat(res1).isNotEmpty();
        assertThat(runsDb).hasSize(1);

        RecommendationRun run1 = runsDb.values().iterator().next();
        assertThat(run1.getStatus()).isEqualTo(RecommendationHistoryService.STATUS_CURRENT);
        assertThat(run1.getAlgorithmVersion()).isEqualTo("Deterministic Algorithm v5.0");
        assertThat(run1.getDatasetVersion()).isEqualTo("golden-2026.10");

        // 2: Repeated identical GET returns cached run results without creating another run
        List<CareerMatchResponse> res2 = careerDiscoveryService.getOrCalculateCurrentMatches(userId);
        assertThat(res2).isNotEmpty();
        assertThat(runsDb).hasSize(1); // Still 1! No duplicate runs created!

        // 3 & 4 & 5: Trigger a new run (e.g. manual recalculate)
        List<CareerMatchResponse> res3 = careerDiscoveryService.recalculateMatches(userId);
        assertThat(res3).isNotEmpty();
        assertThat(runsDb).hasSize(2);

        // Verify Run #1 became SUPERSEDED, and Run #2 is CURRENT
        assertThat(run1.getStatus()).isEqualTo(RecommendationHistoryService.STATUS_SUPERSEDED);

        RecommendationRun run2 = runsDb.values().stream()
                .filter(r -> !r.getId().equals(run1.getId()))
                .findFirst().orElseThrow();
        assertThat(run2.getStatus()).isEqualTo(RecommendationHistoryService.STATUS_CURRENT);
        assertThat(run2.getTrigger()).isEqualTo(RecommendationHistoryService.TRIGGER_MANUAL_RECALCULATION);
    }

    @Test
    @DisplayName("Matrix 6, 7, 8, 9, 10, 11: Immutability of past runs and snapshots when current data changes")
    void immutabilityOfHistoricalRunsAndSnapshots() {
        String userId = "user-bob";
        User user = User.builder().id(userId).name("Bob").email("bob@test.com").experienceYears(1).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        Skill python = Skill.builder().id("python").name("Python").build();
        Career c1 = Career.builder().id("c1").title("Software Engineer").category("Eng")
                .requiredSkills(List.of(CareerSkillRequirement.builder().id("r1").skill(python).requiredLevel(2).isEssential(true).build()))
                .build();
        when(careerRepository.findByIsActiveTrue()).thenReturn(List.of(c1));

        UserSkill us = UserSkill.builder().user(user).skill(python).level(2).build();
        when(userSkillRepository.findByUserId(userId)).thenReturn(List.of(us));
        when(userInterestDomainRepository.findByUserId(userId)).thenReturn(List.of());
        when(userCareerInterestRepository.findByUserId(userId)).thenReturn(List.of());
        when(userQuestionAnswerRepository.findByUserId(userId)).thenReturn(List.of());

        // Run 1
        careerDiscoveryService.recalculateMatches(userId);
        RecommendationRun run1 = runsDb.values().iterator().next();
        String originalEvidenceJson = run1.getEvidenceSnapshot();
        String originalRequirementsJson = run1.getRequirementsSnapshot();
        String originalConfigJson = run1.getConfigSnapshot();
        Integer originalScore = resultsDb.get(run1.getId()).get(0).getFitScore();

        // Bob later updates his profile: Experience -> 10 years, Python level -> 5
        user.setExperienceYears(10);
        us.setLevel(5);

        // Verify Run 1's historical evidence snapshot remained unchanged!
        assertThat(run1.getEvidenceSnapshot()).isEqualTo(originalEvidenceJson);
        assertThat(run1.getEvidenceSnapshot()).contains("\"assessedLevel\":2");
        assertThat(run1.getRequirementsSnapshot()).isEqualTo(originalRequirementsJson);
        assertThat(run1.getConfigSnapshot()).isEqualTo(originalConfigJson);
        assertThat(resultsDb.get(run1.getId()).get(0).getFitScore()).isEqualTo(originalScore);
    }

    @Test
    @DisplayName("Matrix 17, 18, 19: User-Scoped History, Ownership Validation, and Cross-User Denial")
    void historyOwnershipAndSecurityValidation() {
        User user1 = User.builder().id("u1").name("User 1").email("u1@test.com").build();
        User user2 = User.builder().id("u2").name("User 2").email("u2@test.com").build();

        RecommendationRun run1 = RecommendationRun.builder()
                .id("run-101")
                .user(user1)
                .algorithmVersion("Deterministic Algorithm v5.0")
                .datasetVersion("golden-2026.10")
                .configSnapshot("{}")
                .evidenceSnapshot("{}")
                .requirementsSnapshot("[]")
                .inputFingerprint("fp1")
                .trigger("INITIAL_EVALUATION")
                .status(RecommendationHistoryService.STATUS_CURRENT)
                .generatedAt(LocalDateTime.now())
                .build();
        runsDb.put(run1.getId(), run1);

        // User 1 can view run-101
        RecommendationRunDetailResponse details = recommendationHistoryService.getRunDetails("u1", "run-101", false);
        assertThat(details.getRunId()).isEqualTo("run-101");

        // User 2 trying to access User 1's run-101 -> AccessDeniedException (Matrix 19)
        assertThatThrownBy(() -> recommendationHistoryService.getRunDetails("u2", "run-101", false))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You do not have permission");

        // Admin can access run-101
        RecommendationRunDetailResponse adminDetails = recommendationHistoryService.getRunDetails("u2", "run-101", true);
        assertThat(adminDetails.getRunId()).isEqualTo("run-101");

        // Non-existent run -> ResourceNotFoundException
        assertThatThrownBy(() -> recommendationHistoryService.getRunDetails("u1", "non-existent-run", false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Matrix 23, 24: Change Metadata Accuracy and Deterministic Run Comparison")
    void changeMetadataAndRunComparisonTest() {
        User user = User.builder().id("u1").name("User 1").email("u1@test.com").build();
        Career cData = Career.builder().id("data-analyst").title("Data Analyst").category("Data").build();
        Career cDev = Career.builder().id("dev").title("Developer").category("Dev").build();

        // Run 1: Base Run
        RecommendationRun runA = RecommendationRun.builder()
                .id("run-a")
                .user(user)
                .algorithmVersion("Deterministic Algorithm v5.0")
                .datasetVersion("golden-2026.10")
                .configSnapshot("{}")
                .evidenceSnapshot("{\"skills\":[{\"skillId\":\"sql\",\"assessedLevel\":1}],\"interestDomains\":[\"Data\"]}")
                .requirementsSnapshot("[]")
                .inputFingerprint("fpa")
                .trigger("INITIAL_EVALUATION")
                .status(RecommendationHistoryService.STATUS_SUPERSEDED)
                .topCareerId("dev")
                .topCareerTitle("Developer")
                .topFitScore(70)
                .generatedAt(LocalDateTime.now().minusDays(1))
                .build();
        runsDb.put("run-a", runA);

        RecommendationResult resA1 = RecommendationResult.builder()
                .id("ra1").run(runA).career(cDev).careerTitle("Developer").rankPosition(1).fitScore(70).confidence("HIGH").build();
        RecommendationResult resA2 = RecommendationResult.builder()
                .id("ra2").run(runA).career(cData).careerTitle("Data Analyst").rankPosition(2).fitScore(55).confidence("MEDIUM").build();
        resultsDb.put("run-a", List.of(resA1, resA2));

        // Run 2: Target Run after learning SQL to level 4
        RecommendationRun runB = RecommendationRun.builder()
                .id("run-b")
                .user(user)
                .algorithmVersion("Deterministic Algorithm v5.0")
                .datasetVersion("golden-2026.10")
                .configSnapshot("{}")
                .evidenceSnapshot("{\"skills\":[{\"skillId\":\"sql\",\"assessedLevel\":4}],\"interestDomains\":[\"Data\"]}")
                .requirementsSnapshot("[]")
                .inputFingerprint("fpb")
                .trigger("EVIDENCE_UPDATED")
                .changeType(RecommendationHistoryService.CHANGE_USER_EVIDENCE)
                .status(RecommendationHistoryService.STATUS_CURRENT)
                .topCareerId("data-analyst")
                .topCareerTitle("Data Analyst")
                .topFitScore(85)
                .generatedAt(LocalDateTime.now())
                .build();
        runsDb.put("run-b", runB);

        RecommendationResult resB1 = RecommendationResult.builder()
                .id("rb1").run(runB).career(cData).careerTitle("Data Analyst").rankPosition(1).fitScore(85).confidence("HIGH").build();
        RecommendationResult resB2 = RecommendationResult.builder()
                .id("rb2").run(runB).career(cDev).careerTitle("Developer").rankPosition(2).fitScore(70).confidence("HIGH").build();
        resultsDb.put("run-b", List.of(resB1, resB2));

        // Compare runs
        RecommendationRunComparisonResponse comp = recommendationHistoryService.compareRuns("u1", "run-a", "run-b");

        assertThat(comp.getBaseRunId()).isEqualTo("run-a");
        assertThat(comp.getTargetRunId()).isEqualTo("run-b");
        assertThat(comp.getTopCareerChanged()).isTrue();
        assertThat(comp.getBaseTopCareer()).isEqualTo("Developer");
        assertThat(comp.getTargetTopCareer()).isEqualTo("Data Analyst");
        assertThat(comp.getChangedDimensions()).contains("SKILLS");

        // Data Analyst moved from rank 2 to 1 (delta = +1 rank, +30 score)
        RankingChangeDto dataChange = comp.getRankingChanges().stream()
                .filter(rc -> rc.getCareerId().equals("data-analyst"))
                .findFirst().orElseThrow();
        assertThat(dataChange.getBaseRank()).isEqualTo(2);
        assertThat(dataChange.getTargetRank()).isEqualTo(1);
        assertThat(dataChange.getRankDelta()).isEqualTo(1);
        assertThat(dataChange.getScoreDelta()).isEqualTo(30);
        assertThat(dataChange.getStatus()).isEqualTo("MOVED_UP");

        // Developer moved down from rank 1 to 2
        RankingChangeDto devChange = comp.getRankingChanges().stream()
                .filter(rc -> rc.getCareerId().equals("dev"))
                .findFirst().orElseThrow();
        assertThat(devChange.getBaseRank()).isEqualTo(1);
        assertThat(devChange.getTargetRank()).isEqualTo(2);
        assertThat(devChange.getRankDelta()).isEqualTo(-1);
        assertThat(devChange.getStatus()).isEqualTo("MOVED_DOWN");
    }

    @Test
    @DisplayName("Matrix 21: Paginated recommendation history retrieval")
    void historyPaginationTest() {
        User user = User.builder().id("u1").name("User 1").email("u1@test.com").build();
        RecommendationRun r1 = RecommendationRun.builder().id("r1").user(user).algorithmVersion("v5.0").datasetVersion("golden-2026.10")
                .configSnapshot("{}").evidenceSnapshot("{}").requirementsSnapshot("[]").inputFingerprint("f1")
                .trigger("T1").status("SUPERSEDED").resultCount(5).generatedAt(LocalDateTime.now().minusHours(2)).build();
        RecommendationRun r2 = RecommendationRun.builder().id("r2").user(user).algorithmVersion("v5.0").datasetVersion("golden-2026.10")
                .configSnapshot("{}").evidenceSnapshot("{}").requirementsSnapshot("[]").inputFingerprint("f2")
                .trigger("T2").status("CURRENT").resultCount(5).generatedAt(LocalDateTime.now()).build();

        when(recommendationRunRepository.findByUserIdOrderByGeneratedAtDesc(eq("u1"), any()))
                .thenReturn(new PageImpl<>(List.of(r2, r1), PageRequest.of(0, 10), 2));

        Page<RecommendationRunSummaryResponse> page = recommendationHistoryService.getUserRecommendationHistory("u1", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent().get(0).getRunId()).isEqualTo("r2");
        assertThat(page.getContent().get(1).getRunId()).isEqualTo("r1");
    }

    @Test
    @DisplayName("Consistency Check: Live Engine Thresholds == Persisted Configuration Snapshot")
    void testLiveEngineThresholdsMatchConfigurationSnapshot() throws Exception {
        // 1. Authoritative Engine Constants
        int engineStrong = CareerMatchingEngineV5.THRESHOLD_STRONG_FIT;
        int engineGood = CareerMatchingEngineV5.THRESHOLD_GOOD_FIT;
        int enginePossible = CareerMatchingEngineV5.THRESHOLD_POSSIBLE_FIT;

        assertThat(engineStrong).isEqualTo(80);
        assertThat(engineGood).isEqualTo(65);
        assertThat(enginePossible).isEqualTo(50);

        // 2. Compatibility Adapter (CareerScoringEngine) Constants match
        assertThat(CareerScoringEngine.THRESHOLD_STRONG_FIT).isEqualTo(engineStrong);
        assertThat(CareerScoringEngine.THRESHOLD_GOOD_FIT).isEqualTo(engineGood);
        assertThat(CareerScoringEngine.THRESHOLD_POSSIBLE_FIT).isEqualTo(enginePossible);

        // 3. Recommendation History Service Configuration Map matches live engine
        Map<String, Object> configMap = recommendationHistoryService.captureConfigMap();
        assertThat(configMap).containsKey("thresholds");

        @SuppressWarnings("unchecked")
        Map<String, Integer> thresholds = (Map<String, Integer>) configMap.get("thresholds");
        assertThat(thresholds.get("strongFit")).isEqualTo(engineStrong);
        assertThat(thresholds.get("goodFit")).isEqualTo(engineGood);
        assertThat(thresholds.get("possibleFit")).isEqualTo(enginePossible);

        // 4. Persisted JSON serialization roundtrip
        String configJson = recommendationHistoryService.captureConfigSnapshotJson();
        JsonNode root = objectMapper.readTree(configJson);
        JsonNode thresholdsNode = root.get("thresholds");

        assertThat(thresholdsNode.get("strongFit").asInt()).isEqualTo(engineStrong);
        assertThat(thresholdsNode.get("goodFit").asInt()).isEqualTo(engineGood);
        assertThat(thresholdsNode.get("possibleFit").asInt()).isEqualTo(enginePossible);
    }

    @Test
    @DisplayName("Consistency Check: CareerRecommendationExplainer adheres to CareerMatchingEngineV5 thresholds")
    void testExplainerAdheresToEngineThresholds() {
        CareerRecommendationExplainer explainer = new CareerRecommendationExplainer();
        Career dummyCareer = Career.builder().id("c1").title("Software Engineer").build();

        // Fit Score 80 -> STRONG FIT and STRONG_MATCH (with HIGH confidence)
        var strongExp = explainer.explain(dummyCareer, 80, false, "HIGH", 5, null, null, null, null, null);
        assertThat(strongExp.getFitLabel()).isEqualTo("STRONG FIT");
        assertThat(strongExp.getRecommendationLevel()).isEqualTo("STRONG_MATCH");

        // Fit Score 79 (just below strong) -> GOOD FIT and GOOD_MATCH
        var goodUpperExp = explainer.explain(dummyCareer, 79, false, "HIGH", 5, null, null, null, null, null);
        assertThat(goodUpperExp.getFitLabel()).isEqualTo("GOOD FIT");
        assertThat(goodUpperExp.getRecommendationLevel()).isEqualTo("GOOD_MATCH");

        // Fit Score 65 -> GOOD FIT and GOOD_MATCH
        var goodLowerExp = explainer.explain(dummyCareer, 65, false, "HIGH", 5, null, null, null, null, null);
        assertThat(goodLowerExp.getFitLabel()).isEqualTo("GOOD FIT");
        assertThat(goodLowerExp.getRecommendationLevel()).isEqualTo("GOOD_MATCH");

        // Fit Score 64 (just below good) -> POSSIBLE FIT and POSSIBLE_MATCH
        var possibleUpperExp = explainer.explain(dummyCareer, 64, false, "HIGH", 5, null, null, null, null, null);
        assertThat(possibleUpperExp.getFitLabel()).isEqualTo("POSSIBLE FIT");
        assertThat(possibleUpperExp.getRecommendationLevel()).isEqualTo("POSSIBLE_MATCH");

        // Fit Score 50 -> POSSIBLE FIT and POSSIBLE_MATCH
        var possibleLowerExp = explainer.explain(dummyCareer, 50, false, "HIGH", 5, null, null, null, null, null);
        assertThat(possibleLowerExp.getFitLabel()).isEqualTo("POSSIBLE FIT");
        assertThat(possibleLowerExp.getRecommendationLevel()).isEqualTo("POSSIBLE_MATCH");

        // Fit Score 49 -> LOW FIT and LOW_MATCH
        var lowExp = explainer.explain(dummyCareer, 49, false, "HIGH", 5, null, null, null, null, null);
        assertThat(lowExp.getFitLabel()).isEqualTo("LOW FIT");
        assertThat(lowExp.getRecommendationLevel()).isEqualTo("LOW_MATCH");
    }
}
