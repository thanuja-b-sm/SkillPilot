package com.skillpilot.integration;

import com.skillpilot.SkillPilotApplication;
import com.skillpilot.config.FlywayMigrationSafetyConfiguration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 2 Stage H.1: Permanent opt-in real MySQL 8.0.42 V36 -> V40 upgrade rehearsal.
 *
 * - Strictly fails closed unless the active JDBC catalog is exactly 'skillpilot_test'.
 * - Creates a genuine non-empty V36 database using Flyway target=36.
 * - Preserves 40 career_external_mappings, careers, skills, questions, and representative
 *   assessment + roadmap rows seeded at V36.
 * - Verifies FlywayMigrationSafetyConfiguration.inspectReadOnly reports UPGRADE_ALLOWED,
 *   targetVersion=40, pending=[V37, V38, V39, V40], and zero pending destructive migrations.
 * - Upgrades V36 -> V40, verifies verbatim row preservation, and validates the upgraded
 *   schema with Hibernate ddl-auto=validate via a real SpringApplication context.
 */
@EnabledIfSystemProperty(named = "skillpilot.run.okb.upgrade.mysql.tests", matches = "true")
class OkbV36ToV40UpgradeMySqlIntegrationTest {

    private static final String REQUIRED_SCHEMA = "skillpilot_test";

    @Test
    void genuineV36ToV40UpgradePreservesDataAndPassesHibernateValidate() throws Exception {
        String url = requireEnv("E2E_DB_URL");
        String user = requireEnv("E2E_DB_USERNAME");
        String pass = System.getenv("E2E_DB_PASSWORD");
        if (pass == null) {
            throw new IllegalStateException("ABORTING: E2E_DB_PASSWORD environment variable is required.");
        }

        DriverManagerDataSource ds = new DriverManagerDataSource(url, user, pass);
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");

        // Fail closed unless JDBC catalog is strictly 'skillpilot_test'
        try (Connection conn = ds.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !REQUIRED_SCHEMA.equalsIgnoreCase(catalog.trim())) {
                throw new IllegalStateException(
                        "ABORTING: V36->V40 upgrade test MUST run ONLY on '" + REQUIRED_SCHEMA
                                + "', got '" + catalog + "'.");
            }
            String product = conn.getMetaData().getDatabaseProductName() + " "
                    + conn.getMetaData().getDatabaseProductVersion();
            System.out.println("STAGE_H1_DB_IDENTITY: " + product + " schema=" + catalog);
        }

        JdbcTemplate jdbc = new JdbcTemplate(ds);

        // 1. Initialize genuine V36 schema
        Flyway flywayV36 = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .target("36")
                .load();
        flywayV36.migrate();

        // 2. Seed representative V36 assessment & roadmap rows alongside master catalog data
        jdbc.update("INSERT INTO users (id, name, email, password_hash, role, is_verified, is_active, created_at, updated_at) "
                + "VALUES ('h1-stu-1', 'Stage H1 Student', 'h1.student@skillpilot.test', 'hash', 'STUDENT', 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");

        String sampleQuestionId = jdbc.queryForObject(
                "SELECT id FROM questions ORDER BY id LIMIT 1", String.class);
        String sampleOptionId = jdbc.queryForObject(
                "SELECT id FROM question_options WHERE question_id = ? ORDER BY id LIMIT 1", String.class, sampleQuestionId);
        String optionJson = "[\"" + sampleOptionId + "\"]";
        jdbc.update("INSERT INTO user_question_answers (id, user_id, question_id, selected_option_ids, source, confidence, created_at, updated_at) "
                + "VALUES ('h1-ans-1', 'h1-stu-1', ?, ?, 'QUESTIONNAIRE', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                sampleQuestionId, optionJson);

        jdbc.update("INSERT INTO roadmaps (id, user_id, target_career_id, duration_months, duration_weeks, weekly_hours, "
                + "weekly_capacity_hours, planning_budget_hours, planned_hours, start_date, expected_end_date, status, "
                + "algorithm_version, adaptive_status, created_at, updated_at) "
                + "VALUES ('h1-rm-1', 'h1-stu-1', 'software-engineer', 6, 24, 8, 6.8, 163.2, 160.0, '2026-01-01', '2026-06-30', "
                + "'ACTIVE', 'Adaptive Roadmap v5.0', 'ON_TRACK', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");

        // 3. Snapshot pre-upgrade V36 state
        List<Map<String, Object>> legacyBefore = jdbc.queryForList(
                "SELECT id, career_id, source, external_id, source_version, mapping_confidence, review_status, mapping_rationale "
                        + "FROM career_external_mappings ORDER BY id");
        assertThat(legacyBefore).hasSize(40);

        Integer careersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM careers", Integer.class);
        Integer skillsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM skills", Integer.class);
        Integer questionsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class);
        List<Map<String, Object>> answersBefore = jdbc.queryForList(
                "SELECT id, user_id, question_id, selected_option_ids, source, confidence FROM user_question_answers WHERE id = 'h1-ans-1'");
        List<Map<String, Object>> roadmapsBefore = jdbc.queryForList(
                "SELECT id, user_id, target_career_id, duration_months, duration_weeks, status, algorithm_version FROM roadmaps WHERE id = 'h1-rm-1'");

        assertThat(careersBefore).isPositive();
        assertThat(skillsBefore).isPositive();
        assertThat(questionsBefore).isPositive();
        assertThat(answersBefore).hasSize(1);
        assertThat(roadmapsBefore).hasSize(1);

        // 4. Inspect pre-upgrade safety report (V36 -> V40)
        Flyway flywayLatest = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .load();
        var preReport = FlywayMigrationSafetyConfiguration.inspectReadOnly(ds, flywayLatest);
        System.out.println("STAGE_H1_PRE_UPGRADE: status=" + preReport.getCompatibilityStatus()
                + " current=" + preReport.getCurrentVersion()
                + " target=" + preReport.getTargetVersion()
                + " pending=" + preReport.getPendingVersions()
                + " destructive=" + preReport.getPendingDestructiveMigrations());

        assertThat(preReport.isUpgradeBlocked()).isFalse();
        assertThat(preReport.getCompatibilityStatus()).isEqualTo("UPGRADE_ALLOWED");
        assertThat(preReport.getCurrentVersion()).isEqualTo("36");
        assertThat(preReport.getTargetVersion()).isEqualTo("40");
        assertThat(preReport.getPendingVersions()).containsExactly("V37", "V38", "V39", "V40");
        assertThat(preReport.getPendingDestructiveMigrations()).isEmpty();

        // 5. Execute real V36 -> V40 upgrade
        var migrateResult = flywayLatest.migrate();
        assertThat(migrateResult.migrationsExecuted).isEqualTo(4);
        assertThat(migrateResult.targetSchemaVersion).isEqualTo("40");

        var postReport = FlywayMigrationSafetyConfiguration.inspectReadOnly(ds, flywayLatest);
        assertThat(postReport.isUpgradeBlocked()).isFalse();
        assertThat(postReport.getCompatibilityStatus()).isEqualTo("UP_TO_DATE");
        assertThat(postReport.getCurrentVersion()).isEqualTo("40");
        assertThat(postReport.getTargetVersion()).isEqualTo("40");
        assertThat(postReport.getPendingVersions()).isEmpty();

        // 6. Verify verbatim preservation of all V36 pre-existing data
        List<Map<String, Object>> legacyAfter = jdbc.queryForList(
                "SELECT id, career_id, source, external_id, source_version, mapping_confidence, review_status, mapping_rationale "
                        + "FROM career_external_mappings ORDER BY id");
        assertThat(legacyAfter).isEqualTo(legacyBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM careers", Integer.class)).isEqualTo(careersBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM skills", Integer.class)).isEqualTo(skillsBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM questions", Integer.class)).isEqualTo(questionsBefore);
        assertThat(jdbc.queryForList(
                "SELECT id, user_id, question_id, selected_option_ids, source, confidence FROM user_question_answers WHERE id = 'h1-ans-1'"))
                .isEqualTo(answersBefore);
        assertThat(jdbc.queryForList(
                "SELECT id, user_id, target_career_id, duration_months, duration_weeks, status, algorithm_version FROM roadmaps WHERE id = 'h1-rm-1'"))
                .isEqualTo(roadmapsBefore);

        System.out.println("STAGE_H1_PRESERVATION: legacy=" + legacyAfter.size()
                + " careers=" + careersBefore + " skills=" + skillsBefore
                + " questions=" + questionsBefore + " answers=1 roadmaps=1");

        // 7. Verify Hibernate ddl-auto=validate passes cleanly against upgraded V40 schema
        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(SkillPilotApplication.class)
                .profiles("e2e")
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.datasource.url=" + url,
                        "--spring.datasource.username=" + user,
                        "--spring.datasource.password=" + pass,
                        "--spring.flyway.enabled=true",
                        "--spring.jpa.hibernate.ddl-auto=validate",
                        "--skillpilot.scheduling.enabled=false"
                )) {
            assertThat(ctx.isActive()).isTrue();
            System.out.println("STAGE_H1_HIBERNATE_VALIDATE: PASS");
        }
    }

    private static String requireEnv(String key) {
        String val = System.getenv(key);
        if (val == null || val.isBlank()) {
            throw new IllegalStateException("ABORTING: Required environment variable '" + key + "' is missing.");
        }
        return val.trim();
    }
}
