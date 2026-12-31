package com.skillpilot.controller.okb;

import com.skillpilot.dto.okb.OkbCurationDtos.*;
import com.skillpilot.dto.okb.OkbPageResponse;
import com.skillpilot.dto.okb.OkbReadDtos.CandidateEvidenceDto;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.okb.*;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.okb.*;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.okb.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Phase 2 Stage F.3: Admin-only curation, RIASEC, candidate generation, and
 * publication lifecycle APIs.
 *
 * SECURITY:
 * - Every endpoint enforces ROLE_ADMIN.
 * - Every mutating endpoint derives actorId exclusively from @AuthenticationPrincipal SecurityUser.
 * - Zero business logic duplicated from Stage D/E transactional services.
 * - Zero legacy backfill or conflict-resolution write endpoints (deferred per owner decision).
 */
@RestController
@RequestMapping("/api/admin/okb")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class OkbAdminCurationController {

    private final OkbCandidateGenerationService candidateService;
    private final OkbMappingCurationService mappingService;
    private final OkbRiasecCurationService riasecService;
    private final OkbCareerPublicationService publicationService;
    private final OkbPublishedKnowledgeQueryService publishedQueryService;

    private final CareerRepository careerRepo;
    private final SkillRepository skillRepo;
    private final OkbDatasetReleaseRepository releaseRepo;
    private final OkbSourceOccupationRepository sourceOccRepo;
    private final OkbSourceConceptRepository sourceConceptRepo;
    private final OkbSourceRiasecProfileRepository sourceRiasecRepo;
    private final OkbOccupationMappingRepository occMapRepo;
    private final OkbSkillMappingRepository skillMapRepo;
    private final CareerRiasecProfileRepository riasecRepo;
    private final OkbCareerPublicationRepository publicationRepo;

    // ------------------------------------------------------------------
    // Candidate generation (read/compute only)
    // ------------------------------------------------------------------

    @PostMapping("/candidates/generate")
    @Transactional(readOnly = true)
    public ResponseEntity<List<CandidateEvidenceDto>> generateCandidates(
            @Valid @RequestBody GenerateCandidatesRequest req) {
        Career career = careerRepo.findById(req.careerId())
                .orElseThrow(() -> new ResourceNotFoundException("Career not found: " + req.careerId()));
        OkbDatasetRelease release = releaseRepo.findById(req.releaseId())
                .orElseThrow(() -> new ResourceNotFoundException("OKB dataset release not found: " + req.releaseId()));
        List<OkbSourceOccupation> sourceOccs = sourceOccRepo.findByReleaseId(release.getId());
        int maxResults = req.maxResults() != null ? req.maxResults() : OkbPaginationSupport.DEFAULT_PAGE_SIZE;
        var candidates = candidateService.generateCandidates(
                career, release.getProvider(), sourceOccs, req.includeExtendedScope(), maxResults);
        return ResponseEntity.ok(candidates.stream().map(CandidateEvidenceDto::from).toList());
    }

    // ------------------------------------------------------------------
    // Occupation mappings
    // ------------------------------------------------------------------

    @GetMapping("/mappings/occupations")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<OccupationMappingDto>> listOccupationMappings(
            @RequestParam(required = false) String careerId,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) OkbEnums.ReviewStatus reviewStatus,
            @RequestParam(required = false) Boolean isCurrent,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(page, size, Sort.by(Sort.Direction.DESC, "updatedAt", "id"));
        var result = occMapRepo.findFiltered(
                OkbPaginationSupport.blankToNull(careerId),
                OkbPaginationSupport.blankToNull(provider),
                reviewStatus,
                isCurrent,
                pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, OccupationMappingDto::from));
    }

    @GetMapping("/mappings/occupations/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<OccupationMappingDto> getOccupationMapping(@PathVariable String id) {
        var mapping = occMapRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Occupation mapping not found: " + id));
        return ResponseEntity.ok(OccupationMappingDto.from(mapping));
    }

    @GetMapping("/mappings/occupations/history/{mappingKey}")
    @Transactional(readOnly = true)
    public ResponseEntity<List<OccupationMappingDto>> getOccupationMappingHistory(@PathVariable String mappingKey) {
        return ResponseEntity.ok(mappingService.getOccupationMappingHistory(mappingKey).stream()
                .map(OccupationMappingDto::from)
                .toList());
    }

    @PostMapping("/mappings/occupations")
    public ResponseEntity<OccupationMappingDto> createOccupationMapping(
            @AuthenticationPrincipal SecurityUser user,
            @Valid @RequestBody CreateOccupationMappingRequest req) {
        requireCareerExists(req.careerId());
        if (req.sourceOccId() != null && !req.sourceOccId().isBlank()) {
            requireSourceOccExists(req.sourceOccId());
        }
        var created = mappingService.createPendingOccupationMapping(
                req.careerId(),
                req.sourceOccId(),
                req.provider(),
                req.externalId(),
                req.sourceVersion(),
                req.mappingType(),
                req.confidence(),
                req.rationale(),
                null,
                requireActorId(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(OccupationMappingDto.from(created));
    }

    @PostMapping("/mappings/occupations/{id}/approve")
    public ResponseEntity<OccupationMappingDto> approveOccupationMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody ApproveMappingRequest req) {
        requireOccMappingExists(id);
        var saved = mappingService.approveOccupationMapping(
                id, requireActorId(user), req.rationale(), req.mappingType(), req.confidence());
        return ResponseEntity.ok(OccupationMappingDto.from(saved));
    }

    @PostMapping("/mappings/occupations/{id}/reject")
    public ResponseEntity<OccupationMappingDto> rejectOccupationMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requireOccMappingExists(id);
        var saved = mappingService.rejectOccupationMapping(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(OccupationMappingDto.from(saved));
    }

    @PostMapping("/mappings/occupations/{id}/withdraw")
    public ResponseEntity<OccupationMappingDto> withdrawOccupationMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requireOccMappingExists(id);
        var saved = mappingService.withdrawOccupationMapping(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(OccupationMappingDto.from(saved));
    }

    @PostMapping("/mappings/occupations/{id}/revise")
    public ResponseEntity<OccupationMappingDto> reviseOccupationMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody ReviseOccupationMappingRequest req) {
        requireOccMappingExists(id);
        if (req.sourceOccId() != null && !req.sourceOccId().isBlank()) {
            requireSourceOccExists(req.sourceOccId());
        }
        var next = mappingService.createNextOccupationRevision(
                id, req.sourceOccId(), req.sourceVersion(), req.mappingType(),
                req.confidence(), req.rationale(), requireActorId(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(OccupationMappingDto.from(next));
    }

    // ------------------------------------------------------------------
    // Skill mappings
    // ------------------------------------------------------------------

    @GetMapping("/mappings/skills")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<SkillMappingDto>> listSkillMappings(
            @RequestParam(required = false) String skillId,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) OkbEnums.ReviewStatus reviewStatus,
            @RequestParam(required = false) Boolean isCurrent,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(page, size, Sort.by(Sort.Direction.DESC, "updatedAt", "id"));
        var result = skillMapRepo.findFiltered(
                OkbPaginationSupport.blankToNull(skillId),
                OkbPaginationSupport.blankToNull(provider),
                reviewStatus,
                isCurrent,
                pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, SkillMappingDto::from));
    }

    @GetMapping("/mappings/skills/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<SkillMappingDto> getSkillMapping(@PathVariable String id) {
        var mapping = skillMapRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill mapping not found: " + id));
        return ResponseEntity.ok(SkillMappingDto.from(mapping));
    }

    @GetMapping("/mappings/skills/history/{mappingKey}")
    @Transactional(readOnly = true)
    public ResponseEntity<List<SkillMappingDto>> getSkillMappingHistory(@PathVariable String mappingKey) {
        return ResponseEntity.ok(mappingService.getSkillMappingHistory(mappingKey).stream()
                .map(SkillMappingDto::from)
                .toList());
    }

    @PostMapping("/mappings/skills")
    public ResponseEntity<SkillMappingDto> createSkillMapping(
            @AuthenticationPrincipal SecurityUser user,
            @Valid @RequestBody CreateSkillMappingRequest req) {
        requireSkillExists(req.skillId());
        if (req.sourceConceptId() != null && !req.sourceConceptId().isBlank()) {
            requireSourceConceptExists(req.sourceConceptId());
        }
        var created = mappingService.createPendingSkillMapping(
                req.skillId(),
                req.sourceConceptId(),
                req.provider(),
                req.externalId(),
                req.sourceVersion(),
                req.mappingType(),
                req.confidence(),
                req.rationale(),
                requireActorId(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(SkillMappingDto.from(created));
    }

    @PostMapping("/mappings/skills/{id}/approve")
    public ResponseEntity<SkillMappingDto> approveSkillMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody ApproveMappingRequest req) {
        requireSkillMappingExists(id);
        var saved = mappingService.approveSkillMapping(
                id, requireActorId(user), req.rationale(), req.mappingType(), req.confidence());
        return ResponseEntity.ok(SkillMappingDto.from(saved));
    }

    @PostMapping("/mappings/skills/{id}/reject")
    public ResponseEntity<SkillMappingDto> rejectSkillMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requireSkillMappingExists(id);
        var saved = mappingService.rejectSkillMapping(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(SkillMappingDto.from(saved));
    }

    @PostMapping("/mappings/skills/{id}/withdraw")
    public ResponseEntity<SkillMappingDto> withdrawSkillMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requireSkillMappingExists(id);
        var saved = mappingService.withdrawSkillMapping(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(SkillMappingDto.from(saved));
    }

    @PostMapping("/mappings/skills/{id}/revise")
    public ResponseEntity<SkillMappingDto> reviseSkillMapping(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody ReviseSkillMappingRequest req) {
        requireSkillMappingExists(id);
        if (req.sourceConceptId() != null && !req.sourceConceptId().isBlank()) {
            requireSourceConceptExists(req.sourceConceptId());
        }
        var next = mappingService.createNextSkillRevision(
                id, req.sourceConceptId(), req.sourceVersion(), req.mappingType(),
                req.confidence(), req.rationale(), requireActorId(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(SkillMappingDto.from(next));
    }

    // ------------------------------------------------------------------
    // Curated RIASEC profiles
    // ------------------------------------------------------------------

    @GetMapping("/riasec/careers/{careerId}")
    @Transactional(readOnly = true)
    public ResponseEntity<List<CareerRiasecProfileDto>> listCareerRiasecProfiles(@PathVariable String careerId) {
        return ResponseEntity.ok(riasecRepo.findByCareerIdOrderByRevisionNumberDesc(careerId).stream()
                .map(CareerRiasecProfileDto::from)
                .toList());
    }

    @PostMapping("/riasec/careers/{careerId}/direct")
    public ResponseEntity<CareerRiasecProfileDto> createDirectRiasecProfile(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String careerId,
            @Valid @RequestBody CreateDirectRiasecRequest req) {
        requireCareerExists(careerId);
        requireSourceRiasecExists(req.sourceRiasecProfileId());
        var created = riasecService.createFromDirectOrPrimarySource(
                careerId, req.sourceRiasecProfileId(), req.derivationMethod(),
                req.rationale(), requireActorId(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(CareerRiasecProfileDto.from(created));
    }

    @PostMapping("/riasec/careers/{careerId}/composite")
    public ResponseEntity<CareerRiasecProfileDto> createCompositeRiasecProfile(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String careerId,
            @Valid @RequestBody CreateCompositeRiasecRequest req) {
        requireCareerExists(careerId);
        req.weightedSources().forEach(r -> requireSourceRiasecExists(r.sourceRiasecProfileId()));
        var refs = req.weightedSources().stream()
                .map(r -> new OkbRiasecCurationService.WeightedSourceRef(r.sourceRiasecProfileId(), r.weight()))
                .toList();
        var created = riasecService.createCompositeProfile(careerId, refs, req.rationale(), requireActorId(user));
        return ResponseEntity.status(HttpStatus.CREATED).body(CareerRiasecProfileDto.from(created));
    }

    @PostMapping("/riasec/{id}/approve")
    public ResponseEntity<CareerRiasecProfileDto> approveRiasecProfile(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requireRiasecProfileExists(id);
        var saved = riasecService.approveProfile(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(CareerRiasecProfileDto.from(saved));
    }

    @PostMapping("/riasec/{id}/reject")
    public ResponseEntity<CareerRiasecProfileDto> rejectRiasecProfile(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requireRiasecProfileExists(id);
        var saved = riasecService.rejectProfile(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(CareerRiasecProfileDto.from(saved));
    }

    // ------------------------------------------------------------------
    // Career publications
    // ------------------------------------------------------------------

    @GetMapping("/publications/careers/{careerId}")
    @Transactional(readOnly = true)
    public ResponseEntity<List<CareerPublicationDto>> listCareerPublications(@PathVariable String careerId) {
        return ResponseEntity.ok(publicationRepo.findByCareerIdOrderByRevisionNumberDesc(careerId).stream()
                .map(CareerPublicationDto::from)
                .toList());
    }

    @GetMapping("/publications/careers/{careerId}/current")
    @Transactional(readOnly = true)
    public ResponseEntity<PublishedCareerSnapshotDto> getCurrentPublication(@PathVariable String careerId) {
        var current = publishedQueryService.findCurrentPublished(careerId)
                .orElseThrow(() -> new ResourceNotFoundException("No current published OKB snapshot for career: " + careerId));
        return ResponseEntity.ok(PublishedCareerSnapshotDto.from(current));
    }

    @PostMapping("/publications/careers/{careerId}")
    public ResponseEntity<CareerPublicationDto> createDraftPublication(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String careerId,
            @Valid @RequestBody RationaleRequest req) {
        requireCareerExists(careerId);
        var draft = publicationService.createDraft(careerId, requireActorId(user), req.rationale());
        return ResponseEntity.status(HttpStatus.CREATED).body(CareerPublicationDto.from(draft));
    }

    @PostMapping("/publications/{id}/submit")
    public ResponseEntity<CareerPublicationDto> submitPublication(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requirePublicationExists(id);
        var saved = publicationService.submitForReview(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(CareerPublicationDto.from(saved));
    }

    @PostMapping("/publications/{id}/approve")
    public ResponseEntity<CareerPublicationDto> approvePublication(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requirePublicationExists(id);
        var saved = publicationService.approvePublication(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(CareerPublicationDto.from(saved));
    }

    @PostMapping("/publications/{id}/publish")
    public ResponseEntity<CareerPublicationDto> publish(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requirePublicationExists(id);
        var saved = publicationService.publish(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(CareerPublicationDto.from(saved));
    }

    @PostMapping("/publications/{id}/withdraw")
    public ResponseEntity<CareerPublicationDto> withdrawPublication(
            @AuthenticationPrincipal SecurityUser user,
            @PathVariable String id,
            @Valid @RequestBody RationaleRequest req) {
        requirePublicationExists(id);
        var saved = publicationService.withdraw(id, requireActorId(user), req.rationale());
        return ResponseEntity.ok(CareerPublicationDto.from(saved));
    }

    private void requireCareerExists(String careerId) {
        if (!careerRepo.existsById(careerId)) {
            throw new ResourceNotFoundException("Career not found: " + careerId);
        }
    }

    private void requireSkillExists(String skillId) {
        if (!skillRepo.existsById(skillId)) {
            throw new ResourceNotFoundException("Skill not found: " + skillId);
        }
    }

    private void requireSourceOccExists(String sourceOccId) {
        if (!sourceOccRepo.existsById(sourceOccId)) {
            throw new ResourceNotFoundException("OKB source occupation not found: " + sourceOccId);
        }
    }

    private void requireSourceConceptExists(String sourceConceptId) {
        if (!sourceConceptRepo.existsById(sourceConceptId)) {
            throw new ResourceNotFoundException("OKB source concept not found: " + sourceConceptId);
        }
    }

    private void requireSourceRiasecExists(String sourceRiasecId) {
        if (!sourceRiasecRepo.existsById(sourceRiasecId)) {
            throw new ResourceNotFoundException("Source RIASEC profile not found: " + sourceRiasecId);
        }
    }

    private void requireOccMappingExists(String mappingId) {
        if (!occMapRepo.existsById(mappingId)) {
            throw new ResourceNotFoundException("Occupation mapping not found: " + mappingId);
        }
    }

    private void requireSkillMappingExists(String mappingId) {
        if (!skillMapRepo.existsById(mappingId)) {
            throw new ResourceNotFoundException("Skill mapping not found: " + mappingId);
        }
    }

    private void requireRiasecProfileExists(String profileId) {
        if (!riasecRepo.existsById(profileId)) {
            throw new ResourceNotFoundException("RIASEC profile not found: " + profileId);
        }
    }

    private void requirePublicationExists(String publicationId) {
        if (!publicationRepo.existsById(publicationId)) {
            throw new ResourceNotFoundException("Publication not found: " + publicationId);
        }
    }

    private static String requireActorId(SecurityUser user) {
        if (user == null || user.getId() == null || user.getId().isBlank()) {
            throw new IllegalStateException("Authenticated principal is missing a valid user ID");
        }
        return user.getId();
    }
}
