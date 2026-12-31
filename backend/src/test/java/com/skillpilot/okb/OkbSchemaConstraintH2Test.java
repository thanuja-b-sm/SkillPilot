package com.skillpilot.okb;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.Skill;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.SkillRepository;
import com.skillpilot.repository.okb.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class OkbSchemaConstraintH2Test {

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CareerRepository careerRepository;
    @Autowired private SkillRepository skillRepository;

    @Autowired private OkbDatasetReleaseRepository releaseRepo;
    @Autowired private OkbRawSourceRecordRepository rawRepo;
    @Autowired private OkbSourceOccupationRepository sourceOccRepo;
    @Autowired private OkbSourceConceptRepository sourceConceptRepo;
    @Autowired private OkbSourceOccConceptRelRepository occConceptRelRepo;
    @Autowired private OkbSourceConceptRelRepository conceptRelRepo;
    @Autowired private OkbSourceRiasecProfileRepository sourceRiasecRepo;
    @Autowired private OkbOccupationMappingRepository occMapRepo;
    @Autowired private OkbSkillMappingRepository skillMapRepo;
    @Autowired private CareerRiasecProfileRepository careerRiasecRepo;
    @Autowired private OkbCareerPublicationRepository publicationRepo;
    @Autowired private OkbCurationAuditEventRepository auditRepo;

    private String suffix;
    private Career existingCareer;
    private Skill existingSkill;

    @BeforeEach
    void setup() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        existingCareer = careerRepository.findAll().get(0);
        existingSkill = skillRepository.findAll().get(0);
    }

    private OkbDatasetRelease saveRelease(String provider, String version, String sha) {
        return releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("rel-" + suffix + "-" + UUID.randomUUID().toString().substring(0, 6))
                .provider(provider)
                .version(version)
                .sha256Checksum(sha)
                .releaseDate(LocalDate.of(2025, 12, 1))
                .importStatus(OkbEnums.ReleaseImportStatus.COMPLETED)
                .build());
    }

    private OkbRawSourceRecord saveRaw(OkbDatasetRelease rel, int rowNum, String kind, String extId, String sha) {
        return rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("raw-" + suffix + "-" + rowNum + "-" + UUID.randomUUID().toString().substring(0, 4))
                .release(rel)
                .sourceFile("test.csv")
                .sourceRowNumber(rowNum)
                .entityKind(kind)
                .externalId(extId)
                .payloadSha256(sha)
                .rawPayloadJson("{\"id\":\"" + extId + "\"}")
                .resolutionStatus(OkbEnums.RawResolutionStatus.CANONICALIZED)
                .build());
    }

    private static String pad64(String seed) {
        return (seed + "0".repeat(64)).substring(0, 64);
    }

    @Test
    void test01_duplicateDatasetReleaseIdentityRejected() {
        String sha = pad64("a1" + suffix);
        saveRelease("ESCO", "1.2.1-" + suffix, sha);

        assertThatThrownBy(() -> saveRelease("ESCO", "1.2.1-" + suffix, sha))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void test02_duplicateCanonicalExternalIdWithinReleaseRejected() {
        OkbDatasetRelease rel = saveRelease("ESCO", "1.2.1-d-" + suffix, pad64("b1" + suffix));
        OkbRawSourceRecord raw1 = saveRaw(rel, 1, "OCCUPATION", "occ-dup-" + suffix, pad64("r1" + suffix));
        OkbRawSourceRecord raw2 = saveRaw(rel, 2, "OCCUPATION", "occ-dup-" + suffix, pad64("r2" + suffix));

        sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("socc-1-" + suffix).release(rel).externalId("occ-dup-" + suffix)
                .canonicalRawRecord(raw1).preferredLabel("Dev A").build());

        assertThatThrownBy(() -> sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("socc-2-" + suffix).release(rel).externalId("occ-dup-" + suffix)
                .canonicalRawRecord(raw2).preferredLabel("Dev B").build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void test03_invalidReleaseReferenceRejected() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO okb_raw_source_records (id, release_id, source_file, source_row_number, entity_kind, external_id, payload_sha256, raw_payload_json, resolution_status) " +
                "VALUES (?, 'nonexistent-release', 'f.csv', 1, 'OCCUPATION', 'ext-1', ?, '{}', 'PENDING')",
                "raw-bad-" + suffix, pad64("c1" + suffix)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void test04_invalidOccConceptRelationshipReferenceRejected() {
        OkbDatasetRelease rel = saveRelease("ONET", "31.1-r-" + suffix, pad64("d1" + suffix));
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO okb_source_occ_concept_rels (id, release_id, source_occ_id, source_concept_id, relation_type) " +
                "VALUES (?, ?, 'missing-occ', 'missing-con', 'ESSENTIAL')",
                "ocr-bad-" + suffix, rel.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void test05_06_07_mappingRevisionsAndActiveApprovedUniqueness() {
        String key = "map-occ-" + suffix;

        // Revision 1: APPROVED then superseded (is_current = false)
        OkbOccupationMapping rev1 = occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id("om-1-" + suffix).mappingKey(key).revisionNumber(1)
                .isCurrent(false).career(existingCareer).provider("ONET")
                .externalId("15-1252.00").sourceVersion("31.1")
                .reviewStatus(OkbEnums.ReviewStatus.SUPERSEDED).build());

        // Revision 2: active APPROVED
        OkbOccupationMapping rev2 = occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id("om-2-" + suffix).mappingKey(key).revisionNumber(2)
                .isCurrent(true).career(existingCareer).provider("ONET")
                .externalId("15-1252.00").sourceVersion("31.1")
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build());

        rev1.setSupersededBy(rev2);
        occMapRepo.saveAndFlush(rev1);

        // Revision 3: second active APPROVED with SAME mapping_key MUST be rejected
        assertThatThrownBy(() -> occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id("om-3-" + suffix).mappingKey(key).revisionNumber(3)
                .isCurrent(true).career(existingCareer).provider("ONET")
                .externalId("15-1252.00").sourceVersion("31.1")
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Historical inactive revision remains preserved
        List<OkbOccupationMapping> history = occMapRepo.findByMappingKeyOrderByRevisionNumberDesc(key);
        assertThat(history).hasSize(2);
        assertThat(history.get(0).getRevisionNumber()).isEqualTo(2);
        assertThat(history.get(1).getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.SUPERSEDED);
    }

    @Test
    void test08_secondActiveApprovedRiasecProfileRejected() {
        CareerRiasecProfile p1 = careerRiasecRepo.saveAndFlush(CareerRiasecProfile.builder()
                .id("crp-1-" + suffix).career(existingCareer).revisionNumber(100 + Math.abs(suffix.hashCode() % 10000))
                .isCurrent(true)
                .rScore(new BigDecimal("4.10")).iScore(new BigDecimal("6.20")).aScore(new BigDecimal("3.00"))
                .sScore(new BigDecimal("2.50")).eScore(new BigDecimal("3.10")).cScore(new BigDecimal("5.40"))
                .derivationMethod(OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE)
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build());

        int nextRev = p1.getRevisionNumber() + 1;
        assertThatThrownBy(() -> careerRiasecRepo.saveAndFlush(CareerRiasecProfile.builder()
                .id("crp-2-" + suffix).career(existingCareer).revisionNumber(nextRev)
                .isCurrent(true)
                .rScore(new BigDecimal("4.00")).iScore(new BigDecimal("6.00")).aScore(new BigDecimal("3.00"))
                .sScore(new BigDecimal("2.00")).eScore(new BigDecimal("3.00")).cScore(new BigDecimal("5.00"))
                .derivationMethod(OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE)
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void test09_secondCurrentPublishedPublicationRejected() {
        int baseRev = 100 + Math.abs(suffix.hashCode() % 10000);
        publicationRepo.saveAndFlush(OkbCareerPublication.builder()
                .id("pub-1-" + suffix).career(existingCareer).revisionNumber(baseRev)
                .publicationStatus(OkbEnums.PublicationStatus.PUBLISHED)
                .isCurrentPublished(true).build());

        assertThatThrownBy(() -> publicationRepo.saveAndFlush(OkbCareerPublication.builder()
                .id("pub-2-" + suffix).career(existingCareer).revisionNumber(baseRev + 1)
                .publicationStatus(OkbEnums.PublicationStatus.PUBLISHED)
                .isCurrentPublished(true).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void test10_auditEventsAndSourceEntitiesPersistCleanly() {
        OkbDatasetRelease rel = saveRelease("ONET", "31.1-full-" + suffix, pad64("e1" + suffix));
        OkbRawSourceRecord rawOcc = saveRaw(rel, 1, "OCCUPATION", "15-1252.00", pad64("ro" + suffix));
        OkbRawSourceRecord rawCon = saveRaw(rel, 2, "CONCEPT", "2.B.1.a", pad64("rc" + suffix));

        OkbSourceOccupation occ = sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("socc-full-" + suffix).release(rel).externalId("15-1252.00")
                .canonicalRawRecord(rawOcc).preferredLabel("Software Developers")
                .classificationCode("15-1252.00").classificationScheme("ONET-SOC").jobZone(4).build());

        OkbSourceConcept con = sourceConceptRepo.saveAndFlush(OkbSourceConcept.builder()
                .id("scon-full-" + suffix).release(rel).externalId("2.B.1.a")
                .canonicalRawRecord(rawCon).preferredLabel("Programming")
                .conceptKind(OkbEnums.ConceptKind.SKILL).isDigitalSkill(true).build());

        occConceptRelRepo.saveAndFlush(OkbSourceOccConceptRel.builder()
                .id("ocr-full-" + suffix).release(rel).sourceOccupation(occ).sourceConcept(con)
                .relationType(OkbEnums.OccConceptRelationType.ESSENTIAL)
                .onetImportance(new BigDecimal("4.50")).onetLevel(new BigDecimal("5.20")).build());

        conceptRelRepo.saveAndFlush(OkbSourceConceptRel.builder()
                .id("ccr-full-" + suffix).release(rel).fromConcept(con).toConcept(con)
                .relationType("SELF_CHECK").build());

        sourceRiasecRepo.saveAndFlush(OkbSourceRiasecProfile.builder()
                .id("srp-full-" + suffix).release(rel).sourceOccupation(occ)
                .rScore(new BigDecimal("2.33")).iScore(new BigDecimal("5.67")).aScore(new BigDecimal("3.00"))
                .sScore(new BigDecimal("1.67")).eScore(new BigDecimal("2.67")).cScore(new BigDecimal("5.00"))
                .scaleName("OI").dateUpdated("08/2025").sourceRawRecord(rawOcc).build());

        skillMapRepo.saveAndFlush(OkbSkillMapping.builder()
                .id("smap-full-" + suffix).mappingKey("smap-" + suffix).revisionNumber(1)
                .isCurrent(true).skill(existingSkill).sourceConcept(con)
                .provider("ONET").externalId("2.B.1.a").sourceVersion("31.1")
                .reviewStatus(OkbEnums.ReviewStatus.PENDING_REVIEW).build());

        OkbCurationAuditEvent evt = auditRepo.saveAndFlush(OkbCurationAuditEvent.builder()
                .id("aud-" + suffix).entityType("OKB_SOURCE_OCCUPATION").entityId(occ.getId())
                .actionType("CANONICALIZED").actorId("system").newState("CANONICALIZED")
                .rationale("Stage A test").build());

        assertThat(auditRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDesc("OKB_SOURCE_OCCUPATION", occ.getId()))
                .extracting(OkbCurationAuditEvent::getId)
                .containsExactly(evt.getId());
    }
}
