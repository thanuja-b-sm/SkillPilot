package com.skillpilot.controller;

import com.skillpilot.dto.request.MatchingConfigPublishRequest;
import com.skillpilot.dto.response.MatchingConfigResponse;
import com.skillpilot.entity.MatchingConfiguration;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.MatchingConfigGovernanceService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/matching-config")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminMatchingConfigController {

    private final MatchingConfigGovernanceService matchingConfigService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getMatchingConfiguration() {
        MatchingConfiguration active = matchingConfigService.getActiveConfiguration();
        List<MatchingConfiguration> all = matchingConfigService.getAllConfigurations();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("active", toResponse(active));
        res.put("history", all.stream().map(this::toResponse).toList());
        return ResponseEntity.ok(res);
    }

    @PostMapping("/publish")
    public ResponseEntity<MatchingConfigResponse> publishConfiguration(
            @Valid @RequestBody MatchingConfigPublishRequest req,
            @AuthenticationPrincipal SecurityUser user,
            HttpServletRequest request
    ) {
        MatchingConfiguration published = matchingConfigService.publishConfiguration(
                req.getSkillWeight(),
                req.getInterestWeight(),
                req.getOrientationWeight(),
                req.getExperienceWeight(),
                req.getEducationWeight(),
                req.getThresholdStrongFit(),
                req.getThresholdGoodFit(),
                req.getThresholdPossibleFit(),
                req.getMinEvidenceThreshold(),
                user != null ? user.getUser() : null,
                request.getRemoteAddr()
        );

        return new ResponseEntity<>(toResponse(published), HttpStatus.CREATED);
    }

    private MatchingConfigResponse toResponse(MatchingConfiguration c) {
        return MatchingConfigResponse.builder()
                .id(c.getId())
                .version(c.getVersion())
                .algorithmVersion(c.getAlgorithmVersion())
                .skillWeight(c.getSkillWeight())
                .interestWeight(c.getInterestWeight())
                .orientationWeight(c.getOrientationWeight())
                .experienceWeight(c.getExperienceWeight())
                .educationWeight(c.getEducationWeight())
                .thresholdStrongFit(c.getThresholdStrongFit())
                .thresholdGoodFit(c.getThresholdGoodFit())
                .thresholdPossibleFit(c.getThresholdPossibleFit())
                .minEvidenceThreshold(c.getMinEvidenceThreshold())
                .status(c.getStatus())
                .publishedAt(c.getPublishedAt())
                .createdAt(c.getCreatedAt())
                .build();
    }
}
