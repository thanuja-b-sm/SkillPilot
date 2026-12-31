package com.skillpilot.integration;

import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.entity.okb.OkbOccupationMapping;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.okb.OkbOccupationMappingRepository;
import com.skillpilot.service.okb.OkbLegacyMappingBackfillService;
import com.skillpilot.service.okb.OkbMappingCurationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 2 Stage D: Real MySQL 8 concurrency, generated-column uniqueness, backfill
 * idempotency, and legacy table immutability verification on disposable skillpilot_test.
 */
@SpringBootTest
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.okb.staged.mysql.tests", matches = "true")
class OkbStageDMySqlIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_test", "skillpilot_e2e");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CareerExternalMappingRepository legacyRepo;
    @Autowired private com.skillpilot.repository.SkillRepository skillRepo;
    @Autowired private OkbOccupationMappingRepository occMapRepo;
    @Autowired private OkbLegacyMappingBackfillService backfillService;
    @Autowired private OkbMappingCurationService curationService;

    @BeforeEach
    void verifyIsolatedSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("ABORTING: Refusing to run Stage D test on schema '" + catalog + "'");
            }
        }
    }

    @Test
    void backfillIdempotencyLegacyImmutabilityAndConcurrentApprovalSafety() throws Exception {
        // 1. Backfill dry-run & live idempotency on real MySQL 8
        assertThat(legacyRepo.count()).isEqualTo(40L);
        var dry = backfillService.runBackfill(true, "mysql-admin");
        assertThat(dry.getEligibleCount()).isEqualTo(17);
        assertThat(dry.getExcludedCount()).isEqualTo(23);

        var run1 = backfillService.runBackfill(false, "mysql-admin");
        assertThat(run1.getInsertedCount()).isEqualTo(17);
        var run2 = backfillService.runBackfill(false, "mysql-admin");
        assertThat(run2.getInsertedCount()).isZero();
        assertThat(run2.getAlreadyExistingCount()).isEqualTo(17);
        assertThat(legacyRepo.count()).isEqualTo(40L);

        // 2. Concurrent approval race: 2 threads try to approve the SAME pending revision simultaneously
        String ext = "99-" + UUID.randomUUID().toString().substring(0, 6);
        OkbOccupationMapping pending = curationService.createPendingOccupationMapping(
                "software-engineer", null, "RACE_TEST", ext, "1.0",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.MEDIUM,
                "Concurrent race test", null, "curator");

        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final String reviewer = "reviewer-" + i;
            futures.add(pool.submit(() -> {
                startGate.await();
                try {
                    curationService.approveOccupationMapping(
                            pending.getId(), reviewer, "Race approval by " + reviewer,
                            OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH);
                    return true;
                } catch (IllegalStateException | DataIntegrityViolationException ex) {
                    return false;
                }
            }));
        }
        startGate.countDown();
        int successes = 0;
        int failures = 0;
        for (Future<Boolean> f : futures) {
            if (f.get(30, TimeUnit.SECONDS)) successes++; else failures++;
        }
        pool.shutdownNow();

        // Exactly ONE concurrent approval may succeed!
        assertThat(successes).isEqualTo(1);
        assertThat(failures).isEqualTo(1);
        System.out.println("CONCURRENT_APPROVAL_RACE: successes=" + successes + " failures=" + failures);

        // 3. Revision supersede history persists cleanly & audit trail recorded
        OkbOccupationMapping rev2 = curationService.createNextOccupationRevision(
                pending.getId(), null, "1.1",
                OkbEnums.MappingType.COMPOSITE, OkbEnums.MappingConfidence.MEDIUM,
                "Supersede after new evidence", "lead-reviewer");
        assertThat(rev2.getRevisionNumber()).isEqualTo(2);
        assertThat(occMapRepo.findByMappingKeyOrderByRevisionNumberDesc(pending.getMappingKey())).hasSize(2);

        // 4. Generated column active_approved_key is NULL on superseded rev1
        String genVal = jdbcTemplate.queryForObject(
                "SELECT active_approved_key FROM okb_occupation_mappings WHERE id = ?", String.class, pending.getId());
        assertThat(genVal).isNull();

        // 5. Skill-level concurrent approval race on real MySQL 8
        String skillId = skillRepo.findAll().get(0).getId();
        var pendingSkill = curationService.createPendingSkillMapping(
                skillId, null, "ESCO", "urn:esco:skill:race-" + UUID.randomUUID(), "1.2.1",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.MEDIUM,
                "Skill concurrent race test", "curator");
        CountDownLatch skillGate = new CountDownLatch(1);
        ExecutorService skillPool = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> skillFutures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final String reviewer = "skill-reviewer-" + i;
            skillFutures.add(skillPool.submit(() -> {
                skillGate.await();
                try {
                    curationService.approveSkillMapping(
                            pendingSkill.getId(), reviewer, "Skill race approval by " + reviewer,
                            OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH);
                    return true;
                } catch (IllegalStateException | DataIntegrityViolationException ex) {
                    return false;
                }
            }));
        }
        skillGate.countDown();
        int skillOk = 0, skillFail = 0;
        for (Future<Boolean> f : skillFutures) {
            if (f.get(30, TimeUnit.SECONDS)) skillOk++; else skillFail++;
        }
        skillPool.shutdownNow();
        assertThat(skillOk).isEqualTo(1);
        assertThat(skillFail).isEqualTo(1);
        System.out.println("SKILL_CONCURRENT_APPROVAL_RACE: successes=" + skillOk + " failures=" + skillFail);
    }
}
