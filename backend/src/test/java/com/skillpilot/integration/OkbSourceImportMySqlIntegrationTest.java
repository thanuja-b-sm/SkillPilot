package com.skillpilot.integration;

import com.skillpilot.service.okb.OkbImportReport;
import com.skillpilot.service.okb.OkbSourceImportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 2 Stage C: Real ESCO v1.2.1 & O*NET 31.1 import + idempotency verification
 * against a fresh disposable MySQL 8 schema (skillpilot_test / skillpilot_e2e).
 *
 * Run explicitly with:
 *   -Dtest=OkbSourceImportMySqlIntegrationTest -Dskillpilot.run.okb.import.mysql.tests=true
 */
@SpringBootTest
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.okb.import.mysql.tests", matches = "true")
class OkbSourceImportMySqlIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_test", "skillpilot_e2e");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private OkbSourceImportService importService;

    @BeforeEach
    void verifyIsolatedSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("ABORTING: Refusing to import into non-disposable schema '" + catalog + "'");
            }
        }
    }

    @Test
    void importRealEscoAndOnetDatasetsWithIdempotency() {
        Path repoRoot = Path.of("..").toAbsolutePath().normalize();
        Path escoDir = repoRoot.resolve("local-data/05_import_ready/esco/v1.2.1");
        Path onetDir = repoRoot.resolve("local-data/05_import_ready/onet/31.1");

        // 1. ESCO v1.2.1: dry-run -> live run 1 -> live run 2 (idempotency)
        OkbImportReport escoDry = importService.importDataset(escoDir, true);
        assertThat(escoDry.getStatus()).isEqualTo("DRY_RUN_OK");
        assertThat(escoDry.isChecksumsVerified()).isTrue();

        OkbImportReport escoRun1 = importService.importDataset(escoDir, false);
        assertThat(escoRun1.getStatus()).isEqualTo("COMPLETED");
        assertThat(escoRun1.isReferentialIntegrityOk()).isTrue();
        assertThat(escoRun1.getDbCounts().get("okb_source_occupations")).isEqualTo(3039L);
        assertThat(escoRun1.getDbCounts().get("okb_source_concepts")).isEqualTo(13939L);
        assertThat(escoRun1.getDbCounts().get("okb_source_occ_concept_rels")).isEqualTo(126051L);
        assertThat(escoRun1.getDbCounts().get("okb_source_concept_rels")).isEqualTo(12278L);
        assertThat(escoRun1.getUnresolved().get("concept_concept_taxonomy_group_refs")).isEqualTo(14359L);

        OkbImportReport escoRun2 = importService.importDataset(escoDir, false);
        assertThat(escoRun2.getStatus()).isEqualTo("ALREADY_IMPORTED");
        assertThat(escoRun2.getAlreadyExisting()).isEqualTo(escoRun1.getDbCounts());
        System.out.println("ESCO_MYSQL_IMPORT_RUN1=" + escoRun1);
        System.out.println("ESCO_MYSQL_IMPORT_RUN2_STATUS=" + escoRun2.getStatus());

        // 2. O*NET 31.1: dry-run -> live run 1 -> live run 2 (idempotency)
        OkbImportReport onetDry = importService.importDataset(onetDir, true);
        assertThat(onetDry.getStatus()).isEqualTo("DRY_RUN_OK");
        assertThat(onetDry.isChecksumsVerified()).isTrue();

        OkbImportReport onetRun1 = importService.importDataset(onetDir, false);
        assertThat(onetRun1.getStatus()).isEqualTo("COMPLETED");
        assertThat(onetRun1.isReferentialIntegrityOk()).isTrue();
        assertThat(onetRun1.getDbCounts().get("okb_source_occupations")).isEqualTo(1016L);
        assertThat(onetRun1.getDbCounts().get("okb_source_concepts")).isEqualTo(270L);
        assertThat(onetRun1.getDbCounts().get("okb_source_occ_concept_rels")).isEqualTo(136485L);
        assertThat(onetRun1.getDbCounts().get("okb_source_riasec_profiles")).isEqualTo(923L);

        OkbImportReport onetRun2 = importService.importDataset(onetDir, false);
        assertThat(onetRun2.getStatus()).isEqualTo("ALREADY_IMPORTED");
        assertThat(onetRun2.getAlreadyExisting()).isEqualTo(onetRun1.getDbCounts());
        System.out.println("ONET_MYSQL_IMPORT_RUN1=" + onetRun1);
        System.out.println("ONET_MYSQL_IMPORT_RUN2_STATUS=" + onetRun2.getStatus());

        // Verify SQL duplicate retained newer timestamp in MySQL 8
        String sqlMod = jdbcTemplate.queryForObject(
                "SELECT source_modified_at FROM okb_source_concepts WHERE release_id = ? AND external_id = ?",
                String.class, escoRun1.getReleaseId(),
                "http://data.europa.eu/esco/skill/598de5b0-5b58-4ea7-8058-a4bc4d18c742");
        assertThat(sqlMod).startsWith("2025-11-26");
    }
}
