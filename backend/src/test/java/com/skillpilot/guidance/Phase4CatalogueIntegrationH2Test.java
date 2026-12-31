package com.skillpilot.guidance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.dto.request.PublishStagedCareersRequest;
import com.skillpilot.dto.request.StagedReviewActionRequest;
import com.skillpilot.entity.DataIngestionRun;
import com.skillpilot.entity.StagedCareerRecord;
import com.skillpilot.entity.User;
import com.skillpilot.entity.UserRole;
import com.skillpilot.entity.okb.OkbEnums;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.CareerRepository;
import com.skillpilot.repository.CareerSkillRequirementRepository;
import com.skillpilot.repository.DataIngestionRunRepository;
import com.skillpilot.repository.StagedCareerRecordRepository;
import com.skillpilot.repository.UserRepository;
import com.skillpilot.repository.okb.CareerRiasecProfileRepository;
import com.skillpilot.security.SecurityUser;
import com.skillpilot.service.market.CareerMarketPublishingService;
import com.skillpilot.service.market.CareerStagingReviewService;
import com.skillpilot.service.market.Phase4CandidateStagingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Phase4CatalogueIntegrationH2Test {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private Phase4CandidateStagingService stagingService;
    @Autowired private CareerStagingReviewService reviewService;
    @Autowired private CareerMarketPublishingService publishingService;
    @Autowired private StagedCareerRecordRepository stagedRepo;
    @Autowired private DataIngestionRunRepository runRepo;
    @Autowired private CareerRepository careerRepo;
    @Autowired private CareerRiasecProfileRepository riasecRepo;
    @Autowired private CareerSkillRequirementRepository reqRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private JdbcTemplate jdbc;

    private static final List<String> CORE_12_CAREERS = List.of(
            "ai-solutions-engineer", "backend-developer", "bi-analyst",
            "cloud-devops-engineer", "cybersecurity-analyst", "data-analyst",
            "data-engineer", "data-scientist", "frontend-developer",
            "machine-learning-engineer", "software-engineer", "ui-ux-designer"
    );

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM career_riasec_profiles WHERE career_id IN ('computer-systems-analyst','database-administrator','penetration-tester')");
        jdbc.update("DELETE FROM career_external_mappings WHERE career_id IN ('computer-systems-analyst','database-administrator','penetration-tester')");
        jdbc.update("DELETE FROM career_aliases WHERE career_id IN ('computer-systems-analyst','database-administrator','penetration-tester')");
        jdbc.update("DELETE FROM career_typical_roles WHERE career_id IN ('computer-systems-analyst','database-administrator','penetration-tester')");
        jdbc.update("DELETE FROM career_skill_requirements WHERE career_id IN ('computer-systems-analyst','database-administrator','penetration-tester')");
        jdbc.update("DELETE FROM careers WHERE id IN ('computer-systems-analyst','database-administrator','penetration-tester')");
        jdbc.update("DELETE FROM staged_career_records WHERE ingestion_run_id IN (SELECT id FROM data_ingestion_runs WHERE trigger_type IN ('PHASE4_BUNDLE','MANUAL_DUP_TEST'))");
        jdbc.update("DELETE FROM data_ingestion_runs WHERE trigger_type IN ('PHASE4_BUNDLE','MANUAL_DUP_TEST')");
        jdbc.update("DELETE FROM users WHERE id LIKE 'p4ci-%'");
    }

    private static final String TEST_BUNDLE_RESOURCE = "fixtures/phase4_expansion/ict_expansion_candidates_v1.json";

    private byte[] loadTestBundleBytes() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(TEST_BUNDLE_RESOURCE)) {
            if (is == null) {
                throw new IllegalStateException("Missing test fixture resource: " + TEST_BUNDLE_RESOURCE);
            }
            return is.readAllBytes();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read test fixture resource: " + TEST_BUNDLE_RESOURCE, e);
        }
    }

    private SecurityUser persistedUser(String prefix, UserRole role) {
        String uid = prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
        return new SecurityUser(userRepo.saveAndFlush(User.builder()
                .id(uid).email(uid + "@skillpilot.test").name("User " + uid)
                .passwordHash("hash").role(role).isActive(true).build()));
    }

    @Test
    void fullIdempotentStagingApprovalRejectionRollbackAndRbacLifecycle() throws Exception {
        SecurityUser student = persistedUser("p4ci-stu", UserRole.STUDENT);
        SecurityUser admin = persistedUser("p4ci-adm", UserRole.ADMIN);

        // Verify the temporary special-purpose REST endpoint has been removed (404/405/401-after-auth)
        mockMvc.perform(post("/api/admin/ingestion/imports/stage-phase4-expansion").with(user(admin)))
                .andExpect(status().isNotFound());

        // 1. System-level dry-run preview performs zero writes
        byte[] bundleBytes = loadTestBundleBytes();
        var dryRun = stagingService.dryRunBundleBytes(bundleBytes);
        assertThat(dryRun.ingestionRunId()).isNull();
        assertThat(dryRun.totalInBundle()).isEqualTo(26);
        assertThat(dryRun.importedCount()).isEqualTo(26);
        assertThat(dryRun.skippedExistingCount()).isZero();
        assertThat(stagedRepo.findByReviewStatus("PENDING_REVIEW"))
                .noneMatch(r -> "15-1211.00".equals(r.getSourceExternalId()));

        // 2. Execute system-level backend staging -> creates exactly 26 PENDING_REVIEW candidates
        var staged = stagingService.stageBundleBytes(bundleBytes, admin.getUsername());
        assertThat(staged.totalInBundle()).isEqualTo(26);
        assertThat(staged.importedCount()).isEqualTo(26);
        assertThat(staged.skippedExistingCount()).isZero();

        // 11. All 12 core careers preserved untouched; NONE of the 15 expansion slugs in active careers yet
        for (String coreId : CORE_12_CAREERS) {
            assertThat(careerRepo.findById(coreId)).isPresent();
        }
        assertThat(careerRepo.findById("computer-systems-analyst")).isEmpty();
        assertThat(careerRepo.findById("database-administrator")).isEmpty();

        // 4 & 5. Verify complete 6/6 RIASEC raw (1-7) vs normalized (0-100) distinct
        StagedCareerRecord csa = stagedRepo.findBySourceAndSourceExternalId("ONET", "15-1211.00").orElseThrow();
        JsonNode diff = objectMapper.readTree(csa.getDiffSummaryJson());
        assertThat(diff.path("bundleType").asText()).isEqualTo("PHASE4_ICT_EXPANSION");
        assertThat(diff.path("riasecRaw1to7").size()).isEqualTo(6);
        assertThat(diff.path("riasecNormalized0to100").size()).isEqualTo(6);
        assertThat(diff.path("riasecRaw1to7").path("I").asDouble())
                .isNotEqualTo(diff.path("riasecNormalized0to100").path("I").asDouble());
        assertThat(diff.path("sourceSkillsPendingReview").size()).isEqualTo(10);
        assertThat(csa.getStagedSkillsJson()).isNull();

        // 6. Reject database-administrator (15-1242.00)
        StagedCareerRecord dba = stagedRepo.findBySourceAndSourceExternalId("ONET", "15-1242.00").orElseThrow();
        StagedReviewActionRequest rejectReq = new StagedReviewActionRequest();
        rejectReq.setAction("REJECT");
        reviewService.reviewRecord(dba.getId(), rejectReq, admin.getUsername());

        // 2 & 3. Repeated import creates NO duplicates and preserves REJECTED decision
        var replay = stagingService.stageBundleBytes(bundleBytes, admin.getUsername());
        assertThat(replay.importedCount()).isZero();
        assertThat(replay.skippedExistingCount()).isEqualTo(26);
        assertThat(stagedRepo.findById(dba.getId()).orElseThrow().getReviewStatus()).isEqualTo("REJECTED");

        // 8. Corrupted RIASEC metadata rolls back BOTH career & profile on publish
        StagedCareerRecord pen = stagedRepo.findBySourceAndSourceExternalId("ONET", "15-1299.04").orElseThrow();
        pen.setDiffSummaryJson("{\"bundleType\":\"PHASE4_ICT_EXPANSION\",\"riasecRaw1to7\":{},\"riasecNormalized0to100\":{}}");
        stagedRepo.saveAndFlush(pen);
        StagedReviewActionRequest approvePen = new StagedReviewActionRequest();
        approvePen.setAction("APPROVE");
        reviewService.reviewRecord(pen.getId(), approvePen, admin.getUsername());

        PublishStagedCareersRequest pubReq = new PublishStagedCareersRequest();
        pubReq.setVersionName("phase4-test-rollback");
        assertThatThrownBy(() -> publishingService.publishApprovedRecords(pubReq, admin.getId(), admin.getUsername(), "127.0.0.1"))
                .isInstanceOf(BadRequestException.class);
        assertThat(careerRepo.findById("penetration-tester")).isEmpty();
        assertThat(riasecRepo.findByCareerIdOrderByRevisionNumberDesc("penetration-tester")).isEmpty();

        // Restore pen to REJECTED so we can cleanly approve & publish computer-systems-analyst
        StagedReviewActionRequest rejectPen = new StagedReviewActionRequest();
        rejectPen.setAction("REJECT");
        reviewService.reviewRecord(pen.getId(), rejectPen, admin.getUsername());

        // 7 & 10. Approve & selectively publish ONLY computer-systems-analyst via recordIds
        StagedReviewActionRequest approveCsa = new StagedReviewActionRequest();
        approveCsa.setAction("APPROVE");
        reviewService.reviewRecord(csa.getId(), approveCsa, admin.getUsername());

        // Verify read-only publish preview reflects ONLY the selected approved candidate
        var preview = publishingService.buildPublishPreview(List.of(csa.getId()));
        assertThat(preview.get("newCareersCount")).isEqualTo(1);
        assertThat(preview.get("newRiasecProfilesCount")).isEqualTo(1);
        assertThat(preview.get("excludedSourceSkillsCount")).isEqualTo(10);

        PublishStagedCareersRequest pubCsa = new PublishStagedCareersRequest();
        pubCsa.setVersionName("phase4-test-pub");
        pubCsa.setRecordIds(List.of(csa.getId()));
        publishingService.publishApprovedRecords(pubCsa, admin.getId(), admin.getUsername(), "127.0.0.1");

        assertThat(careerRepo.findById("computer-systems-analyst")).isPresent();
        assertThat(careerRepo.findById("computer-systems-analyst").orElseThrow().getIsActive()).isTrue();
        assertThat(riasecRepo.findByCareerIdAndIsCurrentTrueAndReviewStatus("computer-systems-analyst", OkbEnums.ReviewStatus.APPROVED)).isPresent();
        // Rejected candidate STILL absent
        assertThat(careerRepo.findById("database-administrator")).isEmpty();
        // Pending source skills NEVER became active Readiness requirements
        assertThat(reqRepo.findByCareerId("computer-systems-analyst")).isEmpty();
        // Unapproved candidates remain excluded from active careers
        assertThat(careerRepo.findById("information-security-engineer")).isEmpty();
        assertThat(careerRepo.findById("digital-forensics-analyst")).isEmpty();
    }

    @Test
    void stagesAll15Phase4CandidatesAlongsideHistoricalOnet310DuplicatesWithOverlapWarning() throws Exception {
        SecurityUser admin = persistedUser("p4ci-dup", UserRole.ADMIN);

        // Seed 3 historical duplicate O*NET 31.0 manual runs sharing (ONET, 15-1221.00),
        // matching the real skillpilot DB condition.
        String rejectedId = null;
        for (int i = 1; i <= 3; i++) {
            DataIngestionRun priorRun = runRepo.saveAndFlush(DataIngestionRun.builder()
                    .id("dup-run-" + i + "-" + UUID.randomUUID().toString().substring(0, 8))
                    .source("ONET")
                    .sourceVersion("31.0 (August 2026)")
                    .triggerType("MANUAL_DUP_TEST")
                    .startedAt(LocalDateTime.now().minusDays(4 - i))
                    .status("COMPLETED")
                    .createdBy(admin.getUsername())
                    .build());
            StagedCareerRecord dup = stagedRepo.saveAndFlush(StagedCareerRecord.builder()
                    .id(UUID.randomUUID().toString())
                    .ingestionRun(priorRun)
                    .source("ONET")
                    .sourceExternalId("15-1221.00")
                    .sourceTitle("Computer and Information Research Scientists")
                    .proposedCareerId("ai-solutions-engineer")
                    .proposedTitle("Computer and Information Research Scientists")
                    .proposedCategory("ICT")
                    .proposedDescription("Historical O*NET 31.0 record")
                    .changeType("UPDATED")
                    .reviewStatus(i == 2 ? "REJECTED" : "PENDING_REVIEW")
                    .mappingStatus("EXACT_MATCH")
                    .confidence("HIGH")
                    .build());
            if (i == 2) {
                rejectedId = dup.getId();
            }
        }

        // First PHASE4_BUNDLE 31.1 run stages all 26 candidates as PENDING_REVIEW with complete RIASEC
        byte[] bundleBytes = loadTestBundleBytes();
        var first = stagingService.stageBundleBytes(bundleBytes, admin.getUsername());
        assertThat(first.totalInBundle()).isEqualTo(26);
        assertThat(first.importedCount()).isEqualTo(26);
        assertThat(first.skippedExistingCount()).isZero();

        // Verify all 3 historical 31.0 rows remain untouched, including the REJECTED decision
        Integer historicalCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM staged_career_records s JOIN data_ingestion_runs r ON r.id = s.ingestion_run_id "
                        + "WHERE s.source = 'ONET' AND s.source_external_id = '15-1221.00' AND r.trigger_type = 'MANUAL_DUP_TEST'",
                Integer.class);
        assertThat(historicalCount).isEqualTo(3);
        assertThat(stagedRepo.findById(rejectedId).orElseThrow().getReviewStatus()).isEqualTo("REJECTED");

        // Verify the new Phase 4 31.1 row for 15-1221.00 is PENDING_REVIEW with complete 6/6 RIASEC + overlapNotice
        StagedCareerRecord p4Rec = stagedRepo
                .findBySourceAndSourceExternalIdAndIngestionRun_SourceVersionAndIngestionRun_TriggerType(
                        "ONET", "15-1221.00", "31.1", "PHASE4_BUNDLE")
                .orElseThrow();
        assertThat(p4Rec.getReviewStatus()).isEqualTo("PENDING_REVIEW");
        JsonNode diff = objectMapper.readTree(p4Rec.getDiffSummaryJson());
        assertThat(diff.path("riasecRaw1to7").size()).isEqualTo(6);
        assertThat(diff.path("riasecNormalized0to100").size()).isEqualTo(6);
        assertThat(diff.path("overlapNotice").path("warning").asBoolean()).isTrue();
        assertThat(diff.path("overlapNotice").path("priorStagedCount").asInt()).isEqualTo(3);
        assertThat(diff.path("overlapNotice").path("priorProposedCareerIds").toString()).contains("ai-solutions-engineer");
        assertThat(diff.path("overlapNotice").path("priorSourceVersions").toString()).contains("31.0 (August 2026)");

        // Second PHASE4_BUNDLE 31.1 run creates zero duplicates
        var second = stagingService.stageBundleBytes(bundleBytes, admin.getUsername());
        assertThat(second.totalInBundle()).isEqualTo(26);
        assertThat(second.importedCount()).isZero();
        assertThat(second.skippedExistingCount()).isEqualTo(26);
    }
}
