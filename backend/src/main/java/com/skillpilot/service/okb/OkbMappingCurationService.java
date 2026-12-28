package com.skillpilot.service.okb;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.okb.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 2 Stage D.2: Transactional, audited, revisioned mapping curation service.
 *
 * Enforces the V39 mapping lifecycle:
 * - New candidates always start as PENDING_REVIEW (no auto-approval).
 * - APPROVED requires reviewer, timestamp, rationale, mappingType, confidence.
 * - REJECTED requires reviewer and rationale.
 * - WITHDRAWN requires reviewer and rationale (approved mappings only).
 * - Superseding marks prior revision (is_current=false, SUPERSEDED, superseded_by_id=new)
 *   and inserts revision N+1 atomically inside one transaction.
 * - Reconsideration of REJECTED or WITHDRAWN creates revision N+1 as PENDING_REVIEW.
 * - Pessimistic write lock on parent Career/Skill serializes concurrent approvals alongside
 *   MySQL 8's unique generated active_approved_key constraint.
 * - Every mutation emits an immutable okb_curation_audit_events record.
 */
@Service
@RequiredArgsConstructor
public class OkbMappingCurationService {

    private final OkbOccupationMappingRepository occMapRepo;
    private final OkbSkillMappingRepository skillMapRepo;
    private final OkbCurationAuditEventRepository auditRepo;
    private final CareerRepository careerRepo;
    private final SkillRepository skillRepo;
    private final OkbSourceOccupationRepository sourceOccRepo;
    private final OkbSourceConceptRepository sourceConceptRepo;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public OkbOccupationMapping createPendingOccupationMapping(
            String careerId,
            String sourceOccId,
            String provider,
            String externalId,
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            String rationale,
            String legacyMappingId,
            String actorId) {

        Career career = lockCareer(careerId);
        String mappingKey = OkbMappingKey.forOccupation(careerId, provider, externalId);
        List<OkbOccupationMapping> existing = occMapRepo.findByMappingKeyOrderByRevisionNumberDesc(mappingKey);
        if (!existing.isEmpty()) {
            throw new IllegalStateException("Logical occupation mapping already exists for mapping_key=" + mappingKey
                    + ". Use supersede or reconsider to create a new revision.");
        }
        OkbSourceOccupation sourceOcc = sourceOccId != null
                ? sourceOccRepo.findById(sourceOccId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown source_occ_id: " + sourceOccId))
                : null;

        OkbOccupationMapping created = occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id(newId("omap"))
                .mappingKey(mappingKey)
                .revisionNumber(1)
                .isCurrent(true)
                .career(career)
                .sourceOccupation(sourceOcc)
                .provider(provider.trim().toUpperCase(Locale.ROOT))
                .externalId(externalId.trim())
                .sourceVersion(sourceVersion)
                .mappingType(mappingType != null ? mappingType : OkbEnums.MappingType.DIRECT)
                .confidence(confidence != null ? confidence : OkbEnums.MappingConfidence.MEDIUM)
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW)
                .rationale(rationale)
                .legacyMappingId(legacyMappingId)
                .build());

        recordAudit("OKB_OCCUPATION_MAPPING", created.getId(),
                legacyMappingId != null ? "LEGACY_BACKFILL" : "CANDIDATE_CREATED",
                actorId, null, "PENDING_REVIEW", rationale,
                legacyMappingId != null ? "{\"legacy_mapping_id\":\"" + legacyMappingId + "\",\"mapping_key\":\"" + mappingKey + "\"}" : "{\"mapping_key\":\"" + mappingKey + "\"}");
        return created;
    }

    @Transactional
    public OkbSkillMapping createPendingSkillMapping(
            String skillId,
            String sourceConceptId,
            String provider,
            String externalId,
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            String rationale,
            String actorId) {

        Skill skill = lockSkill(skillId);
        String mappingKey = OkbMappingKey.forSkill(skillId, provider, externalId);
        if (!skillMapRepo.findByMappingKeyOrderByRevisionNumberDesc(mappingKey).isEmpty()) {
            throw new IllegalStateException("Logical skill mapping already exists for mapping_key=" + mappingKey);
        }
        OkbSourceConcept sourceConcept = sourceConceptId != null
                ? sourceConceptRepo.findById(sourceConceptId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown source_concept_id: " + sourceConceptId))
                : null;

        OkbSkillMapping created = skillMapRepo.saveAndFlush(OkbSkillMapping.builder()
                .id(newId("smap"))
                .mappingKey(mappingKey)
                .revisionNumber(1)
                .isCurrent(true)
                .skill(skill)
                .sourceConcept(sourceConcept)
                .provider(provider.trim().toUpperCase(Locale.ROOT))
                .externalId(externalId.trim())
                .sourceVersion(sourceVersion)
                .mappingType(mappingType != null ? mappingType : OkbEnums.MappingType.DIRECT)
                .confidence(confidence != null ? confidence : OkbEnums.MappingConfidence.MEDIUM)
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW)
                .rationale(rationale)
                .build());

        recordAudit("OKB_SKILL_MAPPING", created.getId(), "CANDIDATE_CREATED",
                actorId, null, "PENDING_REVIEW", rationale, "{\"mapping_key\":\"" + mappingKey + "\"}");
        return created;
    }

    @Transactional
    public OkbOccupationMapping approveOccupationMapping(
            String mappingId,
            String reviewerId,
            String rationale,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence) {

        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");
        if (mappingType == null) throw new IllegalArgumentException("mappingType is required for approval");
        if (confidence == null) throw new IllegalArgumentException("confidence is required for approval");

        OkbOccupationMapping mapping = occMapRepo.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Mapping not found: " + mappingId));
        lockCareer(mapping.getCareer().getId());
        entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(mapping.getIsCurrent()) || mapping.getReviewStatus() != OkbEnums.ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only current PENDING_REVIEW mappings may be approved. Current status="
                    + mapping.getReviewStatus() + ", isCurrent=" + mapping.getIsCurrent());
        }

        // Guard against a second active approved revision on the same mapping_key
        occMapRepo.findByMappingKeyAndIsCurrentTrueAndReviewStatus(mapping.getMappingKey(), OkbEnums.ReviewStatus.APPROVED)
                .ifPresent(active -> {
                    throw new IllegalStateException("An active APPROVED revision already exists for mapping_key="
                            + mapping.getMappingKey() + " (id=" + active.getId() + ")");
                });

        String prev = mapping.getReviewStatus().name();
        mapping.setReviewStatus(OkbEnums.ReviewStatus.APPROVED);
        mapping.setMappingType(mappingType);
        mapping.setConfidence(confidence);
        mapping.setRationale(rationale);
        mapping.setReviewedBy(reviewerId);
        mapping.setReviewedAt(LocalDateTime.now());
        OkbOccupationMapping saved = occMapRepo.saveAndFlush(mapping);

        recordAudit("OKB_OCCUPATION_MAPPING", saved.getId(), "APPROVED",
                reviewerId, prev, "APPROVED", rationale, "{\"mapping_key\":\"" + saved.getMappingKey() + "\"}");
        return saved;
    }

    @Transactional
    public OkbOccupationMapping rejectOccupationMapping(String mappingId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");

        OkbOccupationMapping mapping = occMapRepo.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Mapping not found: " + mappingId));
        lockCareer(mapping.getCareer().getId());
        entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(mapping.getIsCurrent()) || mapping.getReviewStatus() != OkbEnums.ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only current PENDING_REVIEW mappings may be rejected. Current status="
                    + mapping.getReviewStatus());
        }
        String prev = mapping.getReviewStatus().name();
        mapping.setReviewStatus(OkbEnums.ReviewStatus.REJECTED);
        mapping.setRationale(rationale);
        mapping.setReviewedBy(reviewerId);
        mapping.setReviewedAt(LocalDateTime.now());
        OkbOccupationMapping saved = occMapRepo.saveAndFlush(mapping);

        recordAudit("OKB_OCCUPATION_MAPPING", saved.getId(), "REJECTED",
                reviewerId, prev, "REJECTED", rationale, "{\"mapping_key\":\"" + saved.getMappingKey() + "\"}");
        return saved;
    }

    @Transactional
    public OkbOccupationMapping withdrawOccupationMapping(String mappingId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");

        OkbOccupationMapping mapping = occMapRepo.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Mapping not found: " + mappingId));
        lockCareer(mapping.getCareer().getId());
        entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(mapping.getIsCurrent()) || mapping.getReviewStatus() != OkbEnums.ReviewStatus.APPROVED) {
            throw new IllegalStateException("Only current APPROVED mappings may be withdrawn. Current status="
                    + mapping.getReviewStatus());
        }
        String prev = mapping.getReviewStatus().name();
        mapping.setReviewStatus(OkbEnums.ReviewStatus.WITHDRAWN);
        mapping.setRationale(rationale);
        mapping.setReviewedBy(reviewerId);
        mapping.setReviewedAt(LocalDateTime.now());
        OkbOccupationMapping saved = occMapRepo.saveAndFlush(mapping);

        recordAudit("OKB_OCCUPATION_MAPPING", saved.getId(), "WITHDRAWN",
                reviewerId, prev, "WITHDRAWN", rationale, "{\"mapping_key\":\"" + saved.getMappingKey() + "\"}");
        return saved;
    }

    /**
     * Atomically supersedes a current PENDING_REVIEW or APPROVED revision, or reconsiders a
     * current REJECTED or WITHDRAWN revision, creating revision N+1 as PENDING_REVIEW.
     * Previous approved revision is immediately deactivated (is_current=false, SUPERSEDED)
     * so it can never remain falsely active.
     */
    @Transactional
    public OkbOccupationMapping createNextOccupationRevision(
            String previousMappingId,
            String sourceOccId,
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            String rationale,
            String actorId) {

        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");

        OkbOccupationMapping prev = occMapRepo.findById(previousMappingId)
                .orElseThrow(() -> new IllegalArgumentException("Previous mapping not found: " + previousMappingId));
        lockCareer(prev.getCareer().getId());
        entityManager.refresh(prev, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(prev.getIsCurrent())) {
            throw new IllegalStateException("Cannot revise non-current mapping revision: " + previousMappingId);
        }
        if (prev.getReviewStatus() == OkbEnums.ReviewStatus.SUPERSEDED) {
            throw new IllegalStateException("Cannot revise an already SUPERSEDED mapping: " + previousMappingId);
        }

        boolean isReconsider = prev.getReviewStatus() == OkbEnums.ReviewStatus.REJECTED
                || prev.getReviewStatus() == OkbEnums.ReviewStatus.WITHDRAWN;

        OkbSourceOccupation sourceOcc = sourceOccId != null
                ? sourceOccRepo.findById(sourceOccId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown source_occ_id: " + sourceOccId))
                : prev.getSourceOccupation();

        int nextRev = prev.getRevisionNumber() + 1;
        String prevStatus = prev.getReviewStatus().name();

        // Insert new revision first? No: deactivate previous first so active_approved_key clears cleanly,
        // then insert revision N+1 and link superseded_by_id inside the SAME transaction.
        prev.setIsCurrent(false);
        if (!isReconsider) {
            prev.setReviewStatus(OkbEnums.ReviewStatus.SUPERSEDED);
        }
        occMapRepo.saveAndFlush(prev);

        OkbOccupationMapping next = occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id(newId("omap"))
                .mappingKey(prev.getMappingKey())
                .revisionNumber(nextRev)
                .isCurrent(true)
                .career(prev.getCareer())
                .sourceOccupation(sourceOcc)
                .provider(prev.getProvider())
                .externalId(prev.getExternalId())
                .sourceVersion(sourceVersion != null ? sourceVersion : prev.getSourceVersion())
                .mappingType(mappingType != null ? mappingType : prev.getMappingType())
                .confidence(confidence != null ? confidence : prev.getConfidence())
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW)
                .rationale(rationale)
                .legacyMappingId(prev.getLegacyMappingId())
                .build());

        prev.setSupersededBy(next);
        occMapRepo.saveAndFlush(prev);

        String action = isReconsider ? "RECONSIDERED" : "SUPERSEDED";
        recordAudit("OKB_OCCUPATION_MAPPING", prev.getId(), action,
                actorId, prevStatus, prev.getReviewStatus().name(), rationale,
                "{\"superseded_by_id\":\"" + next.getId() + "\",\"next_revision\":" + nextRev + "}");
        recordAudit("OKB_OCCUPATION_MAPPING", next.getId(), "REVISION_CREATED",
                actorId, null, "PENDING_REVIEW", rationale,
                "{\"previous_id\":\"" + prev.getId() + "\",\"mapping_key\":\"" + next.getMappingKey() + "\"}");
        return next;
    }

    @Transactional
    public OkbSkillMapping approveSkillMapping(
            String mappingId,
            String reviewerId,
            String rationale,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence) {

        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");
        if (mappingType == null) throw new IllegalArgumentException("mappingType is required for approval");
        if (confidence == null) throw new IllegalArgumentException("confidence is required for approval");

        OkbSkillMapping mapping = skillMapRepo.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Skill mapping not found: " + mappingId));
        lockSkill(mapping.getSkill().getId());
        entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(mapping.getIsCurrent()) || mapping.getReviewStatus() != OkbEnums.ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only current PENDING_REVIEW skill mappings may be approved. Current status="
                    + mapping.getReviewStatus() + ", isCurrent=" + mapping.getIsCurrent());
        }

        skillMapRepo.findByMappingKeyAndIsCurrentTrueAndReviewStatus(mapping.getMappingKey(), OkbEnums.ReviewStatus.APPROVED)
                .ifPresent(active -> {
                    throw new IllegalStateException("An active APPROVED revision already exists for skill mapping_key="
                            + mapping.getMappingKey() + " (id=" + active.getId() + ")");
                });

        String prev = mapping.getReviewStatus().name();
        mapping.setReviewStatus(OkbEnums.ReviewStatus.APPROVED);
        mapping.setMappingType(mappingType);
        mapping.setConfidence(confidence);
        mapping.setRationale(rationale);
        mapping.setReviewedBy(reviewerId);
        mapping.setReviewedAt(LocalDateTime.now());
        OkbSkillMapping saved = skillMapRepo.saveAndFlush(mapping);

        recordAudit("OKB_SKILL_MAPPING", saved.getId(), "APPROVED",
                reviewerId, prev, "APPROVED", rationale, "{\"mapping_key\":\"" + saved.getMappingKey() + "\"}");
        return saved;
    }

    @Transactional
    public OkbSkillMapping rejectSkillMapping(String mappingId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");

        OkbSkillMapping mapping = skillMapRepo.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Skill mapping not found: " + mappingId));
        lockSkill(mapping.getSkill().getId());
        entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(mapping.getIsCurrent()) || mapping.getReviewStatus() != OkbEnums.ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only current PENDING_REVIEW skill mappings may be rejected. Current status="
                    + mapping.getReviewStatus());
        }
        String prev = mapping.getReviewStatus().name();
        mapping.setReviewStatus(OkbEnums.ReviewStatus.REJECTED);
        mapping.setRationale(rationale);
        mapping.setReviewedBy(reviewerId);
        mapping.setReviewedAt(LocalDateTime.now());
        OkbSkillMapping saved = skillMapRepo.saveAndFlush(mapping);

        recordAudit("OKB_SKILL_MAPPING", saved.getId(), "REJECTED",
                reviewerId, prev, "REJECTED", rationale, "{\"mapping_key\":\"" + saved.getMappingKey() + "\"}");
        return saved;
    }

    @Transactional
    public OkbSkillMapping withdrawSkillMapping(String mappingId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");

        OkbSkillMapping mapping = skillMapRepo.findById(mappingId)
                .orElseThrow(() -> new IllegalArgumentException("Skill mapping not found: " + mappingId));
        lockSkill(mapping.getSkill().getId());
        entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(mapping.getIsCurrent()) || mapping.getReviewStatus() != OkbEnums.ReviewStatus.APPROVED) {
            throw new IllegalStateException("Only current APPROVED skill mappings may be withdrawn. Current status="
                    + mapping.getReviewStatus());
        }
        String prev = mapping.getReviewStatus().name();
        mapping.setReviewStatus(OkbEnums.ReviewStatus.WITHDRAWN);
        mapping.setRationale(rationale);
        mapping.setReviewedBy(reviewerId);
        mapping.setReviewedAt(LocalDateTime.now());
        OkbSkillMapping saved = skillMapRepo.saveAndFlush(mapping);

        recordAudit("OKB_SKILL_MAPPING", saved.getId(), "WITHDRAWN",
                reviewerId, prev, "WITHDRAWN", rationale, "{\"mapping_key\":\"" + saved.getMappingKey() + "\"}");
        return saved;
    }

    @Transactional
    public OkbSkillMapping createNextSkillRevision(
            String previousMappingId,
            String sourceConceptId,
            String sourceVersion,
            OkbEnums.MappingType mappingType,
            OkbEnums.MappingConfidence confidence,
            String rationale,
            String actorId) {

        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");

        OkbSkillMapping prev = skillMapRepo.findById(previousMappingId)
                .orElseThrow(() -> new IllegalArgumentException("Previous skill mapping not found: " + previousMappingId));
        lockSkill(prev.getSkill().getId());
        entityManager.refresh(prev, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(prev.getIsCurrent())) {
            throw new IllegalStateException("Cannot revise non-current skill mapping revision: " + previousMappingId);
        }
        if (prev.getReviewStatus() == OkbEnums.ReviewStatus.SUPERSEDED) {
            throw new IllegalStateException("Cannot revise an already SUPERSEDED skill mapping: " + previousMappingId);
        }

        boolean isReconsider = prev.getReviewStatus() == OkbEnums.ReviewStatus.REJECTED
                || prev.getReviewStatus() == OkbEnums.ReviewStatus.WITHDRAWN;

        OkbSourceConcept sourceConcept = sourceConceptId != null
                ? sourceConceptRepo.findById(sourceConceptId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown source_concept_id: " + sourceConceptId))
                : prev.getSourceConcept();

        int nextRev = prev.getRevisionNumber() + 1;
        String prevStatus = prev.getReviewStatus().name();

        prev.setIsCurrent(false);
        if (!isReconsider) {
            prev.setReviewStatus(OkbEnums.ReviewStatus.SUPERSEDED);
        }
        skillMapRepo.saveAndFlush(prev);

        OkbSkillMapping next = skillMapRepo.saveAndFlush(OkbSkillMapping.builder()
                .id(newId("smap"))
                .mappingKey(prev.getMappingKey())
                .revisionNumber(nextRev)
                .isCurrent(true)
                .skill(prev.getSkill())
                .sourceConcept(sourceConcept)
                .provider(prev.getProvider())
                .externalId(prev.getExternalId())
                .sourceVersion(sourceVersion != null ? sourceVersion : prev.getSourceVersion())
                .mappingType(mappingType != null ? mappingType : prev.getMappingType())
                .confidence(confidence != null ? confidence : prev.getConfidence())
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW)
                .rationale(rationale)
                .build());

        prev.setSupersededBy(next);
        skillMapRepo.saveAndFlush(prev);

        String action = isReconsider ? "RECONSIDERED" : "SUPERSEDED";
        recordAudit("OKB_SKILL_MAPPING", prev.getId(), action,
                actorId, prevStatus, prev.getReviewStatus().name(), rationale,
                "{\"superseded_by_id\":\"" + next.getId() + "\",\"next_revision\":" + nextRev + "}");
        recordAudit("OKB_SKILL_MAPPING", next.getId(), "REVISION_CREATED",
                actorId, null, "PENDING_REVIEW", rationale,
                "{\"previous_id\":\"" + prev.getId() + "\",\"mapping_key\":\"" + next.getMappingKey() + "\"}");
        return next;
    }

    public List<OkbSkillMapping> getSkillMappingHistory(String mappingKey) {
        return skillMapRepo.findByMappingKeyOrderByRevisionNumberDesc(mappingKey);
    }

    public List<OkbOccupationMapping> getOccupationMappingHistory(String mappingKey) {
        return occMapRepo.findByMappingKeyOrderByRevisionNumberDesc(mappingKey);
    }

    public List<OkbCurationAuditEvent> getAuditHistory(String entityType, String entityId) {
        return auditRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId);
    }

    private void recordAudit(String entityType, String entityId, String actionType,
                             String actorId, String previousState, String newState,
                             String rationale, String metadataJson) {
        auditRepo.saveAndFlush(OkbCurationAuditEvent.builder()
                .id(newId("aud"))
                .entityType(entityType)
                .entityId(entityId)
                .actionType(actionType)
                .actorId(actorId)
                .previousState(previousState)
                .newState(newState)
                .rationale(rationale)
                .metadataJson(metadataJson)
                .build());
    }

    private Career lockCareer(String careerId) {
        Career career = entityManager.find(Career.class, careerId, LockModeType.PESSIMISTIC_WRITE);
        if (career == null) {
            throw new IllegalArgumentException("Career not found: " + careerId);
        }
        return career;
    }

    private Skill lockSkill(String skillId) {
        Skill skill = entityManager.find(Skill.class, skillId, LockModeType.PESSIMISTIC_WRITE);
        if (skill == null) {
            throw new IllegalArgumentException("Skill not found: " + skillId);
        }
        return skill;
    }

    private static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }

    private static void requireNonBlank(String val, String field) {
        if (val == null || val.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " is required and must not be blank");
        }
    }
}
