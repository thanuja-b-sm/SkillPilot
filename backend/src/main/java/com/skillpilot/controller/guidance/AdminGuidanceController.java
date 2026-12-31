package com.skillpilot.controller.guidance;

import com.skillpilot.config.RoadmapProperties;
import com.skillpilot.dto.guidance.Phase4Dtos.*;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.guidance.Phase4GuidanceEvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/guidance")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminGuidanceController {

    private final Phase4GuidanceEvaluationService evaluationService;
    private final RoadmapProperties roadmapProperties;

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public ResponseEntity<GuidanceRuntimeSummaryDto> getRuntimeSummary() {
        return ResponseEntity.ok(evaluationService.getRuntimeSummary(roadmapProperties));
    }

    @GetMapping("/configs")
    @Transactional(readOnly = true)
    public ResponseEntity<List<GuidanceConfigDto>> listConfigs() {
        return ResponseEntity.ok(evaluationService.listConfigs().stream()
                .map(GuidanceConfigDto::from).toList());
    }

    @PostMapping("/configs")
    @Transactional
    public ResponseEntity<GuidanceConfigDto> publishConfig(
            @AuthenticationPrincipal SecurityUser admin,
            @Valid @RequestBody PublishConfigRequest req) {
        var created = evaluationService.publishNewConfig(
                req.configVersion(), req.riasecWeight(), req.workValuesWeight(), req.academicWeight(),
                req.riasecWeightFloor(), req.elevationWarningSpreadThreshold(),
                req.essentialSkillMultiplier(), req.rationale(), admin.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(GuidanceConfigDto.from(created));
    }

    @PutMapping("/careers/{careerId}/work-values")
    @Transactional
    public ResponseEntity<List<WorkValueProfileDto>> upsertWorkValues(
            @PathVariable String careerId,
            @Valid @RequestBody UpsertWorkValuesRequest req) {
        var saved = evaluationService.upsertWorkValues(
                careerId, req.values(), req.reviewStatus(), req.sourceNote());
        return ResponseEntity.ok(saved.stream().map(WorkValueProfileDto::from).toList());
    }
}
