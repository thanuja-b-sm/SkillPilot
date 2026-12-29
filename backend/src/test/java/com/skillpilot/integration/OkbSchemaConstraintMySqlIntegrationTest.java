package com.skillpilot.integration;

import com.skillpilot.entity.Career;
import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.okb.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 2 Stage A: Real MySQL 8 fresh migration (V1–V39) & constraint verification.
 * Runs ONLY against disposable schemas (skillpilot_test / skillpilot_e2e) when
 * explicitly enabled with: -Dskillpilot.run.okb.mysql.tests=true
 */
@SpringBootTest
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.okb.mysql.tests", matches = "true")
class OkbSchemaConstraintMySqlIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_test", "skillpilot_e2e");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CareerRepository careerRepository;

    @Autowired private OkbDatasetReleaseRepository releaseRepo;
    @Autowired private OkbRawSourceRecordRepository rawRepo;
    @Autowired private OkbSourceOccupationRepository sourceOccRepo;
    @Autowired private OkbOccupationMappingRepository occMapRepo;
    @Autowired private CareerRiasecProfileRepository careerRiasecRepo;
    @Autowired private OkbCareerPublicationRepository publicationRepo;
    @Autowired private OkbCurationAuditEventRepository auditRepo;

    @BeforeEach
    void verifyIsolatedMySqlSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("ABORTING: Refusing to run OKB MySQL test on schema '" + catalog
                        + "'. Allowed schemas: " + ALLOWED_SCHEMAS);
            }
        }
    }

    private static String pad64(String seed) {
        return (seed + "0".repeat(64)).substring(0, 64);
    }

    @Test
    void verifyMySqlVersionFlywayV39AndAllOkbTablesPresent() {
        String mysqlVersion = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
        assertThat(mysqlVersion).startsWith("8.");

        Integer flywayMaxVersion = jdbcTemplate.queryForObject(
                "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(flywayMaxVersion).isEqualTo(40);

        Integer failedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0", Integer.class);
        assertThat(failedCount).isZero();

        List<String> expectedTables = List.of(
                "okb_dataset_releases",
                "okb_raw_source_records",
                "okb_source_occupations",
                "okb_source_concepts",
                "okb_source_occ_concept_rels",
                "okb_source_concept_rels",
                "okb_source_riasec_profiles",
                "okb_occupation_mappings",
                "okb_skill_mappings",
                "career_riasec_profiles",
                "okb_career_publications",
                "okb_curation_audit_events"
        );
        List<String> actualTables = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()", String.class);
        assertThat(actualTables).containsAll(expectedTables);
    }

    @Test
    void verifyMySqlGeneratedColumnsAndConstraintsEnforced() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        Career career = careerRepository.findAll().get(0);

        // 1. Duplicate release identity rejected
        OkbDatasetRelease rel = releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("mrel-" + s).provider("ESCO").version("1.2.1-" + s)
                .sha256Checksum(pad64("m1" + s)).build());
        assertThatThrownBy(() -> releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("mrel-dup-" + s).provider("ESCO").version("1.2.1-" + s)
                .sha256Checksum(pad64("m1" + s)).build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 2. Duplicate canonical external_id within release rejected
        OkbRawSourceRecord r1 = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("mr1-" + s).release(rel).sourceFile("occ.csv").sourceRowNumber(1)
                .entityKind("OCCUPATION").externalId("ext-" + s).payloadSha256(pad64("p1" + s))
                .rawPayloadJson("{}").build());
        OkbRawSourceRecord r2 = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("mr2-" + s).release(rel).sourceFile("occ.csv").sourceRowNumber(2)
                .entityKind("OCCUPATION").externalId("ext-" + s).payloadSha256(pad64("p2" + s))
                .rawPayloadJson("{\"v\":2}").build());
        sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("msocc1-" + s).release(rel).externalId("ext-" + s)
                .canonicalRawRecord(r1).preferredLabel("Occ 1").build());
        assertThatThrownBy(() -> sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("msocc2-" + s).release(rel).externalId("ext-" + s)
                .canonicalRawRecord(r2).preferredLabel("Occ 2").build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 3. Invalid FK references rejected
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO okb_raw_source_records (id, release_id, source_file, source_row_number, entity_kind, external_id, payload_sha256, raw_payload_json, resolution_status) " +
                "VALUES (?, 'missing-rel', 'f.csv', 1, 'OCC', 'e', ?, '{}', 'PENDING')",
                "mr-bad-" + s, pad64("x" + s)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO okb_source_occ_concept_rels (id, release_id, source_occ_id, source_concept_id, relation_type) " +
                "VALUES (?, ?, 'missing-occ', 'missing-con', 'ESSENTIAL')",
                "mocr-bad-" + s, rel.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 4. Stored generated column active_approved_key allows history & blocks duplicate active APPROVED
        String mapKey = "mkey-" + s;
        occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id("mom1-" + s).mappingKey(mapKey).revisionNumber(1)
                .isCurrent(false).career(career).provider("ONET").externalId("15-1252.00")
                .reviewStatus(OkbEnums.ReviewStatus.SUPERSEDED).build());
        occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id("mom2-" + s).mappingKey(mapKey).revisionNumber(2)
                .isCurrent(true).career(career).provider("ONET").externalId("15-1252.00")
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build());
        assertThatThrownBy(() -> occMapRepo.saveAndFlush(OkbOccupationMapping.builder()
                .id("mom3-" + s).mappingKey(mapKey).revisionNumber(3)
                .isCurrent(true).career(career).provider("ONET").externalId("15-1252.00")
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        String genVal1 = jdbcTemplate.queryForObject(
                "SELECT active_approved_key FROM okb_occupation_mappings WHERE id = ?", String.class, "mom1-" + s);
        String genVal2 = jdbcTemplate.queryForObject(
                "SELECT active_approved_key FROM okb_occupation_mappings WHERE id = ?", String.class, "mom2-" + s);
        assertThat(genVal1).isNull();
        assertThat(genVal2).isEqualTo(mapKey);

        // 5. Stored generated column active_approved_career on career_riasec_profiles
        int baseRev = 200 + Math.abs(s.hashCode() % 10000);
        careerRiasecRepo.saveAndFlush(CareerRiasecProfile.builder()
                .id("mcrp1-" + s).career(career).revisionNumber(baseRev).isCurrent(true)
                .rScore(BigDecimal.ONE).iScore(BigDecimal.ONE).aScore(BigDecimal.ONE)
                .sScore(BigDecimal.ONE).eScore(BigDecimal.ONE).cScore(BigDecimal.ONE)
                .derivationMethod(OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE)
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build());
        assertThatThrownBy(() -> careerRiasecRepo.saveAndFlush(CareerRiasecProfile.builder()
                .id("mcrp2-" + s).career(career).revisionNumber(baseRev + 1).isCurrent(true)
                .rScore(BigDecimal.ONE).iScore(BigDecimal.ONE).aScore(BigDecimal.ONE)
                .sScore(BigDecimal.ONE).eScore(BigDecimal.ONE).cScore(BigDecimal.ONE)
                .derivationMethod(OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE)
                .reviewStatus(OkbEnums.ReviewStatus.APPROVED).build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 6. Stored generated column active_published_career on okb_career_publications
        publicationRepo.saveAndFlush(OkbCareerPublication.builder()
                .id("mpub1-" + s).career(career).revisionNumber(baseRev)
                .publicationStatus(OkbEnums.PublicationStatus.PUBLISHED)
                .isCurrentPublished(true).build());
        assertThatThrownBy(() -> publicationRepo.saveAndFlush(OkbCareerPublication.builder()
                .id("mpub2-" + s).career(career).revisionNumber(baseRev + 1)
                .publicationStatus(OkbEnums.PublicationStatus.PUBLISHED)
                .isCurrentPublished(true).build()))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 7. Audit event association
        auditRepo.saveAndFlush(OkbCurationAuditEvent.builder()
                .id("maud-" + s).entityType("OKB_CAREER_PUBLICATION").entityId("mpub1-" + s)
                .actionType("PUBLISHED").actorId("test-admin").newState("PUBLISHED").build());
        assertThat(auditRepo.findByEntityTypeAndEntityIdOrderByCreatedAtDesc("OKB_CAREER_PUBLICATION", "mpub1-" + s))
                .hasSize(1);
    }
}
