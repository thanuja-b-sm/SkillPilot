package com.skillpilot.ai;

import com.skillpilot.dto.ai.*;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.UserTargetCareer;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.UserTargetCareerRepository;
import com.skillpilot.service.*;
import com.skillpilot.service.ai.AiContextBuilder;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import com.skillpilot.service.guidance.CareerSuitabilityEngine;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import com.skillpilot.service.market.MarketIntelligenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class AiContextBuilderTest {

    @Mock
    private Phase4GuidanceEvaluationService guidanceEvaluationService;
    @Mock
    private RoadmapService roadmapService;
    @Mock
    private MarketIntelligenceService marketIntelligenceService;
    @Mock
    private LearningResourceService learningResourceService;
    @Mock
    private UserTargetCareerRepository userTargetCareerRepository;
    @Mock
    private CareerRepository careerRepository;

    private AiContextBuilder contextBuilder;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        contextBuilder = new AiContextBuilder(
                guidanceEvaluationService,
                roadmapService,
                marketIntelligenceService,
                learningResourceService,
                userTargetCareerRepository,
                careerRepository
        );
    }

    @Test
    @DisplayName("Career Explanation context uses authoritative Phase 4 evaluation and no PII")
    void careerExplanationContextNoPii() {
        Career career = Career.builder().id("data-analyst").title("Data Analyst").category("Data & Analytics").build();
        Phase4GuidanceEvaluation ev = Phase4GuidanceEvaluation.builder().id("ev-1").career(career).build();
        var suit = new CareerSuitabilityEngine.SuitabilityResult(
                new java.math.BigDecimal("88.00"),
                new java.math.BigDecimal("100.00"),
                GuidanceEnums.SuitabilityConfidence.HIGH,
                true,
                false,
                new CareerSuitabilityEngine.RiasecDimensionResult(new java.math.BigDecimal("90.00"), new java.math.BigDecimal("0.55"), 6, 6, "NORMALIZED_0_100", "AVAILABLE"),
                new CareerSuitabilityEngine.WorkValuesDimensionResult(null, new java.math.BigDecimal("0.20"), 0, 6, "UNAVAILABLE"),
                new CareerSuitabilityEngine.AcademicDimensionResult(new java.math.BigDecimal("80.00"), new java.math.BigDecimal("0.25"), GuidanceEnums.AcademicAlignmentStatus.MATCHED, "DIRECT", "MATCHED", "Computer Science"),
                List.of(),
                List.of(),
                List.of(),
                "Exploratory"
        );
        var met = new CareerReadinessEngine.MetSkillItem("sql", "SQL", 3, 4, true, "ev-s1", AssessmentEnums.SkillEvidenceSource.PROJECT, AssessmentEnums.VerificationStatus.UNVERIFIED, false, false, List.of(4));
        var gap = new CareerReadinessEngine.SkillGapItem("bq", "BigQuery", 3, null, null, false, GuidanceEnums.SkillGapStatus.UNASSESSED, false, null, null, null, false, false, List.of());
        var read = new CareerReadinessEngine.ReadinessResult(
                new java.math.BigDecimal("85.00"),
                new java.math.BigDecimal("50.00"),
                GuidanceEnums.ReadinessBand.DEVELOPING,
                new java.math.BigDecimal("50.00"),
                1, 2, 1, 1, 1,
                new CareerReadinessEngine.VerificationSummary(0, 0, 1, new java.math.BigDecimal("0.00"), 0, 0, 0, new java.math.BigDecimal("0.00")),
                List.of(met),
                List.of(gap)
        );
        var view = new Phase4GuidanceEvaluationService.EvaluationView(
                ev, "Data Analyst", "Data & Analytics",
                new Phase4GuidanceEvaluationService.EvaluationDetail(suit, read), true
        );

        when(guidanceEvaluationService.getCurrentForCareer("user-123", "data-analyst")).thenReturn(view);

        CareerExplanationContext ctx = contextBuilder.buildCareerExplanationContext("user-123", "data-analyst");

        assertThat(ctx.getCareerId()).isEqualTo("data-analyst");
        assertThat(ctx.getCareerTitle()).isEqualTo("Data Analyst");
        assertThat(ctx.getFitScore()).isEqualTo(88);
        assertThat(ctx.getFitLabel()).isEqualTo("HIGH");
        assertThat(ctx.getStrengths()).contains("SQL");
        assertThat(ctx.getLimitingEvidence()).isEmpty();
        assertThat(ctx.getMissingSkills()).contains("BigQuery");

        assertThat(ctx.toString()).doesNotContain("user@example.com");
        assertThat(ctx.toString()).doesNotContain("password");
    }

    @Test
    @DisplayName("Market explanation context retains provenance and data classification")
    void marketExplanationContext() {
        CareerMarketProfileResponse profile = CareerMarketProfileResponse.builder()
                .careerId("software-eng")
                .careerTitle("Software Engineer")
                .geography("US")
                .currency("USD")
                .medianSalary(132000.0)
                .medianSalaryProvenance("OBSERVED")
                .employmentCount(1650000.0)
                .employmentProvenance("OBSERVED")
                .projectedGrowthRate(17.0)
                .projectedGrowthProvenance("PROJECTED")
                .projectedAnnualOpenings(153000.0)
                .projectedOpeningsProvenance("PROJECTED")
                .currentJobPostings(180307.0)
                .vacancyProvenance("LIVE")
                .primarySource("BLS / Adzuna")
                .build();

        when(marketIntelligenceService.getCareerMarketProfile("software-eng", "US")).thenReturn(profile);

        MarketExplanationContext ctx = contextBuilder.buildMarketExplanationContext("software-eng", "US");

        assertThat(ctx.getCareerTitle()).isEqualTo("Software Engineer");
        assertThat(ctx.getMedianSalaryUsd()).contains("132000");
        assertThat(ctx.getProjectedGrowthPct()).isEqualTo("17.0%");
        assertThat(ctx.getProvenanceMap().get("salary")).isEqualTo("OBSERVED");
        assertThat(ctx.getProvenanceMap().get("growth")).isEqualTo("PROJECTED");
        assertThat(ctx.getProvenanceMap().get("vacancies")).isEqualTo("LIVE");
    }

    @Test
    @DisplayName("Resource guidance context maps verified resources with valid URLs")
    void resourceGuidanceContext() {
        LearningResourceResponse res = LearningResourceResponse.builder()
                .id("res-sql")
                .title("SQL for Data Science")
                .provider("Coursera")
                .url("https://coursera.org/learn/sql-data-science")
                .resourceType("COURSE")
                .accessType("FREE")
                .estimatedMinutes(300)
                .difficulty("BEGINNER")
                .status("ACTIVE")
                .build();

        when(learningResourceService.getResourcesForTask("user-123", "task-1")).thenReturn(List.of(res));

        ResourceGuidanceContext ctx = contextBuilder.buildResourceGuidanceContext("user-123", "task-1", null);

        assertThat(ctx.getAvailableResources()).hasSize(1);
        ResourceGuidanceContext.ResourceItem item = ctx.getAvailableResources().get(0);
        assertThat(item.getTitle()).isEqualTo("SQL for Data Science");
        assertThat(item.getUrl()).isEqualTo("https://coursera.org/learn/sql-data-science");
        assertThat(item.getCostTier()).isEqualTo("FREE");
        assertThat(item.getDurationHours()).isEqualTo(5); // 300 min / 60
    }

    @Test
    @DisplayName("Phase 4 skill gap context preserves NULL currentLevel for unassessed skills")
    void skillGapContextPreservesNullForUnassessed() {
        var gapItem = new CareerReadinessEngine.SkillGapItem(
                "bq", "BigQuery", 3, null, null, true,
                GuidanceEnums.SkillGapStatus.UNASSESSED, false,
                null, null, null, false, false, List.of()
        );
        var targetSnap = new com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto(
                "data-analyst", "Data Analyst", "Data & Analytics",
                "MANUAL", null, null, true, false, null, "ev-1", null,
                "phase4-v1.0", "readiness-v1", new java.math.BigDecimal("85.00"),
                new java.math.BigDecimal("50.00"), GuidanceEnums.ReadinessBand.DEVELOPING,
                new java.math.BigDecimal("50.00"),
                new CareerReadinessEngine.VerificationSummary(0, 0, 1, java.math.BigDecimal.ZERO, 0, 0, 0, java.math.BigDecimal.ZERO),
                1, 1, 0, 0, List.of(), List.of(), List.of(gapItem), List.of(), true, "abc"
        );
        when(guidanceEvaluationService.getTargetGapSnapshot("user-123")).thenReturn(targetSnap);

        SkillGapExplanationContext ctx = contextBuilder.buildSkillGapExplanationContext("user-123", null, "bq");
        assertThat(ctx.getSkillId()).isEqualTo("bq");
        assertThat(ctx.getRequiredLevel()).isEqualTo(3);
        assertThat(ctx.getCurrentLevel()).isNull(); // NEVER coerced to 0
        assertThat(ctx.getStatus()).isEqualTo("UNASSESSED");
        assertThat(ctx.getEvidenceSource()).isEqualTo("UNASSESSED");
    }

    @Test
    @DisplayName("Career assistant context formats unassessed skills honestly without L0")
    void careerAssistantContextDoesNotCoerceNullToZero() {
        var gapItem = new CareerReadinessEngine.SkillGapItem(
                "k8s", "Kubernetes", 3, null, null, true,
                GuidanceEnums.SkillGapStatus.UNASSESSED, false,
                null, null, null, false, false, List.of()
        );
        var targetSnap = new com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto(
                "cloud-eng", "Cloud Engineer", "Infrastructure",
                "MANUAL", null, null, true, false, null, "ev-2", null,
                "phase4-v1.0", "readiness-v1", null, null,
                GuidanceEnums.ReadinessBand.NO_SKILL_EVIDENCE,
                java.math.BigDecimal.ZERO,
                new CareerReadinessEngine.VerificationSummary(0, 0, 1, java.math.BigDecimal.ZERO, 0, 0, 0, java.math.BigDecimal.ZERO),
                1, 1, 0, 0, List.of(), List.of(), List.of(gapItem), List.of(), true, "def"
        );
        when(userTargetCareerRepository.findByUserId("user-123")).thenReturn(Optional.empty());
        when(guidanceEvaluationService.listCurrent("user-123")).thenReturn(List.of());
        when(guidanceEvaluationService.getTargetGapSnapshot("user-123")).thenReturn(targetSnap);
        when(roadmapService.getRoadmapForUser("user-123")).thenReturn(null);

        CareerAssistantContext ctx = contextBuilder.buildCareerAssistantContext("user-123", "What next?", List.of());
        assertThat(ctx.getProminentSkillGaps()).hasSize(1);
        assertThat(ctx.getProminentSkillGaps().get(0)).contains("Unassessed");
        assertThat(ctx.getProminentSkillGaps().get(0)).doesNotContain("L0");
    }

    @Test
    @DisplayName("Roadmap explanation context forwards Phase 8 v7.0 personalization fields and UNASSESSED baseline")
    void roadmapContextForwardsPhase8Fields() {
        var task = RoadmapTaskResponse.builder()
                .title("Build REST API").taskOrder(1).status("NOT_STARTED").estimatedHours(3.0).build();
        var milestone = RoadmapMilestoneResponse.builder()
                .title("Master REST APIs").tasks(List.of(task)).build();
        var phase = RoadmapPhaseResponse.builder()
                .milestones(List.of(milestone)).build();
        var roadmap = CareerRoadmapResponse.builder()
                .careerTitle("Backend Developer")
                .weeklyHours(8)
                .overallReadiness(50)
                .startingLevel("UNASSESSED")
                .desiredLevel("ADVANCED")
                .feasibilityStatus("STRETCHED")
                .estimatedRequiredHours(120.0)
                .preferenceSignals(List.of("HANDS_ON_PROJECTS", "EMPHASIZE_TESTING"))
                .planningRationale("Built using Adaptive Roadmap v7.0.")
                .personalInstructions("Prefer hands-on projects.")
                .phases(List.of(phase))
                .build();
        when(roadmapService.getRoadmapForUser("user-123")).thenReturn(roadmap);

        var ctx = contextBuilder.buildRoadmapExplanationContext("user-123");
        assertThat(ctx.getStartingLevel()).isEqualTo("UNASSESSED");
        assertThat(ctx.getDesiredLevel()).isEqualTo("ADVANCED");
        assertThat(ctx.getFeasibilityStatus()).isEqualTo("STRETCHED");
        assertThat(ctx.getEstimatedRequiredHours()).isEqualTo(120.0);
        assertThat(ctx.getPreferenceSignals()).containsExactly("HANDS_ON_PROJECTS", "EMPHASIZE_TESTING");
        assertThat(ctx.getPlanningRationale()).isEqualTo("Built using Adaptive Roadmap v7.0.");
        assertThat(ctx.getPersonalInstructions()).isEqualTo("Prefer hands-on projects.");
    }
}
