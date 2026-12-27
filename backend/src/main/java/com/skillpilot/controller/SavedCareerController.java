package com.skillpilot.controller;

import com.skillpilot.dto.response.SavedCareerResponse;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.SavedCareerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user/saved-careers")
public class SavedCareerController {

    private final SavedCareerService savedCareerService;

    @GetMapping
    public ResponseEntity<List<SavedCareerResponse>> getSavedCareers(
            @AuthenticationPrincipal SecurityUser securityUser) {
        List<SavedCareerResponse> savedCareers = savedCareerService.getSavedCareersForUser(securityUser.getId());
        return ResponseEntity.ok(savedCareers);
    }

    @PostMapping("/{careerId}")
    public ResponseEntity<SavedCareerResponse> saveCareer(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String careerId,
            @RequestBody(required = false) com.skillpilot.dto.request.SaveCareerRequest request) {
        String notes = request != null ? request.getNotes() : null;
        SavedCareerResponse response = savedCareerService.saveCareer(securityUser.getId(), careerId, notes);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{careerId}")
    public ResponseEntity<com.skillpilot.dto.response.SavedCareerActionResponse> unsaveCareer(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String careerId) {
        savedCareerService.unsaveCareer(securityUser.getId(), careerId);
        return ResponseEntity.ok(com.skillpilot.dto.response.SavedCareerActionResponse.builder()
                .message("Career removed from saved list")
                .careerId(careerId)
                .saved(false)
                .build());
    }

    @GetMapping("/{careerId}/status")
    public ResponseEntity<com.skillpilot.dto.response.SavedCareerStatusResponse> isCareerSaved(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String careerId) {
        boolean saved = savedCareerService.isCareerSaved(securityUser.getId(), careerId);
        return ResponseEntity.ok(com.skillpilot.dto.response.SavedCareerStatusResponse.builder()
                .careerId(careerId)
                .saved(saved)
                .build());
    }
}
