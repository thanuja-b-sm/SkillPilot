package com.skillpilot;

import com.skillpilot.dto.request.MilestoneProgressUpdateRequest;
import com.skillpilot.dto.request.TaskCompletionRequest;
import com.skillpilot.dto.request.TaskMoveRequest;
import com.skillpilot.dto.request.TaskNoteRequest;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.exception.ForbiddenException;
import com.skillpilot.repository.RoadmapMilestoneRepository;
import com.skillpilot.repository.RoadmapRepository;
import com.skillpilot.repository.RoadmapTaskRepository;
import com.skillpilot.service.RoadmapService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

class OwnershipSecurityTest {

    private RoadmapRepository roadmapRepository;
    private RoadmapMilestoneRepository roadmapMilestoneRepository;
    private RoadmapTaskRepository roadmapTaskRepository;
    private RoadmapService roadmapService;

    private User ownerUser;
    private User attackerUser;
    private Roadmap ownerRoadmap;
    private RoadmapPhase ownerPhase;
    private RoadmapMilestone ownerMilestone;
    private RoadmapTask ownerTask;

    @BeforeEach
    void setUp() {
        roadmapRepository = Mockito.mock(RoadmapRepository.class);
        roadmapMilestoneRepository = Mockito.mock(RoadmapMilestoneRepository.class);
        roadmapTaskRepository = Mockito.mock(RoadmapTaskRepository.class);

        roadmapService = new RoadmapService(
                null,
                roadmapRepository,
                null,
                roadmapMilestoneRepository,
                roadmapTaskRepository,
                null,
                null,
                null,
                (com.skillpilot.service.guidance.Phase4GuidanceEvaluationService) null,
                null,
                null,
                null
        );

        ownerUser = User.builder().id("owner-user-123").email("owner@example.com").build();
        attackerUser = User.builder().id("attacker-user-456").email("attacker@example.com").build();

        ownerRoadmap = Roadmap.builder()
                .id("roadmap-100")
                .user(ownerUser)
                .durationWeeks(24)
                .weeklyHours(8)
                .status(RoadmapStatus.ACTIVE)
                .build();

        ownerPhase = RoadmapPhase.builder()
                .id("phase-1")
                .roadmap(ownerRoadmap)
                .build();

        ownerMilestone = RoadmapMilestone.builder()
                .id("milestone-1")
                .phase(ownerPhase)
                .build();

        ownerTask = RoadmapTask.builder()
                .id("task-1")
                .milestone(ownerMilestone)
                .title("Complete React tutorial")
                .estimatedHours(4.0)
                .plannedWeek(1)
                .status(RoadmapItemStatus.NOT_STARTED)
                .build();
    }

    @Test
    @DisplayName("IDOR Prevention: User A cannot read User B's roadmap by ID")
    void testUserCannotViewOtherUserRoadmap() {
        when(roadmapRepository.findById("roadmap-100")).thenReturn(Optional.of(ownerRoadmap));

        assertThatThrownBy(() -> roadmapService.getRoadmapById("attacker-user-456", "roadmap-100"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("You are not authorized to view this roadmap.");
    }

    @Test
    @DisplayName("IDOR Prevention: User A cannot complete User B's task")
    void testUserCannotCompleteOtherUserTask() {
        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(ownerTask));

        TaskCompletionRequest req = TaskCompletionRequest.builder().completed(true).build();
        assertThatThrownBy(() -> roadmapService.completeTask("attacker-user-456", "task-1", req))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("You are not authorized to modify this task.");
    }

    @Test
    @DisplayName("IDOR Prevention: User A cannot move User B's task")
    void testUserCannotMoveOtherUserTask() {
        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(ownerTask));

        TaskMoveRequest req = TaskMoveRequest.builder().newPlannedWeek(2).build();
        assertThatThrownBy(() -> roadmapService.moveTask("attacker-user-456", "task-1", req))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("You are not authorized to modify this task.");
    }

    @Test
    @DisplayName("IDOR Prevention: User A cannot add notes to User B's task")
    void testUserCannotAddNoteToOtherUserTask() {
        when(roadmapTaskRepository.findById("task-1")).thenReturn(Optional.of(ownerTask));

        TaskNoteRequest req = TaskNoteRequest.builder().note("Malicious note").build();
        assertThatThrownBy(() -> roadmapService.addNoteToTask("attacker-user-456", "task-1", req))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("You are not authorized to modify this task.");
    }

    @Test
    @DisplayName("IDOR Prevention: User A cannot update User B's milestone progress")
    void testUserCannotUpdateOtherUserMilestoneProgress() {
        when(roadmapMilestoneRepository.findById("milestone-1")).thenReturn(Optional.of(ownerMilestone));

        MilestoneProgressUpdateRequest req = MilestoneProgressUpdateRequest.builder().status("completed").build();
        assertThatThrownBy(() -> roadmapService.updateMilestoneProgress("attacker-user-456", "roadmap-100", "milestone-1", req))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("You are not authorized to modify this milestone.");
    }
}
