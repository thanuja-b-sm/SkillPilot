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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 4 Stage 4.E: Opt-in real MySQL 8.0.42 V43 -> V45 upgrade & Hibernate validate test.
 * Strictly fails closed unless JDBC catalog is exactly 'skillpilot_test'.
 */
@EnabledIfSystemProperty(named = "skillpilot.run.phase4.mysql.tests", matches = "true")
class Phase4V43ToV45UpgradeMySqlIntegrationTest {

    private static final String REQUIRED_SCHEMA = "skillpilot_test";

    @Test
    void genuineV43ToV45UpgradePreservesPhase3DataAndPassesHibernateValidate() throws Exception {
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
                throw new IllegalStateException("ABORTING: Must run ONLY on '" + REQUIRED_SCHEMA + "', got '" + catalog + "'.");
            }
            System.out.println("PHASE4_MYSQL_IDENTITY: " + conn.getMetaData().getDatabaseProductName()
                    + " " + conn.getMetaData().getDatabaseProductVersion() + " schema=" + catalog);
        }

        JdbcTemplate jdbc = new JdbcTemplate(ds);

        // 1. Migrate to V43 baseline
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("43").load().migrate();
        Integer itemsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM pg_assessment_items", Integer.class);
        Integer careersBefore = jdbc.queryForObject("SELECT COUNT(*) FROM careers", Integer.class);

        // 2. Inspect V43 -> V45 safety
        Flyway flywayLatest = Flyway.configure().dataSource(ds).locations("classpath:db/migration").load();
        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(ds, flywayLatest);
        assertThat(report.isUpgradeBlocked()).isFalse();
        assertThat(report.getCompatibilityStatus()).isEqualTo("UPGRADE_ALLOWED");
        assertThat(report.getCurrentVersion()).isEqualTo("43");
        assertThat(report.getTargetVersion()).isEqualTo("45");
        assertThat(report.getPendingVersions()).containsExactly("V44", "V45");

        // 3. Upgrade V43 -> V45
        flywayLatest.migrate();

        // 4. Verify Phase 3 & catalog preserved, config seeded, work-values empty
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM pg_assessment_items", Integer.class)).isEqualTo(itemsBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM careers", Integer.class)).isEqualTo(careersBefore);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM phase4_scoring_configurations WHERE config_version = 'phase4-v1.0' AND is_active = TRUE",
                Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM career_work_value_profiles", Integer.class)).isEqualTo(0);

        // 5. Hibernate ddl-auto=validate on V45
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
            System.out.println("PHASE4_MYSQL_HIBERNATE_VALIDATE: PASS");
        }
    }

    private static String requireEnv(String key) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) throw new IllegalStateException("Missing env var " + key);
        return v;
    }
}
