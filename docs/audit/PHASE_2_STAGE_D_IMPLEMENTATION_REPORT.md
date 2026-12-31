# SkillPilot — Phase 2, Stage D Implementation Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Starting Commit:** `2d9f4e6` (`feat(okb): import ESCO and O*NET source datasets`)  
**Status:** **Stage D COMPLETE (uncommitted — awaiting owner review). Stage E NOT started.**

---

## 1. Architecture & Files Created

### Services (`com.skillpilot.service.okb`, 4 new files)
- `OkbMappingKey.java` — canonical deterministic mapping identity `<prefix>:<normalizedTargetId>:<PROVIDER>:<full_sha256_64(externalId)>` (FULL 64-char SHA-256 for `externalId`; falls back to 32-char SHA-256 `targetId` hash when `targetId + provider` exceeds `VARCHAR(128)`, keeping full 64-char `externalId` digest intact). Shared identically by legacy backfill, candidate generation, revision creation, lookup, and superseding. Never uses `legacy:<id>`; original row ID is stored in `legacy_mapping_id`.
- `OkbMappingCurationService.java` — transactional, audited `V39` lifecycle engine (`PENDING_REVIEW`, `APPROVED`, `REJECTED`, `SUPERSEDED`, `WITHDRAWN`) for **both occupation AND skill mappings**: pessimistic locking on parent `Career`/`Skill` **plus** `entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE)` so concurrent threads never evaluate stale L1-cache state; atomic superseding and reconsideration; mandatory reviewer/rationale validation; immutable `okb_curation_audit_events`.
- `OkbLegacyMappingBackfillService.java` — one-time, idempotent, read-only-source backfill of the `17` eligible `ONET 31.1` rows from `career_external_mappings` as `PENDING_REVIEW` (`revision_number = 1`, `0` auto-approvals). Supports `dryRun = true` and duplicate logical key detection.
- `OkbCandidateGenerationService.java` — deterministic, explainable two-tier ICT candidate generator (`PRIMARY_ICT`: ESCO `25*`, `35*`, `133*` & O*NET `15-xxxx` excluding residuals `15-1299.00`, `15-2099.00`; `EXTENDED_ADJACENT`: ESCO `2166`, `2120`, `2421`). Uses NFKC/case normalization + whole-token word boundaries (eliminating short-token substring collisions like `"ui"` → `telecommunications manager`) + documented uncalibrated ranking weights (`0.50` exact / `0.35` token Jaccard / `0.15` desc Jaccard — ordering signal only, never auto-approves).

### Tests (2 new files)
- `backend/src/test/java/com/skillpilot/okb/OkbStageDServicesH2Test.java`
- `backend/src/test/java/com/skillpilot/integration/OkbStageDMySqlIntegrationTest.java`

### Planning Docs (already created in Stage D research phase, preserved)
- `docs/audit/PHASE_2_STAGE_D_RESEARCH_REPORT.md`
- `docs/architecture/PHASE_2_STAGE_D_IMPLEMENTATION_PLAN.md`

Zero existing source files, `V1–V39` migrations, `career_external_mappings`, V5, Roadmap, or `local-data/` files were modified.

---

## 2. Legacy Backfill & Canonical Identity Verification

| Metric | H2 | Real MySQL `8.0.42` (`skillpilot_test`) |
|---|---:|---:|
| Total `career_external_mappings` rows | `40` | `40` (untouched before & after) |
| Eligible (`ONET 31.1`) | **`17`** | **`17`** |
| Excluded | **`23`** | **`23`** (`5` retired `ESCO`, `2` superseded `ONET`, `16` `BLS NEM-2025`) |
| Inserted (Run 1, `PENDING_REVIEW`) | **`17`** | **`17`** |
| Auto-approved | **`0`** | **`0`** |
| Duplicate logical keys | **`0`** | **`0`** |
| Inserted (Run 2 — idempotency) | **`0`** (`17` already existing) | **`0`** (`17` already existing) |

- Canonical key example: `OkbMappingKey.forOccupation("software-engineer", "ONET", "15-1252.00")` matches `cem-swe-onet` backfilled row (`legacy_mapping_id = 'cem-swe-onet'`).
- Distinct careers sharing the same external occupation (`software-engineer` vs. `backend-developer`; `machine-learning-engineer` vs. `ai-solutions-engineer`) produce **distinct** canonical mapping keys.

---

## 3. Real MySQL `8.0.42` Concurrency Catch & Fix

- **Genuine bug caught by `OkbStageDMySqlIntegrationTest`:** First run of the 2-thread concurrent approval race returned `2` successes instead of `1` because `mapping` was loaded into Hibernate's L1 cache *before* acquiring the pessimistic write lock on `Career`, so Thread 2 saw a stale `PENDING_REVIEW` status after Thread 1 committed.
- **Fix applied (`OkbMappingCurationService.java`):** Added `entityManager.refresh(mapping, LockModeType.PESSIMISTIC_WRITE)` immediately after `lockCareer(...)` in all four transition methods (`approve`, `reject`, `withdraw`, `createNextOccupationRevision`).
- **Re-run result on MySQL `8.0.42`:** **`CONCURRENT_APPROVAL_RACE: successes=1 failures=1`** and **`SKILL_CONCURRENT_APPROVAL_RACE: successes=1 failures=1` (`PASS`)**; superseded `rev1.active_approved_key` verified `NULL`; disposable `skillpilot_test` dropped cleanly.

---

## 4. Test & Regression Results

| Suite | Command | Result |
|---|---|---|
| **Stage D H2 tests** | Inside full Maven suite (`OkbStageDServicesH2Test`) | **`5/5` passed** (full 64-char SHA-256 key, long-ID <= 128, backfill dry-run/live/idempotency, occupation lifecycle, **full skill lifecycle**, false-positive guards) |
| **Stage D MySQL `8.0.42` test** | `mvnw test -Dtest=OkbStageDMySqlIntegrationTest -Dskillpilot.run.okb.staged.mysql.tests=true` | **`1/1` passed** (`44.3s`; occupation + skill concurrent races both `1/1`; `skillpilot_test` dropped) |
| **Python pipelines** | `okb`, `onet`, `bls` `unittest discover` | **`OKB 10/10`, `O*NET 4/4`, `BLS 3/3` — all OK** |
| **Full backend Maven suite (H2)** | `cd backend; .\mvnw.cmd -B test` | **`311` run, `0` failures, `0` errors, `11` skipped (`BUILD SUCCESS`, `01:38 min`)** |

Count delta vs. Stage C (`305` run, `10` skipped): `+5` `OkbStageDServicesH2Test`, `+1` opt-in `OkbStageDMySqlIntegrationTest`.

---

## 5. Known Limitations & Boundaries

- **Skill-level automated candidate generation** is deferred to Stage E/F; full skill-level mapping identity, curation lifecycle, revision history, audit events, and MySQL 8 concurrency safety are implemented and verified.
- **No automatic approvals occurred.** All `17` backfilled legacy mappings start as `PENDING_REVIEW`.
- **All `40` legacy `career_external_mappings` rows remain unchanged.**
- **No commit, push, merge, deployment, admin APIs, UI, or Stage E work performed.**
