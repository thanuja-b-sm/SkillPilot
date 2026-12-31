package com.skillpilot.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class FlywayMigrationSafetyConfigurationTest {

    @Test
    void permitsFreshEmptyDatabaseBeforeFlywayCreatesItsHistory() {
        DriverManagerDataSource dataSource = source("fresh");
        Flyway flyway = flyway(dataSource, null);

        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(dataSource, flyway);
        assertFalse(report.isUpgradeBlocked());
        assertEquals("FRESH_INSTALL_ALLOWED", report.getCompatibilityStatus());
        assertDoesNotThrow(() -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, flyway));
    }

    @Test
    void blocksV10WhenLegacyTablesContainDataAndFormatsVersionCleanly() throws Exception {
        DriverManagerDataSource dataSource = source("v10");
        flyway(dataSource, "9").migrate();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE legacy_dummy (id VARCHAR(10))");
            statement.execute("CREATE TABLE audit_logs (id VARCHAR(10) PRIMARY KEY)");
            statement.executeUpdate("INSERT INTO audit_logs (id) VALUES ('a1')");
        }
        Flyway pending = flyway(dataSource, null);

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
        assertTrue(error.getMessage().contains("V10 is pending"));
        assertFalse(error.getMessage().contains("VV10"));
    }

    @Test
    void blocksV12WhenUsersOrLegacyCareerColumnsContainData() throws Exception {
        DriverManagerDataSource dataSource = source("v12_users");
        flyway(dataSource, "11").migrate();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users (id, name, email, password_hash) VALUES ('u1', 'Student', 's@example.test', 'hash')");
        }
        Flyway pending = flyway(dataSource, null);

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
        assertTrue(error.getMessage().contains("V12 is pending"));
    }

    @Test
    void blocksV13WhenDroppedProfileColumnContainsData() throws Exception {
        DriverManagerDataSource dataSource = source("v13_dob");
        flyway(dataSource, "12").migrate();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users (id, name, email, password_hash, bio) VALUES ('u1', 'Student', 's2@example.test', 'hash', 'Real student bio')");
        }
        Flyway pending = flyway(dataSource, null);

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
        assertTrue(error.getMessage().contains("V13 is pending"));
        assertTrue(error.getMessage().contains("users.bio"));
    }

    @Test
    void blocksV15WhenSkillCategoryFreeTextColumnContainsData() throws Exception {
        DriverManagerDataSource dataSource = source("v15_cat");
        flyway(dataSource, "14").migrate();
        Flyway pending = flyway(dataSource, null);

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
        assertTrue(error.getMessage().contains("V15 is pending"));
        assertTrue(error.getMessage().contains("skills.category"));
    }

    @Test
    void blocksV16WhenPendingResetWouldDeleteUserSkillEvidence() throws Exception {
        DriverManagerDataSource dataSource = source("populated_v15");
        flyway(dataSource, "15").migrate();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users (id, name, email, password_hash) VALUES ('qa-user', 'QA Student', 'qa.student@example.test', 'not-a-real-password-hash')");
            statement.executeUpdate("INSERT INTO user_skills (id, user_id, skill_id, level) VALUES ('qa-skill', 'qa-user', 'python', 2)");
        }
        Flyway pending = flyway(dataSource, null);

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
        assertTrue(error.getMessage().contains("V16 is pending"));
        assertTrue(error.getMessage().contains("would be deleted"));
    }

    @Test
    void blocksV17WhenRoadmapRecordsExist() throws Exception {
        DriverManagerDataSource dataSource = source("populated_v16");
        flyway(dataSource, "16").migrate();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO users (id, name, email, password_hash) VALUES ('u1', 'Student', 's3@example.test', 'hash')");
            statement.executeUpdate("INSERT INTO user_roadmaps (id, user_id, career_id, overall_timeline) VALUES ('r1', 'u1', 'software-engineer', '6 months')");
        }
        Flyway pending = flyway(dataSource, null);

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
        assertTrue(error.getMessage().contains("V17 is pending"));
    }

    @Test
    void blocksFailedFlywayHistoryRow() throws Exception {
        DriverManagerDataSource dataSource = source("failed_history");
        flyway(dataSource, "33").migrate();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO flyway_schema_history (installed_rank, version, description, type, script, checksum, installed_by, execution_time, success) VALUES (999, '99', 'simulated failure', 'SQL', 'V99__fail.sql', 0, 'sa', 1, FALSE)");
        }
        Flyway pending = flyway(dataSource, null);

        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(dataSource, pending);
        assertTrue(report.isUpgradeBlocked());
        assertEquals("BLOCKED_FAILED_HISTORY", report.getCompatibilityStatus());
        assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, pending));
    }

    @Test
    void blocksExistingSchemaWithoutFlywayHistory() throws Exception {
        DriverManagerDataSource dataSource = source("unmanaged");
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE users (id VARCHAR(36) PRIMARY KEY)");
        }

        FlywayException error = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(dataSource, flyway(dataSource, null)));
        assertTrue(error.getMessage().contains("Flyway history is missing from a non-empty database"));
    }

    @Test
    void reportsUpToDateAndSupportedOnV40SchemaAndUpgradeAllowedFromV33AndV36AndV39() {
        DriverManagerDataSource v33Source = source("upgrade_v33_to_v40");
        flyway(v33Source, "33").migrate();
        var v33Report = FlywayMigrationSafetyConfiguration.inspectReadOnly(v33Source, flyway(v33Source, null));
        assertFalse(v33Report.isUpgradeBlocked());
        assertEquals("UPGRADE_ALLOWED", v33Report.getCompatibilityStatus());
        assertEquals("33", v33Report.getCurrentVersion());

        DriverManagerDataSource v36Source = source("upgrade_v36_to_v40");
        flyway(v36Source, "36").migrate();
        var v36Report = FlywayMigrationSafetyConfiguration.inspectReadOnly(v36Source, flyway(v36Source, null));
        assertFalse(v36Report.isUpgradeBlocked());
        assertEquals("UPGRADE_ALLOWED", v36Report.getCompatibilityStatus());
        assertEquals("36", v36Report.getCurrentVersion());
        assertEquals("52", v36Report.getTargetVersion());
        assertEquals(16, v36Report.getPendingVersions().size());

        DriverManagerDataSource v39Source = source("upgrade_v39_to_v52");
        flyway(v39Source, "39").migrate();
        var v39Report = FlywayMigrationSafetyConfiguration.inspectReadOnly(v39Source, flyway(v39Source, null));
        assertFalse(v39Report.isUpgradeBlocked());
        assertEquals("UPGRADE_ALLOWED", v39Report.getCompatibilityStatus());
        assertEquals("39", v39Report.getCurrentVersion());
        assertEquals(13, v39Report.getPendingVersions().size());

        DriverManagerDataSource dataSource = source("uptodate_v52");
        flyway(dataSource, "52").migrate();
        Flyway flyway = flyway(dataSource, null);

        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(dataSource, flyway);
        assertFalse(report.isUpgradeBlocked());
        assertEquals("UP_TO_DATE", report.getCompatibilityStatus());
        assertEquals("52", report.getCurrentVersion());
        assertEquals("52", report.getTargetVersion());
        assertTrue(report.getPendingVersions().isEmpty());
    }

    @Test
    void blocksPendingUpgradeOnProtectedLiveDatabaseWhenUnauthorized() {
        DriverManagerDataSource liveLike = namedSource("skillpilot");
        flyway(liveLike, "48").migrate();
        Flyway pending = flyway(liveLike, null);

        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(liveLike, pending, false);
        assertTrue(report.isUpgradeBlocked());
        assertEquals("BLOCKED_LIVE_UPGRADE_UNAUTHORIZED", report.getCompatibilityStatus());
        assertTrue(report.getPendingVersions().contains("V49"));

        FlywayException ex = assertThrows(FlywayException.class,
                () -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(liveLike, pending, false));
        assertTrue(ex.getMessage().toLowerCase().contains("skillpilot"));
        assertTrue(ex.getMessage().contains("V49"));
        assertTrue(ex.getMessage().contains(FlywayMigrationSafetyConfiguration.LIVE_UPGRADE_ENV));
    }

    @Test
    void allowsPendingUpgradeOnProtectedLiveDatabaseWhenExplicitlyAuthorized() {
        DriverManagerDataSource liveLike = namedSource("SkillPilot");
        flyway(liveLike, "48").migrate();
        Flyway pending = flyway(liveLike, null);

        var blockedDefault = FlywayMigrationSafetyConfiguration.inspectReadOnly(liveLike, pending);
        assertTrue(blockedDefault.isUpgradeBlocked());
        assertEquals("BLOCKED_LIVE_UPGRADE_UNAUTHORIZED", blockedDefault.getCompatibilityStatus());

        var allowed = FlywayMigrationSafetyConfiguration.inspectReadOnly(liveLike, pending, true);
        assertFalse(allowed.isUpgradeBlocked());
        assertEquals("UPGRADE_ALLOWED", allowed.getCompatibilityStatus());
        assertTrue(allowed.getPendingVersions().contains("V49"));
        assertDoesNotThrow(() -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(liveLike, pending, true));
    }

    @Test
    void allowsProtectedLiveDatabaseWhenNoPendingMigrationsExist() {
        DriverManagerDataSource liveUpToDate = namedSource("SKILLPILOT");
        flyway(liveUpToDate, "52").migrate();
        Flyway flyway = flyway(liveUpToDate, null);

        var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(liveUpToDate, flyway, false);
        assertFalse(report.isUpgradeBlocked());
        assertEquals("UP_TO_DATE", report.getCompatibilityStatus());
        assertTrue(report.getPendingVersions().isEmpty());
        assertDoesNotThrow(() -> FlywayMigrationSafetyConfiguration.inspectDatabaseBeforeMigration(liveUpToDate, flyway, false));
    }

    @Test
    void preservesExistingBehaviorForDisposableDatabases() {
        for (String name : new String[]{"skillpilot_stage71_verify", "skillpilot_test_guard", "skillpilot_e2e_guard"}) {
            DriverManagerDataSource ds = namedSource(name);
            flyway(ds, "48").migrate();
            Flyway pending = flyway(ds, null);

            var report = FlywayMigrationSafetyConfiguration.inspectReadOnly(ds, pending, false);
            assertFalse(report.isUpgradeBlocked(), "Expected disposable DB to remain allowed: " + name);
            assertEquals("UPGRADE_ALLOWED", report.getCompatibilityStatus());
            assertTrue(report.getPendingVersions().contains("V49"));
        }
    }

    private static DriverManagerDataSource namedSource(String name) {
        DriverManagerDataSource ds = new DriverManagerDataSource("jdbc:h2:mem:" + name
                + ";DB_CLOSE_DELAY=-1;MODE=MySQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE", "sa", "");
        try (Connection c = ds.getConnection(); Statement s = c.createStatement()) {
            s.execute("DROP ALL OBJECTS");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to reset H2 database " + name, e);
        }
        return ds;
    }

    private static DriverManagerDataSource source(String suffix) {
        return new DriverManagerDataSource("jdbc:h2:mem:migration_safety_" + suffix
                + ";DB_CLOSE_DELAY=-1;MODE=MySQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE", "sa", "");
    }

    private static Flyway flyway(DriverManagerDataSource source, String target) {
        var configuration = Flyway.configure().dataSource(source).locations("classpath:db/migration");
        if (target != null) configuration.target(target);
        return configuration.load();
    }
}
