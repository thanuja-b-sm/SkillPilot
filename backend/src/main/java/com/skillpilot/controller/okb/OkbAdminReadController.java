package com.skillpilot.controller.okb;

import com.skillpilot.dto.okb.OkbPageResponse;
import com.skillpilot.dto.okb.OkbReadDtos.*;
import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.exception.ResourceNotFoundException;
import com.skillpilot.repository.okb.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Phase 2 Stage F.2: Admin-only read-only inspection APIs for OKB source releases,
 * quarantined raw conflicts (Option A — no write resolution), canonical source
 * occupations/concepts/relationships/RIASEC profiles, and immutable audit history.
 */
@RestController
@RequestMapping("/api/admin/okb")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class OkbAdminReadController {

    private final OkbDatasetReleaseRepository releaseRepo;
    private final OkbRawSourceRecordRepository rawRecordRepo;
    private final OkbSourceOccupationRepository sourceOccRepo;
    private final OkbSourceConceptRepository sourceConceptRepo;
    private final OkbSourceOccConceptRelRepository occConceptRelRepo;
    private final OkbSourceRiasecProfileRepository sourceRiasecRepo;
    private final OkbCurationAuditEventRepository auditRepo;

    @GetMapping("/releases")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<DatasetReleaseDto>> listReleases(
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) OkbEnums.ReleaseImportStatus importStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = releaseRepo.findFiltered(OkbPaginationSupport.blankToNull(provider), importStatus, pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, DatasetReleaseDto::from));
    }

    @GetMapping("/releases/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<DatasetReleaseDto> getRelease(@PathVariable String id) {
        var release = releaseRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OKB dataset release not found: " + id));
        return ResponseEntity.ok(DatasetReleaseDto.from(release));
    }

    @GetMapping("/conflicts")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<RawSourceRecordDto>> listConflicts(
            @RequestParam(required = false) String releaseId,
            @RequestParam(required = false) OkbEnums.RawResolutionStatus resolutionStatus,
            @RequestParam(required = false) String entityKind,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(
                page, size, Sort.by(Sort.Direction.ASC, "sourceFile", "sourceRowNumber"));
        OkbEnums.RawResolutionStatus effectiveStatus = resolutionStatus != null
                ? resolutionStatus
                : OkbEnums.RawResolutionStatus.CONFLICT_QUARANTINED;
        var result = rawRecordRepo.findFiltered(
                OkbPaginationSupport.blankToNull(releaseId),
                effectiveStatus,
                OkbPaginationSupport.blankToNull(entityKind),
                pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, RawSourceRecordDto::from));
    }

    @GetMapping("/source/occupations")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<SourceOccupationDto>> listSourceOccupations(
            @RequestParam(required = false) String releaseId,
            @RequestParam(required = false) String classificationPrefix,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(
                page, size, Sort.by(Sort.Direction.ASC, "preferredLabel", "id"));
        var result = sourceOccRepo.findFiltered(
                OkbPaginationSupport.blankToNull(releaseId),
                OkbPaginationSupport.blankToNull(classificationPrefix),
                OkbPaginationSupport.blankToNull(q),
                pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, SourceOccupationDto::from));
    }

    @GetMapping("/source/occupations/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<SourceOccupationDto> getSourceOccupation(@PathVariable String id) {
        var occ = sourceOccRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OKB source occupation not found: " + id));
        return ResponseEntity.ok(SourceOccupationDto.from(occ));
    }

    @GetMapping("/source/occupations/{id}/concepts")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<SourceOccConceptRelDto>> listOccupationConcepts(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        if (!sourceOccRepo.existsById(id)) {
            throw new ResourceNotFoundException("OKB source occupation not found: " + id);
        }
        Pageable pageable = OkbPaginationSupport.resolve(
                page, size, Sort.by(Sort.Direction.ASC, "relationType", "id"));
        var result = occConceptRelRepo.findBySourceOccupationIdWithConcept(id, pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, SourceOccConceptRelDto::from));
    }

    @GetMapping("/source/occupations/{id}/riasec")
    @Transactional(readOnly = true)
    public ResponseEntity<SourceRiasecProfileDto> getSourceOccupationRiasec(@PathVariable String id) {
        var occ = sourceOccRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OKB source occupation not found: " + id));
        var riasec = sourceRiasecRepo.findByReleaseIdAndSourceOccupationId(occ.getRelease().getId(), id)
                .orElseThrow(() -> new ResourceNotFoundException("Source RIASEC profile not found for occupation: " + id));
        return ResponseEntity.ok(SourceRiasecProfileDto.from(riasec));
    }

    @GetMapping("/source/concepts")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<SourceConceptDto>> listSourceConcepts(
            @RequestParam(required = false) String releaseId,
            @RequestParam(required = false) OkbEnums.ConceptKind conceptKind,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(
                page, size, Sort.by(Sort.Direction.ASC, "preferredLabel", "id"));
        var result = sourceConceptRepo.findFiltered(
                OkbPaginationSupport.blankToNull(releaseId),
                conceptKind,
                OkbPaginationSupport.blankToNull(q),
                pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, SourceConceptDto::from));
    }

    @GetMapping("/source/concepts/{id}")
    @Transactional(readOnly = true)
    public ResponseEntity<SourceConceptDto> getSourceConcept(@PathVariable String id) {
        var concept = sourceConceptRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("OKB source concept not found: " + id));
        return ResponseEntity.ok(SourceConceptDto.from(concept));
    }

    @GetMapping("/audit")
    @Transactional(readOnly = true)
    public ResponseEntity<OkbPageResponse<AuditEventDto>> listAuditEvents(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) String actionType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "" + OkbPaginationSupport.DEFAULT_PAGE_SIZE) int size) {
        Pageable pageable = OkbPaginationSupport.resolve(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var result = auditRepo.findFiltered(
                OkbPaginationSupport.blankToNull(entityType),
                OkbPaginationSupport.blankToNull(entityId),
                OkbPaginationSupport.blankToNull(actionType),
                pageable);
        return ResponseEntity.ok(OkbPageResponse.from(result, AuditEventDto::from));
    }
}
