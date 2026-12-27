package com.skillpilot.integration;

import com.skillpilot.dto.request.*;
import com.skillpilot.dto.response.*;
import com.skillpilot.entity.*;
import com.skillpilot.exception.BadRequestException;
import com.skillpilot.repository.*;
import com.skillpilot.service.*;
import com.skillpilot.service.market.CareerMarketPublishingService;
import com.skillpilot.service.market.MarketIntelligenceService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Phase 4 Checkpoint C: End-to-End Cross-Journey Integration Validation
 * against isolated MySQL 8 (skillpilot_e2e, Flyway V36).
 *
 * Run explicitly with:
 *   -Dskillpilot.run.e2e.db.tests=true -Dtest=CrossJourneyValidationIntegrationTest
 *
 * NEVER runs against skillpilot or skillpilot_dev.
 */
@SpringBootTest
@ActiveProfiles("e2e")
@EnabledIfSystemProperty(named = "skillpilot.run.e2e.db.tests", matches = "true")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CrossJourneyValidationIntegrationTest {

    private static final Set<String> ALLOWED_SCHEMAS = Set.of("skillpilot_e2e", "skillpilot_test");
    private static boolean cleanedLeftovers = false;

    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CareerMarketPublishingService publishingService;
    @Autowired private MarketIntelligenceService marketIntelligenceService;
    @Autowired private CareerService careerService;
    @Autowired private QuestionnaireService questionnaireService;
    @Autowired private CareerDiscoveryService careerDiscoveryService;
    @Autowired private TargetCareerService targetCareerService;
    @Autowired private RoadmapService roadmapService;
    @Autowired private LearningResourceService learningResourceService;

    @Autowired private DataIngestionRunRepository runRepository;
    @Autowired private StagedCareerRecordRepository stagedRecordRepository;
    @Autowired private CareerRepository careerRepository;
    @Autowired private CareerExternalMappingRepository mappingRepository;
    @Autowired private CareerAliasRepository aliasRepository;
    @Autowired private CareerDatasetVersionRepository datasetVersionRepository;
    @Autowired private SkillRepository skillRepository;
    @Autowired private CareerSkillRequirementRepository requirementRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private LearningResourceRepository learningResourceRepository;

    @BeforeEach
    void verifyIsolatedSchema() throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !ALLOWED_SCHEMAS.contains(catalog.toLowerCase(Locale.ROOT))) {
                throw new IllegalStateException("ABORTING: Refusing to run E2E integration test on schema '" + catalog
                        + "'. Allowed schemas: " + ALLOWED_SCHEMAS);
            }
        }
        if (!cleanedLeftovers) {
            cleanedLeftovers = true;
            List<String> staleUsers = jdbcTemplate.queryForList("SELECT id FROM users WHERE id LIKE 'p4c-%'", String.class);
            for (String u : staleUsers) {
                cleanupTestUser(u);
            }
            jdbcTemplate.update("DELETE FROM admin_audit_logs WHERE entity_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_dataset_versions WHERE id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM staged_career_records WHERE id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM data_ingestion_runs WHERE id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM recommendation_results WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_match_results WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_skill_requirements WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_external_mappings WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_aliases WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_typical_roles WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM career_prerequisites WHERE career_id LIKE 'p4c-%'");
            jdbcTemplate.update("DELETE FROM careers WHERE id LIKE 'p4c-%'");
        }
    }

    private String savePreviousActiveDatasetVersion() {
        return datasetVersionRepository.findFirstByStatusOrderByPublishedAtDesc("ACTIVE")
                .map(CareerDatasetVersion::getId)
                .orElse(null);
    }

    private void restoreActiveDatasetVersion(String prevActiveVersionId, String createdVersionId) {
        if (createdVersionId != null) {
            jdbcTemplate.update("DELETE FROM admin_audit_logs WHERE entity_id = ?", createdVersionId);
            jdbcTemplate.update("DELETE FROM career_dataset_versions WHERE id = ?", createdVersionId);
        }
        if (prevActiveVersionId != null) {
            jdbcTemplate.update("UPDATE career_dataset_versions SET status = 'ACTIVE' WHERE id = ?", prevActiveVersionId);
        }
    }

    private void cleanupPublishedTestCareer(String careerId, String runId, String stagedId) {
        if (careerId != null) {
            jdbcTemplate.update("DELETE FROM career_skill_requirements WHERE career_id = ?", careerId);
            jdbcTemplate.update("DELETE FROM career_external_mappings WHERE career_id = ?", careerId);
            jdbcTemplate.update("DELETE FROM career_aliases WHERE career_id = ?", careerId);
            jdbcTemplate.update("DELETE FROM career_typical_roles WHERE career_id = ?", careerId);
            jdbcTemplate.update("DELETE FROM career_prerequisites WHERE career_id = ?", careerId);
            jdbcTemplate.update("DELETE FROM careers WHERE id = ?", careerId);
        }
        if (stagedId != null) {
            jdbcTemplate.update("DELETE FROM staged_career_records WHERE id = ?", stagedId);
        }
        if (runId != null) {
            jdbcTemplate.update("DELETE FROM data_ingestion_runs WHERE id = ?", runId);
        }
    }

    private void cleanupTestUser(String userId) {
        if (userId == null) return;
        jdbcTemplate.update("DELETE FROM user_resource_interactions WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM roadmap_activity WHERE roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?)", userId);
        jdbcTemplate.update("DELETE FROM roadmap_tasks WHERE milestone_id IN (SELECT rm.id FROM roadmap_milestones rm JOIN roadmap_phases rp ON rm.phase_id = rp.id JOIN roadmaps r ON rp.roadmap_id = r.id WHERE r.user_id = ?)", userId);
        jdbcTemplate.update("DELETE FROM roadmap_milestones WHERE phase_id IN (SELECT rp.id FROM roadmap_phases rp JOIN roadmaps r ON rp.roadmap_id = r.id WHERE r.user_id = ?)", userId);
        jdbcTemplate.update("DELETE FROM roadmap_phases WHERE roadmap_id IN (SELECT id FROM roadmaps WHERE user_id = ?)", userId);
        jdbcTemplate.update("DELETE FROM roadmaps WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM user_target_careers WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM recommendation_results WHERE run_id IN (SELECT id FROM recommendation_runs WHERE user_id = ?)", userId);
        jdbcTemplate.update("DELETE FROM recommendation_runs WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM career_match_results WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM user_question_answers WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM user_skills WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    @Order(1)
    @DisplayName("Scenario A: Admin publishes MEDIUM/31.1 staged career + skill -> Student APIs reflect exact provenance; LOW_CONFIDENCE stays PENDING_REVIEW; repeat publish preserves curated skill req")
    void scenarioA_adminPublishReachesStudentApis() {
        assertThat(stagedRecordRepository.findByReviewStatus("APPROVED"))
                .as("No pre-existing APPROVED staged records should exist in skillpilot_e2e")
                .isEmpty();

        Skill realSkill = skillRepository.findByIsActiveTrue().stream().findFirst()
                .orElseThrow(() -> new AssertionError("Expected at least one active Skill in skillpilot_e2e"));

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String careerId = "p4c-career-" + suffix;
        String ambigCareerId = "p4c-ambig-" + suffix;
        String runId = "p4c-run-" + suffix;
        String stagedId = "p4c-staged-" + suffix;
        String ambigStagedId = "p4c-staged-ambig-" + suffix;
        String repeatStagedId = "p4c-staged-repeat-" + suffix;
        String ver1 = "p4c-ver1-" + suffix;
        String ver2 = "p4c-ver2-" + suffix;
        String prevActive = savePreviousActiveDatasetVersion();

        try {
            DataIngestionRun run = runRepository.save(DataIngestionRun.builder()
                    .id(runId).source("ONET").sourceVersion("31.1").triggerType("MANUAL")
                    .status("COMPLETED").createdBy("p4c-admin").build());

            String skillsJson = String.format(
                    "[{\"externalSkillId\":\"ONET-TEST\",\"skillName\":\"%s\",\"requiredLevel\":4,\"isEssential\":true}]",
                    realSkill.getName().replace("\"", "\\\"")
            );

            stagedRecordRepository.save(StagedCareerRecord.builder()
                    .id(stagedId).ingestionRun(run).source("ONET").sourceExternalId("15-9991.00")
                    .sourceTitle("P4C Test Analyst " + suffix)
                    .proposedCareerId(careerId).proposedTitle("P4C Test Analyst " + suffix)
                    .proposedCategory("Data").proposedDescription("Controlled Phase 4 Checkpoint C test career.")
                    .changeType("NEW").reviewStatus("APPROVED").mappingStatus("HIGH_CONFIDENCE")
                    .confidence("MEDIUM").stagedSkillsJson(skillsJson)
                    .stagedAliasesJson("[\"P4C Analyst Alias " + suffix + "\"]")
                    .reviewedBy("p4c-admin@skillpilot.io").reviewedAt(LocalDateTime.now())
                    .build());

            stagedRecordRepository.save(StagedCareerRecord.builder()
                    .id(ambigStagedId).ingestionRun(run).source("ONET").sourceExternalId("15-9992.00")
                    .sourceTitle("P4C Ambiguous Role " + suffix)
                    .proposedCareerId(ambigCareerId).proposedTitle("P4C Ambiguous Role " + suffix)
                    .proposedCategory("Data").proposedDescription("Ambiguous mapping test career.")
                    .changeType("NEW").reviewStatus("APPROVED").mappingStatus("LOW_CONFIDENCE")
                    .confidence("LOW").stagedSkillsJson("[]")
                    .reviewedBy("p4c-admin@skillpilot.io").reviewedAt(LocalDateTime.now())
                    .build());

            // Publish through actual service
            Map<String, Object> pub1 = publishingService.publishApprovedRecords(
                    PublishStagedCareersRequest.builder().versionName(ver1).description("P4C Scenario A").build(),
                    "p4c-admin", "p4c-admin@skillpilot.io", "127.0.0.1"
            );
            assertThat(pub1.get("createdCareers")).isEqualTo(2);
            assertThat(pub1.get("createdMappings")).isEqualTo(2);
            assertThat(pub1.get("createdSkillRequirements")).isEqualTo(1);

            // Verify in MySQL
            CareerExternalMapping mapping = mappingRepository
                    .findByCareerIdAndSourceAndExternalId(careerId, "ONET", "15-9991.00").orElseThrow();
            assertThat(mapping.getMappingConfidence()).isEqualTo("MEDIUM");
            assertThat(mapping.getSourceVersion()).isEqualTo("31.1");
            assertThat(mapping.getReviewStatus()).isEqualTo("VERIFIED");
            assertThat(mapping.getMappingRationale()).contains("p4c-admin@skillpilot.io").contains(runId);

            CareerExternalMapping ambigMapping = mappingRepository
                    .findByCareerIdAndSourceAndExternalId(ambigCareerId, "ONET", "15-9992.00").orElseThrow();
            assertThat(ambigMapping.getMappingConfidence()).isEqualTo("LOW");
            assertThat(ambigMapping.getReviewStatus()).isEqualTo("PENDING_REVIEW");

            // Verify Student-facing CareerService APIs & DB demoScope
            CareerResponse careerResp = careerService.getCareerById(careerId);
            assertThat(careerResp.getTitle()).isEqualTo("P4C Test Analyst " + suffix);
            String dbDemoScope = jdbcTemplate.queryForObject(
                    "SELECT demo_scope FROM careers WHERE id = ?", String.class, careerId);
            assertThat(dbDemoScope).isEqualTo("SECONDARY");

            List<CareerRequirementResponse> reqs = careerService.getSkillsForCareer(careerId);
            assertThat(reqs).hasSize(1);
            assertThat(reqs.get(0).getSkillId()).isEqualTo(realSkill.getId());
            assertThat(reqs.get(0).getRequiredLevel()).isEqualTo(4);
            assertThat(reqs.get(0).getIsEssential()).isTrue();

            // Simulate manual curation change (level 5, optional) and repeat publish with level 2
            jdbcTemplate.update("UPDATE career_skill_requirements SET required_level = 5, is_essential = false WHERE career_id = ? AND skill_id = ?",
                    careerId, realSkill.getId());
            String lowerSkillJson = String.format(
                    "[{\"skillName\":\"%s\",\"requiredLevel\":2,\"isEssential\":true}]",
                    realSkill.getName().replace("\"", "\\\"")
            );
            stagedRecordRepository.save(StagedCareerRecord.builder()
                    .id(repeatStagedId).ingestionRun(run).source("ONET").sourceExternalId("15-9991.00")
                    .sourceTitle("P4C Test Analyst " + suffix)
                    .proposedCareerId(careerId).proposedTitle("P4C Test Analyst " + suffix)
                    .proposedCategory("   ").proposedDescription("")
                    .changeType("UPDATED").reviewStatus("APPROVED").mappingStatus("HIGH_CONFIDENCE")
                    .confidence("MEDIUM").stagedSkillsJson(lowerSkillJson)
                    .reviewedBy("p4c-admin@skillpilot.io").reviewedAt(LocalDateTime.now())
                    .build());

            Map<String, Object> pub2 = publishingService.publishApprovedRecords(
                    PublishStagedCareersRequest.builder().versionName(ver2).description("P4C Repeat").build(),
                    "p4c-admin", "p4c-admin@skillpilot.io", "127.0.0.1"
            );
            assertThat(pub2.get("preservedSkillRequirements")).isEqualTo(1);
            assertThat(pub2.get("createdSkillRequirements")).isEqualTo(0);

            CareerResponse afterRepeat = careerService.getCareerById(careerId);
            assertThat(afterRepeat.getCategory()).isEqualTo("Data");
            assertThat(afterRepeat.getDescription()).isEqualTo("Controlled Phase 4 Checkpoint C test career.");
            List<CareerRequirementResponse> reqsAfter = careerService.getSkillsForCareer(careerId);
            assertThat(reqsAfter.get(0).getRequiredLevel()).isEqualTo(5);
            assertThat(reqsAfter.get(0).getIsEssential()).isFalse();
        } finally {
            restoreActiveDatasetVersion(prevActive, ver2);
            restoreActiveDatasetVersion(null, ver1);
            cleanupPublishedTestCareer(ambigCareerId, null, ambigStagedId);
            jdbcTemplate.update("DELETE FROM staged_career_records WHERE id = ?", repeatStagedId);
            cleanupPublishedTestCareer(careerId, runId, stagedId);
        }
    }

    @Test
    @Order(2)
    @DisplayName("Mandatory MySQL Rollback: Invalid/unresolved staged skill rolls back ALL career, mapping, alias, skill, dataset version, and audit writes")
    void realMysqlTransactionRollbackOnInvalidSkill() {
        assertThat(stagedRecordRepository.findByReviewStatus("APPROVED")).isEmpty();

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String careerId = "p4c-rb-" + suffix;
        String runId = "p4c-rb-run-" + suffix;
        String stagedId = "p4c-rb-staged-" + suffix;
        String ver = "p4c-rb-ver-" + suffix;

        Integer beforeCareers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM careers", Integer.class);
        Integer beforeMappings = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_external_mappings", Integer.class);
        Integer beforeAliases = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_aliases", Integer.class);
        Integer beforeReqs = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_skill_requirements", Integer.class);
        Integer beforeVersions = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_dataset_versions", Integer.class);
        Integer beforeAudits = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs", Integer.class);

        try {
            DataIngestionRun run = runRepository.save(DataIngestionRun.builder()
                    .id(runId).source("ONET").sourceVersion("31.1").triggerType("MANUAL")
                    .status("COMPLETED").createdBy("p4c-admin").build());

            stagedRecordRepository.save(StagedCareerRecord.builder()
                    .id(stagedId).ingestionRun(run).source("ONET").sourceExternalId("15-9999.00")
                    .sourceTitle("P4C Rollback Role " + suffix)
                    .proposedCareerId(careerId).proposedTitle("P4C Rollback Role " + suffix)
                    .proposedCategory("Engineering").proposedDescription("Should roll back cleanly.")
                    .changeType("NEW").reviewStatus("APPROVED").mappingStatus("HIGH_CONFIDENCE")
                    .confidence("MEDIUM")
                    .stagedSkillsJson("[{\"skillName\":\"UnknownRollbackSkillXYZ\",\"requiredLevel\":3,\"isEssential\":true}]")
                    .stagedAliasesJson("[\"P4C Rollback Alias\"]")
                    .reviewedBy("p4c-admin@skillpilot.io").reviewedAt(LocalDateTime.now())
                    .build());

            assertThatThrownBy(() -> publishingService.publishApprovedRecords(
                    PublishStagedCareersRequest.builder().versionName(ver).build(),
                    "p4c-admin", "p4c-admin@skillpilot.io", "127.0.0.1"
            )).isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unresolved staged skill");

            // Confirm ZERO partial writes committed in MySQL
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM careers", Integer.class)).isEqualTo(beforeCareers);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_external_mappings", Integer.class)).isEqualTo(beforeMappings);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_aliases", Integer.class)).isEqualTo(beforeAliases);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_skill_requirements", Integer.class)).isEqualTo(beforeReqs);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM career_dataset_versions", Integer.class)).isEqualTo(beforeVersions);
            assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM admin_audit_logs", Integer.class)).isEqualTo(beforeAudits);
            String persistedStatus = jdbcTemplate.queryForObject(
                    "SELECT review_status FROM staged_career_records WHERE id = ?", String.class, stagedId);
            assertThat(persistedStatus).isEqualTo("APPROVED");
        } finally {
            cleanupPublishedTestCareer(careerId, runId, stagedId);
            restoreActiveDatasetVersion(null, ver);
        }
    }

    @Test
    @Order(3)
    @DisplayName("Scenario B: BLS OFFICIAL_RELEASE market data returns US-only P25/P75 percentiles, excludes DEVELOPMENT_FIXTURE, and reports missing data honestly")
    void scenarioB_marketDataOfficialVsFixtureAndMissing() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String officialCareerId = "p4c-bls-" + suffix;
        String fixtureOnlyCareerId = "p4c-fixonly-" + suffix;
        String emptyCareerId = "p4c-nomarket-" + suffix;
        String runId = "p4c-bls-run-" + suffix;
        LocalDateTime now = LocalDateTime.now();

        try {
            Career officialCareer = careerRepository.save(Career.builder()
                    .id(officialCareerId).title("P4C BLS Official " + suffix)
                    .category("Engineering").description("Controlled Scenario B official BLS test career.")
                    .demoScope("SECONDARY").isActive(true).build());
            Career fixtureOnlyCareer = careerRepository.save(Career.builder()
                    .id(fixtureOnlyCareerId).title("P4C Fixture Only " + suffix)
                    .category("Engineering").description("Controlled Scenario B fixture-only test career.")
                    .demoScope("SECONDARY").isActive(true).build());
            careerRepository.save(Career.builder()
                    .id(emptyCareerId).title("P4C No Market " + suffix)
                    .category("Other").description("No observations exist.")
                    .demoScope("SECONDARY").isActive(true).build());

            // Seed controlled official BLS P25/P50/P75 observations + a quarantined bogus fixture
            jdbcTemplate.update(
                    "INSERT INTO market_observations (id, career_id, source, metric_type, numeric_value, unit, currency, geography, data_classification, is_synthetic_fixture, is_projection, confidence, retrieved_at) "
                            + "VALUES (?, ?, 'BLS', 'SALARY_RANGE_LOW', 100000.0, 'CURRENCY_ANNUAL', 'USD', 'US', 'OFFICIAL_RELEASE', false, false, 'HIGH', ?),"
                            + "(?, ?, 'BLS', 'MEDIAN_SALARY', 130000.0, 'CURRENCY_ANNUAL', 'USD', 'US', 'OFFICIAL_RELEASE', false, false, 'HIGH', ?),"
                            + "(?, ?, 'BLS', 'SALARY_RANGE_HIGH', 165000.0, 'CURRENCY_ANNUAL', 'USD', 'US', 'OFFICIAL_RELEASE', false, false, 'HIGH', ?),"
                            + "(?, ?, 'BLS', 'MEDIAN_SALARY', 999999.0, 'CURRENCY_ANNUAL', 'USD', 'US', 'DEVELOPMENT_FIXTURE', true, false, 'INSUFFICIENT_DATA', ?),"
                            + "(?, ?, 'BLS', 'MEDIAN_SALARY', 888888.0, 'CURRENCY_ANNUAL', 'USD', 'US', 'DEVELOPMENT_FIXTURE', true, false, 'INSUFFICIENT_DATA', ?)",
                    "p4c-obs-p25-" + suffix, officialCareer.getId(), now,
                    "p4c-obs-p50-" + suffix, officialCareer.getId(), now,
                    "p4c-obs-p75-" + suffix, officialCareer.getId(), now,
                    "p4c-obs-bogus-" + suffix, officialCareer.getId(), now.plusSeconds(1),
                    "p4c-obs-fix-" + suffix, fixtureOnlyCareer.getId(), now
            );

            // 1. Official + quarantined fixture: ONLY official values returned
            CareerMarketProfileResponse profile = marketIntelligenceService.getCareerMarketProfile(officialCareerId, "US");
            assertThat(profile.getAvailability()).isTrue();
            assertThat(profile.getGeography()).isEqualTo("US");
            assertThat(profile.getDataClassification()).isEqualTo("OFFICIAL_RELEASE");
            assertThat(profile.getSalaryRangeLow()).isEqualTo(100000.0);
            assertThat(profile.getMedianSalary()).isEqualTo(130000.0);
            assertThat(profile.getSalaryRangeHigh()).isEqualTo(165000.0);
            assertThat(profile.getSalaryRangeLow()).isLessThanOrEqualTo(profile.getMedianSalary());
            assertThat(profile.getMedianSalary()).isLessThanOrEqualTo(profile.getSalaryRangeHigh());

            // 2. Fixture-only career: quarantined, never exposes synthetic salary
            CareerMarketProfileResponse fixtureOnly = marketIntelligenceService.getCareerMarketProfile(fixtureOnlyCareerId, "US");
            assertThat(fixtureOnly.getAvailability()).isFalse();
            assertThat(fixtureOnly.getCoverage()).isEqualTo("UNAVAILABLE");
            assertThat(fixtureOnly.getDataClassification()).isEqualTo("DEVELOPMENT_FIXTURE");
            assertThat(fixtureOnly.getMedianSalary()).isNull();

            // 3. Empty career with zero observations: honest UNAVAILABLE
            CareerMarketProfileResponse missing = marketIntelligenceService.getCareerMarketProfile(emptyCareerId, "US");
            assertThat(missing.getAvailability()).isFalse();
            assertThat(missing.getCoverage()).isEqualTo("UNAVAILABLE");
            assertThat(missing.getDataClassification()).isEqualTo("UNAVAILABLE");
            assertThat(missing.getMedianSalary()).isNull();
        } finally {
            jdbcTemplate.update("DELETE FROM market_observations WHERE id LIKE 'p4c-obs-%'");
            cleanupPublishedTestCareer(officialCareerId, runId, null);
            cleanupPublishedTestCareer(fixtureOnlyCareerId, null, null);
            cleanupPublishedTestCareer(emptyCareerId, null, null);
        }
    }

    @Test
    @Order(4)
    @DisplayName("Scenario C: Student assessment change -> deterministic V5 recalculation & recommendation history; confidence reflects evidence coverage")
    void scenarioC_studentEvidenceToV5Recommendations() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String userId = "p4c-user-" + suffix;

        try {
            User user = userRepository.save(User.builder()
                    .id(userId).email(userId + "@test.local")
                    .passwordHash("test-hash-not-used-for-login")
                    .name("P4C Test Student")
                    .role(UserRole.STUDENT).isActive(true).isVerified(true)
                    .build());

            List<QuestionResponse> questions = questionnaireService.getActiveQuestionnaire();
            assertThat(questions).isNotEmpty();

            List<QuestionAnswerRequest.AnswerItem> firstAnswers = questions.stream()
                    .filter(q -> q.getOptions() != null && !q.getOptions().isEmpty())
                    .map(q -> QuestionAnswerRequest.AnswerItem.builder()
                            .questionId(q.getId())
                            .selectedOptionIds(List.of(q.getOptions().get(0).getId()))
                            .build())
                    .toList();
            questionnaireService.saveUserAnswers(user.getId(), QuestionAnswerRequest.builder().answers(firstAnswers).build());

            List<CareerMatchResponse> run1 = careerDiscoveryService.calculateAndPersistCareerMatches(user.getId());
            List<CareerMatchResponse> run1Repeat = careerDiscoveryService.calculateAndPersistCareerMatches(user.getId());
            assertThat(run1).isNotEmpty();
            assertThat(run1.get(0).getCareerId()).isEqualTo(run1Repeat.get(0).getCareerId());
            assertThat(run1.get(0).getMatchScore()).isEqualTo(run1Repeat.get(0).getMatchScore());
            assertThat(run1.get(0).getConfidenceLevel()).isIn("HIGH", "MEDIUM", "LOW");

            // Change every question's selected option to its last option
            List<QuestionAnswerRequest.AnswerItem> secondAnswers = questions.stream()
                    .filter(q -> q.getOptions() != null && q.getOptions().size() > 1)
                    .map(q -> QuestionAnswerRequest.AnswerItem.builder()
                            .questionId(q.getId())
                            .selectedOptionIds(List.of(q.getOptions().get(q.getOptions().size() - 1).getId()))
                            .build())
                    .toList();
            questionnaireService.saveUserAnswers(user.getId(), QuestionAnswerRequest.builder().answers(secondAnswers).build());

            List<CareerMatchResponse> run2 = careerDiscoveryService.recalculateMatches(user.getId());
            assertThat(run2).isNotEmpty();

            Integer runCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM recommendation_runs WHERE user_id = ?", Integer.class, user.getId());
            assertThat(runCount).isGreaterThanOrEqualTo(3);
            Integer currentCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM recommendation_runs WHERE user_id = ? AND status = 'CURRENT'",
                    Integer.class, user.getId());
            assertThat(currentCount).isEqualTo(1);
        } finally {
            cleanupTestUser(userId);
        }
    }

    @Test
    @Order(5)
    @DisplayName("Scenario D: Roadmap generation -> task completion/note persist across reload; resource OPENED does not mutate completion")
    void scenarioD_roadmapPersistenceAndResourceIsolation() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String userId = "p4c-rm-user-" + suffix;

        try {
            User user = userRepository.save(User.builder()
                    .id(userId).email(userId + "@test.local")
                    .passwordHash("test-hash-not-used-for-login")
                    .name("P4C Roadmap Student")
                    .role(UserRole.STUDENT).isActive(true).isVerified(true)
                    .build());

            String targetCareerId = careerRepository.findByIsActiveTrue().stream().findFirst()
                    .orElseThrow().getId();
            targetCareerService.setTargetCareer(user.getId(), targetCareerId);

            CareerRoadmapResponse generated = roadmapService.generateAndPersistRoadmap(user.getId(), 6, 8);
            assertThat(generated.getId()).isNotBlank();
            assertThat(generated.getPhases()).isNotEmpty();

            List<RoadmapTaskResponse> allTasks = generated.getPhases().stream()
                    .flatMap(p -> p.getMilestones().stream())
                    .flatMap(m -> m.getTasks().stream())
                    .toList();
            assertThat(allTasks).isNotEmpty();
            RoadmapTaskResponse firstTask = allTasks.get(0);
            RoadmapTaskResponse secondTask = allTasks.size() > 1 ? allTasks.get(1) : null;

            roadmapService.completeTask(user.getId(), firstTask.getId(),
                    TaskCompletionRequest.builder().completed(true).note("Completed in P4C").build());
            roadmapService.addNoteToTask(user.getId(), firstTask.getId(),
                    TaskNoteRequest.builder().note("Verified reload note").build());

            CareerRoadmapResponse reloaded = roadmapService.getRoadmapById(user.getId(), generated.getId());
            RoadmapTaskResponse reloadedTask = reloaded.getPhases().stream()
                    .flatMap(p -> p.getMilestones().stream())
                    .flatMap(m -> m.getTasks().stream())
                    .filter(t -> t.getId().equals(firstTask.getId()))
                    .findFirst().orElseThrow();
            assertThat(reloadedTask.getStatus()).isEqualTo("COMPLETED");
            assertThat(reloadedTask.getNote()).isEqualTo("Verified reload note");
            assertThat(reloaded.getProgressPercentage()).isGreaterThan(0);

            if (secondTask != null) {
                Optional<LearningResource> anyRes = learningResourceRepository.findAll().stream().findFirst();
                if (anyRes.isPresent()) {
                    learningResourceService.trackInteraction(user.getId(), anyRes.get().getId(),
                            UserResourceTrackRequest.builder()
                                    .taskId(secondTask.getId())
                                    .interactionType("OPENED")
                                    .build());
                    CareerRoadmapResponse afterOpen = roadmapService.getRoadmapById(user.getId(), generated.getId());
                    RoadmapTaskResponse stillOpen = afterOpen.getPhases().stream()
                            .flatMap(p -> p.getMilestones().stream())
                            .flatMap(m -> m.getTasks().stream())
                            .filter(t -> t.getId().equals(secondTask.getId()))
                            .findFirst().orElseThrow();
                    assertThat(stillOpen.getStatus()).isNotEqualTo("COMPLETED");
                }
            }
        } finally {
            cleanupTestUser(userId);
        }
    }

    @Test
    @Order(6)
    @DisplayName("Scenario E: Deactivating a career removes it from active student discovery while preserving historical external mappings")
    void scenarioE_withdrawalPreservesHistoricalMappings() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String careerId = "p4c-withdraw-" + suffix;

        try {
            Career career = careerRepository.save(Career.builder()
                    .id(careerId).title("P4C Withdraw Role " + suffix)
                    .category("Other").description("Disposable withdrawal test career.")
                    .demoScope("SECONDARY").isActive(true).build());
            mappingRepository.save(CareerExternalMapping.builder()
                    .id(UUID.randomUUID().toString()).career(career).source("ONET")
                    .externalId("15-9998.00").sourceVersion("31.1")
                    .mappingConfidence("MEDIUM").reviewStatus("VERIFIED").build());

            assertThat(careerService.getActiveCareers()).extracting(CareerResponse::getId).contains(careerId);

            career.setIsActive(false);
            careerRepository.save(career);

            assertThat(careerService.getActiveCareers()).extracting(CareerResponse::getId).doesNotContain(careerId);
            assertThat(mappingRepository.findByCareerIdAndSourceAndExternalId(careerId, "ONET", "15-9998.00"))
                    .isPresent();
        } finally {
            cleanupPublishedTestCareer(careerId, null, null);
        }
    }
}
