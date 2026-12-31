package com.skillpilot.controller.v2;

import com.skillpilot.dto.okb.OkbPageResponse;
import com.skillpilot.dto.v2.Phase3Dtos.*;
import com.skillpilot.entity.assessment.AssessmentEnums;
import com.skillpilot.entity.assessment.PgAssessmentVersion;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.assessment.PgAdaptiveRuleRepository;
import com.skillpilot.repository.assessment.PgAssessmentItemRepository;
import com.skillpilot.repository.assessment.PgAssessmentSessionRepository;
import com.skillpilot.repository.assessment.PgAssessmentVersionRepository;
import com.skillpilot.repository.assessment.StudentInterestProfileRepository;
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
    private final PgAdaptiveRuleRepository ruleRepo;
    private final PgAssessmentSessionRepository sessionRepo;
    private final StudentInterestProfileRepository profileRepo;
    private final StudentEvidenceService evidenceService;

    @GetMapping("/assessment/overview")
    @Transactional(readOnly = true)
    public ResponseEntity<AdminAssessmentOverviewDto> getAssessmentOverview() {
        var versions = versionRepo.findAllByOrderByCreatedAtDesc();
        PgAssessmentVersion published = versions.stream()
                .filter(v -> v.getInstrumentStatus() == AssessmentEnums.InstrumentStatus.PUBLISHED)
                .findFirst()
                .orElse(null);

        long activeItems = 0, l1 = 0, l2 = 0, riasec = 0, workVal = 0, activeRules = 0;
        if (published != null) {
            var items = itemRepo.findByVersionIdAndIsActiveTrueOrderByDisplayOrderAsc(published.getId());
            activeItems = items.size();
            l1 = items.stream().filter(i -> i.getLevel() == AssessmentEnums.AssessmentLevel.LEVEL_1).count();
            l2 = items.stream().filter(i -> i.getLevel() == AssessmentEnums.AssessmentLevel.LEVEL_2).count();
            riasec = items.stream().filter(i -> i.getConstructDomain() == AssessmentEnums.ConstructDomain.RIASEC).count();
            workVal = items.stream().filter(i -> i.getConstructDomain() == AssessmentEnums.ConstructDomain.WORK_VALUE).count();
            activeRules = ruleRepo.findByVersionIdAndIsActiveTrueOrderByPriorityAsc(published.getId()).size();
        }

        var allSessions = sessionRepo.findAll();
        long completed = allSessions.stream().filter(s -> s.getStatus() == AssessmentEnums.SessionStatus.COMPLETED).count();
        long inProgress = allSessions.stream().filter(s -> s.getStatus() == AssessmentEnums.SessionStatus.IN_PROGRESS).count();
        long abandoned = allSessions.stream().filter(s -> s.getStatus() == AssessmentEnums.SessionStatus.ABANDONED).count();
        long currentProfiles = profileRepo.findAll().stream().filter(p -> Boolean.TRUE.equals(p.getIsCurrent())).count();

        return ResponseEntity.ok(new AdminAssessmentOverviewDto(
                published != null ? published.getId() : null,
                published != null ? published.getVersionCode() : null,
                published != null ? published.getTitle() : null,
                versions.size(),
                activeItems,
                l1,
                l2,
                riasec,
                workVal,
                activeRules,
                allSessions.size(),
                completed,
                inProgress,
                abandoned,
                currentProfiles
        ));
    }

    @GetMapping("/assessment/versions")
    @Transactional(readOnly = true)
    public ResponseEntity<List<AdminVersionSummaryDto>> listVersions() {
        return ResponseEntity.ok(versionRepo.findAllByOrderByCreatedAtDesc().stream()
                .map(v -> new AdminVersionSummaryDto(
                        v.getId(), v.getVersionCode(), v.getTitle(), v.getInstrumentStatus(),
                        Boolean.TRUE.equals(v.getIsExploratory()), itemRepo.countByVersionId(v.getId()), v.getPublishedAt()))
                .toList());
    }

    @GetMapping("/assessment/versions/{versionId}/details")
    @Transactional(readOnly = true)
    public ResponseEntity<AdminVersionDetailDto> getVersionDetails(@PathVariable String versionId) {
        PgAssessmentVersion v = versionRepo.findById(versionId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment version not found: " + versionId));

        var items = itemRepo.findByVersionIdAndIsActiveTrueOrderByDisplayOrderAsc(v.getId()).stream()
                .map(i -> new AdminAssessmentItemDto(
                        i.getId(), i.getItemCode(), i.getLevel(), i.getConstructDomain(),
                        i.getDimensionCode(), i.getPromptText(), i.getResponseFormat(),
                        i.getDisplayOrder(), Boolean.TRUE.equals(i.getIsActive())))
                .toList();

        var rules = ruleRepo.findByVersionIdAndIsActiveTrueOrderByPriorityAsc(v.getId()).stream()
                .map(r -> new AdminAdaptiveRuleDto(
                        r.getId(), r.getRuleCode(), r.getPriority(), r.getTriggerType(),
                        r.getDescription(), r.getConditionJson(), Boolean.TRUE.equals(r.getIsActive())))
                .toList();

        return ResponseEntity.ok(new AdminVersionDetailDto(
                v.getId(), v.getVersionCode(), v.getTitle(), v.getInstrumentStatus(),
                Boolean.TRUE.equals(v.getIsExploratory()), v.getDisclaimerText(), v.getPublishedAt(),
                items, rules
        ));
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
