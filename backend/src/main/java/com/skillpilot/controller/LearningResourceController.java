package com.skillpilot.controller;

import com.skillpilot.dto.request.UserResourceTrackRequest;
import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.LearningResourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class LearningResourceController {

    private final LearningResourceService resourceService;

    /**
     * Get learning resources mapped to a specific skill.
     * Public or authenticated.
     */
    @GetMapping("/api/skills/{skillId}/learning-resources")
    public ResponseEntity<List<LearningResourceResponse>> getResourcesForSkill(
            @PathVariable String skillId,
            @AuthenticationPrincipal SecurityUser securityUser) {
        String userId = securityUser != null ? securityUser.getId() : null;
        List<LearningResourceResponse> resources = resourceService.getResourcesForSkill(skillId, userId);
        return ResponseEntity.ok(resources);
    }

    /**
     * Get learning resources recommended for a roadmap task.
     * Authenticated endpoint.
     */
    @GetMapping("/api/user/roadmap/tasks/{taskId}/resources")
    public ResponseEntity<List<LearningResourceResponse>> getResourcesForTask(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String taskId) {
        List<LearningResourceResponse> resources = resourceService.getResourcesForTask(securityUser.getId(), taskId);
        return ResponseEntity.ok(resources);
    }

    /**
     * Track user interaction with a resource (OPENED or SAVED).
     * INVARIANT: Never modifies task completion or skill proficiency!
     */
    @PostMapping("/api/user/learning-resources/{resourceId}/track")
    public ResponseEntity<LearningResourceResponse> trackInteraction(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String resourceId,
            @Valid @RequestBody UserResourceTrackRequest request) {
        LearningResourceResponse response = resourceService.trackInteraction(securityUser.getId(), resourceId, request);
        return ResponseEntity.ok(response);
    }

    /**
     * Un-save / remove saved bookmark.
     */
    @DeleteMapping("/api/user/learning-resources/{resourceId}/saved")
    public ResponseEntity<Void> unsaveResource(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String resourceId) {
        resourceService.unsaveResource(securityUser.getId(), resourceId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Get list of resources saved by the authenticated user.
     */
    @GetMapping("/api/user/learning-resources/saved")
    public ResponseEntity<List<LearningResourceResponse>> getSavedResources(
            @AuthenticationPrincipal SecurityUser securityUser) {
        List<LearningResourceResponse> saved = resourceService.getSavedResources(securityUser.getId());
        return ResponseEntity.ok(saved);
    }
}
