package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.dto.request.RoadmapGenerateRequest;
import com.skillpilot.dto.response.CareerRoadmapResponse;
import com.skillpilot.entity.*;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.entity.guidance.Phase4GuidanceEvaluation;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.repository.guidance.Phase4GuidanceEvaluationRepository;
import com.skillpilot.service.guidance.CareerReadinessEngine;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RoadmapV6Phase4IntegrationTest {

    private UserTargetCareerRepository targetRepo;
    private RoadmapRepository roadmapRepo;
    private RoadmapPhaseRepository phaseRepo;
    private RoadmapMilestoneRepository milestoneRepo;
    private RoadmapTaskRepository taskRepo;
    private RoadmapActivityRepository activityRepo;
    private UserRepository userRepo;
    private SkillRepository skillRepo;
    private Phase4GuidanceEvaluationService phase4Service;
    private Phase4GuidanceEvaluationRepository phase4EvalRepo;
    private SkillPrerequisiteRepository prereqRepo;
    private SkillLearningProfileRepository profileRepo;
    private RoadmapGenerationEngine engine;
    private RoadmapService service;

    private User user;
    private Career career;
    private Skill pythonSkill;
    private Skill telecomSkill;

    @BeforeEach
    void setUp() {
        targetRepo = Mockito.mock(UserTargetCareerRepository.class);
        roadmapRepo = Mockito.mock(RoadmapRepository.class);
        phaseRepo = Mockito.mock(RoadmapPhaseRepository.class);
        milestoneRepo = Mockito.mock(RoadmapMilestoneRepository.class);
        taskRepo = Mockito.mock(RoadmapTaskRepository.class);
        activityRepo = Mockito.mock(RoadmapActivityRepository.class);
        userRepo = Mockito.mock(UserRepository.class);
        skillRepo = Mockito.mock(SkillRepository.class);
        phase4Service = Mockito.mock(Phase4GuidanceEvaluationService.class);
        phase4EvalRepo = Mockito.mock(Phase4GuidanceEvaluationRepository.class);
        prereqRepo = Mockito.mock(SkillPrerequisiteRepository.class);
        profileRepo = Mockito.mock(SkillLearningProfileRepository.class);

        engine = new RoadmapGenerationEngine(prereqRepo, profileRepo, new ObjectMapper());
        service = new RoadmapService(
                targetRepo, roadmapRepo, phaseRepo, milestoneRepo, taskRepo, activityRepo,
                userRepo, skillRepo, phase4Service, phase4EvalRepo, engine, new ObjectMapper(), prereqRepo, null);

        user = User.builder().id("u-1").preferredRoadmapDuration(6).weeklyHoursAvailable(8).build();
        career = Career.builder().id("software-engineer").title("Software Engineer").category("Tech").isActive(true).build();
        pythonSkill = Skill.builder().id("python").name("Python").build();
        telecomSkill = Skill.builder().id("telecom-systems").name("Telecommunications & RF Systems").build();

        when(userRepo.findById("u-1")).thenReturn(Optional.of(user));
        when(targetRepo.findByUserId("u-1")).thenReturn(Optional.of(
                UserTargetCareer.builder().id("tc-1").user(user).career(career).build()));
        when(skillRepo.findById("python")).thenReturn(Optional.of(pythonSkill));
        when(skillRepo.findById("telecom-systems")).thenReturn(Optional.of(telecomSkill));
        when(roadmapRepo.save(any(Roadmap.class))).thenAnswer(inv -> inv.getArgument(0));
        when(milestoneRepo.save(any(RoadmapMilestone.class))).thenAnswer(inv -> inv.getArgument(0));
        when(taskRepo.save(any(RoadmapTask.class))).thenAnswer(inv -> inv.getArgument(0));
        when(phaseRepo.save(any(RoadmapPhase.class))).thenAnswer(inv -> inv.getArgument(0));
        when(activityRepo.save(any(RoadmapActivity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private TargetGapAnalysisDto gapDto(
            String evalId, String sha256, String configVersion, boolean hasEval, boolean isStale,
            List<CareerReadinessEngine.SkillGapItem> essential,
            List<CareerReadinessEngine.SkillGapItem> supporting,
            List<CareerReadinessEngine.SkillGapItem> unassessed,
            List<CareerReadinessEngine.MetSkillItem> met) {
        return new TargetGapAnalysisDto(
                career.getId(), career.getTitle(), career.getCategory(),
                "PHASE4_GUIDANCE", evalId, LocalDateTime.now(),
                hasEval, isStale, isStale ? "INPUTS_CHANGED_SINCE_EVALUATION" : null,
                evalId, LocalDateTime.now(), configVersion, "readiness-v1",
                new BigDecimal("40.00"), new BigDecimal("30.00"),
                GuidanceEnums.ReadinessBand.EARLY_STAGE, new BigDecimal("50.00"),
                null, essential.size() + supporting.size() + unassessed.size() + met.size(),
                essential.size(), 0, met.size(),
                essential, supporting, unassessed, met, true, sha256
        );
    }

    @Test
    void rejectsGenerationWhenNoPhase4EvaluationExists() {
        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto(null, null, null, false, true, List.of(), List.of(), List.of(), List.of()));

        assertThatThrownBy(() -> service.generateAndPersistRoadmap("u-1", 6, 8, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("career guidance evaluation");
    }

    @Test
    void generatesRoadmapFromPhase4PreservingNullAndProvisionalMetadata() {
        String evalId = "eval-" + "a".repeat(59);
        String sha = "b".repeat(64);
        when(phase4EvalRepo.findById(evalId)).thenReturn(Optional.of(Phase4GuidanceEvaluation.builder().id(evalId).build()));
        when(profileRepo.findBySkillIdAndIsActiveTrue("python")).thenReturn(Optional.of(
                SkillLearningProfile.builder().id("slp-py").skill(pythonSkill)
                        .difficulty("INTERMEDIATE").estimatedHoursPerLevel(10).validationHours(2)
                        .provenance("CURATED_V17").confidence("HIGH").isActive(true).build()));
        when(profileRepo.findBySkillIdAndIsActiveTrue("telecom-systems")).thenReturn(Optional.empty());

        var unassessed = new CareerReadinessEngine.SkillGapItem(
                "telecom-systems", "Telecommunications & RF Systems", 2, null, null,
                true, GuidanceEnums.SkillGapStatus.UNASSESSED, false, null, null, null, false, false, List.of());
        var essential = new CareerReadinessEngine.SkillGapItem(
                "python", "Python", 3, 2, 1,
                true, GuidanceEnums.SkillGapStatus.BELOW_REQUIRED, false, null, null, null, false, false, List.of());

        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto(evalId, sha, "phase4-v1.0", true, false, List.of(essential), List.of(), List.of(unassessed), List.of()));

        CareerRoadmapResponse res = service.generateAndPersistRoadmap("u-1", 6, 8, new BigDecimal("0.85"));

        assertThat(res.getAlgorithmVersion()).isEqualTo("Adaptive Roadmap v6.0");
        assertThat(res.getSourceEvaluationId()).isEqualTo(evalId);
        assertThat(res.getSourceSnapshotSha256()).isEqualTo(sha);
        assertThat(res.getSourceConfigVersion()).isEqualTo("phase4-v1.0");
        assertThat(res.getVersionNumber()).isEqualTo(1);
        assertThat(res.getCapacityBufferRatio()).isEqualTo(0.85);
        assertThat(res.getHasProvisionalMetadata()).isTrue();
        assertThat(res.getProvisionalSkillCount()).isEqualTo(1);
        assertThat(res.getIsStale()).isFalse();

        // Check task traceability & learning outcome
        var tasks = res.getPhases().stream().flatMap(p -> p.getMilestones().stream()).flatMap(m -> m.getTasks().stream()).toList();
        assertThat(tasks).isNotEmpty();
        assertThat(tasks).allMatch(t -> t.getSourceRequirementSkillId() != null && t.getLearningOutcome() != null);
        assertThat(tasks.stream().anyMatch(t -> "PROVISIONAL_FALLBACK".equals(t.getEffortProvenance()))).isTrue();
        assertThat(tasks.stream().anyMatch(t -> "CURATED_V17".equals(t.getEffortProvenance()))).isTrue();
    }

    @Test
    void doesNotMarkStaleWhenNewEvaluationIdHasSameSnapshotHashAndConfig() {
        String sha = "c".repeat(64);
        Roadmap existing = Roadmap.builder()
                .id("rm-1").user(user).career(career)
                .durationMonths(6).durationWeeks(24).weeklyHours(8)
                .capacityBufferRatio(new BigDecimal("0.85")).versionNumber(1)
                .plannedHours(20.0).startDate(LocalDate.now()).expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .sourceEvaluation(Phase4GuidanceEvaluation.builder().id("eval-old").build())
                .sourceSnapshotSha256(sha)
                .sourceConfigVersion("phase4-v1.0")
                .phases(new ArrayList<>())
                .build();
        when(roadmapRepo.findFirstByUserIdAndStatusOrderByCreatedAtDesc("u-1", RoadmapStatus.ACTIVE))
                .thenReturn(Optional.of(existing));
        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto("eval-new-id", sha, "phase4-v1.0", true, false, List.of(), List.of(), List.of(), List.of()));

        CareerRoadmapResponse res = service.getRoadmapForUser("u-1");
        assertThat(res.getIsStale()).isFalse();
        assertThat(res.getStaleReasonCode()).isNull();
    }

    @Test
    void detectsMeaningfulConfigChangedAndEvidenceChangedStaleReasons() {
        Roadmap existing = Roadmap.builder()
                .id("rm-1").user(user).career(career)
                .durationMonths(6).durationWeeks(24).weeklyHours(8)
                .capacityBufferRatio(new BigDecimal("0.85")).versionNumber(1)
                .plannedHours(20.0).startDate(LocalDate.now()).expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .sourceSnapshotSha256("1".repeat(64))
                .sourceConfigVersion("phase4-v1.0")
                .phases(new ArrayList<>())
                .build();
        when(roadmapRepo.findFirstByUserIdAndStatusOrderByCreatedAtDesc("u-1", RoadmapStatus.ACTIVE))
                .thenReturn(Optional.of(existing));

        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto("eval-2", "1".repeat(64), "phase4-v2.0", true, false, List.of(), List.of(), List.of(), List.of()));
        assertThat(service.getRoadmapForUser("u-1").getStaleReasonCode()).isEqualTo("CONFIG_CHANGED");

        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto("eval-3", "2".repeat(64), "phase4-v1.0", true, false, List.of(), List.of(), List.of(), List.of()));
        assertThat(service.getRoadmapForUser("u-1").getStaleReasonCode()).isEqualTo("EVIDENCE_OR_INPUTS_CHANGED");
    }

    @Test
    void adaptiveReplanPreservesCompletedTasksObsoletesClosedAndAddsNewGaps() {
        Roadmap rm = Roadmap.builder()
                .id("rm-1").user(user).career(career)
                .durationMonths(6).durationWeeks(24).weeklyHours(8)
                .capacityBufferRatio(new BigDecimal("0.85")).versionNumber(1)
                .plannedHours(10.0).startDate(LocalDate.now()).expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE).phases(new ArrayList<>())
                .build();
        RoadmapPhase p1 = RoadmapPhase.builder().id("ph-1").roadmap(rm).phaseOrder(1).title("P1").objective("O1")
                .startWeek(1).endWeek(24).status(RoadmapItemStatus.IN_PROGRESS).milestones(new ArrayList<>()).build();
        RoadmapMilestone m1 = RoadmapMilestone.builder().id("ms-1").phase(p1).skill(pythonSkill).title("Python")
                .description("D").targetLevel(3).priority("HIGH").estimatedHours(4.0).startWeek(1).endWeek(2)
                .status(RoadmapItemStatus.IN_PROGRESS).tasks(new ArrayList<>()).build();
        RoadmapTask doneTask = RoadmapTask.builder().id("t-done").milestone(m1).taskOrder(1).taskType(RoadmapTaskType.LEARN)
                .title("Done").description("D").estimatedHours(2.0).plannedWeek(1).status(RoadmapItemStatus.COMPLETED)
                .note("My study note").build();
        RoadmapTask openTask = RoadmapTask.builder().id("t-open").milestone(m1).taskOrder(2).taskType(RoadmapTaskType.PRACTICE)
                .title("Open").description("D").estimatedHours(2.0).plannedWeek(2).status(RoadmapItemStatus.NOT_STARTED).build();
        m1.getTasks().addAll(List.of(doneTask, openTask));
        p1.getMilestones().add(m1);
        rm.getPhases().add(p1);

        when(roadmapRepo.findFirstByUserIdAndStatusOrderByCreatedAtDesc("u-1", RoadmapStatus.ACTIVE))
                .thenReturn(Optional.of(rm));

        var metPy = new CareerReadinessEngine.MetSkillItem("python", "Python", 3, 3, true, null, null, null, false, false, List.of());
        var newGap = new CareerReadinessEngine.SkillGapItem("telecom-systems", "Telecommunications & RF Systems", 2, null, null,
                true, GuidanceEnums.SkillGapStatus.UNASSESSED, false, null, null, null, false, false, List.of());
        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto("eval-r", "d".repeat(64), "phase4-v1.0", true, false,
                        List.of(), List.of(), List.of(newGap), List.of(metPy)));

        CareerRoadmapResponse replanned = service.replanRoadmap("u-1");
        assertThat(doneTask.getStatus()).isEqualTo(RoadmapItemStatus.COMPLETED);
        assertThat(doneTask.getNote()).isEqualTo("My study note");
        assertThat(openTask.getStatus()).isEqualTo(RoadmapItemStatus.OBSOLETE);
        assertThat(p1.getMilestones()).hasSize(2);
        assertThat(p1.getMilestones().get(1).getSkill().getId()).isEqualTo("telecom-systems");
        assertThat(replanned.getAdaptiveStatus()).isEqualTo("ADAPTED");
    }

    @Test
    void detectsPrerequisiteCycleWithActionableError() {
        Skill a = Skill.builder().id("skill-a").name("Skill A").build();
        Skill b = Skill.builder().id("skill-b").name("Skill B").build();
        when(prereqRepo.findByIsActiveTrueOrderByPriorityOrderAsc()).thenReturn(List.of(
                SkillPrerequisite.builder().id("e1").skill(a).prerequisiteSkill(b).priorityOrder(1).isActive(true).build(),
                SkillPrerequisite.builder().id("e2").skill(b).prerequisiteSkill(a).priorityOrder(1).isActive(true).build()
        ));

        var gapA = new CareerReadinessEngine.SkillGapItem("skill-a", "Skill A", 3, 1, 2, true,
                GuidanceEnums.SkillGapStatus.BELOW_REQUIRED, false, null, null, null, false, false, List.of());
        var gapB = new CareerReadinessEngine.SkillGapItem("skill-b", "Skill B", 3, 1, 2, true,
                GuidanceEnums.SkillGapStatus.BELOW_REQUIRED, false, null, null, null, false, false, List.of());
        var dto = gapDto("eval-c", "e".repeat(64), "phase4-v1.0", true, false, List.of(gapA, gapB), List.of(), List.of(), List.of());

        assertThatThrownBy(() -> engine.generateRoadmapFromPhase4(career, dto, 6, 8, new BigDecimal("0.85")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cycle")
                .hasMessageContaining("skill-a")
                .hasMessageContaining("skill-b");
    }

    @Test
    void regenerationArchivesPreviousAndIncrementsVersionAndSupersedes() {
        Roadmap oldRm = Roadmap.builder()
                .id("rm-v1").user(user).career(career)
                .durationMonths(6).durationWeeks(24).weeklyHours(8)
                .capacityBufferRatio(new BigDecimal("0.85")).versionNumber(1)
                .plannedHours(10.0).startDate(LocalDate.now()).expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE).phases(new ArrayList<>()).build();
        when(roadmapRepo.findFirstByUserIdAndStatusOrderByCreatedAtDesc("u-1", RoadmapStatus.ACTIVE))
                .thenReturn(Optional.of(oldRm));
        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto("eval-v2", "f".repeat(64), "phase4-v1.0", true, false, List.of(), List.of(), List.of(), List.of()));

        CareerRoadmapResponse regenerated = service.regenerateRoadmap("u-1",
                RoadmapGenerateRequest.builder().durationMonths(3).weeklyHours(4).capacityBufferRatio(new BigDecimal("0.80")).build());

        assertThat(oldRm.getStatus()).isEqualTo(RoadmapStatus.ARCHIVED);
        assertThat(regenerated.getVersionNumber()).isEqualTo(2);
        assertThat(regenerated.getSupersedesRoadmapId()).isEqualTo("rm-v1");
        assertThat(regenerated.getCapacityBufferRatio()).isEqualTo(0.80);
    }

    @Test
    void deferredGapsPersistAcrossReloadDeduplicateAndFilterClosedOrScheduledSkills() throws Exception {
        // Store snapshot with duplicate deferred entries and one skill that is now closed (python)
        String snapshot = """
                {
                  "careerId": "software-engineer",
                  "sourceEvaluationId": "eval-d",
                  "inputSnapshotSha256": "%s",
                  "configVersion": "phase4-v1.0",
                  "deferredGaps": [
                    {"skillId": "telecom-systems", "skillName": "Telecom Systems", "currentLevel": null, "requiredLevel": 3, "priority": "LOW", "estimatedHours": 28.0, "reason": "Exceeds budget"},
                    {"skillId": "networking-fundamentals", "skillName": "Networking Fundamentals", "currentLevel": 1, "requiredLevel": 4, "priority": "HIGH", "estimatedHours": 40.0, "reason": "Exceeds budget"},
                    {"skillId": "networking-fundamentals", "skillName": "Networking Fundamentals", "currentLevel": 1, "requiredLevel": 4, "priority": "HIGH", "estimatedHours": 40.0, "reason": "Duplicate entry"},
                    {"skillId": "python", "skillName": "Python", "currentLevel": 2, "requiredLevel": 3, "priority": "CRITICAL", "estimatedHours": 14.0, "reason": "Now met"}
                  ]
                }
                """.formatted("a".repeat(64));

        Roadmap rm = Roadmap.builder()
                .id("rm-def").user(user).career(career)
                .durationMonths(3).durationWeeks(12).weeklyHours(4)
                .capacityBufferRatio(new BigDecimal("0.75")).versionNumber(1)
                .plannedHours(20.0).startDate(LocalDate.now()).expectedEndDate(LocalDate.now().plusWeeks(12))
                .status(RoadmapStatus.ACTIVE)
                .sourceSnapshotSha256("a".repeat(64))
                .sourceConfigVersion("phase4-v1.0")
                .sourceGapSnapshot(snapshot)
                .phases(new ArrayList<>())
                .build();
        when(roadmapRepo.findFirstByUserIdAndStatusOrderByCreatedAtDesc("u-1", RoadmapStatus.ACTIVE))
                .thenReturn(Optional.of(rm));

        var metPy = new CareerReadinessEngine.MetSkillItem("python", "Python", 3, 3, true, null, null, null, false, false, List.of());
        when(phase4Service.getTargetGapSnapshot("u-1"))
                .thenReturn(gapDto("eval-d", "a".repeat(64), "phase4-v1.0", true, false,
                        List.of(), List.of(), List.of(), List.of(metPy)));

        CareerRoadmapResponse reloaded = service.getRoadmapForUser("u-1");

        // Python excluded (closed), networking-fundamentals deduplicated, HIGH before LOW
        assertThat(reloaded.getDeferredGapsCount()).isEqualTo(2);
        assertThat(reloaded.getDeferredGaps()).hasSize(2);
        assertThat(reloaded.getDeferredGaps().get(0).getSkillId()).isEqualTo("networking-fundamentals");
        assertThat(reloaded.getDeferredGaps().get(1).getSkillId()).isEqualTo("telecom-systems");
        assertThat(reloaded.getCapacityBufferRatio()).isEqualTo(0.75);
    }

    @Test
    void returnsConfiguredServerDefaultCapacityBufferRatio() {
        assertThat(service.getConfiguredCapacityBufferRatio()).isEqualByComparingTo("0.85");

        var customProps = new com.skillpilot.config.RoadmapProperties();
        customProps.setCapacityBufferRatio(new BigDecimal("0.75"));
        RoadmapService customService = new RoadmapService(
                targetRepo, roadmapRepo, phaseRepo, milestoneRepo, taskRepo, activityRepo,
                userRepo, skillRepo, phase4Service, phase4EvalRepo, engine, new ObjectMapper(), prereqRepo, customProps);
        assertThat(customService.getConfiguredCapacityBufferRatio()).isEqualByComparingTo("0.75");
    }
}
