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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 2 Stage E.2: Curated career RIASEC profile lifecycle service.
 *
 * - Source RIASEC vectors in okb_source_riasec_profiles remain immutable and verbatim.
 * - Never silently averages multiple source vectors.
 * - EXPERT_CURATED_COMPOSITE requires explicit contributing source profile IDs,
 *   documented weights summing to 1.00 (tolerance 0.001), and curator rationale.
 * - Enforces pessimistic locking + refresh before state checks alongside V39 unique
 *   generated column active_approved_career.
 */
@Service
@RequiredArgsConstructor
public class OkbRiasecCurationService {

    private static final BigDecimal WEIGHT_SUM_TOLERANCE = new BigDecimal("0.001");

    private final CareerRiasecProfileRepository riasecRepo;
    private final OkbSourceRiasecProfileRepository sourceRiasecRepo;
    private final OkbCurationAuditEventRepository auditRepo;
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    public record WeightedSourceRef(String sourceRiasecProfileId, BigDecimal weight) {}

    @Transactional
    public CareerRiasecProfile createFromDirectOrPrimarySource(
            String careerId,
            String sourceRiasecProfileId,
            OkbEnums.RiasecDerivationMethod method,
            String rationale,
            String actorId) {

        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");
        if (method != OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE
                && method != OkbEnums.RiasecDerivationMethod.SINGLE_PRIMARY_DESIGNATED) {
            throw new IllegalArgumentException("Expected DIRECT_SOURCE or SINGLE_PRIMARY_DESIGNATED, got " + method);
        }

        Career career = lockCareer(careerId);
        OkbSourceRiasecProfile src = sourceRiasecRepo.findById(sourceRiasecProfileId)
                .orElseThrow(() -> new IllegalArgumentException("Source RIASEC profile not found: " + sourceRiasecProfileId));

        // Preserve NULL distinction: curated profile requires all 6 dimensions present
        requireAllDimensions(src);

        int nextRev = nextRevisionNumber(careerId);
        String refsJson = toJson(List.of(Map.of(
                "source_riasec_profile_id", src.getId(),
                "source_occ_id", src.getSourceOccupation().getId(),
                "weight", "1.00",
                "original_scale", src.getScaleName() != null ? src.getScaleName() : "Occupational Interests"
        )));

        CareerRiasecProfile saved = riasecRepo.saveAndFlush(CareerRiasecProfile.builder()
                .id(newId("crp"))
                .career(career)
                .revisionNumber(nextRev)
                .isCurrent(true)
                .rScore(src.getRScore())
                .iScore(src.getIScore())
                .aScore(src.getAScore())
                .sScore(src.getSScore())
                .eScore(src.getEScore())
                .cScore(src.getCScore())
                .derivationMethod(method)
                .sourceRiasecRefsJson(refsJson)
                .curatorRationale(rationale)
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW)
                .build());

        recordAudit(saved.getId(), "CREATED", actorId, null, "PENDING_REVIEW", rationale,
                "{\"derivation_method\":\"" + method.name() + "\",\"source_riasec_profile_id\":\"" + src.getId() + "\"}");
        return saved;
    }

    @Transactional
    public CareerRiasecProfile createCompositeProfile(
            String careerId,
            List<WeightedSourceRef> weightedSources,
            String rationale,
            String actorId) {

        requireNonBlank(actorId, "actorId");
        requireNonBlank(rationale, "rationale");
        if (weightedSources == null || weightedSources.size() < 2) {
            throw new IllegalArgumentException("EXPERT_CURATED_COMPOSITE requires at least 2 explicit source profiles.");
        }

        BigDecimal weightSum = BigDecimal.ZERO;
        Set<String> seenIds = new HashSet<>();
        List<OkbSourceRiasecProfile> sources = new ArrayList<>();
        for (WeightedSourceRef ref : weightedSources) {
            if (ref.weight() == null || ref.weight().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Every composite weight must be > 0.");
            }
            if (!seenIds.add(ref.sourceRiasecProfileId())) {
                throw new IllegalArgumentException("Duplicate source RIASEC profile in composite: " + ref.sourceRiasecProfileId());
            }
            OkbSourceRiasecProfile src = sourceRiasecRepo.findById(ref.sourceRiasecProfileId())
                    .orElseThrow(() -> new IllegalArgumentException("Source RIASEC profile not found: " + ref.sourceRiasecProfileId()));
            requireAllDimensions(src);
            sources.add(src);
            weightSum = weightSum.add(ref.weight());
        }
        if (weightSum.subtract(BigDecimal.ONE).abs().compareTo(WEIGHT_SUM_TOLERANCE) > 0) {
            throw new IllegalArgumentException("Composite weights must sum to 1.00 (got " + weightSum + ").");
        }

        Career career = lockCareer(careerId);
        BigDecimal r = BigDecimal.ZERO, i = BigDecimal.ZERO, a = BigDecimal.ZERO;
        BigDecimal s = BigDecimal.ZERO, e = BigDecimal.ZERO, c = BigDecimal.ZERO;
        List<Map<String, Object>> refs = new ArrayList<>();

        for (int idx = 0; idx < sources.size(); idx++) {
            OkbSourceRiasecProfile src = sources.get(idx);
            BigDecimal w = weightedSources.get(idx).weight();
            r = r.add(src.getRScore().multiply(w));
            i = i.add(src.getIScore().multiply(w));
            a = a.add(src.getAScore().multiply(w));
            s = s.add(src.getSScore().multiply(w));
            e = e.add(src.getEScore().multiply(w));
            c = c.add(src.getCScore().multiply(w));

            Map<String, Object> refMap = new LinkedHashMap<>();
            refMap.put("source_riasec_profile_id", src.getId());
            refMap.put("source_occ_id", src.getSourceOccupation().getId());
            refMap.put("weight", w.toPlainString());
            refMap.put("verbatim_r", src.getRScore().toPlainString());
            refMap.put("verbatim_i", src.getIScore().toPlainString());
            refMap.put("verbatim_a", src.getAScore().toPlainString());
            refMap.put("verbatim_s", src.getSScore().toPlainString());
            refMap.put("verbatim_e", src.getEScore().toPlainString());
            refMap.put("verbatim_c", src.getCScore().toPlainString());
            refs.add(refMap);
        }

        CareerRiasecProfile saved = riasecRepo.saveAndFlush(CareerRiasecProfile.builder()
                .id(newId("crp"))
                .career(career)
                .revisionNumber(nextRevisionNumber(careerId))
                .isCurrent(true)
                .rScore(r.setScale(2, RoundingMode.HALF_UP))
                .iScore(i.setScale(2, RoundingMode.HALF_UP))
                .aScore(a.setScale(2, RoundingMode.HALF_UP))
                .sScore(s.setScale(2, RoundingMode.HALF_UP))
                .eScore(e.setScale(2, RoundingMode.HALF_UP))
                .cScore(c.setScale(2, RoundingMode.HALF_UP))
                .derivationMethod(OkbEnums.RiasecDerivationMethod.EXPERT_CURATED_COMPOSITE)
                .sourceRiasecRefsJson(toJson(refs))
                .curatorRationale(rationale)
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW)
                .build());

        recordAudit(saved.getId(), "CREATED", actorId, null, "PENDING_REVIEW", rationale,
                "{\"derivation_method\":\"EXPERT_CURATED_COMPOSITE\",\"source_count\":" + sources.size() + "}");
        return saved;
    }

    @Transactional
    public CareerRiasecProfile approveProfile(String profileId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");

        CareerRiasecProfile profile = riasecRepo.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("RIASEC profile not found: " + profileId));
        lockCareer(profile.getCareer().getId());
        entityManager.refresh(profile, LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(profile.getIsCurrent()) || profile.getReviewStatus() != OkbEnums.ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only current PENDING_REVIEW RIASEC profiles may be approved.");
        }

        // Supersede any existing active APPROVED profile for this career atomically
        riasecRepo.findByCareerIdAndIsCurrentTrueAndReviewStatus(profile.getCareer().getId(), OkbEnums.ReviewStatus.APPROVED)
                .ifPresent(existing -> {
                    existing.setIsCurrent(false);
                    existing.setReviewStatus(OkbEnums.ReviewStatus.SUPERSEDED);
                    riasecRepo.saveAndFlush(existing);
                    recordAudit(existing.getId(), "SUPERSEDED", reviewerId, "APPROVED", "SUPERSEDED", rationale,
                            "{\"superseded_by_id\":\"" + profile.getId() + "\"}");
                });

        profile.setReviewStatus(OkbEnums.ReviewStatus.APPROVED);
        profile.setApprovedBy(reviewerId);
        profile.setApprovedAt(LocalDateTime.now());
        CareerRiasecProfile saved = riasecRepo.saveAndFlush(profile);

        recordAudit(saved.getId(), "APPROVED", reviewerId, "PENDING_REVIEW", "APPROVED", rationale, null);
        return saved;
    }

    @Transactional
    public CareerRiasecProfile rejectProfile(String profileId, String reviewerId, String rationale) {
        requireNonBlank(reviewerId, "reviewerId");
        requireNonBlank(rationale, "rationale");
        CareerRiasecProfile profile = riasecRepo.findById(profileId)
                .orElseThrow(() -> new IllegalArgumentException("RIASEC profile not found: " + profileId));
        lockCareer(profile.getCareer().getId());
        entityManager.refresh(profile, LockModeType.PESSIMISTIC_WRITE);

        if (profile.getReviewStatus() != OkbEnums.ReviewStatus.PENDING_REVIEW) {
            throw new IllegalStateException("Only PENDING_REVIEW profiles may be rejected.");
        }
        profile.setReviewStatus(OkbEnums.ReviewStatus.REJECTED);
        profile.setApprovedBy(reviewerId);
        profile.setApprovedAt(LocalDateTime.now());
        profile.setCuratorRationale(rationale);
        CareerRiasecProfile saved = riasecRepo.saveAndFlush(profile);
        recordAudit(saved.getId(), "REJECTED", reviewerId, "PENDING_REVIEW", "REJECTED", rationale, null);
        return saved;
    }

    private int nextRevisionNumber(String careerId) {
        List<CareerRiasecProfile> all = riasecRepo.findByCareerIdOrderByRevisionNumberDesc(careerId);
        return all.isEmpty() ? 1 : all.get(0).getRevisionNumber() + 1;
    }

    private void requireAllDimensions(OkbSourceRiasecProfile s) {
        if (s.getRScore() == null || s.getIScore() == null || s.getAScore() == null
                || s.getSScore() == null || s.getEScore() == null || s.getCScore() == null) {
            throw new IllegalArgumentException("Source RIASEC profile " + s.getId()
                    + " has missing (NULL) dimension(s); NULL values are never coerced to zero.");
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
                .entityType("CAREER_RIASEC_PROFILE")
                .entityId(entityId)
                .actionType(action)
                .actorId(actor)
                .previousState(prev)
                .newState(next)
                .rationale(rationale)
                .metadataJson(meta)
                .build());
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("Failed serializing RIASEC refs", e);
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
