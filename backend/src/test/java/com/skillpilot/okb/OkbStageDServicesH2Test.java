package com.skillpilot.okb;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.okb.*;
import com.skillpilot.service.okb.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OkbStageDServicesH2Test {

    @Autowired private OkbLegacyMappingBackfillService backfillService;
    @Autowired private OkbMappingCurationService curationService;
    @Autowired private OkbCandidateGenerationService candidateService;
    @Autowired private CareerExternalMappingRepository legacyRepo;
    @Autowired private CareerRepository careerRepo;
    @Autowired private com.skillpilot.repository.SkillRepository skillRepo;
    @Autowired private OkbOccupationMappingRepository occMapRepo;
    @Autowired private OkbSkillMappingRepository skillMapRepo;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void canonicalMappingKeyUsesFullSha256AndFitsVarchar128() {
        String k1 = OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1252.00");
        String k2 = OkbMappingKey.forOccupation("SOFTWARE-ENGINEER", "onet", " 15-1252.00 ");
        assertThat(k1).isEqualTo(k2);
        assertThat(k1).doesNotStartWith("legacy:");
        assertThat(k1.length()).isLessThanOrEqualTo(128);
        // Full 64-char SHA-256 suffix
        assertThat(k1.substring(k1.lastIndexOf(':') + 1)).hasSize(64);

        // Distinct providers produce different keys
        assertThat(OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1252.00"))
                .isNotEqualTo(OkbMappingKey.forOccupation("software-engineer", "ESCO", "15-1252.00"));
        // Distinct external IDs produce different keys
        assertThat(OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1252.00"))
                .isNotEqualTo(OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1254.00"));
        // Unusually long career/skill ID still stays <= 128 AND keeps full 64-char SHA-256 for externalId
        String longKey = OkbMappingKey.forOccupation("x".repeat(120), "VERY_LONG_PROVIDER_NAME_EXCEEDING_16", "urn:esco:skill:abc-123");
        assertThat(longKey.length()).isLessThanOrEqualTo(128);
        assertThat(longKey.substring(longKey.lastIndexOf(':') + 1)).hasSize(64);

        // Distinct careers sharing the same external occupation MUST have distinct mapping keys
        String mleKey = OkbMappingKey.forOccupation("machine-learning-engineer", "ONET", "15-1221.00");
        String aiKey = OkbMappingKey.forOccupation("ai-solutions-engineer", "ONET", "15-1221.00");
        assertThat(mleKey).isNotEqualTo(aiKey);

        String sweKey = OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1252.00");
        String bedKey = OkbMappingKey.forOccupation("backend-developer", "ONET", "15-1252.00");
        assertThat(sweKey).isNotEqualTo(bedKey);
    }

    @Test
    void fullSkillMappingLifecycleAndAuditTrail() {
        String skillId = skillRepo.findAll().get(0).getId();
        String ext = "urn:esco:skill:" + UUID.randomUUID();
        String expectedKey = OkbMappingKey.forSkill(skillId, "ESCO", ext);
        assertThat(expectedKey).startsWith("skl:");
        assertThat(expectedKey.substring(expectedKey.lastIndexOf(':') + 1)).hasSize(64);

        // 1. Create pending
        OkbSkillMapping rev1 = curationService.createPendingSkillMapping(
                skillId, null, "ESCO", ext, "1.2.1",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.MEDIUM,
                "Initial skill candidate", "curator-1");
        assertThat(rev1.getMappingKey()).isEqualTo(expectedKey);
        assertThat(rev1.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);

        // 2. Mandatory reviewer/rationale validation
        assertThatThrownBy(() -> curationService.approveSkillMapping(
                rev1.getId(), "reviewer-1", "   ", OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> curationService.rejectSkillMapping(rev1.getId(), "", "missing reviewer"))
                .isInstanceOf(IllegalArgumentException.class);

        // 3. Approve rev1 & block invalid reject
        OkbSkillMapping app1 = curationService.approveSkillMapping(
                rev1.getId(), "reviewer-1", "Verified ESCO skill alignment",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH);
        assertThat(app1.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.APPROVED);
        assertThatThrownBy(() -> curationService.rejectSkillMapping(app1.getId(), "reviewer-1", "nope"))
                .isInstanceOf(IllegalStateException.class);

        // 4. Supersede approved rev1 -> rev1 inactive/SUPERSEDED, rev2 PENDING_REVIEW
        OkbSkillMapping rev2 = curationService.createNextSkillRevision(
                app1.getId(), null, "1.2.1",
                OkbEnums.MappingType.COMPOSITE, OkbEnums.MappingConfidence.MEDIUM,
                "Refined skill scope", "reviewer-1");
        assertThat(rev2.getRevisionNumber()).isEqualTo(2);
        OkbSkillMapping reloaded1 = skillMapRepo.findById(rev1.getId()).orElseThrow();
        assertThat(reloaded1.getIsCurrent()).isFalse();
        assertThat(reloaded1.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.SUPERSEDED);

        // 5. Reject rev2, reconsider -> rev3, approve rev3, withdraw rev3
        OkbSkillMapping rej2 = curationService.rejectSkillMapping(rev2.getId(), "reviewer-2", "Scope too broad");
        OkbSkillMapping rev3 = curationService.createNextSkillRevision(
                rej2.getId(), null, "1.2.1",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.MEDIUM,
                "Reconsidered after review", "reviewer-2");
        OkbSkillMapping app3 = curationService.approveSkillMapping(
                rev3.getId(), "reviewer-2", "Confirmed match",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH);
        OkbSkillMapping wd3 = curationService.withdrawSkillMapping(app3.getId(), "reviewer-2", "Deprecated skill");
        assertThat(wd3.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.WITHDRAWN);

        assertThat(curationService.getSkillMappingHistory(expectedKey)).hasSize(3);
        assertThat(curationService.getAuditHistory("OKB_SKILL_MAPPING", rev1.getId()))
                .extracting(OkbCurationAuditEvent::getActionType)
                .contains("CANDIDATE_CREATED", "APPROVED", "SUPERSEDED");
    }

    @Test
    void legacyBackfillDryRunLiveAndIdempotencyPreserveAll40LegacyRows() {
        // Ensure clean starting state for legacy-backfilled rows in shared H2 context
        // (OkbStageGBackfillH2Test runs on the same H2 DB and may execute first on Linux/CI)
        Integer existingLegacyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_occupation_mappings WHERE legacy_mapping_id IS NOT NULL", Integer.class);
        if (existingLegacyCount != null && existingLegacyCount > 0) {
            jdbcTemplate.update("DELETE FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'");
            jdbcTemplate.update("DELETE FROM okb_occupation_mappings WHERE legacy_mapping_id IS NOT NULL");
        }

        long legacyCountBefore = legacyRepo.count();
        assertThat(legacyCountBefore).isEqualTo(40L);

        // Dry run writes 0 rows
        OkbLegacyMappingBackfillService.BackfillReport dry = backfillService.runBackfill(true, "test-admin");
        assertThat(dry.getTotalLegacyRows()).isEqualTo(40);
        assertThat(dry.getEligibleCount()).isEqualTo(17);
        assertThat(dry.getExcludedCount()).isEqualTo(23);
        assertThat(dry.getExclusionReasons().get("RETIRED_ESCO_STUB")).isEqualTo(5);
        assertThat(dry.getExclusionReasons().get("SUPERSEDED_INCORRECT_ONET")).isEqualTo(2);
        assertThat(dry.getExclusionReasons().get("BLS_LABOUR_MARKET_SOC")).isEqualTo(16);
        assertThat(dry.getInsertedCount()).isZero();

        // Live run inserts 17 PENDING_REVIEW rows using canonical keys (0 auto-approvals)
        OkbLegacyMappingBackfillService.BackfillReport live = backfillService.runBackfill(false, "test-admin");
        assertThat(live.getInsertedCount()).isEqualTo(17);
        assertThat(live.getDuplicateIdentityCount()).isZero();

        Integer approved = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_occupation_mappings WHERE review_status = 'APPROVED' AND legacy_mapping_id IS NOT NULL",
                Integer.class);
        assertThat(approved).isZero();

        // Verify canonical key equivalence for software-engineer ONET 15-1252.00
        String expectedKey = OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1252.00");
        List<OkbOccupationMapping> sweHistory = curationService.getOccupationMappingHistory(expectedKey);
        assertThat(sweHistory).hasSize(1);
        assertThat(sweHistory.get(0).getLegacyMappingId()).isEqualTo("cem-swe-onet");
        assertThat(sweHistory.get(0).getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);

        // Second run is idempotent (0 new inserts)
        OkbLegacyMappingBackfillService.BackfillReport rerun = backfillService.runBackfill(false, "test-admin");
        assertThat(rerun.getInsertedCount()).isZero();
        assertThat(rerun.getAlreadyExistingCount()).isEqualTo(17);

        // Original legacy table untouched
        assertThat(legacyRepo.count()).isEqualTo(40L);
    }

    @Test
    void fullRevisionLifecycleValidationsAndAuditTrail() {
        String ext = "99-" + UUID.randomUUID().toString().substring(0, 6);
        OkbOccupationMapping rev1 = curationService.createPendingOccupationMapping(
                "data-scientist", null, "TEST_PROV", ext, "1.0",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.MEDIUM,
                "Initial candidate", null, "curator-1");
        assertThat(rev1.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);

        // Approval requires non-blank rationale
        assertThatThrownBy(() -> curationService.approveOccupationMapping(
                rev1.getId(), "reviewer-1", "   ", OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH))
                .isInstanceOf(IllegalArgumentException.class);

        // Approve rev1
        OkbOccupationMapping approved = curationService.approveOccupationMapping(
                rev1.getId(), "reviewer-1", "Verified scope match",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH);
        assertThat(approved.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.APPROVED);

        // Cannot reject an already APPROVED mapping
        assertThatThrownBy(() -> curationService.rejectOccupationMapping(approved.getId(), "reviewer-1", "nope"))
                .isInstanceOf(IllegalStateException.class);

        // Supersede APPROVED rev1 -> rev1 becomes SUPERSEDED & is_current=false, rev2 starts PENDING_REVIEW
        OkbOccupationMapping rev2 = curationService.createNextOccupationRevision(
                approved.getId(), null, "1.1",
                OkbEnums.MappingType.COMPOSITE, OkbEnums.MappingConfidence.MEDIUM,
                "New release evidence requires re-review", "reviewer-1");
        assertThat(rev2.getRevisionNumber()).isEqualTo(2);
        assertThat(rev2.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);

        OkbOccupationMapping reloadedRev1 = occMapRepo.findById(rev1.getId()).orElseThrow();
        assertThat(reloadedRev1.getIsCurrent()).isFalse();
        assertThat(reloadedRev1.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.SUPERSEDED);
        assertThat(reloadedRev1.getSupersededBy().getId()).isEqualTo(rev2.getId());

        // Reject rev2, then reconsider -> rev3 PENDING_REVIEW preserving rev2 as REJECTED
        OkbOccupationMapping rej2 = curationService.rejectOccupationMapping(rev2.getId(), "reviewer-2", "Insufficient evidence");
        assertThat(rej2.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.REJECTED);

        OkbOccupationMapping rev3 = curationService.createNextOccupationRevision(
                rej2.getId(), null, "1.2",
                OkbEnums.MappingType.COMPOSITE, OkbEnums.MappingConfidence.MEDIUM,
                "Reconsidering with new skill evidence", "reviewer-2");
        assertThat(rev3.getRevisionNumber()).isEqualTo(3);
        assertThat(rev3.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);

        // Approve rev3, then withdraw it
        OkbOccupationMapping app3 = curationService.approveOccupationMapping(
                rev3.getId(), "reviewer-2", "Approved after review",
                OkbEnums.MappingType.COMPOSITE, OkbEnums.MappingConfidence.HIGH);
        OkbOccupationMapping wd3 = curationService.withdrawOccupationMapping(app3.getId(), "reviewer-2", "Scope changed");
        assertThat(wd3.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.WITHDRAWN);

        // Audit trail captured every transition
        assertThat(curationService.getAuditHistory("OKB_OCCUPATION_MAPPING", rev1.getId()))
                .extracting(OkbCurationAuditEvent::getActionType)
                .contains("CANDIDATE_CREATED", "APPROVED", "SUPERSEDED");
        assertThat(curationService.getOccupationMappingHistory(rev1.getMappingKey())).hasSize(3);
    }

    @Test
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    void candidateGenerationPreventsFalsePositivesAndSeparatesPrimaryVsExtendedScope() {
        Career uiux = careerRepo.findById("ui-ux-designer").orElseThrow();
        Career bi = careerRepo.findById("bi-analyst").orElseThrow();
        Career mle = careerRepo.findById("machine-learning-engineer").orElseThrow();
        Career ai = careerRepo.findById("ai-solutions-engineer").orElseThrow();

        List<OkbSourceOccupation> pool = List.of(
                OkbSourceOccupation.builder().id("s1").externalId("urn:esco:telco").preferredLabel("telecommunications manager")
                        .classificationCode("1330").description("Manages building telecom guide and equipment").build(),
                OkbSourceOccupation.builder().id("s2").externalId("urn:esco:ui").preferredLabel("user interface designer")
                        .classificationCode("2166").description("Designs digital user interface and UX prototypes").build(),
                OkbSourceOccupation.builder().id("s3").externalId("urn:esco:bi").preferredLabel("business intelligence analyst")
                        .classificationCode("2421").description("Analyses enterprise business intelligence metrics").build(),
                OkbSourceOccupation.builder().id("s4").externalId("urn:esco:ai").preferredLabel("artificial intelligence engineer")
                        .classificationCode("2511").description("Builds machine learning and AI solutions").build()
        );

        // 1. ui-ux-designer MUST NOT match telecommunications manager (no "ui" substring collision!)
        var uiPrimary = candidateService.generateCandidates(uiux, "ESCO", pool, false, 10);
        assertThat(uiPrimary).extracting(OkbCandidateGenerationService.CandidateEvidence::getPreferredLabel)
                .doesNotContain("telecommunications manager");

        // With extended scope enabled, finds user interface designer tagged EXTENDED_ADJACENT
        var uiExtended = candidateService.generateCandidates(uiux, "ESCO", pool, true, 10);
        assertThat(uiExtended).anySatisfy(c -> {
            assertThat(c.getPreferredLabel()).isEqualTo("user interface designer");
            assertThat(c.getScopeTier()).isEqualTo(OkbCandidateGenerationService.ScopeTier.EXTENDED_ADJACENT);
        });

        // 2. bi-analyst discovers extended-scope 2421 candidate
        var biExt = candidateService.generateCandidates(bi, "ESCO", pool, true, 10);
        assertThat(biExt).anySatisfy(c -> {
            assertThat(c.getClassificationCode()).isEqualTo("2421");
            assertThat(c.getScopeTier()).isEqualTo(OkbCandidateGenerationService.ScopeTier.EXTENDED_ADJACENT);
        });

        // 3. MLE & AI Solutions Engineer keep distinct canonical keys for shared external occupation
        var mleCands = candidateService.generateCandidates(mle, "ESCO", pool, false, 10);
        var aiCands = candidateService.generateCandidates(ai, "ESCO", pool, false, 10);
        assertThat(mleCands).isNotEmpty();
        assertThat(aiCands).isNotEmpty();
        assertThat(mleCands.get(0).getCanonicalMappingKey()).isNotEqualTo(aiCands.get(0).getCanonicalMappingKey());

        // 4. O*NET residual catch-all excluded
        assertThat(OkbCandidateGenerationService.classifyScopeTier("ONET", "15-1299.00"))
                .isEqualTo(OkbCandidateGenerationService.ScopeTier.OUT_OF_SCOPE);
        assertThat(OkbCandidateGenerationService.classifyScopeTier("ONET", "15-2099.00"))
                .isEqualTo(OkbCandidateGenerationService.ScopeTier.OUT_OF_SCOPE);
    }
}
