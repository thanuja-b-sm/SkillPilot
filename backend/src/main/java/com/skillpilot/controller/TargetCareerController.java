package com.skillpilot.controller;

import com.skillpilot.dto.guidance.Phase4Dtos;
import com.skillpilot.dto.request.TargetCareerRequest;
import com.skillpilot.dto.response.TargetCareerHistoryResponse;
import com.skillpilot.dto.response.TargetCareerResponse;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.TargetCareerService;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class TargetCareerController {

    private final TargetCareerService targetCareerService;
    private final Phase4GuidanceEvaluationService phase4GuidanceEvaluationService;

    @PutMapping("/api/user/target-career")
    public ResponseEntity<TargetCareerResponse> setTargetCareer(
            @AuthenticationPrincipal SecurityUser securityUser,
            @Valid @RequestBody TargetCareerRequest request) {
        TargetCareerResponse response = targetCareerService.setTargetCareer(
                securityUser.getId(),
                request.getCareerId(),
                request.getSelectionSource(),
                request.getSourceEvaluationId()
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/user/target-career")
    public ResponseEntity<TargetCareerResponse> getTargetCareer(
            @AuthenticationPrincipal SecurityUser securityUser) {
        TargetCareerResponse response = targetCareerService.getTargetCareer(securityUser.getId());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/api/user/target-career/history")
    public ResponseEntity<List<TargetCareerHistoryResponse>> getTargetCareerHistory(
            @AuthenticationPrincipal SecurityUser securityUser) {
        return ResponseEntity.ok(targetCareerService.getTargetHistory(securityUser.getId()));
    }

    /**
     * @deprecated Use {@code GET /api/v2/guidance/target/gap} directly.
     * Retained as a Phase 4-backed alias; zero legacy SkillGapService computation remains.
     */
    @Deprecated
    @GetMapping("/api/user/target-career/skill-gap")
    public ResponseEntity<Phase4Dtos.TargetGapAnalysisDto> getTargetCareerSkillGap(
            @AuthenticationPrincipal SecurityUser securityUser) {
        return ResponseEntity.ok(
                phase4GuidanceEvaluationService.getTargetGapSnapshot(securityUser.getId()));
    }

    /**
     * @deprecated Use {@code GET /api/v2/guidance/careers/{careerId}} directly.
     * Retained as a Phase 4-backed alias; zero legacy SkillGapService computation remains.
     */
    @Deprecated
    @GetMapping("/api/careers/{careerId}/skill-gap")
    public ResponseEntity<Phase4Dtos.GuidanceEvaluationDto> getCareerSkillGap(
            @AuthenticationPrincipal SecurityUser securityUser,
            @PathVariable String careerId) {
        return ResponseEntity.ok(Phase4Dtos.GuidanceEvaluationDto.from(
                phase4GuidanceEvaluationService.getCurrentForCareer(securityUser.getId(), careerId)));
    }
}
