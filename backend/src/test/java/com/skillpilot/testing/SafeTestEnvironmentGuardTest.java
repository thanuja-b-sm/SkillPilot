package com.skillpilot.testing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SafeTestEnvironmentGuardTest {

    @Test
    void allowsExplicitlyListedDisposableSchemas() {
        assertDoesNotThrow(() -> SafeTestEnvironmentGuard.assertSafeTestDatabase("skillpilot_e2e", "skillpilot_e2e,skillpilot_test", true));
        assertDoesNotThrow(() -> SafeTestEnvironmentGuard.assertSafeTestDatabase("SKILLPILOT_TEST", "skillpilot_e2e,skillpilot_test", true));
    }

    @Test
    void rejectsProtectedAndUnlistedSchemas() {
        assertThrows(IllegalStateException.class,
                () -> SafeTestEnvironmentGuard.assertSafeTestDatabase("skillpilot", "skillpilot,skillpilot_e2e", true));
        assertThrows(IllegalStateException.class,
                () -> SafeTestEnvironmentGuard.assertSafeTestDatabase("skillpilot_dev", "skillpilot_dev,skillpilot_e2e", true));
        assertThrows(IllegalStateException.class,
                () -> SafeTestEnvironmentGuard.assertSafeTestDatabase("random_schema", "skillpilot_e2e,skillpilot_test", true));
    }

    @Test
    void rejectsWhenResetFlagIsDisabled() {
        assertThrows(IllegalStateException.class,
                () -> SafeTestEnvironmentGuard.assertSafeTestDatabase("skillpilot_e2e", "skillpilot_e2e", false));
    }
}
