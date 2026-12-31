# SkillPilot — Phase 2, Stage G Final Read-Only Code Audit

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `253ff4d` (`feat(okb): expose admin curation and publication APIs`)
**Mode:** Strictly read-only audit — no code, tests, migrations, or existing docs modified; no backfill executed; no active databases accessed; no commits/pushes.

---

## Recommendation

**`NEEDS CORRECTION`**

One **HIGH-severity** startup-ordering safety gap was found in `OkbLegacyBackfillCliRunner`: its `skillpilot_test` database catalog guard executes in `ApplicationRunner.run(...)`, which runs **after** Spring Boot initializes the `DataSource`, executes `FlywayMigrationSafetyConfiguration.safeFlywayMigrationStrategy`, and runs `flyway.migrate()`. If an operator omits or misconfigures `DB_URL`, an active database (e.g., `skillpilot` or `skillpilot_dev`) can be connected to and migrated to `V40` **before** the CLI runner rejects it.

---

## 1. Findings Summary

| ID | Severity | Area | Finding |
|---|---|---|---|
| **G-AUD-1** | **HIGH** | Startup Order / DB Safety | `OkbLegacyBackfillCliRunner.verifyDisposableDatabase()` runs in `ApplicationRunner`, **after** `DataSource` creation (with `createDatabaseIfNotExist=true` default in `application.yml`) and **after** `FlywayMigrationSafetyConfiguration` executes `flyway.migrate()`. An incorrect or omitted `DB_URL` can connect to and migrate an active database before the runner fails closed. |
| **G-AUD-2** | **LOW** | Dry-Run Convenience Overload | `OkbLegacyMappingBackfillService.runBackfill(boolean dryRun, String actorId)` (retained for Stage D compatibility) is annotated `@Transactional` (read-write) rather than `@Transactional(readOnly = true)` when `dryRun == true`. `dryRun()` itself **is** `@Transactional(readOnly = true)`. |
| **G-AUD-3** | **LOW** | One-Shot Process Lifecycle | In `OkbLegacyBackfillCliRunner`, `run(...)` validates `mode` and `catalog`, then returns without closing the web application context unless the caller passes `--spring.main.web-application-type=none`. |
| **G-AUD-4** | **INFO** | Code Inspection | All other Stage G invariants pass (detailed below). |

---

## 2. Priority Safety Question — Detailed Evidence

**Question:** Does the `skillpilot_test` catalog guard execute before Flyway or any other startup process capable of modifying a database? Can an incorrect database URL cause an active database to be accessed or migrated before the CLI runner rejects it?

**Answer: NO — an incorrect or default URL CAN access and migrate an active database before the CLI runner rejects it.**

### Evidence from the Repository
1. **`application.yml` (line 9):**
   ```yaml
   url: ${DB_URL:jdbc:mysql://localhost:3306/skillpilot?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC}
   ```
   When `DB_URL` is omitted, Spring Boot defaults directly to the active `skillpilot` schema with `createDatabaseIfNotExist=true`.
2. **`FlywayMigrationSafetyConfiguration.java` (lines 67–73):**
   ```java
   @Bean
   FlywayMigrationStrategy safeFlywayMigrationStrategy(DataSource dataSource) {
       return flyway -> {
           inspectDatabaseBeforeMigration(dataSource, flyway);
           flyway.migrate();
       };
   }
   ```
   `FlywayMigrationSafetyConfiguration` does **not** restrict schema names to `skillpilot_test` when the `okb-legacy-backfill` profile is active, and `V37–V40` are not in `DESTRUCTIVE_VERSIONS` (`10, 12, 13, 15, 16, 17`). Therefore, on an active database at `V36`, `flyway.migrate()` would be **allowed** (`UPGRADE_ALLOWED`) and would migrate `V37–V40`.
3. **`OkbLegacyBackfillCliRunner.java` (lines 33, 47–49, 108–118):**
   Implements `ApplicationRunner`. Spring Boot invokes `ApplicationRunner.run(...)` only **after** `ApplicationContext` refresh completes — i.e., **after**:
   - `DataSource` creation and connection pool initialization
   - `FlywayMigrationInitializer` → `safeFlywayMigrationStrategy` → `flyway.migrate()`
   - Hibernate `ddl-auto: validate`
   - Embedded servlet container startup (unless `web-application-type=none`)

### Smallest Safe Correction (Proposed — NOT Implemented)
1. **Add a minimal `EnvironmentPostProcessor`** (active **only** when profile `okb-legacy-backfill` is enabled) registered in `backend/src/main/resources/META-INF/spring.factories` that executes **before** `DataSource` creation and **before** `Flyway`:
   - Parses the effective `spring.datasource.url` and strictly verifies the JDBC database name equals `skillpilot_test` (case-insensitive exact match). Rejects missing/default `skillpilot`, `skillpilot_dev`, `skillpilot_e2e`, or any ambiguous URL **before any TCP/JDBC connection is opened**.
   - Validates `skillpilot.okb.backfill.mode` (`dry-run` or `execute`) and non-blank `skillpilot.okb.backfill.operator` when `mode=execute` before startup proceeds.
   - Optionally sets/requires `spring.flyway.enabled=false` or verifies catalog before Flyway in `FlywayMigrationSafetyConfiguration` as defense-in-depth.
2. **Retain `OkbLegacyBackfillCliRunner.verifyDisposableDatabase()`** as a second runtime defense-in-depth check against the actual JDBC `Connection.getCatalog()`.
3. **Add unit tests** proving the `EnvironmentPostProcessor` fails fast for: omitted `DB_URL`, `skillpilot`, `skillpilot_dev`, `skillpilot_e2e`, malformed URLs, missing/invalid `mode`, and missing `operator` on `execute` — and succeeds for valid `jdbc:mysql://localhost:3306/skillpilot_test?...`.

---

## 3. Verification of All Other Audit Criteria

| Criterion | Result | Evidence |
|---|---|---|
| **Normal startup cannot trigger runner** | **PASS** | `OkbLegacyBackfillCliRunner` requires both `@Profile("okb-legacy-backfill")` and `@ConditionalOnProperty(prefix="skillpilot.okb.backfill", name="enabled", havingValue="true")`. |
| **Dry-run performs zero writes** | **PASS** | `OkbLegacyMappingBackfillService.dryRun()` is annotated `@Transactional(readOnly = true)`, returns early before `createPendingOccupationMapping(...)`, reports `plannedInsertCount=17`, `insertedCount=0`, and creates `0` audit events. |
| **Execute requires explicit operator & mode** | **PASS** | `validateMode(...)` accepts only `dry-run` or `execute` (no default). `validateOperator(...)` and `execute(actorId)` both reject null/blank strings with no generic fallback. |
| **Seven `ONE_TO_MANY` IDs matched exactly** | **PASS** | `ONE_TO_MANY_LEGACY_IDS` contains the exact 7 authorized IDs: `cem-mle-onet-1221`, `cem-mle-onet-2051`, `cem-cld-onet-129908`, `cem-cld-onet-1244`, `cem-deng-onet-124301`, `cem-dan-onet-2041`, `cem-ais-onet-1252`. All other eligible rows use `DIRECT`. |
| **Failures roll back mappings & audits** | **PASS** | Single `@Transactional` method wraps the entire execute loop and calls `createPendingOccupationMapping(...)` (default `REQUIRED` propagation). `OkbStageGMySqlIntegrationTest` verified simulated mid-run failure leaves `0` mappings and `0` audit events on real MySQL `8.0.42`. |
| **Second execution is idempotent** | **PASS** | `seenLogicalKeys` prevents intra-run duplicates; `occMapRepo.findByMappingKeyOrderByRevisionNumberDesc(canonicalKey)` skips existing canonical keys. Observed on MySQL `8.0.42`: `inserted=0`, `plannedInserts=0`, `alreadyExisting=17`, still `17` `LEGACY_BACKFILL` audit events. |
| **Legacy 40 rows preserved untouched** | **PASS** | Zero `UPDATE`/`DELETE` on `career_external_mappings`. MySQL `8.0.42` test compares all `40` rows before and after across 8 columns (`id`, `career_id`, `source`, `external_id`, `source_version`, `mapping_confidence`, `review_status`, `mapping_rationale`). |
| **Test & MySQL evidence matches report** | **PASS** | `OkbStageGMySqlIntegrationTest` (`1/1` on disposable `skillpilot_test`, dropped in `finally`) and full Maven suite (`323` run, `0` failures, `0` errors, `14` skipped) match [PHASE_2_STAGE_G_IMPLEMENTATION_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_G_IMPLEMENTATION_REPORT.md) verbatim. |

---

## 4. Boundaries Confirmed

- Read-only inspection performed; zero edits to source, tests, migrations, or existing docs.
- Only `docs/audit/PHASE_2_STAGE_G_FINAL_CODE_AUDIT.md` created.
- Zero active databases accessed; zero backfills executed; zero commits, pushes, merges, or Stage H work.
