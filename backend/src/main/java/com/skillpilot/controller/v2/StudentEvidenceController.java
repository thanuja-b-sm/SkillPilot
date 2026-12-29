package com.skillpilot.controller.v2;

import com.skillpilot.dto.okb.OkbPageResponse;
import com.skillpilot.dto.v2.Phase3Dtos.*;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.assessment.StudentEvidenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v2/evidence")
@RequiredArgsConstructor
public class StudentEvidenceController {

    private static final int MAX_PAGE_SIZE = 100;

    private final StudentEvidenceService evidenceService;

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<EvidenceDto>> list(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) String skillId,
            @RequestParam(required = false) AssessmentEnums.SkillEvidenceSource evidenceSource,
            @RequestParam(required = false) AssessmentEnums.VerificationStatus verificationStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        validatePagination(page, size);
        var result = evidenceService.listForUser(
                user.getId(), skillId, evidenceSource, verificationStatus,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt")));
        return ResponseEntity.ok(OkbPageResponse.from(result, e -> EvidenceDto.from(e, null)));
    }

    @GetMapping("/summary")
    public ResponseEntity<EvidenceSummaryResponseDto> summary(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(new EvidenceSummaryResponseDto(evidenceService.summarizeForUser(user.getId())));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<EvidenceDto> getOne(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id) {
        var ev = evidenceService.getOwned(user.getId(), id);
        var audits = evidenceService.getAuditHistory(id);
        return ResponseEntity.ok(EvidenceDto.from(ev, audits));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<EvidenceDto> create(
            @AuthenticationPrincipal SecurityUser user,
            @Valid @RequestBody CreateOrUpdateEvidenceRequest req) {
        var created = evidenceService.create(
                user.getId(), req.skillId(), req.proficiencyLevel(), req.evidenceSource(),
                req.title(), req.description(), req.artifactUrl(), req.issuer(), req.evidenceDate());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(EvidenceDto.from(created, evidenceService.getAuditHistory(created.getId())));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<EvidenceDto> update(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody CreateOrUpdateEvidenceRequest req) {
        var updated = evidenceService.update(
                user.getId(), id, req.proficiencyLevel(), req.evidenceSource(),
                req.title(), req.description(), req.artifactUrl(), req.issuer(), req.evidenceDate());
        return ResponseEntity.ok(EvidenceDto.from(updated, evidenceService.getAuditHistory(updated.getId())));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<EvidenceDto> archive(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id) {
        var archived = evidenceService.archive(user.getId(), id);
        return ResponseEntity.ok(EvidenceDto.from(archived, evidenceService.getAuditHistory(archived.getId())));
    }

    private static void validatePagination(int page, int size) {
        if (page < 0) throw new IllegalArgumentException("page must be >= 0");
        if (size < 1 || size > MAX_PAGE_SIZE) throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
    }
}
