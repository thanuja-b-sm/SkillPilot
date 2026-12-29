package com.skillpilot.controller.v2;

import com.skillpilot.dto.okb.OkbPageResponse;
import com.skillpilot.dto.v2.Phase3Dtos.*;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.repository.assessment.PgAssessmentItemRepository;
import com.skillpilot.repository.assessment.PgAssessmentVersionRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.assessment.StudentEvidenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminPhase3Controller {

    private static final int MAX_PAGE_SIZE = 100;

    private final PgAssessmentVersionRepository versionRepo;
    private final PgAssessmentItemRepository itemRepo;
    private final StudentEvidenceService evidenceService;

    @GetMapping("/assessment/versions")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AdminVersionSummaryDto>> listVersions() {
        return ResponseEntity.ok(versionRepo.findAllByOrderByCreatedAtDesc().stream()
                .map(v -> new AdminVersionSummaryDto(
                        v.getId(), v.getVersionCode(), v.getTitle(), v.getInstrumentStatus(),
                        Boolean.TRUE.equals(v.getIsExploratory()), itemRepo.countByVersionId(v.getId()), v.getPublishedAt()))
                .toList());
    }

    @GetMapping("/evidence")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<AdminEvidenceDto>> listEvidenceQueue(
            @RequestParam(required = false) String skillId,
            @RequestParam(required = false) AssessmentEnums.SkillEvidenceSource evidenceSource,
            @RequestParam(required = false) AssessmentEnums.VerificationStatus verificationStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        if (page < 0) throw new IllegalArgumentException("page must be >= 0");
        if (size < 1 || size > MAX_PAGE_SIZE) throw new IllegalArgumentException("size must be between 1 and " + MAX_PAGE_SIZE);
        var result = evidenceService.listForAdmin(
                skillId, evidenceSource, verificationStatus,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt")));
        return ResponseEntity.ok(OkbPageResponse.from(result, AdminEvidenceDto::from));
    }

    @GetMapping("/evidence/{id}/audit")
    @Transactional(readOnly = true)
    public ResponseEntity<List<EvidenceAuditDto>> getEvidenceAudit(@PathVariable String id) {
        return ResponseEntity.ok(evidenceService.getAuditHistory(id).stream()
                .map(EvidenceAuditDto::from).toList());
    }

    @PostMapping("/evidence/{id}/verify")
    @Transactional
    public ResponseEntity<AdminEvidenceDto> verifyEvidence(
            @AuthenticationPrincipal SecurityUser admin,
            @PathVariable String id,
            @Valid @RequestBody VerifyEvidenceRequest req) {
        var verified = evidenceService.verifyByAdmin(id, req.verificationStatus(), req.rationale(), admin.getId());
        return ResponseEntity.ok(AdminEvidenceDto.from(verified));
    }
}
