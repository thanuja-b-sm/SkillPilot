# SkillPilot — Phase 2, Stage G Implementation Report

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `253ff4d` (`feat(okb): expose admin curation and publication APIs`)
**Schema Baseline:** Flyway `V1–V40` (unchanged — zero migrations added)
**Status:** **Complete (uncommitted — awaiting owner review and separate commit authorization)**

---

## 1. Owner Decisions Applied

| # | Decision | Implementation |
|---|---|---|
| 1 | Execution surface | One-shot, profile-gated & property-gated CLI runner (`OkbLegacyBackfillCliRunner`). **Zero REST endpoints added.** |
| 2 | Initial mapping types | Exact `7` V36 one-to-many legacy IDs assigned `ONE_TO_MANY`; remaining `10` assigned `DIRECT`. All `17` remain `PENDING_REVIEW` (`0` auto-approvals). |
| 3 | Dry-run semantics | `dryRun()` executes inside `@Transactional(readOnly = true)`; explicit `plannedInsertCount` added while preserving truthful `insertedCount = 0`. |
| 4 | Database safety | CLI runner and `OkbStageGMySqlIntegrationTest` strictly require JDBC catalog `skillpilot_test` (fail closed otherwise). Active `skillpilot` and `skillpilot_dev` were never accessed. |

---

## 2. Implemented Changes & Files

### Modified Production File (1)
- `backend/src/main/java/com/skillpilot/service/okb/OkbLegacyMappingBackfillService.java`
  - Added `ONE_TO_MANY_LEGACY_IDS` (the 7 approved V36 IDs) and `resolveInitialMappingType(...)`.
  - Added `@Transactional(readOnly = true) public BackfillReport dryRun()` (genuinely read-only; zero mutations or audit writes).
  - Added `@Transactional public BackfillReport execute(String actorId)` requiring an explicit non-blank `actorId` (no silent generic fallback).
  - Preserved `runBackfill(boolean dryRun, String actorId)` for Stage D backwards compatibility while requiring non-blank `actorId` for live runs.
  - Extended `BackfillReport` with `plannedInsertCount`, `directCount`, `oneToManyCount`, and `plannedMappingKeys`.

### New Production Files (2)
- `backend/src/main/java/com/skillpilot/service/okb/OkbLegacyBackfillCliRunner.java`
  - Gated by **both** `@Profile("okb-legacy-backfill")` and `@ConditionalOnProperty(prefix = "skillpilot.okb.backfill", name = "enabled", havingValue = "true")`.
  - Normal application startup never loads or triggers the runner.
  - Requires explicit `skillpilot.okb.backfill.mode` (`dry-run` or `execute`; no default; fails closed).
  - Requires explicit non-blank `skillpilot.okb.backfill.operator` for `execute` (no generic fallback).
  - Retains runtime JDBC `Connection.getCatalog()` check verifying `skillpilot_test` as defense-in-depth.
  - Logs pre-execute reconciliation report before every live execution.
- `backend/src/main/java/com/skillpilot/service/okb/OkbLegacyBackfillEnvironmentPostProcessor.java` (registered in `backend/src/main/resources/META-INF/spring.factories`)
  - **G-AUD-1 safety correction:** Runs during `SpringApplication.prepareEnvironment(...)` — **before** `DataSource` initialization, JDBC connection creation, or Flyway execution — strictly when profile `okb-legacy-backfill` is active.
  - Rejects omitted/default `application.yml` datasource fallback, malformed URLs, and any schema other than `skillpilot_test`.
  - Validates `mode` (`dry-run` / `execute`) and non-blank `operator` for `execute`.

### New Test Files (3)
- `backend/src/test/java/com/skillpilot/okb/OkbLegacyBackfillEnvironmentPostProcessorTest.java` (11 tests, incl. real `SpringApplication.run(...)` pre-DataSource/pre-Flyway proof)
- `backend/src/test/java/com/skillpilot/okb/OkbStageGBackfillH2Test.java` (4 tests)
- `backend/src/test/java/com/skillpilot/integration/OkbStageGMySqlIntegrationTest.java` (1 opt-in real MySQL `8.0.42` test)

### Documentation (4)
- `docs/audit/PHASE_2_STAGE_G_STAGE_READINESS_REVIEW.md`
- `docs/audit/PHASE_2_STAGE_G_IMPLEMENTATION_REPORT.md` (this report)
- `docs/audit/PHASE_2_STAGE_G_FINAL_CODE_AUDIT.md`
- `docs/audit/PHASE_2_STAGE_G_SAFETY_CORRECTION_REPORT.md`

---

## 3. CLI Invocation Requirements

To invoke explicitly against a disposable `skillpilot_test` database:

- **Dry-run:**
  `--spring.main.web-application-type=none --spring.profiles.active=okb-legacy-backfill --skillpilot.okb.backfill.enabled=true --skillpilot.okb.backfill.mode=dry-run --spring.datasource.url=jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`
- **Live execute:**
  `--spring.main.web-application-type=none --spring.profiles.active=okb-legacy-backfill --skillpilot.okb.backfill.enabled=true --skillpilot.okb.backfill.mode=execute --skillpilot.okb.backfill.operator=<explicit-operator-id> --spring.datasource.url=jdbc:mysql://localhost:3306/skillpilot_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC`

Both the pre-startup `OkbLegacyBackfillEnvironmentPostProcessor` **and** the runtime `OkbLegacyBackfillCliRunner.verifyDisposableDatabase()` check must pass. Any missing/default/invalid URL, missing/invalid mode, blank operator on `execute`, or JDBC catalog other than `skillpilot_test` fails closed immediately with zero writes.

---

## 4. Real MySQL `8.0.42` Acceptance Results (`skillpilot_test`)

Command: `.\mvnw.cmd -B test -Dtest=OkbStageGMySqlIntegrationTest -Dskillpilot.run.okb.stageg.mysql.tests=true`
Result: **`BUILD SUCCESS`** — **Tests run: `1`, Failures: `0`, Errors: `0`, Skipped: `0`** (`skillpilot_test` dropped cleanly in `finally`).

### Observed CLI Output (Verbatim)
```text
OKB_LEGACY_BACKFILL[DRY-RUN] schema=skillpilot_test operator=n/a dryRun=true total=40 eligible=17 excluded=23 (reasons={BLS_LABOUR_MARKET_SOC=16, RETIRED_ESCO_STUB=5, SUPERSEDED_INCORRECT_ONET=2}) direct=10 oneToMany=7 plannedInserts=17 inserted=0 alreadyExisting=0 duplicates=0
OKB_LEGACY_BACKFILL[EXECUTE] schema=skillpilot_test operator=stage-g-mysql-operator dryRun=false total=40 eligible=17 excluded=23 (reasons={BLS_LABOUR_MARKET_SOC=16, RETIRED_ESCO_STUB=5, SUPERSEDED_INCORRECT_ONET=2}) direct=10 oneToMany=7 plannedInserts=17 inserted=17 alreadyExisting=0 duplicates=0
OKB_LEGACY_BACKFILL[EXECUTE] schema=skillpilot_test operator=stage-g-mysql-operator dryRun=false total=40 eligible=17 excluded=23 (reasons={BLS_LABOUR_MARKET_SOC=16, RETIRED_ESCO_STUB=5, SUPERSEDED_INCORRECT_ONET=2}) direct=10 oneToMany=7 plannedInserts=0 inserted=0 alreadyExisting=17 duplicates=0
```

### Verification Checklist
| Requirement | Observed Result |
|---|---|
| Total legacy rows | `40` (verbatim identical before & after across all checked columns) |
| Eligible / Excluded | `17` eligible / `23` excluded (`16` `BLS_LABOUR_MARKET_SOC`, `5` `RETIRED_ESCO_STUB`, `2` `SUPERSEDED_INCORRECT_ONET`) |
| Dry-run writes | `plannedInserts=17`, `inserted=0`, `0` audit events |
| Atomic rollback proof | Simulated mid-run exception rolled back `0` mappings and `0` audit events |
| Mapping types (Execute 1) | `10` `DIRECT`, `7` `ONE_TO_MANY` (exact match to approved ID set) |
| Review status / revision | All `17` rows `PENDING_REVIEW`, `revision_number=1`, `is_current=true`, `0` auto-approvals |
| Provenance & audit | All `17` preserve `legacy_mapping_id`; `17` `LEGACY_BACKFILL` audit events attributed to `stage-g-mysql-operator` |
| Idempotency (Execute 2) | `inserted=0`, `plannedInserts=0`, `alreadyExisting=17`, still `17` `LEGACY_BACKFILL` audit events |
| Disposable DB cleanup | `skillpilot_test` dropped in `finally` |

---

## 5. Full Backend Regression Results

- **Command:** `cd backend; .\mvnw.cmd -B test`
- **Result:** **`BUILD SUCCESS`** — **Tests run: `334`, Failures: `0`, Errors: `0`, Skipped: `14`** (`+11` `OkbLegacyBackfillEnvironmentPostProcessorTest`, `+4` `OkbStageGBackfillH2Test`, `+1` opt-in `OkbStageGMySqlIntegrationTest` passed separately above).
- **H2 test coverage (`OkbStageGBackfillH2Test`, 4/4 passed):** dry-run/execute/mapping-types/audit/idempotency, CLI fail-closed guards (invalid mode, blank operator, `skillpilot`, `skillpilot_dev`, `null` catalog), `resolveInitialMappingType` exact 7-ID set check, and `@Transactional(readOnly = true)` annotation verification on `dryRun()`.

---

## 6. Known Limitations & Boundaries

- `source_occ_id` remains `null` on backfilled rows until the target O*NET `31.1` release row is linked during curation review (expected per Stage D/G design).
- Active databases (`skillpilot`, `skillpilot_dev`, `skillpilot_e2e`) were never accessed; Stage G was verified exclusively against disposable `skillpilot_test`.
- Zero schema migrations added (`V1–V40` unchanged); zero REST backfill endpoints added; zero V5/Roadmap/student/frontend changes.
- No commit, push, merge, deployment, PR, or Stage H work performed.
