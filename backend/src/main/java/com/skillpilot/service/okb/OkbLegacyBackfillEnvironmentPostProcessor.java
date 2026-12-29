package com.skillpilot.service.okb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;

import java.net.URI;
import java.util.Arrays;
import java.util.Locale;

/**
 * Phase 2 Stage G safety correction (G-AUD-1):
 * Pre-DataSource / pre-Flyway fail-closed guard for the one-shot legacy backfill CLI.
 *
 * Activates ONLY when the 'okb-legacy-backfill' profile is explicitly active.
 * Rejects missing URLs, application.yml defaults, malformed JDBC URLs, any schema other
 * than 'skillpilot_test', invalid/missing mode, and blank operator on 'execute' BEFORE
 * Spring opens any JDBC connection or runs Flyway migrations.
 */
public class OkbLegacyBackfillEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    public static final String PROFILE_NAME = "okb-legacy-backfill";
    public static final String REQUIRED_SCHEMA = "skillpilot_test";

    @Override
    public int getOrder() {
        // Run after ConfigDataEnvironmentPostProcessor so CLI args, env vars, and YAML are loaded,
        // while still executing well before ApplicationContext refreshes DataSource or Flyway beans.
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        boolean active = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> PROFILE_NAME.equalsIgnoreCase(p.trim()));
        if (!active) {
            return;
        }

        // 1. Require explicit mode ('dry-run' or 'execute')
        String mode = OkbLegacyBackfillCliRunner.validateMode(
                environment.getProperty("skillpilot.okb.backfill.mode"));

        // 2. Require explicit non-blank operator for 'execute'
        if ("execute".equals(mode)) {
            OkbLegacyBackfillCliRunner.validateOperator(
                    environment.getProperty("skillpilot.okb.backfill.operator"));
        }

        // 3. Reject omitted/default datasource URL (even if application.yml provides a ${DB_URL:...} fallback)
        if (!isDatasourceUrlExplicitlyConfigured(environment)) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: spring.datasource.url (or DB_URL) must be explicitly configured when profile '"
                            + PROFILE_NAME + "' is active. Default application.yml fallback is forbidden.");
        }

        String rawUrl = environment.getProperty("spring.datasource.url");
        validateJdbcUrlTargetsDisposableSchema(rawUrl);
    }

    static boolean isDatasourceUrlExplicitlyConfigured(ConfigurableEnvironment environment) {
        String dbUrl = environment.getProperty("DB_URL");
        if (dbUrl != null && !dbUrl.trim().isEmpty()) {
            return true;
        }
        for (PropertySource<?> ps : environment.getPropertySources()) {
            Object val = ps.getProperty("spring.datasource.url");
            if (val != null) {
                String str = val.toString().trim();
                // Reject application.yml's unresolved default placeholder when DB_URL is unset
                if (str.startsWith("${DB_URL:")) {
                    return false;
                }
                if (!str.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    static String validateJdbcUrlTargetsDisposableSchema(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: spring.datasource.url is missing or blank. Only disposable schema '"
                            + REQUIRED_SCHEMA + "' is permitted.");
        }
        String url = rawUrl.trim();
        if (!url.toLowerCase(Locale.ROOT).startsWith("jdbc:mysql://")) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: Malformed or unsupported JDBC URL '" + sanitizeUrl(url)
                            + "'. Expected 'jdbc:mysql://<host>[:<port>]/" + REQUIRED_SCHEMA + "'.");
        }

        String stripped = url.substring("jdbc:".length());
        URI uri;
        try {
            uri = URI.create(stripped);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: Malformed JDBC URL '" + sanitizeUrl(url) + "'.", ex);
        }

        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: JDBC URL is missing host: '" + sanitizeUrl(url) + "'.");
        }

        String path = uri.getPath();
        if (path == null || path.isBlank() || "/".equals(path)) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: JDBC URL is missing database schema name: '" + sanitizeUrl(url) + "'.");
        }

        String schema = path.startsWith("/") ? path.substring(1) : path;
        if (schema.contains("/") || schema.contains(";") || schema.contains(",") || schema.isBlank()) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: Ambiguous or malformed database schema segment in JDBC URL: '"
                            + sanitizeUrl(url) + "'.");
        }

        if (!REQUIRED_SCHEMA.equalsIgnoreCase(schema)) {
            throw new IllegalStateException(
                    "FAIL-CLOSED: Refusing to start OKB legacy backfill against database schema '" + schema
                            + "'. Only disposable schema '" + REQUIRED_SCHEMA + "' is permitted.");
        }
        return schema;
    }

    private static String sanitizeUrl(String url) {
        int q = url.indexOf('?');
        return q >= 0 ? url.substring(0, q) + "?..." : url;
    }
}
