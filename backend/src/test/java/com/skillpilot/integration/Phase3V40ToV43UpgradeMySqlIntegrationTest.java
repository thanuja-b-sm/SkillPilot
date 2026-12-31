package com.skillpilot.integration;

import com.skillpilot.SkillPilotApplication;
import com.skillpilot.config.FlywayMigrationSafetyConfiguration;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Phase 3 Stage 3.E: Permanent opt-in real MySQL 8.0.42 V40 -> V43 upgrade & constraint test.
 *
 * - Strictly fails closed unless the active JDBC catalog is exactly 'skillpilot_test'.
 * - Seeds representative V40 user/legacy skill/roadmap rows.
 * - Verifies FlywayMigrationSafetyConfiguration.inspectReadOnly reports UPGRADE_ALLOWED,
 *   targetVersion=43, pending=[V41, V42, V43], zero destructive migrations.
 * - Upgrades V40 -> V43 and confirms legacy data preservation verbatim.
 * - Verifies sp-discovery-v1 seed counts (24 L1 + 12 L2 = 36 items, 3 adaptive rules).
 * - Verifies MySQL CHECK constraint rejects proficiency_level < 0 and > 5.
 * - Validates Hibernate ddl-auto=validate via a real SpringApplication context.
 */
@EnabledIfSystemProperty(named = "skillpilot.run.phase3.mysql.tests", matches = "true")
class Phase3V40ToV43UpgradeMySqlIntegrationTest {

    private static final String REQUIRED_SCHEMA = "skillpilot_test";

    @Test
    void genuineV40ToV43UpgradePreservesLegacyDataAndEnforcesCheckConstraints() throws Exception {
        String url = requireEnv("E2E_DB_URL");
        String user = requireEnv("E2E_DB_USERNAME");
        String pass = System.getenv("E2E_DB_PASSWORD");
        if (pass == null) {
            throw new IllegalStateException("ABORTING: E2E_DB_PASSWORD environment variable is required.");
        }

        DriverManagerDataSource ds = new DriverManagerDataSource(url, user, pass);
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");

        try (Connection conn = ds.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !REQUIRED_SCHEMA.equalsIgnoreCase(catalog.trim())) {
                throw new IllegalStateException(
                        "ABORTING: Phase 3 V40->V43 upgrade test MUST run ONLY on '" + REQUIRED_SCHEMA
                                + "', got '" + catalog + "'.");
            }
            System.out.println("PHASE3_MYSQL_IDENTITY: " + conn.getMetaData().getDatabaseProductName()
                    + " " + conn.getMetaData().getDatabaseProductVersion() + " schema=" + catalog);
        }

        JdbcTemplate jdbc = new JdbcTemplate(ds);

        // 1. Migrate to V40 baseline
        Flyway flywayV40 = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .target("40")
                .load();
        flywayV40.migrate();

        // 2. Seed representative V40 data (including legacy user_skills)
        jdbc.update("INSERT INTO users (id, name, email, password_hash, role, is_verified, is_active, created_at, updated_at) "
                + "VALUES ('p3-upg-u1', 'Phase3 Upgrade User', 'p3.upg@skillpilot.test', 'hash', 'STUDENT', 1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");

        String sampleSkillId = jdbc.queryForObject("SELECT id FROM skills ORDER BY id LIMIT 1", String.class);
        jdbc.update("INSERT INTO user_skills (id, user_id, skill_id, level, source, confidence) "
                + "VALUES ('p3-leg-sk1', 'p3-upg-u1', ?, 3, 'PROFILE', 'HIGH')", sampleSkillId);

        Integer careersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM careers", Integer.class);
        List<Map<String, Object>> legacySkillsBefore = jdbc.queryForList(
                "SELECT id, user_id, skill_id, level, source, confidence FROM user_skills WHERE user_id = 'p3-upg-u1'");
        assertThat(legacySkillsBefore).hasSize(1);

        // 3. Read-only Flyway safety inspection against V40
        Flyway flywayLatest = Flyway.configure()
                .dataSource(ds)
                .locations("classpath:db/migration")
                .load();
        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(ds, flywayLatest);
        assertThat(report.isUpgradeBlocked()).isFalse();
        assertThat(report.getCompatibilityStatus()).isEqualTo("UPGRADE_ALLOWED");
        assertThat(report.getCurrentVersion()).isEqualTo("40");
        assertThat(report.getTargetVersion()).isEqualTo("43");
        assertThat(report.getPendingVersions()).containsExactly("V41", "V42", "V43");
        assertThat(report.getPendingDestructiveMigrations()).isEmpty();

        // 4. Upgrade V40 -> V43
        flywayLatest.migrate();

        // 5. Verify legacy data untouched
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM careers", Integer.class)).isEqualTo(careersBefore);
        List<Map<String, Object>> legacySkillsAfter = jdbc.queryForList(
                "SELECT id, user_id, skill_id, level, source, confidence FROM user_skills WHERE user_id = 'p3-upg-u1'");
        assertThat(legacySkillsAfter).isEqualTo(legacySkillsBefore);

        // 6. Verify V42 sp-discovery-v1 seed counts
        Integer totalItems = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_assessment_items i JOIN pg_assessment_versions v ON i.version_id = v.id WHERE v.version_code = 'sp-discovery-v1'",
                Integer.class);
        Integer l1Items = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_assessment_items i JOIN pg_assessment_versions v ON i.version_id = v.id WHERE v.version_code = 'sp-discovery-v1' AND i.level = 'LEVEL_1'",
                Integer.class);
        Integer l2Items = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_assessment_items i JOIN pg_assessment_versions v ON i.version_id = v.id WHERE v.version_code = 'sp-discovery-v1' AND i.level = 'LEVEL_2'",
                Integer.class);
        Integer rules = jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_adaptive_rules r JOIN pg_assessment_versions v ON r.version_id = v.id WHERE v.version_code = 'sp-discovery-v1'",
                Integer.class);
        assertThat(totalItems).isEqualTo(36);
        assertThat(l1Items).isEqualTo(24);
        assertThat(l2Items).isEqualTo(12);
        assertThat(rules).isEqualTo(3);

        // 7. Verify MySQL CHECK constraint on student_skill_evidence.proficiency_level (NULL and 0..5 allowed; -1 and 6 rejected)
        jdbc.update("INSERT INTO student_skill_evidence (id, user_id, skill_id, proficiency_level, evidence_source, verification_status, title, is_archived, created_at, updated_at) "
                + "VALUES ('p3-ev-null', 'p3-upg-u1', ?, NULL, 'COURSEWORK', 'UNVERIFIED', 'Null prof', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", sampleSkillId);
        jdbc.update("INSERT INTO student_skill_evidence (id, user_id, skill_id, proficiency_level, evidence_source, verification_status, title, is_archived, created_at, updated_at) "
                + "VALUES ('p3-ev-zero', 'p3-upg-u1', ?, 0, 'SELF_REPORT', 'UNVERIFIED', 'Zero prof', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", sampleSkillId);

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO student_skill_evidence (id, user_id, skill_id, proficiency_level, evidence_source, verification_status, title, is_archived, created_at, updated_at) "
                        + "VALUES ('p3-ev-neg', 'p3-upg-u1', ?, -1, 'SELF_REPORT', 'UNVERIFIED', 'Invalid neg', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", sampleSkillId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("chk_sse_prof_range");

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO student_skill_evidence (id, user_id, skill_id, proficiency_level, evidence_source, verification_status, title, is_archived, created_at, updated_at) "
                        + "VALUES ('p3-ev-six', 'p3-upg-u1', ?, 6, 'SELF_REPORT', 'UNVERIFIED', 'Invalid six', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", sampleSkillId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("chk_sse_prof_range");

        // 8. Validate Hibernate ddl-auto=validate against the upgraded MySQL V43 schema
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
            System.out.println("PHASE3_MYSQL_HIBERNATE_VALIDATE: PASS");
        }
    }

    private static String requireEnv(String key) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) {
            throw new IllegalStateException("ABORTING: Missing required env var " + key);
        }
        return v;
    }
}
