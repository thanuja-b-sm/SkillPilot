package com.skillpilot.testing;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fail-closed guard ensuring destructive test resets and synthetic E2E accounts
 * can ONLY operate against explicitly allowlisted disposable test schemas.
 */
public final class SafeTestEnvironmentGuard {

    private static final Set<String> FORBIDDEN_SCHEMAS = Set.of(
            "skillpilot", "skillpilot_dev", "skillpilot_prod", "production", "mysql", "information_schema", "performance_schema", "sys"
    );

    private SafeTestEnvironmentGuard() {}

    public static void assertSafeTestDatabase(String schemaName, String allowedDatabasesCsv, boolean allowReset) {
        if (!allowReset) {
            throw new IllegalStateException("Test database reset/seeding is disabled (skillpilot.testing.allow-reset=false).");
        }
        if (schemaName == null || schemaName.isBlank()) {
            throw new IllegalStateException("Database schema name is empty; refusing test reset/seeding.");
        }
        String normalized = schemaName.trim().toLowerCase(Locale.ROOT);
        if (FORBIDDEN_SCHEMAS.contains(normalized)) {
            throw new IllegalStateException("REFUSED: '" + schemaName + "' is a protected database schema. Test operations aborted.");
        }
        Set<String> allowlist = parseAllowlist(allowedDatabasesCsv);
        if (!allowlist.contains(normalized)) {
            throw new IllegalStateException("REFUSED: '" + schemaName + "' is not in skillpilot.testing.allowed-databases "
                    + allowlist + ". Test operations aborted.");
        }
    }

    public static Set<String> parseAllowlist(String csv) {
        if (csv == null || csv.isBlank()) return Set.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .map(s -> s.toLowerCase(Locale.ROOT))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toSet());
    }
}
