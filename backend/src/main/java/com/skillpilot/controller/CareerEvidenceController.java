package com.skillpilot.controller;

import com.skillpilot.dto.response.CareerEvidenceSummaryResponse;
import com.skillpilot.exception.UnauthorizedException;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.CareerEvidenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authoritative endpoint for reading the Career Evidence & Data Foundation model.
 * Provides a normalized read model for career intent, interests, skills, education,
 * experience, career assessment signals, and work preferences.
 */
@RestController
@RequestMapping("/api/user/career-evidence")
@RequiredArgsConstructor
public class CareerEvidenceController {

    private final CareerEvidenceService careerEvidenceService;

    @GetMapping
    public ResponseEntity<CareerEvidenceSummaryResponse> getCareerEvidence(
            @AuthenticationPrincipal SecurityUser securityUser) {
        if (securityUser == null) {
            throw new UnauthorizedException("Full authentication is required to access this resource");
        }
        return ResponseEntity.ok(careerEvidenceService.getEvidenceSummary(securityUser.getId()));
    }
}
