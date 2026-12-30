package com.skillpilot.config;

import lombok.Builder;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationState;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Fails closed before Flyway can apply historical migrations that may remove user or catalog data. */
@Configuration
@Slf4j
public class FlywayMigrationSafetyConfiguration {

    public static final String LATEST_SCHEMA_VERSION = "50";
    public static final String PROTECTED_LIVE_SCHEMA = "skillpilot";
    public static final String LIVE_UPGRADE_ENV = "FLYWAY_ALLOW_LIVE_UPGRADE";
    public static final String LIVE_UPGRADE_PROPERTY = "skillpilot.flyway.allow-live-upgrade";
    private static final Set<String> DESTRUCTIVE_VERSIONS = Set.of("10", "12", "13", "15", "16", "17");

    private static final List<String> V10_DROPPED_TABLES = List.of(
            "activity_events", "admin_notifications", "admin_users", "ai_bookmarks", "ai_conversations",
            "ai_messages", "ai_prompt_templates", "ai_settings", "ai_usage_logs", "assessment_progress",
            "audit_logs", "bookmarked_resources", "career_categories", "career_goals", "career_matching_rules",
            "career_preferences", "career_recommendations", "career_skills", "education_records", "experience_records",
            "favorite_careers", "feature_flags", "interview_sessions", "learning_effort_reference", "learning_resources",
            "learning_streaks", "milestone_completion", "permissions", "progress_checkpoints", "question_categories",
            "readiness_snapshots", "recommendation_history", "resume_analysis_results", "resume_uploads", "roadmap_history",
            "roadmap_milestones", "roadmaps", "role_permissions", "roles", "saved_careers", "skill_gap_history",
            "skill_gap_reports", "system_metrics", "user_answers", "user_profiles", "user_roles", "user_skill_ratings",
            "weekly_learning_goals");

    private static final List<String> V12_DROPPED_TEMPLATE_TABLES = List.of(
            "roadmap_phase_goals", "roadmap_phase_templates", "roadmap_templates");

    private static final List<String> V12_DROPPED_CAREER_COLUMNS = List.of(
            "growth_rate", "average_salary", "demand_level");

    private static final List<String> V13_DROPPED_USER_COLUMNS = List.of(
            "date_of_birth", "target_focus", "bio", "certifications", "portfolio_url");

    private static final List<String> V16_WIPED_TABLES = List.of(
            "career_skill_requirements", "career_typical_roles", "career_prerequisites", "question_skill_mappings",
            "question_options", "user_question_answers", "user_target_careers", "career_match_results", "saved_careers",
            "user_roadmap_milestones", "user_roadmaps", "user_career_interests", "user_interest_domains", "user_skills",
            "questions", "careers", "skills", "skill_categories");

    private static final List<String> V17_ROADMAP_TABLES = List.of(
            "user_roadmap_milestones", "user_roadmaps", "roadmap_activity", "roadmap_tasks", "roadmap_milestones",
            "roadmap_phases", "roadmaps", "skill_prerequisites", "skill_learning_profiles");

    @Bean
    FlywayMigrationStrategy safeFlywayMigrationStrategy(DataSource dataSource, Environment environment) {
        return flyway -> {
            boolean allowLiveUpgrade = Boolean.parseBoolean(
                    environment.getProperty(LIVE_UPGRADE_PROPERTY,
                            environment.getProperty(LIVE_UPGRADE_ENV, "false")));
            inspectDatabaseBeforeMigration(dataSource, flyway, allowLiveUpgrade);
            flyway.migrate();
        };
    }

    public static void inspectDatabaseBeforeMigration(DataSource dataSource, Flyway flyway) {
        inspectDatabaseBeforeMigration(dataSource, flyway, false);
    }

    public static void inspectDatabaseBeforeMigration(DataSource dataSource, Flyway flyway, boolean allowLiveUpgrade) {
        DatabaseSafetyReport report = inspectReadOnly(dataSource, flyway, allowLiveUpgrade);
        log.info("Database safety preflight: product={} {}, schema={}, flywayHistory={}, currentVersion={}, pendingCount={}, status={}",
                report.getDatabaseProduct(), report.getDatabaseVersion(), report.getSchemaName(),
                report.isHasFlywayHistory(), report.getCurrentVersion(), report.getPendingVersions().size(),
                report.getCompatibilityStatus());
        if (report.isUpgradeBlocked()) {
            throw blocked(String.join(" | ", report.getBlockReasons()));
        }
    }

    public static DatabaseSafetyReport inspectReadOnly(DataSource dataSource, Flyway flyway) {
        return inspectReadOnly(dataSource, flyway, false);
    }

    public static DatabaseSafetyReport inspectReadOnly(DataSource dataSource, Flyway flyway, boolean allowLiveUpgrade) {
        List<String> reasons = new ArrayList<>();
        List<String> pendingVersions = new ArrayList<>();
        List<String> pendingDestructive = new ArrayList<>();
        String dbProduct = "unknown";
        String dbVersion = "unknown";
        String schemaName = "unknown";
        boolean hasHistory = false;
        String currentVersion = "NONE";
        String compatibilityStatus = "SUPPORTED";

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            dbProduct = safe(metadata.getDatabaseProductName());
            dbVersion = safe(metadata.getDatabaseProductVersion());
            schemaName = safe(connection.getCatalog() != null ? connection.getCatalog() : connection.getSchema());

            Set<String> tables = tableNames(metadata, connection.getCatalog());
            hasHistory = tables.contains("flyway_schema_history");
            List<String> applicationTables = tables.stream()
                    .filter(name -> !name.equals("flyway_schema_history"))
                    .toList();

            if (!hasHistory && !applicationTables.isEmpty()) {
                reasons.add("Flyway history is missing from a non-empty database (" + applicationTables.size()
                        + " tables detected). Restore or baseline it only after a reviewed schema and data assessment.");
                return buildReport(dbProduct, dbVersion, schemaName, false, "UNMANAGED",
                        pendingVersions, pendingDestructive, "BLOCKED_UNMANAGED_SCHEMA", true, reasons);
            }
            if (!hasHistory) {
                return buildReport(dbProduct, dbVersion, schemaName, false, "EMPTY",
                        pendingVersions, pendingDestructive, "FRESH_INSTALL_ALLOWED", false, reasons);
            }

            MigrationInfoService info = flyway.info();
            MigrationInfo current = info.current();
            if (current != null && current.getVersion() != null) {
                currentVersion = current.getVersion().getVersion();
            }

            boolean failed = Arrays.stream(info.applied())
                    .anyMatch(m -> m.getState().isFailed());
            boolean futureFailed = Arrays.stream(info.all())
                    .anyMatch(m -> m.getState() == MigrationState.FUTURE_FAILED);
            boolean missingApplied = Arrays.stream(info.applied())
                    .anyMatch(m -> m.getState() == MigrationState.MISSING_SUCCESS || m.getState() == MigrationState.MISSING_FAILED);

            if (failed || futureFailed) {
                reasons.add("Flyway history contains a failed migration. Automatic retry is disabled; inspect the partial schema and follow the recovery guide before repair.");
                compatibilityStatus = "BLOCKED_FAILED_HISTORY";
            }
            if (missingApplied) {
                reasons.add("Flyway history references an applied migration script that is missing from this build. Do not modify history automatically.");
                compatibilityStatus = "BLOCKED_INCOMPATIBLE_HISTORY";
            }

            for (MigrationInfo migration : info.pending()) {
                if (migration.getVersion() != null) {
                    String ver = migration.getVersion().getVersion();
                    pendingVersions.add("V" + ver);
                    if (DESTRUCTIVE_VERSIONS.contains(ver)) {
                        pendingDestructive.add(ver);
                    }
                }
            }

            for (String version : pendingDestructive) {
                switch (version) {
                    case "10" -> checkPopulated(connection, tables, V10_DROPPED_TABLES, "10",
                            "legacy tables slated for removal contain data", reasons);
                    case "12" -> {
                        if (rowCount(connection, tables, "users") > 0) {
                            reasons.add("V12 is pending and users exist. It deletes named demo accounts and rewrites profile defaults; an operator must migrate this database through a reviewed data-preserving path.");
                        }
                        checkColumnsPopulated(connection, metadata, "careers", V12_DROPPED_CAREER_COLUMNS, "12",
                                "legacy career market columns slated for removal contain data", reasons);
                        checkPopulated(connection, tables, V12_DROPPED_TEMPLATE_TABLES, "12",
                                "roadmap template tables slated for removal contain data", reasons);
                    }
                    case "13" -> checkColumnsPopulated(connection, metadata, "users", V13_DROPPED_USER_COLUMNS, "13",
                            "deprecated user profile columns slated for removal contain data", reasons);
                    case "15" -> {
                        if (columnExists(metadata, connection.getCatalog(), "skills", "category")
                                && hasNonNullValue(connection, "skills", "category")) {
                            reasons.add("V15 is pending and skills.category contains free-text data. It reassigns categories with a fallback and drops skills.category; verify category mapping before upgrading.");
                        }
                    }
                    case "16" -> checkPopulated(connection, tables, V16_WIPED_TABLES, "16",
                            "user-linked career, assessment, roadmap, or master catalog data would be deleted", reasons);
                    case "17" -> checkPopulated(connection, tables, V17_ROADMAP_TABLES, "17",
                            "roadmap or skill-prerequisite records slated for rebuild contain data", reasons);
                    default -> reasons.add("An unclassified destructive migration is pending: V" + version);
                }
            }

            if (!pendingVersions.isEmpty()
                    && PROTECTED_LIVE_SCHEMA.equalsIgnoreCase(schemaName)
                    && !allowLiveUpgrade) {
                reasons.add("Protected live database '" + schemaName + "' has pending Flyway migration(s): "
                        + String.join(", ", pendingVersions)
                        + ". Automatic migration is blocked unless " + LIVE_UPGRADE_ENV + "=true"
                        + " (or -D" + LIVE_UPGRADE_PROPERTY + "=true) is explicitly authorized after taking a verified backup.");
                if ("SUPPORTED".equals(compatibilityStatus)) {
                    compatibilityStatus = "BLOCKED_LIVE_UPGRADE_UNAUTHORIZED";
                }
            }

            if (!reasons.isEmpty() && "SUPPORTED".equals(compatibilityStatus)) {
                compatibilityStatus = "BLOCKED_DESTRUCTIVE_MIGRATION";
            } else if (reasons.isEmpty()) {
                compatibilityStatus = pendingVersions.isEmpty() ? "UP_TO_DATE" : "UPGRADE_ALLOWED";
            }

            return buildReport(dbProduct, dbVersion, schemaName, true, currentVersion,
                    pendingVersions, pendingDestructive.stream().map(v -> "V" + v).toList(),
                    compatibilityStatus, !reasons.isEmpty(), reasons);
        } catch (FlywayException e) {
            throw e;
        } catch (SQLException e) {
            throw new FlywayException("Database safety preflight could not inspect the schema; Flyway migration was not started.", e);
        }
    }

    private static DatabaseSafetyReport buildReport(String dbProduct, String dbVersion, String schemaName,
                                                    boolean hasHistory, String currentVersion,
                                                    List<String> pendingVersions, List<String> pendingDestructive,
                                                    String status, boolean blocked, List<String> reasons) {
        return DatabaseSafetyReport.builder()
                .databaseProduct(dbProduct)
                .databaseVersion(dbVersion)
                .schemaName(schemaName)
                .hasFlywayHistory(hasHistory)
                .currentVersion(currentVersion)
                .targetVersion(LATEST_SCHEMA_VERSION)
                .pendingVersions(pendingVersions)
                .pendingDestructiveMigrations(pendingDestructive)
                .compatibilityStatus(status)
                .upgradeBlocked(blocked)
                .blockReasons(reasons)
                .guidance(blocked
                        ? "Do not bypass this safeguard. Preserve the database, take a native MySQL backup, verify restore in isolation, and follow docs/setup/SAFE_DATABASE_UPGRADE_GUIDE.md."
                        : "Schema is compatible with the current SkillPilot release.")
                .build();
    }

    private static void checkColumnsPopulated(Connection connection, DatabaseMetaData metadata, String table,
                                              List<String> columns, String version, String reason,
                                              List<String> reasons) throws SQLException {
        if (!tableNames(metadata, connection.getCatalog()).contains(table)) return;
        List<String> populated = new ArrayList<>();
        for (String column : columns) {
            if (columnExists(metadata, connection.getCatalog(), table, column)
                    && hasNonNullValue(connection, table, column)) {
                populated.add(table + "." + column);
            }
        }
        if (!populated.isEmpty()) {
            reasons.add("V" + version + " is pending and " + reason + " (" + String.join(", ", populated)
                    + "). Migration stopped before Flyway changed the database.");
        }
    }

    private static void checkPopulated(Connection connection, Set<String> tables, List<String> candidates,
                                       String version, String reason, List<String> reasons) throws SQLException {
        List<String> populated = new ArrayList<>();
        for (String table : candidates) {
            if (tables.contains(table) && rowCount(connection, tables, table) > 0) populated.add(table);
        }
        if (!populated.isEmpty()) {
            reasons.add("V" + version + " is pending and " + reason + " (" + String.join(", ", populated)
                    + "). Migration stopped before Flyway changed the database.");
        }
    }

    private static long rowCount(Connection connection, Set<String> tables, String table) throws SQLException {
        if (!tables.contains(table)) return 0;
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM `" + table + "`")) {
            return result.next() ? result.getLong(1) : 0;
        }
    }

    private static boolean hasNonNullValue(Connection connection, String table, String column) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT 1 FROM `" + table + "` WHERE `" + column + "` IS NOT NULL LIMIT 1")) {
            return result.next();
        }
    }

    private static boolean columnExists(DatabaseMetaData metadata, String catalog, String table, String column) throws SQLException {
        for (String tablePattern : List.of(table, table.toUpperCase(Locale.ROOT))) {
            try (ResultSet columns = metadata.getColumns(catalog, null, tablePattern, "%")) {
                while (columns.next()) if (column.equalsIgnoreCase(columns.getString("COLUMN_NAME"))) return true;
            }
        }
        return false;
    }

    private static Set<String> tableNames(DatabaseMetaData metadata, String catalog) throws SQLException {
        HashSet<String> names = new HashSet<>();
        try (ResultSet result = metadata.getTables(catalog, null, "%", new String[]{"TABLE"})) {
            while (result.next()) {
                String schema = result.getString("TABLE_SCHEM");
                if (schema != null && !schema.equalsIgnoreCase("PUBLIC")) continue;
                names.add(result.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
            }
        }
        return names;
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "unknown" : value;
    }

    private static FlywayException blocked(String message) {
        return new FlywayException("Database safety preflight blocked startup before migration: " + message
                + " See docs/setup/SAFE_DATABASE_UPGRADE_GUIDE.md.");
    }

    @Value
    @Builder
    public static class DatabaseSafetyReport {
        String databaseProduct;
        String databaseVersion;
        String schemaName;
        boolean hasFlywayHistory;
        String currentVersion;
        String targetVersion;
        List<String> pendingVersions;
        List<String> pendingDestructiveMigrations;
        String compatibilityStatus;
        boolean upgradeBlocked;
        List<String> blockReasons;
        String guidance;
    }
}
