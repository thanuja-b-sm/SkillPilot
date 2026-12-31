package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.dto.response.CareerRoadmapResponse;
import com.skillpilot.dto.response.RoadmapTaskResponse;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.SkillLearningProfile;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.repository.SkillLearningProfileRepository;
import com.skillpilot.repository.SkillPrerequisiteRepository;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

class RoadmapPersonalizationV7Test {

    private SkillPrerequisiteRepository prereqRepo;
    private SkillLearningProfileRepository profileRepo;
    private RoadmapGenerationEngine engine;
    private Career career;

    @BeforeEach
    void setUp() {
        prereqRepo = Mockito.mock(SkillPrerequisiteRepository.class);
        profileRepo = Mockito.mock(SkillLearningProfileRepository.class);
        when(prereqRepo.findByIsActiveTrueOrderByPriorityOrderAsc()).thenReturn(List.of());
        when(profileRepo.findBySkillIdAndIsActiveTrue("python")).thenReturn(Optional.of(
                SkillLearningProfile.builder().difficulty("INTERMEDIATE")
                        .estimatedHoursPerLevel(12).validationHours(4).provenance("CURATED_V17").confidence("MEDIUM").isActive(true).build()));
        when(profileRepo.findBySkillIdAndIsActiveTrue("sql")).thenReturn(Optional.of(
                SkillLearningProfile.builder().difficulty("BEGINNER")
                        .estimatedHoursPerLevel(10).validationHours(3).provenance("CURATED_V17").confidence("MEDIUM").isActive(true).build()));
        when(profileRepo.findBySkillIdAndIsActiveTrue("automated-testing")).thenReturn(Optional.empty()); // tests PROVISIONAL_FALLBACK

        engine = new RoadmapGenerationEngine(prereqRepo, profileRepo, new ObjectMapper());
        career = Career.builder().id("backend-dev").title("Backend Developer").category("Software Engineering").build();
    }

    private TargetGapAnalysisDto buildSampleGap(boolean unassessedOnly) {
        var pythonGap = new CareerReadinessEngine.SkillGapItem(
                "python", "Python", 4, unassessedOnly ? null : 2, unassessedOnly ? null : 2, true,
                unassessedOnly ? GuidanceEnums.SkillGapStatus.UNASSESSED : GuidanceEnums.SkillGapStatus.BELOW_REQUIRED,
                false, null, null, null, false, false, List.of());
        var sqlGap = new CareerReadinessEngine.SkillGapItem(
                "sql", "SQL", 3, unassessedOnly ? null : 1, unassessedOnly ? null : 2, true,
                unassessedOnly ? GuidanceEnums.SkillGapStatus.UNASSESSED : GuidanceEnums.SkillGapStatus.BELOW_REQUIRED,
                false, null, null, null, false, false, List.of());
        var testingGap = new CareerReadinessEngine.SkillGapItem(
                "automated-testing", "Automated Software Testing", 3, null, null, false,
                GuidanceEnums.SkillGapStatus.UNASSESSED, false, null, null, null, false, false, List.of());

        return new TargetGapAnalysisDto(
                career.getId(), career.getTitle(), career.getCategory(),
                "MANUAL", "ev-1", null, true, false, null, "ev-1", null,
                "phase4-v1.0", "readiness-v1",
                unassessedOnly ? null : new BigDecimal("50.00"),
                unassessedOnly ? null : new BigDecimal("40.00"),
                unassessedOnly ? GuidanceEnums.ReadinessBand.NO_SKILL_EVIDENCE : GuidanceEnums.ReadinessBand.DEVELOPING,
                unassessedOnly ? BigDecimal.ZERO : new BigDecimal("66.70"),
                new CareerReadinessEngine.VerificationSummary(0, 0, 3, BigDecimal.ZERO, 0, 0, 0, BigDecimal.ZERO),
                3, 2, 0, 0,
                List.of(pythonGap, sqlGap), List.of(testingGap), unassessedOnly ? List.of(pythonGap, sqlGap, testingGap) : List.of(testingGap),
                List.of(), true, "sha256-abc"
        );
    }

    private double sumTypeHours(CareerRoadmapResponse r, String type) {
        return r.getPhases().stream()
                .flatMap(p -> p.getMilestones().stream())
                .flatMap(m -> m.getTasks().stream())
                .filter(t -> type.equalsIgnoreCase(t.getTaskType()))
                .mapToDouble(RoadmapTaskResponse::getEstimatedHours)
                .sum();
    }

    @Test
    void generatesMateriallyDifferentPlansFor3m15h_6m8h_and_12m4h() {
        var gap = buildSampleGap(false);
        BigDecimal buffer = new BigDecimal("0.85");

        var plan3m = engine.generateRoadmapFromPhase4(career, gap, 3, 15, buffer, "INTERMEDIATE", null);
        var plan6m = engine.generateRoadmapFromPhase4(career, gap, 6, 8, buffer, "INTERMEDIATE", null);
        var plan12m = engine.generateRoadmapFromPhase4(career, gap, 12, 4, buffer, "INTERMEDIATE", null);

        // Distinct pacing profiles
        assertThat(plan3m.getPacingProfile()).isEqualTo("INTENSIVE_SPRINT");
        assertThat(plan6m.getPacingProfile()).isEqualTo("STEADY_TRACK");
        assertThat(plan12m.getPacingProfile()).isEqualTo("EXTENDED_LIGHT_TRACK");

        // Distinct algorithm version & metadata
        assertThat(plan3m.getAlgorithmVersion()).isEqualTo("Adaptive Roadmap v7.0");
        assertThat(plan3m.getStartingLevel()).isEqualTo("BEGINNER");
        assertThat(plan3m.getDesiredLevel()).isEqualTo("INTERMEDIATE");

        // Materially different total planned effort & structure across durations
        assertThat(plan12m.getPlannedHours()).isGreaterThan(plan6m.getPlannedHours());
        assertThat(plan6m.getPlannedHours()).isGreaterThan(plan3m.getPlannedHours());

        // Distinct review/consolidation share (12m has more review/consolidation hours than 3m)
        assertThat(sumTypeHours(plan12m, "REVIEW")).isGreaterThan(sumTypeHours(plan3m, "REVIEW"));
        assertThat(plan3m.getWeeklyCapacityHours()).isGreaterThan(plan6m.getWeeklyCapacityHours());
        assertThat(plan6m.getWeeklyCapacityHours()).isGreaterThan(plan12m.getWeeklyCapacityHours());
    }

    @Test
    void parsesPersonalInstructionsDeterministicallyWithoutAi() {
        var prefs = RoadmapPersonalizationPlanner.parseInstructions(
                "I have university lectures so avoid heavy weekdays. Prefer hands-on projects and testing to become job-ready.");
        assertThat(prefs.avoidHeavyWeekdays()).isTrue();
        assertThat(prefs.handsOnFocus()).isTrue();
        assertThat(prefs.emphasizeTesting()).isTrue();
        assertThat(prefs.jobReadyFocus()).isTrue();
        assertThat(prefs.matchedSignals()).contains("LIGHT_WEEKDAY_CHUNKS", "HANDS_ON_PROJECTS", "EMPHASIZE_TESTING", "JOB_READY_PORTFOLIO");

        var gap = buildSampleGap(false);
        var handsOnPlan = engine.generateRoadmapFromPhase4(
                career, gap, 6, 12, new BigDecimal("0.85"), "ADVANCED",
                "I prefer hands-on projects instead of long reading materials.");
        var fundamentalsPlan = engine.generateRoadmapFromPhase4(
                career, gap, 6, 12, new BigDecimal("0.85"), "ADVANCED",
                "I want to strengthen my fundamentals first from scratch.");

        assertThat(sumTypeHours(handsOnPlan, "BUILD")).isGreaterThan(sumTypeHours(fundamentalsPlan, "BUILD"));
        assertThat(sumTypeHours(fundamentalsPlan, "LEARN")).isGreaterThan(sumTypeHours(handsOnPlan, "LEARN"));
    }

    @Test
    void preservesUnassessedStartingLevelAndProvisionalFallback() {
        var gap = buildSampleGap(true);
        var plan = engine.generateRoadmapFromPhase4(career, gap, 6, 10, new BigDecimal("0.85"), "INTERMEDIATE", null);
        assertThat(plan.getStartingLevel()).isEqualTo("UNASSESSED");
        assertThat(plan.getHasProvisionalMetadata()).isTrue();
        assertThat(plan.getProvisionalSkillCount()).isGreaterThanOrEqualTo(1);
        assertThat(plan.getPlanningRationale()).contains("Unassessed");
        assertThat(plan.getPlanningRationale()).contains("provisional");
    }

    @Test
    void classifiesNotFeasibleWithoutSilentlyLoweringDesiredLevel() {
        var gap = buildSampleGap(true);
        var plan = engine.generateRoadmapFromPhase4(career, gap, 3, 2, new BigDecimal("0.85"), "VERY_ADVANCED", null);
        assertThat(plan.getFeasibilityStatus()).isEqualTo("NOT_FEASIBLE");
        assertThat(plan.getDesiredLevel()).isEqualTo("VERY_ADVANCED"); // never silently downgraded
        assertThat(plan.getSuggestedDurationMonths()).isNotNull();
        assertThat(plan.getSuggestedWeeklyHours()).isNotNull();
        assertThat(plan.getFeasibilityMessage()).contains("NOT lowered");
    }

    @Test
    void supportsAllFourDesiredLevelsAndRejectsInvalidLevel() {
        var gap = buildSampleGap(false);
        for (String lvl : new String[]{"BEGINNER", "INTERMEDIATE", "ADVANCED", "VERY_ADVANCED"}) {
            var p = engine.generateRoadmapFromPhase4(career, gap, 6, 12, new BigDecimal("0.85"), lvl, null);
            assertThat(p.getDesiredLevel()).isEqualTo(lvl);
        }
        assertThatThrownBy(() -> engine.generateRoadmapFromPhase4(career, gap, 6, 12, new BigDecimal("0.85"), "GURU", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid desired proficiency level");
    }
}
