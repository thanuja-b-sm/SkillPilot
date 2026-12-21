package com.skillpilot.controller;

import com.skillpilot.dto.response.*;
import com.skillpilot.entity.UserRole;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.CareerDiscoveryService;
import com.skillpilot.service.RecommendationHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CareerDiscoveryController {

    private final CareerDiscoveryService careerDiscoveryService;
    private final RecommendationHistoryService recommendationHistoryService;

    @GetMapping("/careers/matches")
    public ResponseEntity<List<CareerMatchResponse>> getCareerMatches(
            @AuthenticationPrincipal SecurityUser securityUser
    ) {
        List<CareerMatchResponse> matches = careerDiscoveryService.getOrCalculateCurrentMatches(securityUser.getId());
        return ResponseEntity.ok(matches);
    }

    @GetMapping("/user/career-results")
    public ResponseEntity<List<CareerMatchResponse>> getUserCareerResults(
            @AuthenticationPrincipal SecurityUser securityUser
    ) {
        List<CareerMatchResponse> matches = careerDiscoveryService.getUserCareerMatches(securityUser.getId());
        return ResponseEntity.ok(matches);
    }

    @PostMapping("/careers/matches/recalculate")
    public ResponseEntity<List<CareerMatchResponse>> recalculateMatches(
            @AuthenticationPrincipal SecurityUser securityUser
    ) {
        List<CareerMatchResponse> matches = careerDiscoveryService.recalculateMatches(securityUser.getId());
        return ResponseEntity.ok(matches);
    }

    @GetMapping("/careers/recommendation-history")
    public ResponseEntity<Page<RecommendationRunSummaryResponse>> getRecommendationHistory(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)));
        Page<RecommendationRunSummaryResponse> history = recommendationHistoryService.getUserRecommendationHistory(securityUser.getId(), pageable);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/careers/recommendation-history/{runId}")
    public ResponseEntity<RecommendationRunDetailResponse> getRecommendationRunDetails(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String runId
    ) {
        boolean isAdmin = securityUser != null && securityUser.getUser() != null && securityUser.getUser().getRole() == UserRole.ADMIN;
        RecommendationRunDetailResponse details = recommendationHistoryService.getRunDetails(securityUser.getId(), runId, isAdmin);
        return ResponseEntity.ok(details);
    }

    @GetMapping("/careers/recommendation-history/compare")
    public ResponseEntity<RecommendationRunComparisonResponse> compareRecommendationRuns(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestParam String baseRunId,
            @RequestParam String targetRunId
    ) {
        boolean isAdmin = securityUser != null && securityUser.getUser() != null && securityUser.getUser().getRole() == UserRole.ADMIN;
        RecommendationRunComparisonResponse comparison = recommendationHistoryService.compareRuns(securityUser.getId(), baseRunId, targetRunId, isAdmin);
        return ResponseEntity.ok(comparison);
    }
}
