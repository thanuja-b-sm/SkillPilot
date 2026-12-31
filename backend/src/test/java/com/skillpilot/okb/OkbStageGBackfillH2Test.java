package com.skillpilot.okb;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbOccupationMapping;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.okb.OkbCurationAuditEventRepository;
import com.skillpilot.repository.okb.OkbOccupationMappingRepository;
import com.skillpilot.service.okb.OkbLegacyBackfillCliRunner;
import com.skillpilot.service.okb.OkbLegacyMappingBackfillService;
import com.skillpilot.service.okb.OkbMappingCurationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.lang.reflect.Method;
import java.sql.Connection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class OkbStageGBackfillH2Test {

    @Autowired private OkbLegacyMappingBackfillService backfillService;
    @Autowired private CareerExternalMappingRepository legacyRepo;
    @Autowired private OkbOccupationMappingRepository occMapRepo;
    @Autowired private OkbCurationAuditEventRepository auditRepo;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void dryRunExecuteMappingTypesAuditAndIdempotency() {
        // Ensure clean starting state for legacy-backfilled rows in shared H2 context
        // (If Stage D test already ran, verify idempotency semantics honestly)
        Integer existingLegacyCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_occupation_mappings WHERE legacy_mapping_id IS NOT NULL", Integer.class);
        if (existingLegacyCount != null && existingLegacyCount > 0) {
            jdbcTemplate.update("DELETE FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'");
            jdbcTemplate.update("DELETE FROM okb_occupation_mappings WHERE legacy_mapping_id IS NOT NULL");
        }

        assertThat(legacyRepo.count()).isEqualTo(40L);

        // 1. Blank operator rejected for live execution
        assertThatThrownBy(() -> backfillService.execute(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> backfillService.execute("   ")).isInstanceOf(IllegalArgumentException.class);

        // 2. Read-only dry-run: 17 planned, 0 inserted, 0 audit events
        var dry = backfillService.dryRun();
        assertThat(dry.isDryRun()).isTrue();
        assertThat(dry.getTotalLegacyRows()).isEqualTo(40);
        assertThat(dry.getEligibleCount()).isEqualTo(17);
        assertThat(dry.getExcludedCount()).isEqualTo(23);
        assertThat(dry.getExclusionReasons().get("RETIRED_ESCO_STUB")).isEqualTo(5);
        assertThat(dry.getExclusionReasons().get("SUPERSEDED_INCORRECT_ONET")).isEqualTo(2);
        assertThat(dry.getExclusionReasons().get("BLS_LABOUR_MARKET_SOC")).isEqualTo(16);
        assertThat(dry.getDirectCount()).isEqualTo(10);
        assertThat(dry.getOneToManyCount()).isEqualTo(7);
        assertThat(dry.getPlannedInsertCount()).isEqualTo(17);
        assertThat(dry.getInsertedCount()).isZero();
        assertThat(dry.getPlannedMappingKeys()).hasSize(17);
        assertThat(dry.getInsertedMappingKeys()).isEmpty();

        Integer auditAfterDry = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'", Integer.class);
        assertThat(auditAfterDry).isZero();

        // 3. First live execution
        var run1 = backfillService.execute("stage-g-h2-operator");
        assertThat(run1.isDryRun()).isFalse();
        assertThat(run1.getInsertedCount()).isEqualTo(17);
        assertThat(run1.getDirectCount()).isEqualTo(10);
        assertThat(run1.getOneToManyCount()).isEqualTo(7);

        List<OkbOccupationMapping> inserted = occMapRepo.findAll().stream()
                .filter(m -> m.getLegacyMappingId() != null)
                .toList();
        assertThat(inserted).hasSize(17);
        assertThat(inserted).allSatisfy(m -> {
            assertThat(m.getReviewStatus()).isEqualTo(OkbEnums.ReviewStatus.PENDING_REVIEW);
            assertThat(m.getRevisionNumber()).isEqualTo(1);
            assertThat(m.getIsCurrent()).isTrue();
        });

        Set<String> oneToManyIds = inserted.stream()
                .filter(m -> m.getMappingType() == OkbEnums.MappingType.ONE_TO_MANY)
                .map(OkbOccupationMapping::getLegacyMappingId)
                .collect(Collectors.toSet());
        assertThat(oneToManyIds).containsExactlyInAnyOrderElementsOf(OkbLegacyMappingBackfillService.ONE_TO_MANY_LEGACY_IDS);

        long directActual = inserted.stream()
                .filter(m -> m.getMappingType() == OkbEnums.MappingType.DIRECT)
                .count();
        assertThat(directActual).isEqualTo(10L);

        Integer auditAfterRun1 = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL' AND actor_id = 'stage-g-h2-operator'",
                Integer.class);
        assertThat(auditAfterRun1).isEqualTo(17);

        // 4. Second live execution: idempotent (0 inserted, 17 already existing, 0 duplicate audits)
        var run2 = backfillService.execute("stage-g-h2-operator");
        assertThat(run2.getInsertedCount()).isZero();
        assertThat(run2.getPlannedInsertCount()).isZero();
        assertThat(run2.getAlreadyExistingCount()).isEqualTo(17);

        Integer auditAfterRun2 = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE action_type = 'LEGACY_BACKFILL'", Integer.class);
        assertThat(auditAfterRun2).isEqualTo(17);
        assertThat(legacyRepo.count()).isEqualTo(40L);
    }

    @Test
    void cliRunnerFailsClosedOnInvalidModeMissingOperatorOrWrongDatabase() throws Exception {
        DataSource prodDs = mock(DataSource.class);
        Connection prodConn = mock(Connection.class);
        when(prodDs.getConnection()).thenReturn(prodConn);
        when(prodConn.getCatalog()).thenReturn("skillpilot");

        OkbLegacyBackfillCliRunner runner = new OkbLegacyBackfillCliRunner(prodDs, mock(OkbLegacyMappingBackfillService.class));

        assertThatThrownBy(() -> runner.executeWithParameters("", "op"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FAIL-CLOSED");
        assertThatThrownBy(() -> runner.executeWithParameters("apply", "op"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FAIL-CLOSED");
        assertThatThrownBy(() -> runner.executeWithParameters("dry-run", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("skillpilot");

        when(prodConn.getCatalog()).thenReturn("skillpilot_dev");
        assertThatThrownBy(() -> runner.executeWithParameters("execute", "op"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("skillpilot_dev");

        when(prodConn.getCatalog()).thenReturn("skillpilot_test");
        assertThatThrownBy(() -> runner.executeWithParameters("execute", "   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("operator");

        // Verify null catalog also fails closed
        when(prodConn.getCatalog()).thenReturn(null);
        assertThatThrownBy(() -> runner.executeWithParameters("dry-run", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAIL-CLOSED");
    }

    @Test
    void resolveInitialMappingTypeMatchesExactApprovedSet() {
        for (String id : OkbLegacyMappingBackfillService.ONE_TO_MANY_LEGACY_IDS) {
            assertThat(OkbLegacyMappingBackfillService.resolveInitialMappingType(id))
                    .isEqualTo(OkbEnums.MappingType.ONE_TO_MANY);
        }
        assertThat(OkbLegacyMappingBackfillService.resolveInitialMappingType("cem-swe-onet"))
                .isEqualTo(OkbEnums.MappingType.DIRECT);
        assertThat(OkbLegacyMappingBackfillService.resolveInitialMappingType("cem-bed-onet"))
                .isEqualTo(OkbEnums.MappingType.DIRECT);
    }

    @Test
    void dryRunMethodIsDeclaredReadOnlyTransactional() throws Exception {
        Method dryRunMethod = OkbLegacyMappingBackfillService.class.getMethod("dryRun");
        var tx = dryRunMethod.getAnnotation(org.springframework.transaction.annotation.Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.readOnly()).isTrue();
    }
}
