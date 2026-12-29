package com.skillpilot.service.okb;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;

/**
 * Phase 2 Stage G.2: One-shot, explicitly enabled, profile-gated CLI runner for the
 * legacy career_external_mappings -> okb_occupation_mappings backfill.
 *
 * SAFETY:
 * - Normal application startup NEVER loads or triggers this bean.
 * - Requires BOTH profile 'okb-legacy-backfill' AND property 'skillpilot.okb.backfill.enabled=true'.
 * - Requires explicit 'skillpilot.okb.backfill.mode' = 'dry-run' or 'execute' (fails closed otherwise).
 * - Requires explicit non-blank 'skillpilot.okb.backfill.operator' for 'execute' (no generic fallback).
 * - Positively verifies the active JDBC catalog is strictly 'skillpilot_test' before running.
 * - Zero REST endpoints added.
 */
@Component
@Profile("okb-legacy-backfill")
@ConditionalOnProperty(prefix = "skillpilot.okb.backfill", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class OkbLegacyBackfillCliRunner implements ApplicationRunner {

    public static final String REQUIRED_DISPOSABLE_SCHEMA = "skillpilot_test";

    private final DataSource dataSource;
    private final OkbLegacyMappingBackfillService backfillService;

    @Value("${skillpilot.okb.backfill.mode:}")
    private String mode;

    @Value("${skillpilot.okb.backfill.operator:}")
    private String operator;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        String normalizedMode = validateMode(mode);
        String catalog = verifyDisposableDatabase();

        if ("dry-run".equals(normalizedMode)) {
            log.info("OKB legacy backfill CLI starting: mode=dry-run, schema={}", catalog);
            OkbLegacyMappingBackfillService.BackfillReport report = backfillService.dryRun();
            logReport("DRY-RUN", catalog, null, report);
            return;
        }

        String validatedOperator = validateOperator(operator);
        log.info("OKB legacy backfill CLI reconciliation preview before live execute: schema={}, operator={}",
                catalog, validatedOperator);
        OkbLegacyMappingBackfillService.BackfillReport preview = backfillService.dryRun();
        logReport("PRE-EXECUTE RECONCILIATION", catalog, validatedOperator, preview);

        OkbLegacyMappingBackfillService.BackfillReport executed = backfillService.execute(validatedOperator);
        logReport("EXECUTE", catalog, validatedOperator, executed);
    }

    public String executeWithParameters(String requestedMode, String requestedOperator) throws SQLException {
        String normalizedMode = validateMode(requestedMode);
        String catalog = verifyDisposableDatabase();

        if ("dry-run".equals(normalizedMode)) {
            OkbLegacyMappingBackfillService.BackfillReport report = backfillService.dryRun();
            logReport("DRY-RUN", catalog, null, report);
            return formatReport("DRY-RUN", catalog, null, report);
        }

        String validatedOperator = validateOperator(requestedOperator);
        OkbLegacyMappingBackfillService.BackfillReport preview = backfillService.dryRun();
        logReport("PRE-EXECUTE RECONCILIATION", catalog, validatedOperator, preview);

        OkbLegacyMappingBackfillService.BackfillReport executed = backfillService.execute(validatedOperator);
        logReport("EXECUTE", catalog, validatedOperator, executed);
        return formatReport("EXECUTE", catalog, validatedOperator, executed);
    }

    static String validateMode(String rawMode) {
        if (rawMode == null || rawMode.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "FAIL-CLOSED: Explicit skillpilot.okb.backfill.mode is required ('dry-run' or 'execute').");
        }
        String normalized = rawMode.trim().toLowerCase(Locale.ROOT);
        if (!"dry-run".equals(normalized) && !"execute".equals(normalized)) {
            throw new IllegalArgumentException(
                    "FAIL-CLOSED: Unsupported skillpilot.okb.backfill.mode='" + rawMode
                            + "'. Allowed values: 'dry-run' or 'execute'.");
        }
        return normalized;
    }

    static String validateOperator(String rawOperator) {
        if (rawOperator == null || rawOperator.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "FAIL-CLOSED: Explicit non-blank skillpilot.okb.backfill.operator is required for live execution.");
        }
        return rawOperator.trim();
    }

    String verifyDisposableDatabase() throws SQLException {
        try (Connection conn = dataSource.getConnection()) {
            String catalog = conn.getCatalog();
            if (catalog == null || !REQUIRED_DISPOSABLE_SCHEMA.equalsIgnoreCase(catalog.trim())) {
                throw new IllegalStateException(
                        "FAIL-CLOSED: Refusing to run OKB legacy backfill on database schema '" + catalog
                                + "'. Only disposable schema '" + REQUIRED_DISPOSABLE_SCHEMA + "' is permitted.");
            }
            return catalog.trim();
        }
    }

    private void logReport(String phase, String catalog, String op,
                           OkbLegacyMappingBackfillService.BackfillReport report) {
        log.info("{}", formatReport(phase, catalog, op, report));
    }

    static String formatReport(String phase, String catalog, String op,
                               OkbLegacyMappingBackfillService.BackfillReport r) {
        return String.format(
                "OKB_LEGACY_BACKFILL[%s] schema=%s operator=%s dryRun=%s total=%d eligible=%d excluded=%d "
                        + "(reasons=%s) direct=%d oneToMany=%d plannedInserts=%d inserted=%d alreadyExisting=%d duplicates=%d",
                phase,
                catalog,
                op != null ? op : "n/a",
                r.isDryRun(),
                r.getTotalLegacyRows(),
                r.getEligibleCount(),
                r.getExcludedCount(),
                r.getExclusionReasons(),
                r.getDirectCount(),
                r.getOneToManyCount(),
                r.getPlannedInsertCount(),
                r.getInsertedCount(),
                r.getAlreadyExistingCount(),
                r.getDuplicateIdentityCount()
        );
    }
}
