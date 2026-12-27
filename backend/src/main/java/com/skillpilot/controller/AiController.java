package com.skillpilot.controller;

import com.skillpilot.dto.ai.AiStructuredResponse;
import com.skillpilot.dto.request.*;
import com.skillpilot.dto.response.*;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.ai.AiOrchestratorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiOrchestratorService aiOrchestratorService;

    // ==========================================
    // Phase 11 Authoritative Structured Endpoints
    // ==========================================

    @PostMapping("/explain/career")
    public ResponseEntity<AiStructuredResponse> explainCareer(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody(required = false) AiExplainCareerRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        String careerId = request != null ? request.getCareerId() : null;
        AiStructuredResponse response = aiOrchestratorService.explainCareer(userId, careerId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/explain/skill-gap")
    public ResponseEntity<AiStructuredResponse> explainSkillGap(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody(required = false) AiExplainSkillGapRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        String careerId = request != null ? request.getCareerId() : null;
        String skillId = request != null ? request.getSkillId() : null;
        AiStructuredResponse response = aiOrchestratorService.explainSkillGap(userId, careerId, skillId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/explain/roadmap")
    public ResponseEntity<AiStructuredResponse> explainRoadmap(
            @AuthenticationPrincipal SecurityUser securityUser) {
        String userId = securityUser != null ? securityUser.getId() : null;
        AiStructuredResponse response = aiOrchestratorService.explainRoadmap(userId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/explain/market")
    public ResponseEntity<AiStructuredResponse> explainMarket(
            @RequestBody @Valid AiExplainMarketRequest request) {
        AiStructuredResponse response = aiOrchestratorService.explainMarket(request.getCareerId(), request.getGeography());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/guidance/resource")
    public ResponseEntity<AiStructuredResponse> guideResources(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody(required = false) AiResourceGuidanceRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        String taskId = request != null ? request.getTaskId() : null;
        String skillId = request != null ? request.getSkillId() : null;
        AiStructuredResponse response = aiOrchestratorService.guideResources(userId, taskId, skillId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/assistant/chat")
    public ResponseEntity<AiStructuredResponse> askAssistant(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody @Valid AiAssistantChatRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        AiStructuredResponse response = aiOrchestratorService.askAssistant(userId, request.getQuestion(), request.getHistory());
        return ResponseEntity.ok(response);
    }

    // ==========================================
    // Legacy Endpoints (Backward Compatibility)
    // ==========================================

    @PostMapping("/enhance-summary")
    public ResponseEntity<AiEnhanceSummaryResponse> enhanceSummary(
            @AuthenticationPrincipal SecurityUser securityUser,
            @Valid @RequestBody AiEnhanceSummaryRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        AiStructuredResponse structured = aiOrchestratorService.explainCareer(userId, null);
        String explanation = structured.getSummary() != null ? structured.getSummary() : "Summary tailored for " + request.getCareerTitle();
        return ResponseEntity.ok(AiEnhanceSummaryResponse.builder().enhancedExplanation(explanation).build());
    }

    @PostMapping("/explain-career")
    public ResponseEntity<AiCareerExplanationResponse> explainCareerLegacy(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody(required = false) AiExplainCareerRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        String careerId = request != null ? request.getCareerId() : null;
        AiStructuredResponse structured = aiOrchestratorService.explainCareer(userId, careerId);

        return ResponseEntity.ok(AiCareerExplanationResponse.builder()
                .careerTitle(request != null && request.getCareerTitle() != null ? request.getCareerTitle() : structured.getTitle())
                .matchScore(request != null && request.getMatchScore() != null ? request.getMatchScore() : 75)
                .summary(structured.getSummary())
                .explanation(structured.getKeyPoints() != null ? String.join(" ", structured.getKeyPoints()) : "")
                .focusAreas(structured.getLimitations() != null ? structured.getLimitations() : java.util.List.of())
                .source(structured.getSource())
                .build());
    }

    @PostMapping("/explain-skill-gap")
    public ResponseEntity<AiSkillGapExplanationResponse> explainSkillGapLegacy(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody(required = false) AiExplainSkillGapRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        String careerId = request != null ? request.getCareerId() : null;
        String skillId = request != null ? request.getSkillId() : null;
        AiStructuredResponse structured = aiOrchestratorService.explainSkillGap(userId, careerId, skillId);

        return ResponseEntity.ok(AiSkillGapExplanationResponse.builder()
                .careerTitle(request != null && request.getCareerTitle() != null ? request.getCareerTitle() : "Target Career")
                .readinessScore(request != null && request.getReadinessScore() != null ? request.getReadinessScore() : 60)
                .summary(structured.getSummary())
                .explanation(structured.getKeyPoints() != null ? String.join(" ", structured.getKeyPoints()) : "")
                .priorityGaps(structured.getKeyPoints() != null ? structured.getKeyPoints() : java.util.List.of())
                .source(structured.getSource())
                .build());
    }

    @PostMapping("/explain-roadmap")
    public ResponseEntity<AiRoadmapExplanationResponse> explainRoadmapLegacy(
            @AuthenticationPrincipal SecurityUser securityUser,
            @RequestBody(required = false) AiExplainRoadmapRequest request) {
        String userId = securityUser != null ? securityUser.getId() : null;
        AiStructuredResponse structured = aiOrchestratorService.explainRoadmap(userId);

        return ResponseEntity.ok(AiRoadmapExplanationResponse.builder()
                .careerTitle(request != null && request.getCareerTitle() != null ? request.getCareerTitle() : "Target Career")
                .overallTimeline(request != null && request.getOverallTimeline() != null ? request.getOverallTimeline() : "6 Months")
                .overallReadiness(request != null && request.getOverallReadiness() != null ? request.getOverallReadiness() : 65)
                .summary(structured.getSummary())
                .explanation(structured.getKeyPoints() != null ? String.join(" ", structured.getKeyPoints()) : "")
                .stageHighlights(structured.getKeyPoints() != null ? structured.getKeyPoints() : java.util.List.of())
                .source(structured.getSource())
                .build());
    }
}
