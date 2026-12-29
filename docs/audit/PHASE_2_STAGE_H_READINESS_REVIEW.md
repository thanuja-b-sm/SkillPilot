# SkillPilot — Phase 2, Stage H Readiness Review

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `05075a4` (`feat(okb): implement safe legacy mapping backfill`)
**Schema Baseline:** Flyway `V1–V40`
**Scope:** Planning-only readiness review — no code, tests, migrations, or existing docs modified; no backfill executed; no databases accessed; no commits, pushes, merges, deployments, or Stage H implementation.
**Primary Reference:** [PHASE_2_IMPLEMENTATION_PLAN.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_2_IMPLEMENTATION_PLAN.md)

---

## 1. Exact Stage H Objective & Acceptance Criteria

Per `PHASE_2_IMPLEMENTATION_PLAN.md` (Section 3, adjusted from `V39` to `V40` after Stage E Option B was committed at `08ff45d`):

> **Stage H Deliverable:** Full MySQL 8 upgrade (`V36 → V40`), rollback/withdrawal, concurrency & regression suite.
> **Mandatory Acceptance Gate:** Full DB compatibility matrix passes on MySQL 8; existing V5 matching, Roadmap, and Playwright suites remain green; zero modifications to active `skillpilot` / `skillpilot_dev` DBs.

### Explicit Scope Exclusions (Verified from Original Plan)
Stage H is **verification & hardening**, NOT:
- Deployment to production or merging to `main` (requires separate owner authorization).
- Executing the legacy backfill against active `skillpilot` / `skillpilot_dev`.
- V5 matching algorithm weight changes (`config-v5.0` remains historical baseline).
- Student assessment UI redesign (Phase 3), suitability/readiness scoring engine (Phase 4), or Roadmap redesign (deferred).
- Admin UI integration for `/api/admin/okb/**`.

---

## 2. Current Committed Baseline Inventory (Stages A–G)

| Stage | Commit | Verified Capability |
|---|---|---|
| **Plan Freeze** | `bde474d` | Phase 1 architecture & Phase 2 plan (`V37–V39` blueprint) |
| **Stage A** | `47d143a` | Flyway `V37–V39`, 12 OKB entities + enums, 12 repositories, H2 & MySQL `8.0.42` constraint tests |
| **Stage B** | `242bd01` | Deterministic Python extractors (`tools/data-pipeline/okb/`) for ESCO `v1.2.1` & O*NET `31.1` |
| **Stage C** | `2d9f4e6` | Chunked transactional `OkbSourceImportService` + idempotency & referential integrity |
| **Stage D** | `9b03b99` | `OkbMappingKey` (full 64-char SHA-256), `OkbMappingCurationService` locking/audit, `OkbCandidateGenerationService`, legacy backfill core |
| **Stage E** | `08ff45d` | Flyway `V40` (Option B), `OkbRiasecCurationService`, `OkbCareerPublicationService`, `OkbPublishedKnowledgeQueryService` |
| **Stage F** | `253ff4d` | Admin-only `/api/admin/okb/**` REST APIs, DTOs, explicit `400/404/409` exception mapping, RBAC `401/403` tests (H2 + MySQL `8.0.42`) |
| **Stage G** | `05075a4` | Hardened `OkbLegacyMappingBackfillService` (`dryRun()`, `execute(actorId)`, `7` `ONE_TO_MANY` / `10` `DIRECT`), profile-gated CLI runner, pre-`DataSource`/pre-Flyway `EnvironmentPostProcessor` |

### Existing MySQL 8 Opt-In Integration Tests (All Verified Individually)
| Test Class | System Property | Current Coverage |
|---|---|---|
| `OkbSchemaConstraintMySqlIntegrationTest` | `skillpilot.run.okb.mysql.tests` | Fresh `V1–V40` constraints & generated columns |
| `OkbSourceImportMySqlIntegrationTest` | `skillpilot.run.okb.import.mysql.tests` | Full ESCO `v1.2.1` + O*NET `31.1` import & idempotency |
| `OkbStageDMySqlIntegrationTest` | `skillpilot.run.okb.staged.mysql.tests` | Occupation + skill concurrent approval races (`1/1`) |
| `OkbStageEMySqlIntegrationTest` | `skillpilot.run.okb.stagee.mysql.tests` | `V40` snapshot lineage & concurrent publish race (`1/1`) |
| `OkbStageFMySqlIntegrationTest` | `skillpilot.run.okb.stagef.mysql.tests` | `/api/admin/okb/**` queries, pagination, RBAC, workflow |
| `OkbStageGMySqlIntegrationTest` | `skillpilot.run.okb.stageg.mysql.tests` | CLI dry-run, rollback, execute, idempotency, 40 legacy rows |

---

## 3. Gap Analysis (What Stage H Must Actually Verify / Close)

1. **Missing `V36 → V40` Upgrade Rehearsal (HIGH — Core Stage H Deliverable):**
   - **Verified fact:** All 6 `Okb*MySqlIntegrationTest` classes run **fresh `V1 → V40`** installs. No automated rehearsal currently initializes a disposable MySQL `8.0.42` database at **`V36`**, confirms `FlywayMigrationSafetyConfiguration` reports `UPGRADE_ALLOWED`, upgrades `V36 → V40`, and proves all pre-existing `V36` data (including `40` `career_external_mappings` rows, careers, skills, assessments, and roadmaps) remains intact and passes Hibernate `ddl-auto: validate`.
2. **Stale Target Version Constant in `FlywayMigrationSafetyConfiguration.java` (MEDIUM):**
   - **Verified fact:** Line 33 still reads `public static final String LATEST_SCHEMA_VERSION = "36";` (used for preflight `targetVersion` reporting metadata; does not block `V37–V40`). Updating it to `"40"` (and verifying `FlywayMigrationSafetyConfigurationTest`) keeps upgrade diagnostics truthful.
3. **Consolidated Cross-Layer Regression Run Against Final `05075a4` Baseline (HIGH):**
   - **Backend Maven suite (H2):** Verify `334+` green on final commit.
   - **All 6 MySQL `8.0.42` OKB integration tests + `CrossJourneyValidationIntegrationTest`:** Execute together against disposable `skillpilot_test` / `skillpilot_e2e` (verify zero cross-test interference and clean teardown).
   - **Python pipeline tests:** Re-run `okb`, `onet`, and `bls` `unittest` suites against final `05075a4`.
   - **Frontend verification:** Run `npm run lint`, `npm test`, and `npm run build`.
   - **Playwright E2E suite:** Verify existing student & admin browser journeys against isolated disposable `skillpilot_e2e` (upgraded to `V40`) on dedicated ports.
4. **End-to-End OKB Withdrawal & Rollback Matrix (MEDIUM):**
   - Verify on upgraded `V36 → V40` MySQL `8.0.42`: publish `rev1` → publish `rev2` (`rev1` becomes `SUPERSEDED`, `superseded_by_id = rev2`) → withdraw `rev2` (no active publication remains; `active_published_career` is `NULL`; audit trail intact) → legacy `career_external_mappings` (`40` rows) untouched.

---

## 4. Dependencies & Sequencing

1. **H.1 — Metadata & Upgrade Test Prep:**
   - *(Owner decision)* Update `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` from `"36"` to `"40"`.
   - Rehearse real **`V36 → V40` upgrade** on disposable `skillpilot_test`:
     - Migrate disposable schema with `flyway.target=36`.
     - Verify `V36` baseline counts (especially `40` `career_external_mappings` rows).
     - Run `FlywayMigrationSafetyConfiguration.inspectReadOnly(...)` → assert `UPGRADE_ALLOWED`, pending = `[V37, V38, V39, V40]`, `pendingDestructiveMigrations = []`.
     - Migrate to `V40` and assert all `V36` rows preserved verbatim + `ddl-auto: validate` passes.
2. **H.2 — Full MySQL 8 Compatibility & Concurrency Matrix:**
   - Run all 6 `Okb*MySqlIntegrationTest` suites + `CrossJourneyValidationIntegrationTest` on disposable MySQL `8.0.42`.
   - Confirm withdrawal/supersession/rollback/concurrency invariants pass.
   - Drop disposable schema(s) cleanly afterward.
3. **H.3 — Cross-Stack Regression Suite:**
   - Backend Maven (`.\mvnw.cmd -B test`).
   - Python (`okb`, `onet`, `bls` `unittest`).
   - Frontend (`npm run lint`, `npm test`, `npm run build`).
   - Playwright E2E against isolated `skillpilot_e2e` (`V40`) + dedicated ports (confirm ports released afterward).
4. **H.4 — Final Phase 2 Closure Report:**
   - Record all observed pass/fail/skip counts, DB safety confirmations, known deferred limitations, and readiness verdict for Phase 3 (or PR/merge review).

---

## 5. Data Integrity, Migration & Rollback Risks

| Risk | Severity | Mitigation |
|---|---|---|
| **Upgrading `V36 → V40` on non-empty MySQL 8 behaves differently than fresh `V1 → V40`** | High | Rehearse true `V36 → V40` upgrade on disposable `skillpilot_test` with `V36` rows present before migration. |
| **Accidental access to active `skillpilot` / `skillpilot_dev`** | High | Use explicit disposable `skillpilot_test` (and `skillpilot_e2e` for Playwright only), enforce `ALLOWED_SCHEMAS` guard, drop disposable `skillpilot_test` afterward. |
| **Cross-test state leakage when running multiple MySQL OKB suites together** | Medium | Run each suite on a fresh disposable schema or verify unique fixture IDs; document exact execution order. |
| **Playwright port conflict with existing dev processes** | Low | Use dedicated isolated E2E ports (e.g., `3002`/`8081`) and shut down only test-started processes afterward. |
| **DB-level audit immutability absent** | Low | Known documented limitation (`okb_curation_audit_events` immutability is app-layer-only; SQL triggers deferred to hardening phase). |

### Rollback / Recovery Strategy
- `V37–V40` are purely **additive** forward-only migrations (zero modifications to `V1–V36` tables).
- Never run Flyway destructive repair or `DROP` against active databases.
- Individual erroneous publications/mappings are reverted via `WITHDRAWN` / `SUPERSEDED` revisions — preserving complete audit history.

---

## 6. Owner Decisions Required Before Stage H Execution

1. **Update `LATEST_SCHEMA_VERSION`:** Approve updating `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` from `"36"` to `"40"` (plus corresponding test assertion if any)?
2. **Playwright E2E execution:** Confirm running the full Playwright suite against isolated disposable `skillpilot_e2e` (`V40`) on dedicated ports (`3002`/`8081`) is authorized during Stage H?
3. **Full corpus import re-run (`OkbSourceImportMySqlIntegrationTest`):** Confirm whether Stage H should re-run the full ESCO `v1.2.1` + O*NET `31.1` MySQL import from `local-data/05_import_ready/` or accept the Stage C committed evidence if datasets are unchanged?
4. **Test-artifact persistence:** Confirm whether the new `V36 → V40` upgrade test should be committed as a permanent opt-in MySQL integration test class (e.g., `OkbV36ToV40UpgradeMySqlIntegrationTest`) or run as a verification-only rehearsal.

---

## 7. Readiness Recommendation

**Status: `READY WITH CONDITIONS`**

All Phase 2 Stages A–G are committed cleanly at `05075a4` with verified H2 and MySQL `8.0.42` test coverage. Stage H is ready to execute once the owner confirms the four decisions in Section 6 (especially `LATEST_SCHEMA_VERSION = "40"`, Playwright E2E authorization, and whether the `V36 → V40` upgrade test is added permanently).
