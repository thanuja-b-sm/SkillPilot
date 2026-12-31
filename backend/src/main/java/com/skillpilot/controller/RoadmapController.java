package com.skillpilot.controller;

import com.skillpilot.dto.request.*;
import com.skillpilot.dto.response.CareerRoadmapResponse;
import com.skillpilot.dto.response.RoadmapMilestoneResponse;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.RoadmapService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class RoadmapController {

    private final RoadmapService roadmapService;

    @GetMapping("/api/user/roadmap/config")
    public ResponseEntity<Map<String, Object>> getRoadmapConfig() {
        return ResponseEntity.ok(Map.of(
                "capacityBufferRatio", roadmapService.getConfiguredCapacityBufferRatio()
        ));
    }

    @GetMapping({"/api/user/roadmap", "/api/user/roadmaps"})
    public ResponseEntity<CareerRoadmapResponse> getUserRoadmap(
            @AuthenticationPrincipal SecurityUser securityUser) {
        CareerRoadmapResponse response = roadmapService.getRoadmapForUser(securityUser.getId());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/user/roadmap/history")
    public ResponseEntity<List<CareerRoadmapResponse>> getRoadmapHistory(
            @AuthenticationPrincipal SecurityUser securityUser) {
        return ResponseEntity.ok(roadmapService.getRoadmapHistory(securityUser.getId()));
    }

    @GetMapping("/api/user/roadmaps/{roadmapId}")
    public ResponseEntity<CareerRoadmapResponse> getRoadmapById(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String roadmapId) {
        CareerRoadmapResponse response = roadmapService.getRoadmapById(securityUser.getId(), roadmapId);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/user/roadmap/generate", "/api/user/roadmaps/generate"})
    public ResponseEntity<CareerRoadmapResponse> generateRoadmap(
            @AuthenticationPrincipal SecurityUser securityUser,
            @Valid @RequestBody(required = false) RoadmapGenerateRequest request) {
        Integer duration = request != null ? request.getDurationMonths() : null;
        Integer hours = request != null ? request.getWeeklyHours() : null;
        BigDecimal buffer = request != null ? request.getCapacityBufferRatio() : null;
        String desiredLevel = request != null ? request.getDesiredLevel() : null;
        String instructions = request != null ? request.getPersonalInstructions() : null;
        CareerRoadmapResponse response = roadmapService.generateAndPersistRoadmap(
                securityUser.getId(), duration, hours, buffer, desiredLevel, instructions);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/regenerate")
    public ResponseEntity<CareerRoadmapResponse> regenerateRoadmap(
            @AuthenticationPrincipal SecurityUser securityUser,
            @Valid @RequestBody(required = false) RoadmapGenerateRequest request) {
        CareerRoadmapResponse response = roadmapService.regenerateRoadmap(securityUser.getId(), request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/api/user/roadmap/preferences")
    public ResponseEntity<CareerRoadmapResponse> updatePreferences(
            @AuthenticationPrincipal SecurityUser securityUser,
            @Valid @RequestBody RoadmapPreferencesRequest request) {
        CareerRoadmapResponse response = roadmapService.updatePreferences(securityUser.getId(), request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/tasks/{taskId}/complete")
    public ResponseEntity<CareerRoadmapResponse> completeTask(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String taskId,
            @RequestBody(required = false) TaskCompletionRequest request) {
        if (request == null) {
            request = TaskCompletionRequest.builder().completed(true).build();
        }
        CareerRoadmapResponse response = roadmapService.completeTask(securityUser.getId(), taskId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/tasks/{taskId}/move")
    public ResponseEntity<CareerRoadmapResponse> moveTask(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String taskId,
            @Valid @RequestBody TaskMoveRequest request) {
        CareerRoadmapResponse response = roadmapService.moveTask(securityUser.getId(), taskId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/tasks/{taskId}/note")
    public ResponseEntity<CareerRoadmapResponse> addNoteToTask(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String taskId,
            @RequestBody TaskNoteRequest request) {
        CareerRoadmapResponse response = roadmapService.addNoteToTask(securityUser.getId(), taskId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/tasks/{taskId}/skip")
    public ResponseEntity<CareerRoadmapResponse> skipTask(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String taskId,
            @RequestBody(required = false) TaskSkipRequest request) {
        CareerRoadmapResponse response = roadmapService.skipTask(securityUser.getId(), taskId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/tasks/{taskId}/defer")
    public ResponseEntity<CareerRoadmapResponse> deferTask(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String taskId,
            @RequestBody(required = false) TaskDeferRequest request) {
        CareerRoadmapResponse response = roadmapService.deferTask(securityUser.getId(), taskId, request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/user/roadmap/replan")
    public ResponseEntity<CareerRoadmapResponse> replanRoadmap(
            @AuthenticationPrincipal SecurityUser securityUser) {
        CareerRoadmapResponse response = roadmapService.replanRoadmap(securityUser.getId());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/api/user/roadmaps/{roadmapId}/milestones/{milestoneId}/progress")
    public ResponseEntity<RoadmapMilestoneResponse> updateMilestoneProgress(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String roadmapId,
            @PathVariable String milestoneId,
            @Valid @RequestBody MilestoneProgressUpdateRequest request) {
        RoadmapMilestoneResponse response = roadmapService.updateMilestoneProgress(
                securityUser.getId(), roadmapId, milestoneId, request);
        return ResponseEntity.ok(response);
    }
}
