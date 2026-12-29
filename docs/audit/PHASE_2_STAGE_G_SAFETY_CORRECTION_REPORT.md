# SkillPilot — Phase 2, Stage G Safety Correction Report (G-AUD-1)

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `253ff4d` (`feat(okb): expose admin curation and publication APIs`)
**Status:** **Complete (uncommitted — awaiting owner review)**

---

## 1. Problem Addressed (`G-AUD-1`)

The Stage G final code audit ([PHASE_2_STAGE_G_FINAL_CODE_AUDIT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_G_FINAL_CODE_AUDIT.md)) identified that `OkbLegacyBackfillCliRunner.verifyDisposableDatabase()` ran inside `ApplicationRunner.run(...)` — **after** Spring Boot opened the `DataSource` (defaulting to `skillpilot?createDatabaseIfNotExist=true` in `application.yml`) and ran `FlywayMigrationSafetyConfiguration` → `flyway.migrate()`.

---

## 2. Implemented Correction

### Pre-Startup Guard (Spring Boot `3.2.4` `EnvironmentPostProcessor`)
- **Added:** `backend/src/main/java/com/skillpilot/service/okb/OkbLegacyBackfillEnvironmentPostProcessor.java`
- **Registered:** `backend/src/main/resources/META-INF/spring.factories` (`org.springframework.boot.env.EnvironmentPostProcessor`)
- **Behavior:**
  - Activates **strictly** when profile `okb-legacy-backfill` is active; returns immediately otherwise (zero impact on normal startup).
  - Executes at `Ordered.LOWEST_PRECEDENCE` inside `SpringApplication.prepareEnvironment(...)` — **before** `ApplicationContext` creation, `DataSource` initialization, JDBC connection opening, or Flyway execution.
  - Validates:
    1. `skillpilot.okb.backfill.mode` is strictly `dry-run` or `execute`.
    2. `skillpilot.okb.backfill.operator` is non-blank when `mode=execute`.
    3. `spring.datasource.url` (or `DB_URL`) is **explicitly configured** (rejects `application.yml`'s `${DB_URL:...}` fallback when `DB_URL` is unset).
    4. Parsed JDBC URL is a valid `jdbc:mysql://<host>[:<port>]/<schema>` targeting **strictly** `skillpilot_test` (rejects `skillpilot`, `skillpilot_dev`, `skillpilot_e2e`, missing host/schema, H2, and malformed/ambiguous segments).

### Defense in Depth & CLI Lifecycle
- Retained `OkbLegacyBackfillCliRunner.verifyDisposableDatabase()` untouched as a runtime check against actual JDBC `Connection.getCatalog()`. Both checks must pass.
- Updated documented CLI invocations in [PHASE_2_STAGE_G_IMPLEMENTATION_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_G_IMPLEMENTATION_REPORT.md) to include `--spring.main.web-application-type=none` and explicit `--spring.datasource.url=.../skillpilot_test?...`.

---

## 3. Startup-Order Proof

`OkbLegacyBackfillEnvironmentPostProcessorTest.springBootStartupInvokesPostProcessorViaSpringFactoriesBeforeDataSourceOrFlyway` launches a real `SpringApplication(SkillPilotApplication.class)` with:
- `--spring.profiles.active=okb-legacy-backfill`
- `--skillpilot.okb.backfill.enabled=true`
- `--skillpilot.okb.backfill.mode=dry-run`
- `--spring.datasource.url=jdbc:mysql://unreachable-host-should-never-connect:3306/skillpilot_dev`

Observed stack trace proves failure occurs inside `SpringApplication.prepareEnvironment(...)` before any `DataSource`, JDBC connection, or Flyway bean exists:
```text
java.lang.IllegalStateException: FAIL-CLOSED: Refusing to start OKB legacy backfill against database schema 'skillpilot_dev'. Only disposable schema 'skillpilot_test' is permitted.
    at com.skillpilot.service.okb.OkbLegacyBackfillEnvironmentPostProcessor.validateJdbcUrlTargetsDisposableSchema(...)
    at com.skillpilot.service.okb.OkbLegacyBackfillEnvironmentPostProcessor.postProcessEnvironment(...)
    at org.springframework.boot.env.EnvironmentPostProcessorApplicationListener.onApplicationEnvironmentPreparedEvent(...)
    at org.springframework.boot.SpringApplication.prepareEnvironment(SpringApplication.java:369)
    at org.springframework.boot.SpringApplication.run(SpringApplication.java:329)
```

---

## 4. Verification Results

| Suite | Command | Result |
|---|---|---|
| **Pre-startup guard + Stage G H2** | `.\mvnw.cmd -B test "-Dtest=OkbLegacyBackfillEnvironmentPostProcessorTest,OkbStageGBackfillH2Test"` | **`BUILD SUCCESS`** (`15/15` passed: `11` guard + `4` H2) |
| **Stage G MySQL `8.0.42`** | `OkbStageGMySqlIntegrationTest` on disposable `skillpilot_test` (dropped in `finally`) | **`BUILD SUCCESS`** (`1/1` passed; dry-run, rollback, execute, idempotency, 40 legacy rows preserved) |
| **Full backend Maven suite** | `cd backend; .\mvnw.cmd -B test` | **`BUILD SUCCESS`** (`334` run, `0` failures, `0` errors, `14` skipped) |
| **Whitespace check** | `git diff --check` | Clean (zero warnings) |

### Focused Test Coverage (`OkbLegacyBackfillEnvironmentPostProcessorTest`, 11/11)
- Inactive profile does not interfere with normal startup.
- Missing datasource URL fails closed.
- `application.yml` `${DB_URL:...}` default fallback fails closed when `DB_URL` is unset.
- Active `skillpilot`, `skillpilot_dev`, and `skillpilot_e2e` URLs fail closed.
- Malformed / non-MySQL / ambiguous JDBC URLs fail closed.
- Missing and invalid `mode` fail closed.
- Missing/blank `operator` on `execute` fails closed.
- Valid `skillpilot_test` `dry-run` and `execute` configurations pass.
- Real `SpringApplication.run(...)` invokes the post-processor via `META-INF/spring.factories` before `DataSource` or `Flyway`.

---

## 5. Boundaries Confirmed
- Zero database migrations added (`V1–V40` unchanged).
- Zero REST endpoints added.
- Zero active databases (`skillpilot`, `skillpilot_dev`, `skillpilot_e2e`) accessed.
- All `40` legacy `career_external_mappings` records preserved untouched.
- `local-data/` remains excluded via `.git/info/exclude`.
- No commit, push, merge, deployment, PR, or Stage H work performed.
