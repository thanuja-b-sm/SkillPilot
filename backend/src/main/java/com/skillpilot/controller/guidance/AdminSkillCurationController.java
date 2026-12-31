package com.skillpilot.controller.guidance;

import com.skillpilot.entity.guidance.StagedCareerSkillRequirement;
import com.skillpilot.entity.guidance.StagedSkillProposal;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.guidance.SkillCurationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/ingestion/curation")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSkillCurationController {

    private final SkillCurationService curationService;

    public record SkillProposalDto(
            String id,
            String proposedSkillId,
            String name,
            String categoryId,
            String definition,
            String relatedSkillIdsJson,
            String sourceProvider,
            String sourceVersion,
            String evidenceJson,
            String rationale,
            String reviewStatus,
            String reviewNote,
            String reviewedBy,
            LocalDateTime reviewedAt,
            LocalDateTime publishedAt
    ) {}

    public record RequirementProposalDto(
            String id,
            String careerId,
            String skillId,
            Boolean isNewSkillProposal,
            Integer proposedRequiredLevel,
            Boolean proposedIsEssential,
            String sourceProvider,
            String sourceVersion,
            String evidenceJson,
            String rationale,
            String reviewStatus,
            String reviewNote,
            String reviewedBy,
            LocalDateTime reviewedAt,
            LocalDateTime publishedAt
    ) {}

    public record SkillReviewRequest(@NotBlank String action, String note) {}

    public record RequirementReviewRequest(
            @NotBlank String action,
            @Min(1) @Max(5) Integer editedLevel,
            Boolean editedIsEssential,
            String note
    ) {}

    public record PromoteProposalsRequest(List<String> skillProposalIds, List<String> requirementProposalIds) {}

    @GetMapping("/skills")
    public ResponseEntity<List<SkillProposalDto>> listSkills(@RequestParam(required = false) String status) {
        return ResponseEntity.ok(curationService.listSkillProposals(status).stream().map(this::toDto).toList());
    }

    @GetMapping("/requirements")
    public ResponseEntity<List<RequirementProposalDto>> listRequirements(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String careerId
    ) {
        return ResponseEntity.ok(curationService.listRequirementProposals(status, careerId).stream().map(this::toDto).toList());
    }

    @PostMapping("/skills/{id}/review")
    public ResponseEntity<SkillProposalDto> reviewSkill(
            @PathVariable String id,
            @Valid @RequestBody SkillReviewRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        String actor = user != null ? user.getUsername() : "admin@skillpilot.io";
        return ResponseEntity.ok(toDto(curationService.reviewSkillProposal(id, req.action(), req.note(), actor)));
    }

    @PostMapping("/requirements/{id}/review")
    public ResponseEntity<RequirementProposalDto> reviewRequirement(
            @PathVariable String id,
            @Valid @RequestBody RequirementReviewRequest req,
            @AuthenticationPrincipal SecurityUser user
    ) {
        String actor = user != null ? user.getUsername() : "admin@skillpilot.io";
        return ResponseEntity.ok(toDto(curationService.reviewRequirementProposal(
                id, req.action(), req.editedLevel(), req.editedIsEssential(), req.note(), actor)));
    }

    @PostMapping("/promote")
    public ResponseEntity<Map<String, Object>> promote(@RequestBody PromoteProposalsRequest req) {
        return ResponseEntity.ok(curationService.promoteApprovedProposals(
                req.skillProposalIds(), req.requirementProposalIds()));
    }

    private SkillProposalDto toDto(StagedSkillProposal p) {
        return new SkillProposalDto(
                p.getId(), p.getProposedSkillId(), p.getName(),
                p.getCategory() != null ? p.getCategory().getId() : null,
                p.getDefinition(), p.getRelatedSkillIdsJson(),
                p.getSourceProvider(), p.getSourceVersion(),
                p.getEvidenceJson(), p.getRationale(),
                p.getReviewStatus(), p.getReviewNote(),
                p.getReviewedBy(), p.getReviewedAt(), p.getPublishedAt());
    }

    private RequirementProposalDto toDto(StagedCareerSkillRequirement r) {
        return new RequirementProposalDto(
                r.getId(), r.getCareerId(), r.getSkillId(), r.getIsNewSkillProposal(),
                r.getProposedRequiredLevel(), r.getProposedIsEssential(),
                r.getSourceProvider(), r.getSourceVersion(),
                r.getEvidenceJson(), r.getRationale(),
                r.getReviewStatus(), r.getReviewNote(),
                r.getReviewedBy(), r.getReviewedAt(), r.getPublishedAt());
    }
}
