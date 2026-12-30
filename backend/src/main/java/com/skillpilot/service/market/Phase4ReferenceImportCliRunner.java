package com.skillpilot.service.market;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Repeatable, opt-in, profile-gated CLI runner for backend reference-data staging
 * (O*NET 31.1 Phase 4 ICT expansion bundle and future compatible releases).
 *
 * SAFETY:
 * - Normal application startup NEVER loads or triggers this runner.
 * - Requires BOTH profile 'phase4-reference-import' AND
 *   property 'skillpilot.phase4.import.enabled=true'.
 * - Requires explicit 'skillpilot.phase4.import.mode' = 'dry-run' or 'execute'.
 * - Requires explicit non-blank 'skillpilot.phase4.import.operator' for 'execute'.
 * - Stages newly discovered candidates strictly as PENDING_REVIEW; NEVER approves
 *   or publishes careers automatically, and NEVER overwrites existing admin decisions
 *   or historical O*NET 31.0 records.
 */
@Component
@Profile("phase4-reference-import")
@ConditionalOnProperty(prefix = "skillpilot.phase4.import", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class Phase4ReferenceImportCliRunner implements ApplicationRunner {

    private final Phase4CandidateStagingService stagingService;

    @Value("${skillpilot.phase4.import.mode:}")
    private String mode;

    @Value("${skillpilot.phase4.import.operator:}")
    private String operator;

    @Value("${skillpilot.phase4.import.bundle-path:}")
    private String bundlePath;

    @Override
    public void run(ApplicationArguments args) {
        String normalizedMode = validateMode(mode);
        Path targetPath = (bundlePath != null && !bundlePath.isBlank())
                ? Path.of(bundlePath.trim())
                : stagingService.resolveDefaultBundlePath();

        if ("dry-run".equals(normalizedMode)) {
            Phase4CandidateStagingService.StagingSummary preview = stagingService.dryRunBundlePath(targetPath);
            log.info("Phase 4 reference import [DRY-RUN]: path={}, source={}, release={}, total={}, wouldImport={}, wouldSkipExisting={}, sha256={}",
                    targetPath, preview.source(), preview.sourceRelease(), preview.totalInBundle(),
                    preview.importedCount(), preview.skippedExistingCount(), preview.bundleSha256());
            return;
        }

        String validatedOperator = validateOperator(operator);
        Phase4CandidateStagingService.StagingSummary result = stagingService.stageBundlePath(targetPath, validatedOperator);
        log.info("Phase 4 reference import [EXECUTE]: runId={}, path={}, source={}, release={}, total={}, imported={}, skippedExisting={}, operator={}, sha256={}",
                result.ingestionRunId(), targetPath, result.source(), result.sourceRelease(),
                result.totalInBundle(), result.importedCount(), result.skippedExistingCount(),
                validatedOperator, result.bundleSha256());
    }

    static String validateMode(String rawMode) {
        if (rawMode == null || rawMode.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "skillpilot.phase4.import.mode is required ('dry-run' or 'execute').");
        }
        String normalized = rawMode.trim().toLowerCase(Locale.ROOT);
        if (!"dry-run".equals(normalized) && !"execute".equals(normalized)) {
            throw new IllegalArgumentException(
                    "Invalid skillpilot.phase4.import.mode: '" + rawMode + "'. Allowed: 'dry-run', 'execute'.");
        }
        return normalized;
    }

    static String validateOperator(String rawOperator) {
        if (rawOperator == null || rawOperator.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "skillpilot.phase4.import.operator must be non-blank for mode='execute'.");
        }
        return rawOperator.trim();
    }
}
