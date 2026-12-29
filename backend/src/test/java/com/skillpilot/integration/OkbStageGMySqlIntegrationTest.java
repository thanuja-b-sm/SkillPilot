package com.skillpilot.integration;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbOccupationMapping;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.okb.OkbOccupationMappingRepository;
import com.skillpilot.service.okb.OkbLegacyBackfillCliRunner;
import com.skillpilot.service.okb.OkbLegacyMappingBackfillService;
import com.skillpilot.service.okb.OkbMappingCurationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 2 Stage G.3: Full real MySQL 8.0.42 acceptance test on disposable skillpilot_test.
 * Verifies dry-run (read-only, 0 writes), first execute (17 PENDING_REVIEW, 10 DIRECT / 7 ONE_TO_MANY,
 * 17 LEGACY_BACKFILL audit events), second execute (idempotent 0 inserts), full 40-row legacy
 * preservation checksum, CLI runner fail-closed guards, and atomic rollback on mid-run failure.
 */
@SpringBootTest
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.okb.stageg.mysql.tests", matches = "true")
class OkbStageGMySqlIntegrationTest {

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private CareerExternalMappingRepository legacyRepo;
    @Autowired private OkbOccupationMappingRepository occMapRepo;
    @Autowired private OkbLegacyMappingBackfillService backfillService;
    @Autowired private OkbMappingCurationService curationService;

    @BeforeEach
    void verifyDisposableSkillpilotTestOnly() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !"skillpilot_test".equalsIgnoreCase(catalog.trim())) {
                throw new IllegalStateException(
                        "ABORTING: Stage G MySQL acceptance test MUST run ONLY on 'skillpilot_test', got '" + catalog + "'");
            }
        }
    }

    @Test
    void fullStageGMySql8AcceptanceSequence() throws Exception {
        Integer maxVersion = jdbcTemplate.queryForObject(
                "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(maxVersion).isEqualTo(40);

        // Snapshot all 40 original legacy rows before any operation
        List<Map<String, Object>> legacyBefore = jdbcTemplate.queryForList(
                "SELECT id, career_id, source, external_id, source_version, mapping_confidence, review_status, mapping_rationale "
                        + "FROM career_external_mappings ORDER BY id");
        assertThat(legacyBefore).hasSize(40);

        OkbLegacyBackfillCliRunner cli = new OkbLegacyBackfillCliRunner(dataSource, backfillService);

        // 0. Fail-closed CLI validation
        assertThatThrownBy(() -> cli.executeWithParameters("", "op")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cli.executeWithParameters("execute", "")).isInstanceOf(IllegalArgumentException.class);

        // 1. DRY-RUN
        String dryOutput = cli.executeWithParameters("dry-run", null);
        System.out.println(dryOutput);
        assertThat(dryOutput)
                .contains("total=40")
                .contains("eligible=17")
                .contains("excluded=23")
                .contains("direct=10")
                .contains("oneToMany=7")
                .contains("plannedInserts=17")
                .contains("inserted=0");

        assertThat(occMapRepo.count()).isZero();
        Integer dryAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'", Integer.class);
        assertThat(dryAudits).isZero();

        // 2. ATOMIC ROLLBACK PROOF (simulated failure mid-run inside transaction)
        TransactionTemplate tx = new TransactionTemplate(txManager);
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            backfillService.execute("stage-g-rollback-test");
            throw new RuntimeException("Simulated mid-run failure");
        })).isInstanceOf(RuntimeException.class);
        assertThat(occMapRepo.count()).isZero();
        Integer rollbackAudits = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'", Integer.class);
        assertThat(rollbackAudits).isZero();

        // 3. FIRST LIVE EXECUTION via CLI runner
        String execOutput = cli.executeWithParameters("execute", "stage-g-mysql-operator");
        System.out.println(execOutput);
        assertThat(execOutput)
                .contains("inserted=17")
                .contains("direct=10")
                .contains("oneToMany=7");

        List<OkbOccupationMapping> mappings = occMapRepo.findAll();
        assertThat(mappings).hasSize(17);
        assertThat(mappings).allSatisfy(m -> {
            assertThat(m.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);
            assertThat(m.getRevisionNumber()).isEqualTo(1);
            assertThat(m.getIsCurrent()).isTrue();
            assertThat(m.getLegacyMappingId()).isNotBlank();
        });

        Set<String> oneToManyIds = mappings.stream()
                .filter(m -> m.getMappingType() == OkbEnums.MappingType.ONE_TO_MANY)
                .map(OkbOccupationMapping::getLegacyMappingId)
                .collect(Collectors.toSet());
        assertThat(oneToManyIds).containsExactlyInAnyOrderElementsOf(OkbLegacyMappingBackfillService.ONE_TO_MANY_LEGACY_IDS);

        long directCount = mappings.stream().filter(m -> m.getMappingType() == OkbEnums.MappingType.DIRECT).count();
        assertThat(directCount).isEqualTo(10L);

        Integer autoApproved = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_occupation_mappings WHERE review_status = 'APPROVED'", Integer.class);
        assertThat(autoApproved).isZero();

        Integer auditCount1 = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL' AND actor_id = 'stage-g-mysql-operator'",
                Integer.class);
        assertThat(auditCount1).isEqualTo(17);

        // 4. SECOND EXECUTION (IDEMPOTENCY)
        String rerunOutput = cli.executeWithParameters("execute", "stage-g-mysql-operator");
        System.out.println(rerunOutput);
        assertThat(rerunOutput)
                .contains("inserted=0")
                .contains("plannedInserts=0")
                .contains("alreadyExisting=17");

        Integer auditCount2 = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'", Integer.class);
        assertThat(auditCount2).isEqualTo(17);

        // 5. FULL 40-ROW LEGACY PRESERVATION CHECK
        List<Map<String, Object>> legacyAfter = jdbcTemplate.queryForList(
                "SELECT id, career_id, source, external_id, source_version, mapping_confidence, review_status, mapping_rationale "
                        + "FROM career_external_mappings ORDER BY id");
        assertThat(legacyAfter).isEqualTo(legacyBefore);
        assertThat(legacyRepo.count()).isEqualTo(40L);
    }
}
