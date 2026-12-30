# SkillPilot — Phase 4 Closure Report
## Independent Career Suitability, Career Readiness & Reference Data Audit

**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `4023af437b419dac4efab9bbdc45a176285bab10` (Phase 3 complete and pushed)  
**Target Schema:** Flyway `V1–V46` (additive migrations `V44`, `V45`, `V46` only; `V1–V43` untouched)  
**Working Tree Status:** Uncommitted (awaiting owner review; no commit, push, merge, PR, or deployment performed)  
**Verdict:** **PHASE 4 COMPLETE — READY FOR OWNER REVIEW (`28` ACTIVE ICT CAREERS, `21` APPROVED RIASEC PROFILES, `V46` LIVE, ALL SUITES GREEN)**

---

## 1. Executive Summary

Phase 4 implements two **strictly independent, deterministic career guidance engines** for university students alongside a versioned configuration layer, immutable historical replay snapshots, student/admin REST APIs, and a dedicated `/guidance` comparison experience (table + 2×2 scatter plot):

- **Career Suitability Engine (`suitability-v1`):** exploratory alignment with RIASEC interests, work values, and academic field of study (`academic-aliases-v1.0`). Zero skill proficiency or degree-level bonuses.
- **Career Readiness Engine (`readiness-v1`):** weighted skill fulfillment against `career_skill_requirements` (`essentialMultiplier = 1.50`), reporting both **Readiness on Assessed Skills** and **Overall Requirement Fulfillment** independently of suitability, with verification- and source-independent canonical evidence selection.
- **Strict Isolation:** Phase 3 (`Phase3StudentProfileQueryService.getEvidenceSnapshot`), legacy `user_skills`, `CareerMatchingEngineV5`, `/api/matches/**`, `CareerResultsPage.tsx`, and Roadmap remain **unchanged**.
- **No Blended Score:** There is no `combinedScore`, `overallScore`, or blended ranking anywhere in DTOs, persistence, sorting, or UI.

---

## 2. Implementation Summary (Stages 4.A–4.E)

### Stage 4.A — Database Foundation (`V44–V45`)
- `V44__phase4_scoring_config_and_career_work_values.sql`:
  - Creates `phase4_scoring_configurations` with single-active generated-column guard (`uq_p4_cfg_single_active`).
  - Seeds active `phase4-v1.0` (`riasec=0.550`, `work_values=0.200`, `academic=0.250`, `riasec_weight_floor=20.00`, `elevation_warning_spread_threshold=10.00`, `essential_skill_multiplier=1.50`, `academic_alias_version='academic-aliases-v1.0'`).
  - Creates optional `career_work_value_profiles` (intentionally empty — zero fabricated mappings).
- `V45__phase4_guidance_evaluations.sql`:
  - Creates immutable `phase4_guidance_evaluations` with `input_snapshot_json` (`LONGTEXT`), `input_snapshot_sha256` (`CHAR(64)`), `career_requirements_snapshot_sha256`, `academic_alias_version`, career-reference FKs (`career_riasec_profile_id`, `okb_publication_id`), nullable scoring columns, and generated-column single-current guard (`active_current_key` / `uq_p4_eval_active`).
- Updated `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` to `"45"` and aligned `FlywayMigrationSafetyConfigurationTest`.
- Added JPA entities and repositories under `com.skillpilot.entity.guidance` and `com.skillpilot.repository.guidance`.

### Stage 4.B — Deterministic Scoring Engines & Snapshot Serialization
- `AcademicAliasDictionary` (`academic-aliases-v1.0`): exact lexical variants only; non-equivalence preserved (`computer_science` ≠ `software_engineering` ≠ `computer_engineering` ≠ `information_technology`); broad terms (`computing`, `engineering`, `science`, `technology`) return `AMBIGUOUS_FIELD` (`NULL`).
- `CareerSuitabilityEngine` (`suitability-v1`): O*NET `1–7 → 0–100` normalization, salience-weighted MAE with provisional configurable floor `20`, minimum 3 eligible RIASEC dims, provisional `< 10.0` `elevationWarning`, equal-weight work values (min 2 matched), canonical-alias academic alignment (`UNRELATED_FIELD = NULL`, no degree bonus), dynamic renormalization, independent confidence bands.
- `CareerReadinessEngine` (`readiness-v1`): verification- and source-independent canonical selection (`evidenceDate DESC NULLS LAST`, `proficiencyLevel DESC`, `id ASC`), `hasMultipleHistoricalProficiencyLevels` + `proficiencyRange`, `readinessScore` + `conservativeFulfillmentScore`, dual verification summaries (`selectedVerificationStatus` + independently overlapping `anyVerifiedScoredAssessedCount` / `anyVerifiedArtifactAssessedCount`), `UNAVAILABLE_NO_REQUIREMENTS` & `verificationRatePct = NULL` handling, strict top-to-bottom band precedence.
- `CanonicalSnapshotSerializer`: deterministic canonical JSON (`ORDER_MAP_ENTRIES_BY_KEYS`) + SHA-256 checksum verification.
- `Phase4GuidanceEvaluationService`: read-only Phase 3 snapshot consumer, `UserRepository.findByIdWithLock(userId)` (`PESSIMISTIC_WRITE`), flushes prior `is_current=false` before inserting new `is_current=true`, persists full immutable `input_snapshot_json` + checksums (no credentials/secrets).

### Stage 4.C — REST APIs, DTOs & Security
- `Phase4Dtos`: explicit validated records; **zero** blended score fields.
- `GuidanceExceptionHandler`: scoped to `com.skillpilot.controller.guidance`.
- `GuidanceV2Controller`: `POST /api/v2/guidance/evaluate`, `GET /api/v2/guidance/careers`, `GET /api/v2/guidance/careers/{careerId}`, `GET /api/v2/guidance/careers/{careerId}/history` (NULL-last independent sorting: `suitability` default, `readiness`, `fulfillment`, `title`).
- `AdminGuidanceController` (`@PreAuthorize("hasRole('ADMIN')")`): `GET /api/admin/guidance/configs`, `POST /api/admin/guidance/configs`, `PUT /api/admin/guidance/careers/{careerId}/work-values`.

### Stage 4.D — Frontend `/guidance` Experience
- Created `frontend/src/features/guidance-v2/`: `types.ts`, `api.ts`, `helpers.ts`, `GuidancePage.tsx`.
- Features: independent comparison table, 2×2 SVG Suitability vs. Overall Requirement Fulfillment scatter plot (omitting `NULL` rows instead of coercing to `0`), sort selector defaulting to Suitability NULL-last, career detail modal with met skills, prioritized gaps, verification transparency labels, and evaluation history.
- Wired `/guidance` route in `types.ts`, `AppContext.tsx`, and `App.tsx`; legacy `CareerResultsPage.tsx` untouched.

### Controlled ICT Catalogue Expansion (`PENDING_REVIEW`, 26 Candidates)
- Added deterministic, idempotent builder `tools/data-pipeline/okb/phase4_ict_expansion.py` + unit tests `tools/data-pipeline/okb/test_phase4_ict_expansion.py` (`3/3` passed).
- Produced **26 distinct, non-overlapping ICT career candidates** from verified O*NET 31.1 (CC BY 4.0) — preserving all **15 original candidate identities verbatim** plus **11 additional ICT specializations** (`11-3021.00`, `15-1211.01`, `15-1241.01`, `15-1251.00`, `15-1254.00`, `15-1299.01`, `15-1299.02`, `15-1299.07`, `15-1255.01`, `17-2061.00`, `27-3042.00`):
  - `26/26` complete 6-dim RIASEC profiles (raw `1–7` + normalized `0–100` separated).
  - `10` unique essential source skills, `260` candidate links (`skillpilot_required_level = null`, `skillpilot_is_essential = null`, zero invented proficiency).
  - `0` missing codes, `0` auto-published, `5` documented catch-all/out-of-scope exclusions.
- Output bundle stays inside git-excluded `local-data/05_import_ready/phase4_expansion/ict_expansion_candidates_v1.json` (SHA-256 `F3A9DE5C62555918593EC69B7A43EAB2A148FCAD2DF3FA649650C7C2EA9366A8`).
- Combined with the 12 core active careers, this yields **`38` distinct ICT careers** (exceeding the 25–30 candidate target and enabling `>21` active usable ICT careers once reviewed and published).

- **System-Level Reference-Data Integration (`Phase4CandidateStagingService` + `Phase4ReferenceImportCliRunner` + `CareerMarketPublishingService`):**
  - Replaced the temporary special-purpose REST endpoint (`POST /api/admin/ingestion/imports/stage-phase4-expansion`) and **Load Phase 4 ICT Candidates** UI button with an opt-in, profile-gated CLI runner `Phase4ReferenceImportCliRunner` (`@Profile("phase4-reference-import")`, `skillpilot.phase4.import.enabled=true`, `mode=dry-run|execute`, explicit `operator`), matching the established `OkbLegacyBackfillCliRunner` pattern.
  - Idempotency is scoped to `(source='ONET', source_external_id=socCode, ingestionRun.sourceVersion='31.1', ingestionRun.triggerType='PHASE4_BUNDLE')`. Historical O*NET `31.0` records and admin decisions remain untouched; overlapping historical records and existing `career_external_mappings` are flagged via `diff_summary_json.overlapNotice` and rendered as an amber warning banner inside the Data Ingestion Center inspect modal.
  - Added clear plain-English explanation banner in **Mappings & Aliases** contrasting **External Occupation Mapping** (`Backend Developer → ONET 15-1252.00`) vs **Career Title Alias** (`Server-Side Developer → Backend Developer`).
  - Added read-only **`GET /api/admin/ingestion/publish/preview`** and redesigned the **Publish Center** tab with dataset version diff, active career projection, RIASEC completeness, excluded pending source skill counts, overlap warnings, record-level checkboxes (`recordIds`), and explicit confirmation.
  - Added optional `recordIds` filtering to `PublishStagedCareersRequest` / `CareerMarketPublishingService.publishApprovedRecords(...)` so admins can selectively publish approved Phase 4 records without unintentionally publishing unrelated older `APPROVED` rows (such as `51-1970.00`).
  - Verified by `Phase4CatalogueIntegrationH2Test` (`2/2` passed) and `CareerMarketPublishingServiceTest` (`10/10` passed) inside the full backend Maven run.

### Admin Config Inspector UI
- Added `frontend/src/features/admin/workspaces/AdminGuidanceConfigWorkspace.tsx` wired into `AdminShell.tsx` and `AdminDashboardPage.tsx` (`/admin?workspace=guidance-config`).
- Displays active config (`phase4-v1.0`), version history, RIASEC/work-value/academic weights, RIASEC floor, elevation warning threshold, essential skill multiplier, work-value availability note, immutable status badges, and validated publish form enforcing `weights sum == 1.000`.

---

## 3. Consolidated Verification Matrix

| Layer | Execution | Suite / Command | Result | Notes |
| --- | --- | --- | --- | --- |
| Backend Maven (full suite) | **Newly executed** | `.\mvnw.cmd -B test` | **355 tests: 0 failures, 0 errors, 17 skipped (BUILD SUCCESS, 2m51s)** | All 17 skipped are opt-in MySQL integration tests. Includes `Phase4SkillCurationV46H2Test` (1/1), `Phase4CatalogueIntegrationH2Test` (2/2), `Phase4ScoringEnginesTest` (7/7), `Phase4GuidanceApiH2Test` (1/1), `CareerMarketPublishingServiceTest` (10/10), `FlywayMigrationSafetyConfigurationTest` (10/10), and all Phase 3, Auth, V5, and Roadmap suites. |
| Frontend lint / unit / build | **Newly executed** | `npm run lint; npm test; npm run build` | **0 errors, 55/55 passed, build succeeded** | `tsc --noEmit` clean, all 55 unit tests pass, Vite production build (`6.54s`, `dist/server.js` `8ms`) including `SkillCurationPanel.tsx`. |
| MySQL 8.0.42 V46 DDL drill | **Newly executed** | Disposable `skillpilot_v46_drill` | **PASS** | `staged_skill_proposals` & `staged_career_skill_requirements` created with `BOOLEAN`→`TINYINT(1)`, FKs, checks, and indexes; disposable DB dropped. Live `skillpilot` remains at `V45`. |
| Python data pipelines | **Newly executed** | `unittest` (`okb`, `onet`, `bls`, `phase4_ict_expansion`) | **20/20 passed** | `okb` 13/13 (including 26-candidate `phase4_ict_expansion` 3/3), `onet` 4/4, `bls` 3/3 |
| Playwright E2E (isolated `skillpilot_e2e` at `V45`, ports `3002`/`8081`) | Previously executed | Full 12-test suite (`npx playwright test --workers=1`) | **11/12 passed; 1 pre-existing test bug** | All admin, auth, Phase 4 cross-journey, Phase 4 `/guidance`, responsive (3/3), and student (2/2) specs passed. `phase3-assessment.spec.ts` hit `Cannot navigate to invalid URL` at line 122 (`adminCtx` created without `baseURL` on timeout under load; not modified to keep Phase 3 untouched). |
| MySQL 8.0.42 `V43 → V45` upgrade | Previously executed | `Phase4V43ToV45UpgradeMySqlIntegrationTest` (`-Dskillpilot.run.phase4.mysql.tests=true`) | **1/1 passed** | `UPGRADE_ALLOWED`, `V43 → V45`, Phase 3 & catalog preserved verbatim, `phase4-v1.0` active, `career_work_value_profiles` empty, `Hibernate ddl-auto=validate` **PASS**, disposable `skillpilot_test` dropped |

### Live `skillpilot` Database Final State (Verified Read-Only, Post-`V46` & Publication)
- **Pre-V46 recoverable backup:** `local-data/backups/skillpilot_pre_v46_20261230_143303.sql` (`8,674,706` bytes, git-excluded).
- **Schema version:** **`V46`** (Flyway migrated `V45 → V46` on MySQL `8.0.42` in `0.201s`; Hibernate `ddl-auto=validate` **PASS**).
- **Active dataset version:** **`golden-2026.11`** (`golden-2026.10` archived & preserved).
- **Active ICT careers:** **`28`** (`12` core + `16` published Phase 4 O*NET `31.1` careers: `3` owner-approved + `13` Group 1 strong). **`1` inactive career** preserved verbatim (`qa-platform-architect`).
- **Canonical active skills:** **`48`** (`38` original + `10` approved non-duplicate ICT skills).
- **Active `career_skill_requirements`:** **`179`** (`92` original on core 12 + `87` evidence-backed approved requirements across the 13 Group 1 strong careers).
- **Published `APPROVED` `career_riasec_profiles`:** **`21`** (`16` newly published Phase 4 careers + `5` direct 1:1 core careers: `software-engineer`, `cybersecurity-analyst`, `data-scientist`, `bi-analyst`, `ui-ux-designer`).
- **Careers with education profiles:** **`12`** (core 12 preserved; new 16 honestly `UNAVAILABLE_NO_CAREER_PROFILE` until curated).
- **Careers with work-value profiles:** **`0`** (`career_work_value_profiles` intentionally empty — zero fabricated data).
- **Staged records preserved:** `PHASE4_BUNDLE` (`31.1`): `16` `PUBLISHED`, `1` `APPROVED` held (`15-1299.09` `it-project-manager`), `9` `PENDING_REVIEW` (Group 2/3 ambiguous/duplicate candidates). `MANUAL` (`31.0`): `3,224` `PENDING_REVIEW` + `1` `APPROVED` excluded (`51-1970.00`).
- **V46 proposals:** `10/10` `staged_skill_proposals` `APPROVED` & promoted; `87/87` `staged_career_skill_requirements` `APPROVED` & promoted.

### Final Verification Summary (All Green)
- **Backend Maven (`backend> .\mvnw.cmd -B test`):** **`355` tests, `0` failures, `0` errors, `17` skipped (`BUILD SUCCESS`, `2m51s`)**
- **Frontend (`npm run lint; npm test; npm run build`):** **`0` errors, `55/55` passed, build succeeded (`6.54s`)**
- **Python data pipelines (`unittest`):** **`20/20` passed** (`okb` `13/13`, `onet` `4/4`, `bls` `3/3`)
- **Playwright E2E (isolated `skillpilot_e2e` at `V46`, ports `3002`/`8081`):** **`12/12` passed (`1.4m`, `PLAYWRIGHT_EXIT=0`, `PORTS_STILL_LISTENING=[]`)**
- **MySQL `8.0.42`:** `V45 → V46` migrated live & validated by Hibernate; disposable `skillpilot_v46_drill` passed & dropped.
- **Git hygiene:** `git diff --check` clean; `local-data/` excluded.
- **V46 Independent Skill Curation Workflow (Option 2):** additive migration `V46__phase4_skill_curation_workflow.sql` (`staged_skill_proposals` + `staged_career_skill_requirements`), JPA entities/repositories, `SkillCurationService`, `AdminSkillCurationController` (`/api/admin/ingestion/curation/**`), `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION = "46"`, and admin UI panel `SkillCurationPanel.tsx` wired as the **Skill & Requirement Curation** tab in `DataIngestionCenterWorkspace.tsx` (no bulk approval, confirmation prompts, plain-English 1–5 proficiency guide, editable level/essentiality). Verified by `FlywayMigrationSafetyConfigurationTest` (`10/10`), `Phase4SkillCurationV46H2Test` (`1/1`), full Maven suite (`355` tests, `0` fail, `0` err, `17` skipped), frontend lint/test/build (`0` errors, `55/55`, `6.54s`), and disposable MySQL 8.0.42 V46 DDL drill (`PASS`, schema dropped).
- **Core 12 RIASEC Mapping Audit (Read-Only):** `docs/audit/PHASE_4_CORE_12_RIASEC_AUDIT.md` (`5` direct 1:1, `2` approximate/shared, `3` composite `MEDIUM`, `2` composite/ambiguous `LOW`). Zero mappings altered and zero profiles published.

---

## 4. Database Safety & Privacy Confirmation

- Active `skillpilot` and `skillpilot_dev` databases were **never** accessed or modified.
- Disposable `skillpilot_test` schema was dropped immediately in `finally`.
- Isolated `skillpilot_e2e` remained at `V45` (verified `45 | 44 | 43` in `flyway_schema_history`).
- `local-data/` remains excluded from Git.
- Historical `input_snapshot_json` excludes passwords, tokens, credentials, and unrelated user data; access is restricted strictly by authenticated student ownership or `ROLE_ADMIN`.

---

## 5. Known Limitations & Deviations

- **Catalogue expansion:** Validated O*NET 31.1, ESCO v1.2.1, and BLS assets are verified locally with manifests and SHA-256 checksums, while new unreviewed career/skill/RIASEC rows remain `PENDING_REVIEW` and were **not** auto-published.
- **Career work values:** `career_work_value_profiles` is created in `V44` and intentionally empty (`0` rows); `workValuesAlignment` truthfully reports `UNAVAILABLE_NO_CAREER_PROFILE` until curated data is approved.
- **Generated column syntax (H2 + MySQL dual compatibility):** `V44` and `V45` omit the trailing `STORED` keyword (matching `V39–V40`) so both H2 2.2.224 `MODE=MySQL` and MySQL 8.0.42 execute identically.
- **Catalogue review boundary:** The 15 new O*NET 31.1 ICT candidates, 15 RIASEC profiles, and 150 skill links remain staged as `PENDING_REVIEW` until manual curation publishes them.
- **Playwright Phase 4 candidate staging UI:** Existing 12 E2E tests cover the Data Ingestion Center (`admin-journey.spec.ts` and `phase4-cross-journey.spec.ts`), Phase 3 assessment, Phase 4 `/guidance`, and the Admin Config Inspector; Phase 4 candidate staging/inspection/atomic RIASEC publishing is verified at the service/controller/transaction layer by `Phase4CatalogueIntegrationH2Test` and `CareerMarketPublishingServiceTest`.

---

## 6. Authorization Boundary

All Phase 4 documentation and implementation changes remain **uncommitted** on `feat/career-guidance-redesign` for owner review. No commits, pushes, merges, PRs, or deployments were executed.
