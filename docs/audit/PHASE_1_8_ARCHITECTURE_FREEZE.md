# SkillPilot — Phase 1.8 Architecture Freeze Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (HEAD: `685254b`, `Merge pull request #1 from thanuja-b-sm/develop`)  
**Status:** **FROZEN FOR PHASE 2** — design & read-only baseline verification only (zero app code, schema, migration, importer, backfill, UI, V5, commit, or push changes).  
**Implementation Plan:** [PHASE_2_IMPLEMENTATION_PLAN.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_2_IMPLEMENTATION_PLAN.md)

---

## 1. Frozen Architecture Decisions

1. **Layered OKB model locked:** Append-only raw ledger (`okb_dataset_releases`, `okb_raw_source_records`) → strict canonical source layer (`UNIQUE (release_id, external_id)` across occupations, concepts, relationships, verbatim source RIASEC) → revisioned curation & crosswalk layer (`okb_occupation_mappings`, `okb_skill_mappings`, `career_riasec_profiles`) → independent publication lifecycle (`okb_career_publications`) → immutable audit trail (`okb_curation_audit_events`).
2. **Three-migration boundary (`V37–V39`):**
   - `V37` — Dataset releases & raw source records
   - `V38` — Canonical source entities, relationships & verbatim RIASEC profiles
   - `V39` — Revisioned crosswalks, curated RIASEC profiles, career publications & audit trail
   - MySQL 8 stored generated columns enforce uniqueness of the single active approved/published revision (`active_approved_key`, `active_approved_career`, `active_published_career`).
3. **Ingestion vs. publication scope locked:** Ingest **full ESCO `v1.2.1`** (`3,043` occs, `13,960` concepts, `126,051` rels) + **O*NET `31.1`** into the immutable source layer; keep initial curation & publication **ICT-only**.
4. **Controlled one-time legacy backfill resolved:**
   - **Preserve** all `40` existing rows in `career_external_mappings` (`V26`/`V36`) untouched.
   - **Backfill `17` eligible `ONET` `31.1` rows** (`10` updated V26 + `7` inserted V36) in Stage G as **`PENDING_REVIEW`**, `revision_number = 1`, `mapping_key = 'legacy:' + id`, with audit records in `okb_curation_audit_events`. Never auto-approve.
   - **Exclude `23` rows** (preserved in `career_external_mappings`):
     - `5` `ESCO` `HISTORICAL_RETIRED_PROVIDER` rows (quarantined — V26 stores non-UUID legacy URIs such as `http://data.europa.eu/esco/occupation/2512.1` that do not match canonical ESCO `v1.2.1` UUID URIs).
     - `2` `ONET` `SUPERSEDED_INCORRECT_CODE` rows (`cem-mle-onet` `15-2099.01` Bioinformatics Technicians; `cem-cld-onet` `15-1254.00` Web Developers).
     - `16` `BLS` `NEM-2025` rows (labour-market SOC crosswalks kept for `MarketIntelligenceService`).
5. **Dual-layer RIASEC & zero silent averaging:** Verbatim O*NET vectors stay immutable in `okb_source_riasec_profiles`; composite careers require explicit `SINGLE_PRIMARY_DESIGNATED` or `EXPERT_CURATED_COMPOSITE` entries in `career_riasec_profiles`.
6. **Legacy & baseline protection:** V5 (`config-v5.0`) remains the unchanged historical/comparative baseline; `careers`, `skills`, `career_skill_requirements`, and the Roadmap Contract remain compatible.

---

## 2. Actual Baseline Verification Results (Read-Only, 2026-12-28)

| Check | Command | Actual Result |
|---|---|---|
| **Git state** | `git branch --show-current; git log -1 --oneline; git status --short` | `feat/career-guidance-redesign` @ `685254b`; only Phase 1–1.8 docs untracked (`0` tracked files modified) |
| **Flyway migrations** | `git ls-files "backend/src/main/resources/db/migration/*.sql"` | **`36`** migrations (`V1–V36`); no `V37+` created yet |
| **Backend Maven (H2)** | `cd backend; .\mvnw.cmd -B test` | **`290` run, `0` failures, `0` errors, `7` skipped** (`BUILD SUCCESS`, `07:11 min`) — includes `V5RepresentativeProfilesValidationTest`, `RoadmapServiceTest` (`9/9`), `SkillGapAnalysisEngineTest` (`14/14`), `QuestionnaireCardinalityTest` (`3/3`), `SafeTestEnvironmentGuardTest` (`3/3`) |
| **Frontend lint** | `cd frontend; npm run lint` (`tsc --noEmit`) | Exit **`0`** (zero TypeScript errors) |
| **Frontend unit tests** | `cd frontend; npm test -- --run` (`tsx --test`) | **`48` passed, `0` failed** across **`8` suites** (`1.25s`) |
| **Python O*NET pipeline** | `python -m unittest discover -s tools/data-pipeline/onet -p "test_*.py" -v` | **`4/4` OK** (`45.579s`) |
| **Python BLS pipeline** | `python -m unittest discover -s tools/data-pipeline/bls -p "test_*.py" -v` | **`3/3` OK** (`6.343s`) |

**Key test profile findings:**
- `backend/src/test/resources/application-test.yml`: H2 `2.2.224` in-memory `MODE=MySQL;CASE_INSENSITIVE_IDENTIFIERS=TRUE`, `ddl-auto: validate`, `flyway.validate-on-migrate: false`.
- `backend/src/main/resources/application-e2e.yml`: Isolated MySQL 8 (`skillpilot_e2e` / `skillpilot_test` enforced via `skillpilot.testing.allowed-databases`), `validate-on-migrate: true`.
- **No active databases** (`skillpilot`, `skillpilot_dev`, `skillpilot_e2e`) were modified during verification.

---

## 3. Database Compatibility Test Matrix (Required in Phase 2)

> H2 `MODE=MySQL` is **not** a substitute for real MySQL 8. Every MySQL-specific constraint and concurrency guarantee must pass on MySQL 8 (`backend-mysql-e2e` / disposable schema).

| Test Area | H2 `MODE=MySQL` (Unit) | Real MySQL 8 (Authoritative) | Verification Assertion |
|---|---|---|---|
| Migrations `V1–V39` & Hibernate `ddl-auto: validate` | Required (Stage A) | Required (Stages A & H) | Clean execution; zero checksum mismatch; `validate` passes |
| Upgrade rehearsal `V36 → V39` | N/A | Required (Stage H) | Existing V26/V36 rows & V5 data preserved intact |
| Generated-column uniqueness (`active_approved_key`, `active_published_career`, `active_approved_career`) | Syntax check only (prefer ANSI `CASE WHEN` if `IF()` fails) | **Mandatory** (Stages D, E, H) | Rejects 2nd active `APPROVED`/`PUBLISHED` row; permits unlimited `NULL` historical rows |
| Multiple mapping revisions & supersede history | Required (Stage D) | Required (Stage D & H) | Revision `1` preserved when revision `2` becomes `APPROVED` |
| Concurrent approval / publish race | Not reliable | **Mandatory** (Stages D, E, H) | Two concurrent threads serialized via `FOR UPDATE` + unique generated col |
| Release import idempotency | Unit stub only | **Mandatory** (Stage C) | Re-importing identical `(provider, version, sha256)` produces `0` new rows |
| Duplicate collapse & conflict quarantine | Unit test | **Mandatory** (Stage C) | ESCO `4` duplicate `conceptUri` rows preserved in raw ledger; conflicting payloads `CONFLICT_QUARANTINED` |
| Atomic career publication & rollback | Partial | **Mandatory** (Stages E & H) | Simulated failure mid-publish rolls back publication & audit rows cleanly |
| Legacy backfill idempotency | Unit test | **Mandatory** (Stage G) | First run inserts `17` `PENDING_REVIEW` + `17` audit events; second run inserts `0`; `career_external_mappings` stays `40` rows |

---

## 4. Remaining Blockers Before Phase 2 Coding

1. **Owner authorization to begin Phase 2 Stage A** (`V37–V39` migrations & JPA entities).
2. **Owner decision on committing Phase 1–1.8 design docs** on `feat/career-guidance-redesign` prior to adding application code (recommended so design freeze has its own clean commit).
3. **Methodology drafts still awaiting expert review (non-blocking for Phase 2 OKB schema, blocking for Phases 4–5):** `SKILL_PROFICIENCY_RUBRIC.md` and `EXPERT_VALIDATION_PROTOCOL.md`.
4. **Runtime note for Stage A:** Verify whether H2 `2.2.224` `MODE=MySQL` accepts `GENERATED ALWAYS AS (IF(...)) STORED`; if not, use ANSI `CASE WHEN ... THEN ... ELSE NULL END` in `V39` so both engines enforce identical semantics.
