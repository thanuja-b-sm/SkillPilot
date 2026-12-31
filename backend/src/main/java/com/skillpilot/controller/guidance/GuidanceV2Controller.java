package com.skillpilot.controller.guidance;

import com.skillpilot.dto.guidance.Phase4Dtos.GuidanceEvaluationDto;
import com.skillpilot.dto.guidance.Phase4Dtos.TargetGapAnalysisDto;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Student-facing Phase 4 Career Suitability & Readiness APIs.
 * Enforces ownership from authenticated principal; NEVER blends suitability & readiness.
 */
@RestController
@RequestMapping("/api/v2/guidance")
@RequiredArgsConstructor
public class GuidanceV2Controller {

    private final Phase4GuidanceEvaluationService evaluationService;

    @PostMapping("/evaluate")
    @Transactional
    public ResponseEntity<List<GuidanceEvaluationDto>> evaluateAll(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(defaultValue = "suitability") String sortBy) {
        var views = evaluationService.evaluateAllActiveCareers(user.getId());
        return ResponseEntity.ok(sortAndMap(views, sortBy));
    }

    @GetMapping("/careers")
    @Transactional(readOnly = true)
    public ResponseEntity<List<GuidanceEvaluationDto>> listCurrentCareers(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(defaultValue = "suitability") String sortBy,
            @RequestParam(required = false) String category) {
        var views = evaluationService.listCurrent(user.getId());
        if (category != null && !category.isBlank()) {
            views = views.stream()
                    .filter(v -> v.careerCategory() != null && v.careerCategory().equalsIgnoreCase(category.trim()))
                    .toList();
        }
        return ResponseEntity.ok(sortAndMap(views, sortBy));
    }

    @GetMapping("/careers/{careerId}")
    @Transactional(readOnly = true)
    public ResponseEntity<GuidanceEvaluationDto> getCareerDetail(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String careerId) {
        return ResponseEntity.ok(GuidanceEvaluationDto.from(
                evaluationService.getCurrentForCareer(user.getId(), careerId)));
    }

    @GetMapping("/careers/{careerId}/history")
    @Transactional(readOnly = true)
    public ResponseEntity<List<GuidanceEvaluationDto>> getCareerHistory(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String careerId) {
        return ResponseEntity.ok(evaluationService.getHistoryForCareer(user.getId(), careerId).stream()
                .map(GuidanceEvaluationDto::from)
                .toList());
    }

    /**
     * Strictly read-only authoritative Gap Analysis backed by the exact persisted Phase 4 evaluation
     * for the student's single target career. Zero recalculation; zero second readiness formula.
     */
    @GetMapping("/target/gap")
    @Transactional(readOnly = true)
    public ResponseEntity<TargetGapAnalysisDto> getTargetGap(
            @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(evaluationService.getTargetGapSnapshot(user.getId()));
    }

    /**
     * Independent NULL-last sorting (NO blended sort).
     * Supported sortBy: suitability (default), readiness, fulfillment, title.
     */
    private List<GuidanceEvaluationDto> sortAndMap(List<Phase4GuidanceEvaluationService.EvaluationView> views, String sortBy) {
        List<Phase4GuidanceEvaluationService.EvaluationView> mutable = new ArrayList<>(views);
        String key = sortBy != null ? sortBy.trim().toLowerCase() : "suitability";
        Comparator<Phase4GuidanceEvaluationService.EvaluationView> byTitle =
                Comparator.comparing(Phase4GuidanceEvaluationService.EvaluationView::careerTitle, String.CASE_INSENSITIVE_ORDER);

        Comparator<Phase4GuidanceEvaluationService.EvaluationView> cmp = switch (key) {
            case "readiness" -> Comparator.<Phase4GuidanceEvaluationService.EvaluationView, BigDecimal>comparing(
                    v -> v.entity().getReadinessScore(), Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(byTitle);
            case "fulfillment" -> Comparator.<Phase4GuidanceEvaluationService.EvaluationView, BigDecimal>comparing(
                    v -> v.entity().getConservativeFulfillmentScore(), Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(byTitle);
            case "title" -> byTitle;
            default -> Comparator.<Phase4GuidanceEvaluationService.EvaluationView, BigDecimal>comparing(
                    v -> v.entity().getSuitabilityScore(), Comparator.nullsLast(Comparator.reverseOrder())).thenComparing(byTitle);
        };
        mutable.sort(cmp);
        return mutable.stream().map(GuidanceEvaluationDto::from).toList();
    }
}
