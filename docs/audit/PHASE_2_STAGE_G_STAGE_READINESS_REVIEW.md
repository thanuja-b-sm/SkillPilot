# SkillPilot — Phase 2, Stage G Planning & Readiness Review

**Date:** 2026-12-28
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `253ff4d` (`feat(okb): expose admin curation and publication APIs`)
**Schema Baseline:** Flyway `V1–V40` (unchanged)
**Scope:** Planning and readiness review **only** — no backfill executed; no production code, tests, migrations, or existing documentation modified; no commits, pushes, merges, deployments, or Stage H work.
**References:** [PHASE_2_IMPLEMENTATION_PLAN.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_2_IMPLEMENTATION_PLAN.md), [PHASE_2_STAGE_D_IMPLEMENTATION_PLAN.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_2_STAGE_D_IMPLEMENTATION_PLAN.md), [PHASE_2_STAGE_D_IMPLEMENTATION_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_D_IMPLEMENTATION_REPORT.md), [PHASE_2_STAGE_F_IMPLEMENTATION_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_F_IMPLEMENTATION_REPORT.md)

---

## 1. Exact Stage G Objective

Per `PHASE_2_IMPLEMENTATION_PLAN.md` (Section 3), **Stage G** is:

> **One-time idempotent legacy backfill runner for the `17` eligible `ONET 31.1` rows.**
> **Acceptance Gate:** Dry-run report matches `17` eligible / `23` excluded; execution inserts `17` `PENDING_REVIEW` rows + `17` audit events; second run inserts `0` rows; `career_external_mappings` row count & values unchanged (`40` rows).

### Important Design Reconciliation vs. Early Blueprint
The early `PHASE_2_IMPLEMENTATION_PLAN.md` sketch described `mapping_key = 'legacy:' + legacy_id`. During **Stage D** (committed `9b03b99`), this was intentionally superseded by canonical **`OkbMappingKey.forOccupation(careerId, provider, externalId)`** (full 64-char SHA-256 of `externalId`) so legacy backfilled rows and newly generated candidates share identity and cannot create duplicate logical mappings. Original row provenance is preserved in `okb_occupation_mappings.legacy_mapping_id`.

---

## 2. Existing Implementation Inventory (What Already Exists vs. What Stage G Needs)

### Already Implemented & Verified (Committed in Stages D–F)
- **`OkbLegacyMappingBackfillService.java`** (Stage D, `9b03b99`):
  - `runBackfill(boolean dryRun, String actorId)` returning `BackfillReport` (`dryRun`, `totalLegacyRows`, `eligibleCount`, `excludedCount`, `insertedCount`, `alreadyExistingCount`, `duplicateIdentityCount`, `exclusionReasons`, `insertedMappingKeys`, `duplicateMappingKeys`).
  - Deterministic sorting by `CareerExternalMapping::getId`.
  - Canonical key generation via `OkbMappingKey.forOccupation(...)`.
  - Duplicate logical key detection inside a single run (`seenLogicalKeys`) and across runs (`occMapRepo.findByMappingKeyOrderByRevisionNumberDesc`).
  - Creates all eligible rows strictly as `PENDING_REVIEW` (`revision_number = 1`, `is_current = true`), with `legacy_mapping_id` set, and `0` auto-approvals.
  - Emits one `okb_curation_audit_events` row (`action_type = 'LEGACY_BACKFILL'`) per newly inserted row via `OkbMappingCurationService.createPendingOccupationMapping(...)`.
  - Already verified in both H2 (`OkbStageDServicesH2Test`) and real MySQL `8.0.42` (`OkbStageDMySqlIntegrationTest`) on disposable `skillpilot_test`.
- **`OkbMappingKey.java`** — full 64-char SHA-256 `externalId` digest, fits `VARCHAR(128)`.
- **`OkbMappingCurationService.java`** — `FOR UPDATE` locking on parent `Career` + `entityManager.refresh(..., PESSIMISTIC_WRITE)` + audit emission.
- **Stage F Admin APIs (`253ff4d`)** — `/api/admin/okb/mappings/occupations/**` and `/api/admin/okb/audit` already provide full read visibility into backfilled mappings and `LEGACY_BACKFILL` audit events, plus review/approve/reject/withdraw/revise workflows.

### What Stage G Genuinely Needs to Add (Minimal Delta)
1. **Execution surface (owner decision):** Currently `OkbLegacyMappingBackfillService` has **no** CLI runner or REST trigger endpoint (intentionally deferred from Stage F). Stage G needs either:
   - *(Option 1 — Recommended)* Two minimal Admin REST endpoints on `/api/admin/okb/backfill/legacy` (`POST /dry-run`, `POST /execute` deriving `actorId` exclusively from `@AuthenticationPrincipal SecurityUser`), **or**
   - *(Option 2)* One-shot profile-gated CLI runner, **or**
   - *(Option 3)* Verification-only acceptance harness calling the existing service directly without adding a runtime route.
2. **Audit/edge-case refinements worth deciding before execution:**
   - **Dry-run read-only transaction:** `runBackfill(true, ...)` currently executes inside `@Transactional` (read-write). Splitting dry-run to `@Transactional(readOnly = true)` guarantees zero DB mutations at the connection level.
   - **Dry-run count clarity:** During `dryRun = true`, `insertedMappingKeys` is populated with planned inserts while `insertedCount` remains `0` (accurate, but a `plannedInsertCount` field or explicit DTO documentation avoids operator confusion).
   - **Initial `mappingType` on the `7` V36 one-to-many rows:** `OkbLegacyMappingBackfillService` currently sets `OkbEnums.MappingType.DIRECT` for all `17` eligible rows. Because all `17` start as `PENDING_REVIEW` (never auto-approved), reviewers can change `mappingType` to `ONE_TO_MANY` at approval time.
   - **`source_occ_id` link:** Currently left `null` during backfill ("resolved separately once target release is linked").

---

## 3. Legacy Data Reconciliation Table (`career_external_mappings`, 40 Rows Total)

| Category | Count | Source / Status | Legacy Row IDs | Stage G Disposition |
|---|---:|---|---|---|
| **V26/V36 primary `ONET 31.1` rows** | `10` | `ONET` / `31.1` | `cem-swe-onet`, `cem-bed-onet`, `cem-fed-onet`, `cem-sec-onet`, `cem-dsc-onet`, `cem-deng-onet`, `cem-dan-onet`, `cem-ais-onet`, `cem-uxd-onet`, `cem-bia-onet` | **ELIGIBLE** → `okb_occupation_mappings` as `PENDING_REVIEW` |
| **V36 one-to-many `ONET 31.1` rows** | `7` | `ONET` / `31.1` | `cem-mle-onet-1221`, `cem-mle-onet-2051`, `cem-cld-onet-129908`, `cem-cld-onet-1244`, `cem-deng-onet-124301`, `cem-dan-onet-2041`, `cem-ais-onet-1252` | **ELIGIBLE** → `okb_occupation_mappings` as `PENDING_REVIEW` (note: reviewers should confirm `ONE_TO_MANY` on approval) |
| **Retired `ESCO` stub rows** | `5` | `ESCO` (non-UUID URIs) | Historical V26 rows | **EXCLUDED** (`RETIRED_ESCO_STUB`); preserved untouched in `career_external_mappings` |
| **Superseded incorrect `ONET` rows** | `2` | `ONET` / `SUPERSEDED_INCORRECT_CODE` | `cem-mle-onet` (`15-2099.01`), `cem-cld-onet` (`15-1254.00`) | **EXCLUDED** (`SUPERSEDED_INCORRECT_ONET`); never resurrected |
| **Labour-market `BLS` SOC crosswalks** | `16` | `BLS` / `NEM-2025` | `cem-*-bls-*` (V36 rows) | **EXCLUDED** (`BLS_LABOUR_MARKET_SOC`); retained for `MarketIntelligenceService` |
| **Total** | **`40`** | — | — | **`17` eligible / `23` excluded / `40` legacy rows preserved untouched** |

---

## 4. Backfill Safety Assessment

| Dimension | Assessment | Evidence / Notes |
|---|---|---|
| **Legacy row preservation** | **PASS** | Zero `UPDATE`/`DELETE` statements against `career_external_mappings`. |
| **Canonical key consistency** | **PASS** | Uses `OkbMappingKey.forOccupation(careerId, source, externalId)` (full 64-char SHA-256). |
| **Duplicate prevention & idempotency** | **PASS** | Checks `seenLogicalKeys` in-run and `occMapRepo.findByMappingKeyOrderByRevisionNumberDesc` across runs; 2nd run inserts `0`, reports `alreadyExistingCount = 17`. |
| **Provenance preservation** | **PASS** | `legacy_mapping_id` stores original `career_external_mappings.id`; original rationale & confidence preserved (`parseConfidence` defaults unknown to `MEDIUM`). |
| **Initial status** | **PASS** | All `17` rows inserted as `PENDING_REVIEW`, `revision_number = 1`, `is_current = true`; `0` auto-approvals. |
| **Audit-event recording** | **PASS** | One `okb_curation_audit_events` row (`action_type = 'LEGACY_BACKFILL'`) per inserted row. |
| **Transaction rollback & partial failure** | **PASS** | Single `@Transactional` method wraps the full loop; failure on row `k` rolls back rows `1..k-1`. |
| **Concurrency safety** | **PASS (with DB guard)** | `createPendingOccupationMapping` locks parent `Career` (`PESSIMISTIC_WRITE`), and `uq_okb_omap_key_rev` guarantees uniqueness across concurrent runs (second run fails cleanly and rolls back). |
| **Dry-run safety** | **MINOR IMPROVEMENT** | Currently runs inside read-write `@Transactional`; does not write rows, and adding `@Transactional(readOnly = true)` strengthens the guarantee. |
| **Actor attribution** | **NOTE** | Service falls back to `"okb-legacy-backfill"` when `actorId == null`. Any REST endpoint MUST derive `actorId` exclusively from `@AuthenticationPrincipal SecurityUser` (matching Stage F). |
| **Truthful reporting** | **PASS (minor doc note)** | `insertedCount = 0` on dry-run while `insertedMappingKeys` lists the `17` planned keys. Document or expose explicit `plannedInsertCount`. |

---

## 5. API & Operational Readiness Assessment

Stage F Admin APIs (`/api/admin/okb/**`) already provide sufficient **post-backfill visibility and curation control**:
- `GET /api/admin/okb/mappings/occupations?reviewStatus=PENDING_REVIEW` lists all `17` backfilled rows with `legacyMappingId`, `mappingKey`, `confidence`, and `rationale`.
- `GET /api/admin/okb/audit?actionType=LEGACY_BACKFILL` lists all `17` backfill audit events with `actorId`, `previousState`, `newState`, and `metadataJson`.
- `POST /api/admin/okb/mappings/occupations/{id}/approve|reject|withdraw|revise` handles the human review lifecycle.

**Only gap:** There is no HTTP endpoint or CLI entrypoint to *trigger* `OkbLegacyMappingBackfillService.runBackfill(...)` cleanly in an environment.

---

## 6. Proposed Execution Sequence (Once Authorized)

1. **G.1 — Backfill hardening (optional/minimal):**
   Ensure dry-run executes read-only (`@Transactional(readOnly = true)`) and report exposes clear dry-run vs. live counts (`plannedInsertCount` or documented contract).
2. **G.2 — Execution entrypoint (per owner decision):**
   Add the approved trigger surface (recommended: `POST /api/admin/okb/backfill/legacy/dry-run` and `POST /api/admin/okb/backfill/legacy/execute` under `@PreAuthorize("hasRole('ADMIN')")` with `@AuthenticationPrincipal SecurityUser` actor derivation).
3. **G.3 — Tests & verification:**
   - H2 MockMvc tests (if REST added): `401` anon, `403` student, `200` admin dry-run (`0` rows written, `17` eligible / `23` excluded), `200` admin execute (`17` `PENDING_REVIEW` + `17` `LEGACY_BACKFILL` audit events attributed to `adminId`), `200` second execute (`0` inserted, `17` already existing), `40` legacy rows unchanged.
   - Real MySQL `8.0.42` test on disposable `skillpilot_test` (`V1–V40`), dropped cleanly afterward.
   - Full backend Maven regression (`.\mvnw.cmd -B test`).

---

## 7. Rollback & Recovery Strategy

- **No destructive legacy writes:** `career_external_mappings` (`40` rows) is never altered.
- **Atomic failure rollback:** If execution fails mid-run, the single transaction rolls back all inserts and audit events from that run.
- **Post-execution correction:** Because backfilled rows start as `PENDING_REVIEW` (`is_current = true`), any unwanted row is rejected via `POST /api/admin/okb/mappings/occupations/{id}/reject` with mandatory rationale (never hard-deleted).
- **Disposable rehearsal:** Always rehearse dry-run + live + rerun against disposable `skillpilot_test` before any active environment execution.

---

## 8. Risks & Mitigations

| Risk | Severity | Mitigation |
|---|---|---|
| **Reviewers miss that 7 V36 rows are one-to-many** | Medium | Service currently defaults `mappingType = DIRECT`; document explicitly for reviewer checklist or infer `ONE_TO_MANY` on the 7 V36 IDs if owner prefers. |
| **Dry-run vs. execute confusion (`insertedMappingKeys` vs. `insertedCount`)** | Low | Separate `/dry-run` and `/execute` routes (never a single default-false boolean) and expose explicit `plannedInsertCount` / truthful labels. |
| **Concurrent backfill execution** | Low | Parent `Career` `PESSIMISTIC_WRITE` + `uq_okb_omap_key_rev` already prevent duplicates and roll back cleanly. |
| **Operator executes backfill with spoofed/generic actor** | Medium | Derive `actorId` exclusively from `@AuthenticationPrincipal SecurityUser` if exposed via REST. |
| **`source_occ_id` left `null` after backfill** | Low | Expected until target O*NET `31.1` release row is linked during curation review; does not block approval or Stage H. |

---

## 9. Acceptance Criteria

- Dry-run reports `totalLegacyRows = 40`, `eligibleCount = 17`, `excludedCount = 23` (`5` retired `ESCO`, `2` superseded `ONET`, `16` `BLS NEM-2025`), `insertedCount = 0`.
- First execution inserts `17` `PENDING_REVIEW` rows into `okb_occupation_mappings` with canonical `OkbMappingKey` and `legacy_mapping_id` set (`0` auto-approved) + `17` `LEGACY_BACKFILL` audit events.
- Second execution inserts `0` rows and reports `alreadyExistingCount = 17`.
- `career_external_mappings` row count and values remain `40` untouched rows.
- Full backend Maven regression (`.\mvnw.cmd -B test`) passes with zero failures/errors.
- Real MySQL `8.0.42` test passes on disposable `skillpilot_test` and cleans up afterward.

---

## 10. Outstanding Owner Decisions

1. **Execution surface:**
   - **Option 1 (Recommended):** Minimal Admin REST endpoints (`POST /api/admin/okb/backfill/legacy/dry-run` and `POST /api/admin/okb/backfill/legacy/execute`, `@PreAuthorize("hasRole('ADMIN')")`, `@AuthenticationPrincipal SecurityUser`).
   - **Option 2:** One-shot profile-gated CLI runner (no HTTP endpoint).
   - **Option 3:** Verification-only (keep service-only; no new endpoint or CLI).
2. **Initial `mappingType` for the `7` V36 one-to-many rows:** Keep `DIRECT` default (reviewer adjusts to `ONE_TO_MANY` on approval) **or** assign `ONE_TO_MANY` during backfill when rationale/ID indicates secondary/one-to-many?
3. **Dry-run read-only & count clarity:** Approve splitting dry-run to `@Transactional(readOnly = true)` and exposing explicit `plannedInsertCount` in the DTO/report?
4. **Target environment execution:** Confirm Stage G executes and verifies ONLY against disposable `skillpilot_test` (active `skillpilot` / `skillpilot_dev` remain untouched).

---

## 11. Readiness Recommendation

**Status: `READY WITH CONDITIONS`**

The core backfill engine (`OkbLegacyMappingBackfillService`), canonical identity (`OkbMappingKey`), locking/audit layer (`OkbMappingCurationService`), and post-backfill Admin visibility/review APIs (`/api/admin/okb/**`) are already implemented, verified on H2 and real MySQL `8.0.42`, and committed at `253ff4d`. Stage G can be completed cleanly with minimal delta once the owner confirms the four decisions in Section 10 (especially the execution surface and initial `mappingType` for the 7 one-to-many rows).
