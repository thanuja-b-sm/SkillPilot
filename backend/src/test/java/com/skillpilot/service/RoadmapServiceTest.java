package com.skillpilot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.dto.request.TaskCompletionRequest;
import com.skillpilot.dto.request.TaskMoveRequest;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.entity.guidance.GuidanceEnums;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ForbiddenException;
import com.skillpilot.repository.*;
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

class RoadmapServiceTest {

    private UserTargetCareerRepository userTargetCareerRepository;
    private RoadmapRepository roadmapRepository;
    private RoadmapPhaseRepository roadmapPhaseRepository;
    private RoadmapMilestoneRepository roadmapMilestoneRepository;
    private RoadmapTaskRepository roadmapTaskRepository;
    private RoadmapActivityRepository roadmapActivityRepository;
    private UserRepository userRepository;
    private SkillRepository skillRepository;
    private Phase4GuidanceEvaluationService phase4Service;
    private RoadmapGenerationEngine roadmapGenerationEngine;
    private ObjectMapper objectMapper;

    private SkillPrerequisiteRepository prerequisiteRepository;

    private RoadmapService roadmapService;

    @BeforeEach
    void setUp() {
        userTargetCareerRepository = Mockito.mock(UserTargetCareerRepository.class);
        roadmapRepository = Mockito.mock(RoadmapRepository.class);
        roadmapPhaseRepository = Mockito.mock(RoadmapPhaseRepository.class);
        roadmapMilestoneRepository = Mockito.mock(RoadmapMilestoneRepository.class);
        roadmapTaskRepository = Mockito.mock(RoadmapTaskRepository.class);
        roadmapActivityRepository = Mockito.mock(RoadmapActivityRepository.class);
        userRepository = Mockito.mock(UserRepository.class);
        skillRepository = Mockito.mock(SkillRepository.class);
        phase4Service = Mockito.mock(Phase4GuidanceEvaluationService.class);
        roadmapGenerationEngine = Mockito.mock(RoadmapGenerationEngine.class);
        objectMapper = new ObjectMapper();
        prerequisiteRepository = Mockito.mock(SkillPrerequisiteRepository.class);

        roadmapService = new RoadmapService(
                userTargetCareerRepository,
                roadmapRepository,
                roadmapPhaseRepository,
                roadmapMilestoneRepository,
                roadmapTaskRepository,
                roadmapActivityRepository,
                userRepository,
                skillRepository,
                phase4Service,
                roadmapGenerationEngine,
                objectMapper,
                prerequisiteRepository
        );
    }

    private TargetGapAnalysisDto phase4Gap(String careerId, int readiness, List<CareerReadinessEngine.MetSkillItem> met) {
        return new TargetGapAnalysisDto(
                careerId, "Test Career", "Tech", "PHASE4_GUIDANCE", "eval-1", LocalDateTime.now(),
                true, false, null, "eval-1", LocalDateTime.now(), "phase4-v1.0", "readiness-v1",
                BigDecimal.valueOf(readiness), BigDecimal.valueOf(readiness),
                GuidanceEnums.ReadinessBand.DEVELOPING, new BigDecimal("50.00"),
                null, met.size(), 0, 0, met.size(),
                List.of(), List.of(), List.of(), met, true, "a".repeat(64)
        );
    }

    @Test
    void throwsExceptionIfNoTargetCareer() {
        User user = User.builder().id("user-1").build();
        when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
        when(userTargetCareerRepository.findByUserId("user-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> roadmapService.generateAndPersistRoadmap("user-1", 6, 8))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Please select your career target");
    }

    @Test
    void completesTaskAndRecomputesProgress() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("Software Engineer").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(10.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder()
                .id("phase-1")
                .roadmap(roadmap)
                .phaseOrder(1)
                .title("Phase 1")
                .objective("Objective 1")
                .startWeek(1)
                .endWeek(6)
                .status(RoadmapItemStatus.NOT_STARTED)
                .milestones(new ArrayList<>())
                .build();
        roadmap.getPhases().add(phase);

        RoadmapMilestone milestone = RoadmapMilestone.builder()
                .id("milestone-1")
                .phase(phase)
                .title("Master Java")
                .description("Java basics")
                .targetLevel(3)
                .priority("HIGH")
                .estimatedHours(10.0)
                .startWeek(1)
                .endWeek(6)
                .status(RoadmapItemStatus.NOT_STARTED)
                .tasks(new ArrayList<>())
                .build();
        phase.getMilestones().add(milestone);

        RoadmapTask task1 = RoadmapTask.builder()
                .id("task-1")
                .milestone(milestone)
                .taskOrder(1)
                .taskType(RoadmapTaskType.LEARN)
                .title("Learn Syntax")
                .description("Study syntax")
                .estimatedHours(5.0)
                .plannedWeek(1)
                .status(RoadmapItemStatus.NOT_STARTED)
                .build();

        RoadmapTask task2 = RoadmapTask.builder()
                .id("task-2")
                .milestone(milestone)
                .taskOrder(2)
                .taskType(RoadmapTaskType.PRACTICE)
                .title("Practice Drills")
                .description("Code drills")
                .estimatedHours(5.0)
                .plannedWeek(2)
                .status(RoadmapItemStatus.NOT_STARTED)
                .build();

        milestone.getTasks().add(task1);
        milestone.getTasks().add(task2);

        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(task1));
        when(userTargetCareerRepository.findByUserId(userId))
                .thenReturn(Optional.of(UserTargetCareer.builder().user(user).career(career).build()));
        when(phase4Service.getTargetGapSnapshot(userId))
                .thenReturn(phase4Gap("career-1", 50, List.of()));

        // Complete task 1
        TaskCompletionRequest req = TaskCompletionRequest.builder().completed(true).note("Done!").build();
        CareerRoadmapResponse response = roadmapService.completeTask(userId, "task-1", req);

        assertThat(task1.getStatus()).isEqualTo(RoadmapItemStatus.COMPLETED);
        assertThat(task1.getCompletedAt()).isNotNull();
        assertThat(task1.getNote()).isEqualTo("Done!");

        // Task estimated hours does NOT change upon completion
        assertThat(task1.getEstimatedHours()).isEqualTo(5.0);

        // Completed hours should be 5.0, progress should be 50% for this milestone
        assertThat(response.getCompletedHours()).isEqualTo(5.0);
        assertThat(response.getPhases().get(0).getMilestones().get(0).getCompletionPercentage()).isEqualTo(50);
        assertThat(response.getPhases().get(0).getMilestones().get(0).getStatus()).isEqualTo("IN_PROGRESS");
    }

    @Test
    void rejectsUnauthorizedUserAction() {
        User otherUser = User.builder().id("other-user").build();
        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(otherUser)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).build();
        RoadmapMilestone milestone = RoadmapMilestone.builder().id("ms-1").phase(phase).build();
        RoadmapTask task = RoadmapTask.builder().id("task-1").milestone(milestone).build();

        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> roadmapService.completeTask("user-1", "task-1", TaskCompletionRequest.builder().completed(true).build()))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void allowsMovingIncompleteTaskToLaterWeekWhenCapacityPermits() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("Software Engineer").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(100.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).milestones(new ArrayList<>()).build();
        roadmap.getPhases().add(phase);
        RoadmapMilestone milestone = RoadmapMilestone.builder().id("ms-1").phase(phase).tasks(new ArrayList<>()).build();
        phase.getMilestones().add(milestone);

        RoadmapTask task = RoadmapTask.builder()
                .id("task-1")
                .milestone(milestone)
                .plannedWeek(2)
                .estimatedHours(4.0)
                .status(RoadmapItemStatus.NOT_STARTED)
                .taskType(RoadmapTaskType.PRACTICE)
                .title("Practice")
                .description("Desc")
                .build();
        milestone.getTasks().add(task);

        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userTargetCareerRepository.findByUserId(userId))
                .thenReturn(Optional.of(UserTargetCareer.builder().user(user).career(career).build()));
        when(phase4Service.getTargetGapSnapshot(userId))
                .thenReturn(phase4Gap("career-1", 50, List.of()));

        TaskMoveRequest moveReq = TaskMoveRequest.builder().newPlannedWeek(5).build();
        CareerRoadmapResponse response = roadmapService.moveTask(userId, "task-1", moveReq);

        assertThat(task.getPlannedWeek()).isEqualTo(5);
        verify(roadmapTaskRepository).save(task);
        verify(roadmapActivityRepository).save(any());
    }

    @Test
    void rejectsMovingTaskIfTargetWeekWouldExceedCapacity() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("Software Engineer").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(100.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).milestones(new ArrayList<>()).build();
        roadmap.getPhases().add(phase);
        RoadmapMilestone milestone = RoadmapMilestone.builder().id("ms-1").phase(phase).tasks(new ArrayList<>()).build();
        phase.getMilestones().add(milestone);

        // Task already in Week 5 (4.0 hrs)
        RoadmapTask taskInWeek5 = RoadmapTask.builder()
                .id("task-existing")
                .milestone(milestone)
                .plannedWeek(5)
                .estimatedHours(4.0)
                .status(RoadmapItemStatus.NOT_STARTED)
                .taskType(RoadmapTaskType.LEARN)
                .title("Existing in W5")
                .description("Desc")
                .build();

        // Task to move (4.0 hrs) from Week 2
        // If moved to Week 5, total = 4.0 + 4.0 = 8.0 hrs > 6.8 weekly capacity!
        RoadmapTask taskToMove = RoadmapTask.builder()
                .id("task-to-move")
                .milestone(milestone)
                .plannedWeek(2)
                .estimatedHours(4.0)
                .status(RoadmapItemStatus.NOT_STARTED)
                .taskType(RoadmapTaskType.PRACTICE)
                .title("Move me")
                .description("Desc")
                .build();

        milestone.getTasks().add(taskInWeek5);
        milestone.getTasks().add(taskToMove);

        when(roadmapTaskRepository.findById("task-to-move")).thenReturn(Optional.of(taskToMove));

        TaskMoveRequest moveReq = TaskMoveRequest.builder().newPlannedWeek(5).build();

        assertThatThrownBy(() -> roadmapService.moveTask(userId, "task-to-move", moveReq))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("This task would exceed this week's planned capacity.");
    }

    @Test
    void skipsTaskSuccessfullyAndDoesNotAwardProgress() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("Software Engineer").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(10.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).milestones(new ArrayList<>()).build();
        roadmap.getPhases().add(phase);
        RoadmapMilestone milestone = RoadmapMilestone.builder().id("ms-1").phase(phase).tasks(new ArrayList<>()).build();
        phase.getMilestones().add(milestone);

        RoadmapTask task = RoadmapTask.builder()
                .id("task-1")
                .milestone(milestone)
                .plannedWeek(1)
                .estimatedHours(4.0)
                .status(RoadmapItemStatus.NOT_STARTED)
                .taskType(RoadmapTaskType.LEARN)
                .title("Learn Foundations")
                .build();
        milestone.getTasks().add(task);

        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userTargetCareerRepository.findByUserId(userId))
                .thenReturn(Optional.of(UserTargetCareer.builder().user(user).career(career).build()));
        when(phase4Service.getTargetGapSnapshot(userId))
                .thenReturn(phase4Gap("career-1", 40, List.of()));

        com.skillpilot.dto.request.TaskSkipRequest skipReq = com.skillpilot.dto.request.TaskSkipRequest.builder()
                .reason("Skipping because already known")
                .build();

        CareerRoadmapResponse response = roadmapService.skipTask(userId, "task-1", skipReq);

        assertThat(task.getStatus()).isEqualTo(RoadmapItemStatus.SKIPPED);
        assertThat(task.getSkippedAt()).isNotNull();
        assertThat(task.getNote()).isEqualTo("Skipping because already known");
        // Skipped task must not award completed hours
        assertThat(response.getCompletedHours()).isEqualTo(0.0);
        assertThat(response.getProgressPercentage()).isEqualTo(0);
        verify(roadmapActivityRepository).save(any());
    }

    @Test
    void defersTaskToNextAvailableWeekWithCapacity() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("Software Engineer").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(10.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).milestones(new ArrayList<>()).build();
        roadmap.getPhases().add(phase);
        RoadmapMilestone milestone = RoadmapMilestone.builder().id("ms-1").phase(phase).tasks(new ArrayList<>()).build();
        phase.getMilestones().add(milestone);

        RoadmapTask task = RoadmapTask.builder()
                .id("task-1")
                .milestone(milestone)
                .plannedWeek(1)
                .estimatedHours(3.0)
                .status(RoadmapItemStatus.NOT_STARTED)
                .taskType(RoadmapTaskType.PRACTICE)
                .title("Practice Drills")
                .build();
        milestone.getTasks().add(task);

        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userTargetCareerRepository.findByUserId(userId))
                .thenReturn(Optional.of(UserTargetCareer.builder().user(user).career(career).build()));
        when(phase4Service.getTargetGapSnapshot(userId))
                .thenReturn(phase4Gap("career-1", 40, List.of()));

        com.skillpilot.dto.request.TaskDeferRequest deferReq = com.skillpilot.dto.request.TaskDeferRequest.builder()
                .deferWeeks(2)
                .reason("Need extra time")
                .build();

        CareerRoadmapResponse response = roadmapService.deferTask(userId, "task-1", deferReq);

        assertThat(task.getStatus()).isEqualTo(RoadmapItemStatus.DEFERRED);
        assertThat(task.getPlannedWeek()).isEqualTo(3);
        verify(roadmapTaskRepository).save(task);
        verify(roadmapActivityRepository).save(any());
    }

    @Test
    void rejectsMovingTaskBeforePrerequisiteMilestoneScheduled() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("AI Engineer").build();

        Skill pySkill = Skill.builder().id("python").name("Python").build();
        Skill mlSkill = Skill.builder().id("ml").name("Machine Learning").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(20.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).milestones(new ArrayList<>()).build();
        roadmap.getPhases().add(phase);

        RoadmapMilestone pyMilestone = RoadmapMilestone.builder().id("ms-py").phase(phase).skill(pySkill).tasks(new ArrayList<>()).build();
        RoadmapMilestone mlMilestone = RoadmapMilestone.builder().id("ms-ml").phase(phase).skill(mlSkill).tasks(new ArrayList<>()).build();
        phase.getMilestones().add(pyMilestone);
        phase.getMilestones().add(mlMilestone);

        // Python task scheduled in week 4
        RoadmapTask pyTask = RoadmapTask.builder().id("py-task").milestone(pyMilestone).plannedWeek(4).estimatedHours(3.0).status(RoadmapItemStatus.NOT_STARTED).build();
        pyMilestone.getTasks().add(pyTask);

        // ML task scheduled in week 5
        RoadmapTask mlTask = RoadmapTask.builder().id("ml-task").milestone(mlMilestone).plannedWeek(5).estimatedHours(3.0).status(RoadmapItemStatus.NOT_STARTED).build();
        mlMilestone.getTasks().add(mlTask);

        SkillPrerequisite prereq = SkillPrerequisite.builder()
                .id("prereq-1")
                .skill(mlSkill)
                .prerequisiteSkill(pySkill)
                .isActive(true)
                .build();
        when(prerequisiteRepository.findBySkillIdAndIsActiveTrue("ml")).thenReturn(List.of(prereq));
        when(roadmapTaskRepository.findById("ml-task")).thenReturn(Optional.of(mlTask));

        // Try to move ML task to week 2 (before Python in week 4)
        TaskMoveRequest moveReq = TaskMoveRequest.builder().newPlannedWeek(2).build();

        assertThatThrownBy(() -> roadmapService.moveTask(userId, "ml-task", moveReq))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot move task before prerequisite skill 'Python' is scheduled or completed.");
    }

    @Test
    void replanRoadmapMarksClosedGapsAsObsolete() {
        String userId = "user-1";
        User user = User.builder().id(userId).build();
        Career career = Career.builder().id("career-1").title("Cloud Architect").build();

        Skill awsSkill = Skill.builder().id("aws").name("AWS Cloud").build();

        Roadmap roadmap = Roadmap.builder()
                .id("roadmap-1")
                .user(user)
                .career(career)
                .durationMonths(6)
                .durationWeeks(24)
                .weeklyHours(8)
                .weeklyCapacityHours(6.8)
                .planningBudgetHours(163.2)
                .plannedHours(10.0)
                .startDate(LocalDate.now())
                .expectedEndDate(LocalDate.now().plusWeeks(24))
                .status(RoadmapStatus.ACTIVE)
                .phases(new ArrayList<>())
                .build();

        RoadmapPhase phase = RoadmapPhase.builder().id("phase-1").roadmap(roadmap).milestones(new ArrayList<>()).build();
        roadmap.getPhases().add(phase);

        RoadmapMilestone awsMilestone = RoadmapMilestone.builder().id("ms-aws").phase(phase).skill(awsSkill).tasks(new ArrayList<>()).build();
        phase.getMilestones().add(awsMilestone);

        RoadmapTask awsTask = RoadmapTask.builder()
                .id("aws-task-1")
                .milestone(awsMilestone)
                .plannedWeek(2)
                .estimatedHours(4.0)
                .status(RoadmapItemStatus.NOT_STARTED)
                .taskType(RoadmapTaskType.LEARN)
                .title("AWS IAM Fundamentals")
                .build();
        awsMilestone.getTasks().add(awsTask);

        when(roadmapRepository.findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId, RoadmapStatus.ACTIVE))
                .thenReturn(Optional.of(roadmap));
        when(userTargetCareerRepository.findByUserId(userId))
                .thenReturn(Optional.of(UserTargetCareer.builder().user(user).career(career).build()));

        var metAws = new CareerReadinessEngine.MetSkillItem("aws", "AWS Cloud", 3, 4, true, null, null, null, false, false, List.of());
        when(phase4Service.getTargetGapSnapshot(userId)).thenReturn(phase4Gap("career-1", 90, List.of(metAws)));

        CareerRoadmapResponse response = roadmapService.replanRoadmap(userId);

        assertThat(awsTask.getStatus()).isEqualTo(RoadmapItemStatus.OBSOLETE);
        assertThat(awsTask.getNote()).contains("Gap closed by updated Phase 4 evaluation");
        // Obsolete tasks must not count in planned hours
        assertThat(response.getPlannedHours()).isEqualTo(0.0);
        assertThat(response.getAdaptiveStatus()).isEqualTo("ADAPTED");
    }
}
