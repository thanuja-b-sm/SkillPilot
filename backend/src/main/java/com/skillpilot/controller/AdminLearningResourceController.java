package com.skillpilot.controller;

import com.skillpilot.dto.request.AdminLearningResourceRequest;
import com.skillpilot.dto.response.LearningResourceResponse;
import com.skillpilot.service.LearningResourceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/learning-resources")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminLearningResourceController {

    private final LearningResourceService resourceService;

    @GetMapping
    public ResponseEntity<List<LearningResourceResponse>> getAllResources(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String skillId) {
        return ResponseEntity.ok(resourceService.getAllResourcesAdmin(search, status, skillId));
    }

    @PostMapping
    public ResponseEntity<LearningResourceResponse> createResource(
            @Valid @RequestBody AdminLearningResourceRequest request) {
        LearningResourceResponse created = resourceService.createResource(request);
        return new ResponseEntity<>(created, HttpStatus.CREATED);
    }

    @PutMapping("/{id}")
    public ResponseEntity<LearningResourceResponse> updateResource(
            @PathVariable String id,
            @Valid @RequestBody AdminLearningResourceRequest request) {
        return ResponseEntity.ok(resourceService.updateResource(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteResource(@PathVariable String id) {
        resourceService.deleteResource(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/verify")
    public ResponseEntity<LearningResourceResponse> verifyResource(@PathVariable String id) {
        return ResponseEntity.ok(resourceService.verifyResource(id));
    }
}
