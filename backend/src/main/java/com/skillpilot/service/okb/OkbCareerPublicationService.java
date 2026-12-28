package com.skillpilot.service.okb;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.Career;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.okb.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 2 Stage E.3: Controlled career publication lifecycle service (V40 Option B).
 *
 * Lifecycle: DRAFT -> PENDING_REVIEW -> APPROVED -> PUBLISHED -> WITHDRAWN / SUPERSEDED.
 * - Requires at least one current APPROVED occupation mapping and an active APPROVED
 *   career_riasec_profiles revision before submission, approval, and publication.
 * - Publishing freezes a deterministic snapshot JSON + SHA-256 directly on
 *   okb_career_publications and atomically supersedes any prior PUBLISHED revision.
 * - Serializes concurrent attempts with pessimistic write lock + refresh + V39 unique
 *   generated column active_published_career.
 */
@Service
@RequiredArgsConstructor
public class OkbCareerPublicationService {

    private final OkbCareerPublicationRepository publicationRepo;
    private final OkbOccupationMappingRepository occMapRepo;
    private final CareerRiasecProfileRepository riasecRepo;
    private final OkbCurationAuditEventRepository auditRepo;
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public OkbCareerPublication createDraft(String careerId, String actorId, String rationale) {
        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");
        Career career = lockCareer(careerId);

        List<OkbCareerPublication> all = publicationRepo.findByCareerIdOrderByRevisionNumberDesc(careerId);
        int nextRev = all.isEmpty() ? 1 : all.get(0).getRevisionNumber() + 1;

        OkbCareerPublication draft = publicationRepo.saveAndFlush(OkbCareerPublication.builder()
                .id(newId("pub"))
                .career(career)
                .revisionNumber(nextRev)
                .publicationStatus(OkbEnums.PublicationStatus.DRAFT)
                .isCurrentPublished(false)
                .actorId(actorId)
                .rationale(rationale)
                .build());

        recordAudit(draft.getId(), "DRAFT_CREATED", actorId, null, "DRAFT", rationale, null);
        return draft;
    }

    @Transactional
    public OkbCareerPublication submitForReview(String publicationId, String actorId, String rationale) {
        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");

        OkbCareerPublication pub = publicationRepo.findById(publicationId)
                .orElseThrow(() -> new IllegalArgumentException("Publication not found: " + publicationId));
        lockCareer(pub.getCareer().getId());
        entityManager.refresh(pub, LockModeType.PESSIMISTIC_WRITE);

        if (pub.getPublicationStatus() != OkbEnums.PublicationStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT publications may be submitted for review.");
        }
        // Hard eligibility gate
        validateEligibility(pub.getCareer().getId());

        pub.setPublicationStatus(OkbEnums.PublicationStatus.PENDING_REVIEW);
        pub.setActorId(actorId);
        pub.setRationale(rationale);
        OkbCareerPublication saved = publicationRepo.saveAndFlush(pub);
        recordAudit(saved.getId(), "SUBMITTED_FOR_REVIEW", actorId, "DRAFT", "PENDING_REVIEW", rationale, null);
        return saved;
    }

    @Transactional
    public OkbCareerPublication approvePublication(String publicationId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");

        OkbCareerPublication pub = publicationRepo.findById(publicationId)
                .orElseThrow(() -> new IllegalArgumentException("Publication not found: " + publicationId));
        lockCareer(pub.getCareer().getId());
        entityManager.refresh(pub, LockModeType.PESSIMISTIC_WRITE);

        if (pub.getPublicationStatus() != OkbEnums.PublicationStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only PENDING_REVIEW publications may be approved.");
        }
        // Re-validate eligibility under lock
        validateEligibility(pub.getCareer().getId());

        pub.setPublicationStatus(OkbEnums.PublicationStatus.APPROVED);
        pub.setActorId(reviewerId);
        pub.setRationale(rationale);
        OkbCareerPublication saved = publicationRepo.saveAndFlush(pub);
        recordAudit(saved.getId(), "APPROVED", reviewerId, "PENDING_REVIEW", "APPROVED", rationale, null);
        return saved;
    }

    @Transactional
    public OkbCareerPublication publish(String publicationId, String actorId, String rationale) {
        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");

        OkbCareerPublication pub = publicationRepo.findById(publicationId)
                .orElseThrow(() -> new IllegalArgumentException("Publication not found: " + publicationId));
        String careerId = pub.getCareer().getId();
        lockCareer(careerId);
        entityManager.refresh(pub, LockModeType.PESSIMISTIC_WRITE);

        if (pub.getPublicationStatus() != OkbEnums.PublicationStatus.APPROVED) {
            throw new IllegalStateException("Only APPROVED publications may be published. Current=" + pub.getPublicationStatus());
        }

        // Re-validate and freeze immutable snapshot
        EligibilityBundle bundle = validateEligibility(careerId);
        String snapshotJson = buildDeterministicSnapshotJson(careerId, pub.getRevisionNumber(), bundle);
        String snapshotSha = sha256Hex(snapshotJson);

        // Atomically supersede any previous currently PUBLISHED revision
        publicationRepo.findByCareerIdAndPublicationStatusAndIsCurrentPublishedTrue(
                        careerId, OkbEnums.PublicationStatus.PUBLISHED)
                .ifPresent(prev -> {
                    prev.setPublicationStatus(OkbEnums.PublicationStatus.SUPERSEDED);
                    prev.setIsCurrentPublished(false);
                    prev.setSupersededBy(pub);
                    publicationRepo.saveAndFlush(prev);
                    recordAudit(prev.getId(), "SUPERSEDED", actorId, "PUBLISHED", "SUPERSEDED", rationale,
                            "{\"superseded_by_id\":\"" + pub.getId() + "\"}");
                });

        pub.setRiasecProfile(bundle.riasecProfile());
        pub.setSnapshotJson(snapshotJson);
        pub.setSnapshotSha256(snapshotSha);
        pub.setPublicationStatus(OkbEnums.PublicationStatus.PUBLISHED);
        pub.setIsCurrentPublished(true);
        pub.setPublishedAt(LocalDateTime.now());
        pub.setActorId(actorId);
        pub.setRationale(rationale);
        OkbCareerPublication saved = publicationRepo.saveAndFlush(pub);

        recordAudit(saved.getId(), "PUBLISHED", actorId, "APPROVED", "PUBLISHED", rationale,
                "{\"snapshot_sha256\":\"" + snapshotSha + "\",\"riasec_profile_id\":\"" + bundle.riasecProfile().getId() + "\"}");
        return saved;
    }

    @Transactional
    public OkbCareerPublication withdraw(String publicationId, String actorId, String rationale) {
        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");

        OkbCareerPublication pub = publicationRepo.findById(publicationId)
                .orElseThrow(() -> new IllegalArgumentException("Publication not found: " + publicationId));
        lockCareer(pub.getCareer().getId());
        entityManager.refresh(pub, LockModeType.PESSIMISTIC_WRITE);

        if (pub.getPublicationStatus() != OkbEnums.PublicationStatus.PUBLISHED) {
            throw new IllegalStateException("Only PUBLISHED publications may be withdrawn.");
        }
        pub.setPublicationStatus(OkbEnums.PublicationStatus.WITHDRAWN);
        pub.setIsCurrentPublished(false);
        pub.setWithdrawnAt(LocalDateTime.now());
        pub.setActorId(actorId);
        pub.setRationale(rationale);
        OkbCareerPublication saved = publicationRepo.saveAndFlush(pub);

        recordAudit(saved.getId(), "WITHDRAWN", actorId, "PUBLISHED", "WITHDRAWN", rationale, null);
        return saved;
    }

    private record EligibilityBundle(List<OkbOccupationMapping> approvedMappings, CareerRiasecProfile riasecProfile) {}

    private EligibilityBundle validateEligibility(String careerId) {
        List<OkbOccupationMapping> approvedMappings = occMapRepo.findByCareerIdAndIsCurrentTrue(careerId).stream()
                .filter(m -> m.getReviewStatus() == OkbEnums.ReviewStatus.APPROVED)
                .sorted(Comparator.comparing(OkbOccupationMapping::getMappingKey))
                .toList();
        if (approvedMappings.isEmpty()) {
            throw new IllegalStateException("Publication gate failed: career '" + careerId
                    + "' has zero current APPROVED occupation mappings.");
        }
        CareerRiasecProfile riasec = riasecRepo.findByCareerIdAndIsCurrentTrueAndReviewStatus(
                        careerId, OkbEnums.ReviewStatus.APPROVED)
                .orElseThrow(() -> new IllegalStateException("Publication gate failed: career '" + careerId
                        + "' has no active APPROVED career_riasec_profiles revision."));
        return new EligibilityBundle(approvedMappings, riasec);
    }

    private String buildDeterministicSnapshotJson(String careerId, int revisionNumber, EligibilityBundle bundle) {
        Map<String, Object> snap = new TreeMap<>();
        snap.put("career_id", careerId);
        snap.put("publication_revision", revisionNumber);
        snap.put("riasec_profile_id", bundle.riasecProfile().getId());
        snap.put("riasec_derivation_method", bundle.riasecProfile().getDerivationMethod().name());
        snap.put("riasec_vector", List.of(
                bundle.riasecProfile().getRScore().toPlainString(),
                bundle.riasecProfile().getIScore().toPlainString(),
                bundle.riasecProfile().getAScore().toPlainString(),
                bundle.riasecProfile().getSScore().toPlainString(),
                bundle.riasecProfile().getEScore().toPlainString(),
                bundle.riasecProfile().getCScore().toPlainString()
        ));
        List<Map<String, Object>> mappings = new ArrayList<>();
        for (OkbOccupationMapping m : bundle.approvedMappings()) {
            Map<String, Object> entry = new TreeMap<>();
            entry.put("external_id", m.getExternalId());
            entry.put("mapping_id", m.getId());
            entry.put("mapping_key", m.getMappingKey());
            entry.put("mapping_type", m.getMappingType().name());
            entry.put("provider", m.getProvider());
            entry.put("revision_number", m.getRevisionNumber());
            entry.put("source_version", m.getSourceVersion() != null ? m.getSourceVersion() : "");
            mappings.add(entry);
        }
        snap.put("approved_mappings", mappings);
        try {
            return objectMapper.writeValueAsString(snap);
        } catch (Exception e) {
            throw new IllegalStateException("Failed serializing publication snapshot", e);
        }
    }

    private Career lockCareer(String careerId) {
        Career c = entityManager.find(Career.class, careerId, LockModeType.PESSIMISTIC_WRITE);
        if (c == null) throw new IllegalArgumentException("Career not found: " + careerId);
        return c;
    }

    private void recordAudit(String entityId, String action, String actor, String prev, String next, String rationale, String meta) {
        auditRepo.saveAndFlush(OkbCurationAuditEvent.builder()
                .id(newId("aud"))
                .entityType("OKB_CAREER_PUBLICATION")
                .entityId(entityId)
                .actionType(action)
                .actorId(actor)
                .previousState(prev)
                .newState(next)
                .rationale(rationale)
                .metadataJson(meta)
                .build());
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8))).toUpperCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
    }

    private static void requireNonBlank(String v, String name) {
        if (v == null || v.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " is required and must not be blank");
        }
    }
}
