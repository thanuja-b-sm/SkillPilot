package com.skillpilot.okb;

import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.okb.*;
import com.skillpilot.service.okb.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OkbStageEServicesH2Test {

    @Autowired private OkbDatasetReleaseRepository releaseRepo;
    @Autowired private OkbRawSourceRecordRepository rawRepo;
    @Autowired private OkbSourceOccupationRepository sourceOccRepo;
    @Autowired private OkbSourceRiasecProfileRepository sourceRiasecRepo;
    @Autowired private OkbMappingCurationService mappingService;
    @Autowired private OkbRiasecCurationService riasecService;
    @Autowired private OkbCareerPublicationService publicationService;
    @Autowired private OkbPublishedKnowledgeQueryService queryService;
    @Autowired private OkbCareerPublicationRepository publicationRepo;
    @Autowired private OkbCurationAuditEventRepository auditRepo;

    private OkbSourceRiasecProfile seedSourceRiasec(String suffix, String ext, BigDecimal r, BigDecimal i, BigDecimal a, BigDecimal s, BigDecimal e, BigDecimal c) {
        String sha = (suffix + "0".repeat(64)).substring(0, 64);
        OkbDatasetRelease rel = releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("erel-" + suffix).provider("ONET").version("31.1-" + suffix).sha256Checksum(sha)
                .releaseDate(LocalDate.of(2026, 2, 1)).importStatus(OkbEnums.ReleaseImportStatus.COMPLETED).build());
        OkbRawSourceRecord raw = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("eraw-" + suffix).release(rel).sourceFile("cit.csv").sourceRowNumber(1)
                .entityKind("RIASEC_PROFILE").externalId(ext).payloadSha256(sha).rawPayloadJson("{}").build());
        OkbSourceOccupation occ = sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("eocc-" + suffix).release(rel).externalId(ext).canonicalRawRecord(raw)
                .preferredLabel("Occ " + ext).classificationCode(ext).build());
        return sourceRiasecRepo.saveAndFlush(OkbSourceRiasecProfile.builder()
                .id("esrp-" + suffix).release(rel).sourceOccupation(occ)
                .rScore(r).iScore(i).aScore(a).sScore(s).eScore(e).cScore(c)
                .scaleName("Occupational Interests").dateUpdated("02/2026").sourceRawRecord(raw).build());
    }

    @Test
    void riasecCompositeValidationsNullPreservationAndFullPublicationLifecycle() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        String careerId = "data-analyst";

        OkbSourceRiasecProfile pBi = seedSourceRiasec("a" + s, "15-2051.01",
                new BigDecimal("1.24"), new BigDecimal("5.41"), new BigDecimal("1.93"),
                new BigDecimal("1.85"), new BigDecimal("4.42"), new BigDecimal("5.79"));
        OkbSourceRiasecProfile pStat = seedSourceRiasec("b" + s, "15-2041.00",
                new BigDecimal("2.14"), new BigDecimal("6.58"), new BigDecimal("1.77"),
                new BigDecimal("1.71"), new BigDecimal("1.82"), new BigDecimal("6.03"));
        OkbSourceRiasecProfile pNull = seedSourceRiasec("c" + s, "15-9999.00",
                null, new BigDecimal("5.00"), new BigDecimal("2.00"),
                new BigDecimal("2.00"), new BigDecimal("2.00"), new BigDecimal("5.00"));

        // 1. NULL source dimension rejected (never coerced to zero)
        assertThatThrownBy(() -> riasecService.createFromDirectOrPrimarySource(
                careerId, pNull.getId(), OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE, "bad", "curator"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NULL");

        // 2. Composite weights != 1.00 rejected
        assertThatThrownBy(() -> riasecService.createCompositeProfile(
                careerId,
                List.of(new OkbRiasecCurationService.WeightedSourceRef(pBi.getId(), new BigDecimal("0.60")),
                        new OkbRiasecCurationService.WeightedSourceRef(pStat.getId(), new BigDecimal("0.60"))),
                "bad sum", "curator"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1.00");

        // 3. Publication hard gate rejects draft submission when no approved mapping or RIASEC exists
        OkbCareerPublication draft1 = publicationService.createDraft(careerId, "curator", "Initial draft");
        assertThatThrownBy(() -> publicationService.submitForReview(draft1.getId(), "curator", "try submit"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(queryService.findCurrentPublished(careerId)).isEmpty();

        // 4. Approve occupation mapping + composite RIASEC profile
        OkbOccupationMapping map1 = mappingService.createPendingOccupationMapping(
                careerId, null, "ONET", "15-stagee-" + s, "31.1",
                OkbEnums.MappingType.ONE_TO_MANY, OkbEnums.MappingConfidence.MEDIUM, "BI ref", null, "curator");
        mappingService.approveOccupationMapping(map1.getId(), "reviewer", "Approved BI ref",
                OkbEnums.MappingType.ONE_TO_MANY, OkbEnums.MappingConfidence.HIGH);

        CareerRiasecProfile comp = riasecService.createCompositeProfile(
                careerId,
                List.of(new OkbRiasecCurationService.WeightedSourceRef(pBi.getId(), new BigDecimal("0.70")),
                        new OkbRiasecCurationService.WeightedSourceRef(pStat.getId(), new BigDecimal("0.30"))),
                "70% BI Analyst / 30% Statistician per expert panel", "curator");
        assertThat(comp.getEScore()).isEqualByComparingTo("3.64"); // 0.7*4.42 + 0.3*1.82 = 3.64
        riasecService.approveProfile(comp.getId(), "lead-reviewer", "Composite validated");

        // 5. Complete lifecycle: DRAFT -> PENDING_REVIEW -> APPROVED -> PUBLISHED
        publicationService.submitForReview(draft1.getId(), "curator", "Ready for review");
        publicationService.approvePublication(draft1.getId(), "lead-reviewer", "Approved v1");
        OkbCareerPublication pub1 = publicationService.publish(draft1.getId(), "publisher", "Publish v1");

        assertThat(pub1.getPublicationStatus()).isEqualTo(OkbEnums.PublicationStatus.PUBLISHED);
        assertThat(pub1.getSnapshotSha256()).hasSize(64);
        assertThat(pub1.getSnapshotJson()).contains("EXPERT_CURATED_COMPOSITE").contains("3.64");
        // Independently recompute SHA-256 from stored snapshot_json
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        String recomputed = java.util.HexFormat.of().formatHex(
                md.digest(pub1.getSnapshotJson().getBytes(java.nio.charset.StandardCharsets.UTF_8))).toUpperCase();
        assertThat(recomputed).isEqualTo(pub1.getSnapshotSha256());
        // Published snapshot cannot be re-submitted / re-approved / re-published
        assertThatThrownBy(() -> publicationService.submitForReview(pub1.getId(), "x", "mutate"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> publicationService.approvePublication(pub1.getId(), "x", "mutate"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> publicationService.publish(pub1.getId(), "x", "mutate"))
                .isInstanceOf(IllegalStateException.class);
        // Source RIASEC vectors remain completely unchanged
        assertThat(sourceRiasecRepo.findById(pBi.getId()).orElseThrow().getEScore()).isEqualByComparingTo("4.42");
        assertThat(sourceRiasecRepo.findById(pStat.getId()).orElseThrow().getEScore()).isEqualByComparingTo("1.82");
        assertThat(queryService.findCurrentPublished(careerId)).isPresent();

        // 6. Publish v2 -> atomically supersedes v1 with superseded_by_id lineage
        OkbCareerPublication draft2 = publicationService.createDraft(careerId, "curator", "Refresh v2");
        publicationService.submitForReview(draft2.getId(), "curator", "Submit v2");
        publicationService.approvePublication(draft2.getId(), "lead-reviewer", "Approve v2");
        OkbCareerPublication pub2 = publicationService.publish(draft2.getId(), "publisher", "Publish v2");

        OkbCareerPublication reloaded1 = publicationRepo.findById(pub1.getId()).orElseThrow();
        assertThat(reloaded1.getPublicationStatus()).isEqualTo(OkbEnums.PublicationStatus.SUPERSEDED);
        assertThat(reloaded1.getIsCurrentPublished()).isFalse();
        assertThat(reloaded1.getSupersededBy().getId()).isEqualTo(pub2.getId());

        // 7. Withdraw v2 -> no longer returned by published query service
        publicationService.withdraw(pub2.getId(), "lead-reviewer", "Under re-evaluation");
        assertThat(queryService.findCurrentPublished(careerId)).isEmpty();

        assertThat(auditRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDesc("OKB_CAREER_PUBLICATION", pub1.getId()))
                .extracting(OkbCurationAuditEvent::getActionType)
                .contains("DRAFT_CREATED", "SUBMITTED_FOR_REVIEW", "APPROVED", "PUBLISHED", "SUPERSEDED");
    }
}
