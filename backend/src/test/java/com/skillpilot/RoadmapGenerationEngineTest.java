package com.skillpilot;

import com.skillpilot.dto.response.CareerRoadmapResponse;
import com.skillpilot.dto.response.SkillGapAnalysisResponse;
import com.skillpilot.dto.response.SkillGapItemResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.SkillPrerequisite;
import com.skillpilot.repository.SkillLearningProfileRepository;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import com.skillpilot.service.RoadmapGenerationEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class RoadmapGenerationEngineTest {

    private SkillPrerequisiteRepository prerequisiteRepository;
    private SkillLearningProfileRepository learningProfileRepository;
    private RoadmapGenerationEngine engine;

    @BeforeEach
    void setUp() {
        prerequisiteRepository = Mockito.mock(SkillPrerequisiteRepository.class);
        learningProfileRepository = Mockito.mock(SkillLearningProfileRepository.class);
        engine = new RoadmapGenerationEngine(prerequisiteRepository, learningProfileRepository, new com.fasterxml.jackson.databind.ObjectMapper());
    }

    @Test
    void supportsThreeSixAndTwelveMonthPlans() {
        Career career = Career.builder().id("backend-engineer").title("Backend Engineer").build();
        var gap = SkillGapItemResponse.builder()
                .skillId("java")
                .skillName("Java")
                .category("Technical")
                .currentLevel(2)
                .requiredLevel(4)
                .gapAmount(2)
                .severity("high")
                .isEssential(true)
                .recommendedAction("Improve Java through focused practice and a project.")
                .build();

        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder()
                .readinessScore(50)
                .skillReadiness(50)
                .overallReadiness(50)
                .missingSkills(List.of(gap))
                .build();

        CareerRoadmapResponse r3 = engine.generateRoadmap(career, analysis, 3, 8);
        CareerRoadmapResponse r6 = engine.generateRoadmap(career, analysis, 6, 8);
        CareerRoadmapResponse r12 = engine.generateRoadmap(career, analysis, 12, 8);

        assertThat(r3.getPhases()).isNotEmpty();
        assertThat(r6.getPhases()).isNotEmpty();
        assertThat(r12.getPhases()).isNotEmpty();

        assertThat(r3.getDurationWeeks()).isEqualTo(12);
        assertThat(r6.getDurationWeeks()).isEqualTo(24);
        assertThat(r12.getDurationWeeks()).isEqualTo(52);

        // Verification of phase and milestone properties
        assertThat(r6.getPhases().get(0).getStatus()).isEqualTo("NOT_STARTED");
        assertThat(r6.getPhases().get(0).getMilestones()).isNotEmpty();
        assertThat(r6.getPhases().get(0).getMilestones().get(0).getTasks()).isNotEmpty();
    }

    @Test
    void generationIsDeterministic() {
        Career career = Career.builder().id("ai-engineer").title("AI Solutions Engineer").build();
        var gap1 = SkillGapItemResponse.builder().skillId("python").skillName("Python").currentLevel(2).requiredLevel(4).severity("critical").isEssential(true).build();
        var gap2 = SkillGapItemResponse.builder().skillId("machine-learning").skillName("Machine Learning").currentLevel(1).requiredLevel(4).severity("critical").isEssential(true).build();
        var gap3 = SkillGapItemResponse.builder().skillId("rest-apis").skillName("REST APIs").currentLevel(null).requiredLevel(3).severity("high").isEssential(true).build();

        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder()
                .missingSkills(List.of(gap1, gap2, gap3))
                .build();

        CareerRoadmapResponse run1 = engine.generateRoadmap(career, analysis, 6, 8);
        CareerRoadmapResponse run2 = engine.generateRoadmap(career, analysis, 6, 8);

        assertThat(run1.getPlannedHours()).isEqualTo(run2.getPlannedHours());
        assertThat(run1.getPhases().size()).isEqualTo(run2.getPhases().size());

        for (int p = 0; p < run1.getPhases().size(); p++) {
            var phase1 = run1.getPhases().get(p);
            var phase2 = run2.getPhases().get(p);
            assertThat(phase1.getTitle()).isEqualTo(phase2.getTitle());
            assertThat(phase1.getStartWeek()).isEqualTo(phase2.getStartWeek());
            assertThat(phase1.getEndWeek()).isEqualTo(phase2.getEndWeek());
            assertThat(phase1.getMilestones().size()).isEqualTo(phase2.getMilestones().size());

            for (int m = 0; m < phase1.getMilestones().size(); m++) {
                var ms1 = phase1.getMilestones().get(m);
                var ms2 = phase2.getMilestones().get(m);
                assertThat(ms1.getTitle()).isEqualTo(ms2.getTitle());
                assertThat(ms1.getEstimatedHours()).isEqualTo(ms2.getEstimatedHours());
                assertThat(ms1.getTasks().size()).isEqualTo(ms2.getTasks().size());
            }
        }
    }

    @Test
    void respectsSkillPrerequisitesInOrdering() {
        Career career = Career.builder().id("ai-engineer").title("AI Solutions Engineer").build();

        Skill pySkill = Skill.builder().id("python").name("Python").build();
        Skill mlSkill = Skill.builder().id("machine-learning").name("Machine Learning").build();

        SkillPrerequisite prereq = SkillPrerequisite.builder()
                .id("prereq-ml-py")
                .skill(mlSkill)
                .prerequisiteSkill(pySkill)
                .priorityOrder(1)
                .isActive(true)
                .build();

        when(prerequisiteRepository.findByIsActiveTrueOrderByPriorityOrderAsc())
                .thenReturn(List.of(prereq));

        var gapML = SkillGapItemResponse.builder().skillId("machine-learning").skillName("Machine Learning").currentLevel(1).requiredLevel(4).severity("critical").build();
        var gapPy = SkillGapItemResponse.builder().skillId("python").skillName("Python").currentLevel(2).requiredLevel(4).severity("critical").build();

        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder()
                .missingSkills(List.of(gapML, gapPy))
                .build();

        CareerRoadmapResponse response = engine.generateRoadmap(career, analysis, 6, 8);

        Integer pyWeek = null;
        Integer mlWeek = null;

        for (var phase : response.getPhases()) {
            for (var ms : phase.getMilestones()) {
                if ("python".equals(ms.getSkillId())) {
                    pyWeek = ms.getStartWeek();
                }
                if ("machine-learning".equals(ms.getSkillId())) {
                    mlWeek = ms.getStartWeek();
                }
            }
        }

        assertThat(pyWeek).isNotNull();
        assertThat(mlWeek).isNotNull();
        assertThat(pyWeek).isLessThanOrEqualTo(mlWeek);
    }

    @Test
    void sixMonthEightHourPlanNeverExceedsPlanningBudgetOrWeeklyCapacity() {
        Career career = Career.builder().id("ai-engineer").title("AI Solutions Engineer").build();

        // 6 months @ 8h/week: available = 192 hrs, planningBudget = 163.2 hrs, weeklyCapacity = 6.8 hrs
        int durationMonths = 6;
        int weeklyHours = 8;

        List<SkillGapItemResponse> largeGaps = List.of(
                SkillGapItemResponse.builder().skillId("s1").skillName("Skill 1").currentLevel(0).requiredLevel(5).severity("critical").build(),
                SkillGapItemResponse.builder().skillId("s2").skillName("Skill 2").currentLevel(0).requiredLevel(5).severity("critical").build(),
                SkillGapItemResponse.builder().skillId("s3").skillName("Skill 3").currentLevel(0).requiredLevel(5).severity("critical").build(),
                SkillGapItemResponse.builder().skillId("s4").skillName("Skill 4").currentLevel(0).requiredLevel(5).severity("high").build(),
                SkillGapItemResponse.builder().skillId("s5").skillName("Skill 5").currentLevel(0).requiredLevel(5).severity("high").build(),
                SkillGapItemResponse.builder().skillId("s6").skillName("Skill 6").currentLevel(0).requiredLevel(5).severity("medium").build(),
                SkillGapItemResponse.builder().skillId("s7").skillName("Skill 7").currentLevel(0).requiredLevel(5).severity("medium").build(),
                SkillGapItemResponse.builder().skillId("s8").skillName("Skill 8").currentLevel(0).requiredLevel(5).severity("low").build()
        );

        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder()
                .missingSkills(largeGaps)
                .build();

        CareerRoadmapResponse response = engine.generateRoadmap(career, analysis, durationMonths, weeklyHours);

        // 1. Never exceeds 163.2 planned hours
        assertThat(response.getPlannedHours()).isLessThanOrEqualTo(163.2);
        assertThat(response.getPlanningBudgetHours()).isEqualTo(163.2);
        assertThat(response.getWeeklyCapacityHours()).isEqualTo(6.8);

        // 2. No week exceeds 6.8 planned hours
        Map<Integer, Double> weeklyHoursMap = new HashMap<>();
        for (var phase : response.getPhases()) {
            for (var ms : phase.getMilestones()) {
                for (var task : ms.getTasks()) {
                    weeklyHoursMap.merge(task.getPlannedWeek(), task.getEstimatedHours(),
                            (a, b) -> RoadmapGenerationEngine.round1(a + b));
                }
            }
        }

        for (Map.Entry<Integer, Double> entry : weeklyHoursMap.entrySet()) {
            assertThat(entry.getValue())
                    .as("Week " + entry.getKey() + " planned hours (" + entry.getValue() + ") must not exceed weekly capacity (6.8)")
                    .isLessThanOrEqualTo(6.8);
        }

        // 3. Hierarchical totals match exactly
        double sumAllTasks = 0.0;
        double sumAllMilestones = 0.0;
        double sumAllPhases = 0.0;

        for (var phase : response.getPhases()) {
            double msSumInPhase = 0.0;
            for (var ms : phase.getMilestones()) {
                double taskSumInMs = ms.getTasks().stream().mapToDouble(t -> t.getEstimatedHours()).sum();
                taskSumInMs = RoadmapGenerationEngine.round1(taskSumInMs);
                assertThat(ms.getEstimatedHours()).isEqualTo(taskSumInMs);

                msSumInPhase = RoadmapGenerationEngine.round1(msSumInPhase + ms.getEstimatedHours());
                sumAllMilestones = RoadmapGenerationEngine.round1(sumAllMilestones + ms.getEstimatedHours());
                sumAllTasks = RoadmapGenerationEngine.round1(sumAllTasks + taskSumInMs);
            }
            assertThat(phase.getEstimatedHours()).isEqualTo(msSumInPhase);
            sumAllPhases = RoadmapGenerationEngine.round1(sumAllPhases + phase.getEstimatedHours());
        }

        assertThat(sumAllPhases).isEqualTo(response.getPlannedHours());
        assertThat(sumAllMilestones).isEqualTo(response.getPlannedHours());
        assertThat(sumAllTasks).isEqualTo(response.getPlannedHours());

        // Deferred gaps should be recorded when work cannot fit
        assertThat(response.getDeferredGaps()).isNotEmpty();
        assertThat(response.getDeferredGapsCount()).isGreaterThan(0);
    }

    @Test
    void threeMonthPlansObeysCapacityForFourAndEightHours() {
        Career career = Career.builder().id("devops").title("DevOps Engineer").build();
        List<SkillGapItemResponse> gaps = List.of(
                SkillGapItemResponse.builder().skillId("docker").skillName("Docker").currentLevel(1).requiredLevel(4).severity("critical").build(),
                SkillGapItemResponse.builder().skillId("linux").skillName("Linux").currentLevel(2).requiredLevel(4).severity("high").build(),
                SkillGapItemResponse.builder().skillId("ci-cd").skillName("CI/CD").currentLevel(1).requiredLevel(4).severity("high").build()
        );
        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder().missingSkills(gaps).build();

        // 3m @ 4h/wk: available = 48, budget = 40.8, weeklyCap = 3.4
        CareerRoadmapResponse r4 = engine.generateRoadmap(career, analysis, 3, 4);
        assertThat(r4.getPlannedHours()).isLessThanOrEqualTo(40.8);
        assertThat(r4.getWeeklyCapacityHours()).isEqualTo(3.4);

        // 3m @ 8h/wk: available = 96, budget = 81.6, weeklyCap = 6.8
        CareerRoadmapResponse r8 = engine.generateRoadmap(career, analysis, 3, 8);
        assertThat(r8.getPlannedHours()).isLessThanOrEqualTo(81.6);
        assertThat(r8.getWeeklyCapacityHours()).isEqualTo(6.8);
    }

    @Test
    void twelveMonthPlanObeysCapacity() {
        Career career = Career.builder().id("data-engineer").title("Data Engineer").build();
        List<SkillGapItemResponse> gaps = List.of(
                SkillGapItemResponse.builder().skillId("python").skillName("Python").currentLevel(1).requiredLevel(5).severity("critical").build(),
                SkillGapItemResponse.builder().skillId("sql").skillName("SQL").currentLevel(2).requiredLevel(5).severity("critical").build(),
                SkillGapItemResponse.builder().skillId("spark").skillName("Spark").currentLevel(0).requiredLevel(4).severity("high").build()
        );
        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder().missingSkills(gaps).build();

        // 12m @ 8h/wk: available = 416, budget = 353.6, weeklyCap = 6.8
        CareerRoadmapResponse r12 = engine.generateRoadmap(career, analysis, 12, 8);
        assertThat(r12.getPlannedHours()).isLessThanOrEqualTo(353.6);
        assertThat(r12.getWeeklyCapacityHours()).isEqualTo(6.8);
        assertThat(r12.getDurationWeeks()).isEqualTo(52);
    }

    @Test
    void unassessedSkillsIncludeDiagnosticTask() {
        Career career = Career.builder().id("data-analyst").title("Data Analyst").build();

        var unassessedGap = SkillGapItemResponse.builder()
                .skillId("sql")
                .skillName("SQL")
                .currentLevel(null) // Unassessed
                .requiredLevel(3)
                .severity("critical")
                .build();

        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder()
                .missingSkills(List.of(unassessedGap))
                .build();

        CareerRoadmapResponse response = engine.generateRoadmap(career, analysis, 3, 8);

        var milestone = response.getPhases().get(0).getMilestones().get(0);
        var firstTask = milestone.getTasks().get(0);

        assertThat(firstTask.getTaskType()).isEqualTo("LEARN");
        assertThat(firstTask.getTitle()).contains("Baseline Diagnostic");
    }

    @Test
    void generatesAuthoritativeCurrentFocusAndNextAction() {
        Career career = Career.builder().id("backend-engineer").title("Backend Engineer").build();
        var gap = SkillGapItemResponse.builder()
                .skillId("java")
                .skillName("Java")
                .currentLevel(1)
                .requiredLevel(3)
                .severity("critical")
                .isEssential(true)
                .build();

        SkillGapAnalysisResponse analysis = SkillGapAnalysisResponse.builder()
                .missingSkills(List.of(gap))
                .build();

        CareerRoadmapResponse response = engine.generateRoadmap(career, analysis, 3, 8);

        assertThat(response.getAlgorithmVersion()).isEqualTo("Adaptive Roadmap v5.0");
        assertThat(response.getGapFingerprint()).isNotNull();
        assertThat(response.getCurrentFocus()).isNotNull();
        assertThat(response.getCurrentFocus().getSkillId()).isEqualTo("java");
        assertThat(response.getCurrentFocus().getWhyThisMatters()).isNotBlank();
        assertThat(response.getNextBestAction()).isNotNull();
        assertThat(response.getNextBestAction().getActionType()).isEqualTo("START_TASK");
    }

    @Test
    void gapFingerprintIsDeterministic() {
        var career = com.skillpilot.dto.response.CareerResponse.builder().id("frontend-engineer").title("Frontend Engineer").build();
        var gap1 = SkillGapItemResponse.builder().skillId("typescript").skillName("TypeScript").currentLevel(2).requiredLevel(4).severity("critical").build();
        var gap2 = SkillGapItemResponse.builder().skillId("react").skillName("React").currentLevel(1).requiredLevel(3).severity("high").build();

        SkillGapAnalysisResponse analysis1 = SkillGapAnalysisResponse.builder().career(career).missingSkills(List.of(gap1, gap2)).build();
        SkillGapAnalysisResponse analysis2 = SkillGapAnalysisResponse.builder().career(career).missingSkills(List.of(gap1, gap2)).build();

        String fp1 = engine.calculateGapFingerprint("frontend-engineer", 6, 8, analysis1);
        String fp2 = engine.calculateGapFingerprint("frontend-engineer", 6, 8, analysis2);

        assertThat(fp1).isEqualTo(fp2);

        var gap2Changed = SkillGapItemResponse.builder().skillId("react").skillName("React").currentLevel(3).requiredLevel(3).severity("high").build();
        SkillGapAnalysisResponse analysisChanged = SkillGapAnalysisResponse.builder().career(career).missingSkills(List.of(gap1, gap2Changed)).build();
        String fpChanged = engine.calculateGapFingerprint("frontend-engineer", 6, 8, analysisChanged);

        assertThat(fp1).isNotEqualTo(fpChanged);
    }
}
