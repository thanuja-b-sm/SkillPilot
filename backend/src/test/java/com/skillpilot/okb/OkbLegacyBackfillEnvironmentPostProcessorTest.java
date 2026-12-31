package com.skillpilot.okb;

import com.skillpilot.service.okb.OkbLegacyBackfillEnvironmentPostProcessor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Phase 2 Stage G safety correction (G-AUD-1):
 * Verifies the pre-DataSource / pre-Flyway EnvironmentPostProcessor fails closed
 * before any JDBC connection or Flyway migration can run.
 */
class OkbLegacyBackfillEnvironmentPostProcessorTest {

    private final OkbLegacyBackfillEnvironmentPostProcessor processor =
            new OkbLegacyBackfillEnvironmentPostProcessor();
    private final SpringApplication app = new SpringApplication();

    private MockEnvironment activeEnv(Map<String, Object> props) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("okb-legacy-backfill");
        env.getPropertySources().addFirst(new MapPropertySource("test-cli", props));
        return env;
    }

    @Test
    void inactiveProfileDoesNotInterfereWithNormalStartup() {
        MockEnvironment env = new MockEnvironment();
        // Even with default/active URL and no backfill mode, normal startup is unaffected
        env.getPropertySources().addFirst(new MapPropertySource("app-default", Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot?useSSL=false"
        )));
        assertThatCode(() -> processor.postProcessEnvironment(env, app)).doesNotThrowAnyException();
    }

    @Test
    void missingDatasourceUrlFailsClosed() {
        MockEnvironment env = activeEnv(Map.of(
                "skillpilot.okb.backfill.mode", "dry-run"
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAIL-CLOSED")
                .hasMessageContaining("explicitly configured");
    }

    @Test
    void applicationYmlDefaultFallbackFailsClosedWhenDbUrlUnset() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("okb-legacy-backfill");
        env.getPropertySources().addFirst(new MapPropertySource("application.yml", Map.of(
                "skillpilot.okb.backfill.mode", "dry-run",
                "spring.datasource.url", "${DB_URL:jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false}"
        )));
        assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Default application.yml fallback is forbidden");
    }

    @Test
    void activeSkillpilotUrlFailsClosed() {
        MockEnvironment env = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot?useSSL=false",
                "skillpilot.okb.backfill.mode", "dry-run"
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("skillpilot")
                .hasMessageContaining("Only disposable schema 'skillpilot_test' is permitted");
    }

    @Test
    void skillpilotDevUrlFailsClosed() {
        MockEnvironment env = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot_dev?useSSL=false",
                "skillpilot.okb.backfill.mode", "dry-run"
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("skillpilot_dev");
    }

    @Test
    void skillpilotE2eUrlFailsClosed() {
        MockEnvironment env = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot_e2e?useSSL=false",
                "skillpilot.okb.backfill.mode", "dry-run"
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("skillpilot_e2e");
    }

    @Test
    void malformedJdbcUrlsFailClosed() {
        for (String badUrl : new String[]{
                "not-a-jdbc-url",
                "jdbc:h2:mem:skillpilot_test",
                "jdbc:mysql://localhost:3306/",
                "jdbc:mysql:///skillpilot_test",
                "jdbc:mysql://localhost:3306/skillpilot_test/extra",
                "jdbc:mysql://localhost:3306/skillpilot_test;drop"
        }) {
            MockEnvironment env = activeEnv(Map.of(
                    "spring.datasource.url", badUrl,
                    "skillpilot.okb.backfill.mode", "dry-run"
            ));
            assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                    .as("Expected failure for URL: %s", badUrl)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("FAIL-CLOSED");
        }
    }

    @Test
    void missingOrInvalidModeFailsClosed() {
        MockEnvironment missingMode = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false"
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(missingMode, app))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FAIL-CLOSED");

        MockEnvironment invalidMode = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false",
                "skillpilot.okb.backfill.mode", "apply"
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(invalidMode, app))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FAIL-CLOSED");
    }

    @Test
    void missingOperatorForExecuteFailsClosed() {
        MockEnvironment env = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false",
                "skillpilot.okb.backfill.mode", "execute",
                "skillpilot.okb.backfill.operator", "   "
        ));
        assertThatThrownBy(() -> processor.postProcessEnvironment(env, app))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("operator");
    }

    @Test
    void validSkillpilotTestDryRunAndExecutePass() {
        MockEnvironment dryRunEnv = activeEnv(Map.of(
                "spring.datasource.url", "jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false&serverTimezone=UTC",
                "skillpilot.okb.backfill.mode", "dry-run"
        ));
        assertThatCode(() -> processor.postProcessEnvironment(dryRunEnv, app)).doesNotThrowAnyException();

        MockEnvironment execEnv = activeEnv(Map.of(
                "DB_URL", "jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false&serverTimezone=UTC",
                "spring.datasource.url", "${DB_URL:jdbc:mysql://localhost:3306/skillpilot?useSSL=false}",
                "skillpilot.okb.backfill.mode", "execute",
                "skillpilot.okb.backfill.operator", "verified-cli-operator"
        ));
        assertThatCode(() -> processor.postProcessEnvironment(execEnv, app)).doesNotThrowAnyException();
    }

    @Test
    void springBootStartupInvokesPostProcessorViaSpringFactoriesBeforeDataSourceOrFlyway() {
        SpringApplication realApp = new SpringApplication(com.skillpilot.SkillPilotApplication.class);
        realApp.setWebApplicationType(org.springframework.boot.WebApplicationType.NONE);
        assertThatThrownBy(() -> realApp.run(
                "--spring.profiles.active=okb-legacy-backfill",
                "--skillpilot.okb.backfill.enabled=true",
                "--skillpilot.okb.backfill.mode=dry-run",
                "--spring.datasource.url=jdbc:mysql://unreachable-host-should-never-connect:3306/skillpilot_dev"
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FAIL-CLOSED")
                .hasMessageContaining("skillpilot_dev");
    }
}
