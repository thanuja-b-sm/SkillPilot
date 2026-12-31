package com.skillpilot.integration;

import com.skillpilot.entity.okb.*;
import com.skillpilot.repository.CareerExternalMappingRepository;
import com.skillpilot.repository.okb.*;
import com.skillpilot.service.okb.*;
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
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 2 Stage E: Real MySQL 8 fresh V1–V40 migration, snapshot lineage,
 * and concurrent publication race verification on disposable skillpilot_test.
 */
@SpringBootTest
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.okb.stagee.mysql.tests", matches = "true")
class OkbStageEMySqlIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_test", "skillpilot_e2e");

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CareerExternalMappingRepository legacyRepo;
    @Autowired private OkbDatasetReleaseRepository releaseRepo;
    @Autowired private OkbRawSourceRecordRepository rawRepo;
    @Autowired private OkbSourceOccupationRepository sourceOccRepo;
    @Autowired private OkbSourceRiasecProfileRepository sourceRiasecRepo;
    @Autowired private OkbMappingCurationService mappingService;
    @Autowired private OkbRiasecCurationService riasecService;
    @Autowired private OkbCareerPublicationService publicationService;
    @Autowired private OkbCareerPublicationRepository publicationRepo;

    @BeforeEach
    void verifyIsolatedSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("ABORTING: Refusing to run Stage E MySQL test on '" + catalog + "'");
            }
        }
    }

    @Test
    void v40FreshSchemaSnapshotLineageAndConcurrentPublishRace() throws Exception {
        Integer maxVersion = jdbcTemplate.queryForObject(
                "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success = 1", Integer.class);
        assertThat(maxVersion).isEqualTo(40);
        assertThat(legacyRepo.count()).isEqualTo(40L);

        String s = UUID.randomUUID().toString().substring(0, 6);
        String sha = (s + "0".repeat(64)).substring(0, 64);
        String careerId = "software-engineer";

        OkbDatasetRelease rel = releaseRepo.saveAndFlush(OkbDatasetRelease.builder()
                .id("m5rel-" + s).provider("ONET").version("31.1-" + s).sha256Checksum(sha)
                .releaseDate(LocalDate.of(2026, 2, 1)).importStatus(OkbEnums.ReleaseImportStatus.COMPLETED).build());
        OkbRawSourceRecord raw = rawRepo.saveAndFlush(OkbRawSourceRecord.builder()
                .id("m5raw-" + s).release(rel).sourceFile("cit.csv").sourceRowNumber(1)
                .entityKind("RIASEC_PROFILE").externalId("15-1252.00").payloadSha256(sha).rawPayloadJson("{}").build());
        OkbSourceOccupation occ = sourceOccRepo.saveAndFlush(OkbSourceOccupation.builder()
                .id("m5occ-" + s).release(rel).externalId("15-1252.00").canonicalRawRecord(raw)
                .preferredLabel("Software Developers").classificationCode("15-1252.00").build());
        OkbSourceRiasecProfile srp = sourceRiasecRepo.saveAndFlush(OkbSourceRiasecProfile.builder()
                .id("m5srp-" + s).release(rel).sourceOccupation(occ)
                .rScore(new BigDecimal("3.61")).iScore(new BigDecimal("6.05")).aScore(new BigDecimal("2.37"))
                .sScore(new BigDecimal("1.81")).eScore(new BigDecimal("1.87")).cScore(new BigDecimal("5.62"))
                .scaleName("Occupational Interests").dateUpdated("02/2026").sourceRawRecord(raw).build());

        OkbOccupationMapping map = mappingService.createPendingOccupationMapping(
                careerId, occ.getId(), "ONET", "15-1252.00", "31.1",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH, "Direct match", null, "curator");
        mappingService.approveOccupationMapping(map.getId(), "reviewer", "Verified",
                OkbEnums.MappingType.DIRECT, OkbEnums.MappingConfidence.HIGH);

        CareerRiasecProfile crp = riasecService.createFromDirectOrPrimarySource(
                careerId, srp.getId(), OkbEnums.RiasecDerivationMethod.DIRECT_SOURCE, "Direct O*NET vector", "curator");
        riasecService.approveProfile(crp.getId(), "reviewer", "Approved");

        // Concurrent publish race on SAME APPROVED publication
        OkbCareerPublication draft = publicationService.createDraft(careerId, "curator", "v1");
        publicationService.submitForReview(draft.getId(), "curator", "submit");
        publicationService.approvePublication(draft.getId(), "reviewer", "approve");

        CountDownLatch gate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final String actor = "pub-" + i;
            futures.add(pool.submit(() -> {
                gate.await();
                try {
                    publicationService.publish(draft.getId(), actor, "race publish");
                    return true;
                } catch (IllegalStateException | DataIntegrityViolationException ex) {
                    return false;
                }
            }));
        }
        gate.countDown();
        int ok = 0, fail = 0;
        for (Future<Boolean> f : futures) {
            if (f.get(30, TimeUnit.SECONDS)) ok++; else fail++;
        }
        pool.shutdownNow();
        assertThat(ok).isEqualTo(1);
        assertThat(fail).isEqualTo(1);
        System.out.println("CONCURRENT_PUBLISH_RACE: successes=" + ok + " failures=" + fail);

        // Publish v2 -> supersedes v1 atomically and populates V40 columns
        OkbCareerPublication d2 = publicationService.createDraft(careerId, "curator", "v2");
        publicationService.submitForReview(d2.getId(), "curator", "submit v2");
        publicationService.approvePublication(d2.getId(), "reviewer", "approve v2");
        OkbCareerPublication pub2 = publicationService.publish(d2.getId(), "publisher", "publish v2");

        OkbCareerPublication reloaded1 = publicationRepo.findById(draft.getId()).orElseThrow();
        assertThat(reloaded1.getPublicationStatus()).isEqualTo(OkbEnums.PublicationStatus.SUPERSEDED);
        assertThat(reloaded1.getSupersededBy().getId()).isEqualTo(pub2.getId());
        assertThat(pub2.getSnapshotSha256()).hasSize(64);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT active_published_career FROM okb_career_publications WHERE id = ?", String.class, draft.getId()))
                .isNull();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT active_published_career FROM okb_career_publications WHERE id = ?", String.class, pub2.getId()))
                .isEqualTo(careerId);

        // Independent SHA-256 verification on stored MySQL snapshot_json
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        String recomputedSha = java.util.HexFormat.of().formatHex(
                md.digest(pub2.getSnapshotJson().getBytes(java.nio.charset.StandardCharsets.UTF_8))).toUpperCase(Locale.ROOT);
        assertThat(recomputedSha).isEqualTo(pub2.getSnapshotSha256());

        // Withdraw pub2 -> no active publication remains & audit recorded
        publicationService.withdraw(pub2.getId(), "lead-reviewer", "Final verification withdrawal");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT active_published_career FROM okb_career_publications WHERE id = ?", String.class, pub2.getId()))
                .isNull();
        Integer wdAuditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM okb_curation_audit_events WHERE entity_id = ? AND action_type = 'WITHDRAWN' AND actor_id = 'lead-reviewer' AND previous_state = 'PUBLISHED' AND new_state = 'WITHDRAWN'",
                Integer.class, pub2.getId());
        assertThat(wdAuditCount).isEqualTo(1);
        assertThat(legacyRepo.count()).isEqualTo(40L);
    }
}
