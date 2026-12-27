# SkillPilot — Phase 4, Checkpoint A: Data-to-Product Journey Audit

**Date:** 2026-12-27  
**Branch:** `develop`  
**HEAD:** `afb360a` (Phase 3 complete; 5 local commits, not pushed)  
**Schema baseline:** Flyway `V36` (`skillpilot_e2e`), Flyway `V35` (active `skillpilot`, untouched)  
**Mode:** **STRICTLY READ-ONLY AUDIT** — no application code, migrations, or databases modified.

---

## 1. Executive Summary

This audit traces the complete **data-to-product journey** across both **Admin** (O*NET 31.1 & BLS 2025 source files → preview → validation → staging → review → approval → publishing → application availability) and **Student** (registration/login → profile → assessment → skills/interests/education/experience → V5 recommendations → career details → market information → skill gaps → learning roadmap → task progress) experiences.

### High-Level Verdict

- **Most core pipelines are genuine and DB-backed:** Student assessment (`V35` `question_option_orientations`), V5 matching (`CareerMatchingEngineV5`), market provenance (`MarketIntelligenceService` + `MarketSnapshot.tsx` with P25–P75 percentiles and explicit US-only geography), and Admin ingestion preview/staging (`OnetIngestionAdapter`, `BlsMarketAdapter`) are all real and verified.
- **Three real publishing defects were discovered in `CareerMarketPublishingService.java`** that break the fidelity of Admin → Student data flow when staged career records are approved and published:
  1. **Hardcoded mapping confidence & missing provenance:** `publishApprovedRecords(...)` hardcodes `.mappingConfidence("HIGH")` and leaves `sourceVersion` `null` and `reviewStatus` at default `PENDING_REVIEW`, ignoring `rec.getConfidence()` and `rec.getIngestionRun().getSourceVersion()`.
  2. **Staged skills are silently dropped:** `SkillRepository` and `CareerSkillRequirementRepository` are injected into `CareerMarketPublishingService`, yet `staged_skills_json` is **never parsed or published** anywhere in the 202-line class.
  3. **Implicit `demoScope` and unconditional overwrite:** Newly created careers omit `demoScope` (defaulting to `SECONDARY`), and updates to existing careers unconditionally overwrite `description` and `category` from staged values.
- **One disconnected-table finding on the Student roadmap side:** In `skillpilot_e2e`, `learning_resources = 39` exist and are served through **skill-level fallback** (`LearningResourceService.java:148-156`), while `roadmap_task_resources = 0` (the explicit task-level join table is unused).
- **Environment split remains clean and intentional:** Active `skillpilot` (`V35`) remains untouched with its historical state (`3,224` stale duplicate `O*NET 31.0` `PENDING_REVIEW` staged rows, `0` `OFFICIAL_RELEASE` BLS observations, `qa-platform-architect` as `SECONDARY`). Disposable `skillpilot_e2e` (`V36`) holds `96` `OFFICIAL_RELEASE` BLS observations (`64` OEWS + `32` Projections), `12` careers, `92` `career_skill_requirements`, `40` `career_external_mappings`, `18` `career_aliases`, `15` `staged_career_records`, and `26` quarantined `DEVELOPMENT_FIXTURE` market observations.

---

## 2. Admin Journey Findings

### Workflow Traced
`O*NET 31.1 / BLS 2025 files → Preview → Validation → Staging → Review → Approval → Publishing → Dataset Version & Integrity Check → Student Availability`

### Verified Working Stages
- **Source file ingestion & preview:** `AdminIngestionController` exposes `/api/admin/ingestion/{runs,trigger,imports/preview,imports/preview-text,imports/stage,imports/stage-text,staged,staged/{id},staged/{id}/review,staged/bulk-approve,publish,sources,sources/{source}/test,sources/{source}/refresh}`.
- **Provider reality cleanup (Phase 3):** `DataIngestionCenterWorkspace.tsx` shows only genuine O*NET 31.1 and BLS file-import workflows. Retired provider museum cards (`ADZUNA`, `DCS`, `ESCO`, `ILOSTAT`) and the `Test Optional API` button have been removed. `DCS` cannot be activated or previewed; `BLS` rejects non-US geographies (e.g., `LK`) and returns `501` on the generic trigger endpoint.
- **Dataset versioning & audit trail:** `CareerMarketPublishingService.publishApprovedRecords(...)` archives the prior `ACTIVE` `CareerDatasetVersion`, creates a new `ACTIVE` version, records a `DATASET_VERSION_PUBLISH` entry in `AdminAuditService`, and invokes `DatasetIntegrityService.runIntegrityChecks()`.
- **Admin Overview honesty (Phase 3):** `AdminOverviewWorkspace.tsx` now reports `'UNAVAILABLE'` rather than fabricating healthy/zero defaults when `apiStatus`, `databaseStatus`, or `openTicketsCount` are absent.

### Defects Found in Admin → Publish Path

| ID | Severity | Location | Finding | Impact |
|---|---|---|---|---|
| **P4-D1** | **HIGH** | `backend/src/main/java/com/skillpilot/service/market/CareerMarketPublishingService.java:84-93` | `.mappingConfidence("HIGH")` is hardcoded when creating `CareerExternalMapping`; `sourceVersion`, `reviewStatus`, `mappingRole`, and `reviewNote` are omitted. | Published mappings lose their actual staged confidence, source release version (`31.1`), and review audit state, appearing as `HIGH` confidence / `PENDING_REVIEW` regardless of evidence. |
| **P4-D2** | **HIGH** | `backend/src/main/java/com/skillpilot/service/market/CareerMarketPublishingService.java:29-30` | `SkillRepository` and `CareerSkillRequirementRepository` are injected but **never used**. `staged_skills_json` is never parsed or written during publishing. | Staged O*NET skills reviewed by an Admin silently disappear upon publish; Student skill gaps and V5 matching never receive newly published skill requirements. |
| **P4-D3** | **MEDIUM** | `backend/src/main/java/com/skillpilot/service/market/CareerMarketPublishingService.java:58-78` | Updating an existing career unconditionally overwrites `description` and `category`. Creating a new career does not explicitly set `demoScope` (silently inherits `SECONDARY`). | Blank/partial staged records can overwrite valid career descriptions/categories; newly published careers are silently excluded from primary demo scope without explicit Admin control. |
| **P4-D4** | **LOW** | Active DB `skillpilot` (`V35`) | Still holds `3,224` stale duplicate `O*NET 31.0` `PENDING_REVIEW` staged rows and `0` `OFFICIAL_RELEASE` BLS rows until an approved cutover executes the rehearsed Phase 3 archival SQL and V36 migration. | Operational confusion if someone inspects the active DB instead of `skillpilot_e2e` before cutover. |

---

## 3. Student Journey Findings

### Workflow Traced
`Registration/Login → Profile → Assessment → Skills/Interests/Education/Experience → V5 Recommendations → Career Details → Market Information → Skill Gaps → Learning Roadmap → Task Progress`

### Verified Working Stages
- **Assessment & DB-backed orientation:** `QuestionnaireController` (`/api/questionnaire`, `/api/questionnaire/answers` GET/POST) persists student responses and consumes `question_option_orientations` (`V35`). Inactive questions are skipped by `CareerEvidenceService` (Phase 3 Checkpoint C).
- **V5 Recommendations & History:** `CareerDiscoveryController` (`/api/careers/matches`, `/api/user/career-results`, `/api/careers/matches/recalculate`, `/api/careers/recommendation-history[/{runId}|/compare]`) executes unchanged `CareerMatchingEngineV5` (`config-v5.0`) using real persisted student evidence.
- **Career Catalog & Details:** `CareerController` (`/api/careers`, `/api/careers/categories`, `/api/careers/{id}`, `/api/careers/{id}/skills`) returns real persisted `careers` and `career_skill_requirements` records.
- **Market Information & Honest Provenance:** `CareerMarketIntelligenceController` (`/api/careers/{careerId}/market`, `/api/careers/{careerId}/market/history`, `/api/market/sources`) serves real `OFFICIAL_RELEASE` BLS observations (`64` OEWS + `32` Projections in `skillpilot_e2e`) with explicit US-only geography, P25–P75 percentile wage semantics (not min/max), and distinct annual openings vs. projected employment growth. `DEVELOPMENT_FIXTURE` V26 rows (`26` rows) remain quarantined.
- **Roadmap & Task Persistence:** `RoadmapController` (`/api/user/roadmap[s]`, `/api/user/roadmaps/{roadmapId}`, `/api/user/roadmap/generate`, `/api/user/roadmap/regenerate`, `/api/user/roadmap/preferences`, `/api/user/roadmap/tasks/{taskId}/{complete,move,note,skip,defer}`) persists roadmap state and task progress. Resource interactions (`OPENED`, `SAVED`, `HELPFUL`/`NOT_HELPFUL`) are recorded in `user_resource_interactions` and strictly do **not** mutate task completion or skill proficiency (`LearningResourceService.java:165-169`).

### Student-Side Findings & Disconnected Data

| ID | Severity | Location | Finding | Impact |
|---|---|---|---|---|
| **P4-D5** | **LOW** | `roadmap_task_resources` (`0` rows in `skillpilot_e2e`) vs. `learning_resources` (`39` rows) | `LearningResourceService.java:140-156` checks `roadmap_task_resources` first (always empty in `skillpilot_e2e`) and falls back to skill-level `learning_resource_skills` mappings. | Resources still reach students via skill-level matching, so the UI is not broken, but task-specific curriculum overrides are unused/unpopulated. |
| **P4-D6** | **INFO** | `SkillGapController.java` (not present) | Skill gaps are exposed through roadmap/career evidence flows rather than a dedicated `SkillGapController`. | No functional defect; documented here for accurate dependency mapping. |

---

## 4. End-to-End Dependency Map

| Feature / UI Surface | Frontend Component / Call | Backend Controller / Service | DB Tables | Data Status (`skillpilot_e2e` V36) | End-to-End Status |
|---|---|---|---|---|---|
| Admin Data Ingestion Center | `DataIngestionCenterWorkspace.tsx` | `AdminIngestionController` → `OnetIngestionAdapter`, `BlsMarketAdapter`, `CareerMarketPublishingService` | `data_ingestion_runs`, `staged_career_records`, `careers`, `career_external_mappings`, `career_aliases`, `career_dataset_versions` | **Real** (`15` staged records; `96` official BLS rows) | **Partial** — preview/staging work; publishing has **P4-D1/D2/D3** |
| Admin Career & Crosswalk Mgmt | Admin Careers / External Mappings UI | `AdminMasterDataController`, `AdminExternalMappingController` | `careers`, `career_skill_requirements`, `career_external_mappings`, `career_aliases` | **Real** (`12` careers, `92` reqs, `40` mappings, `18` aliases) | **Working** |
| Admin Market Imports | Market Import UI | `AdminMarketImportController` → `MarketIntelligenceService` | `market_observations`, `market_data_sources` | **Real** (`96` `OFFICIAL_RELEASE`, `26` `DEVELOPMENT_FIXTURE` quarantined) | **Working** |
| Admin Overview / Health | `AdminOverviewWorkspace.tsx` | `AdminOperationsController`, `AdminIntegrityController`, `HealthController` | `admin_audit_logs`, `support_tickets`, `career_dataset_versions` | **Real** (missing fields render `'UNAVAILABLE'`) | **Working** |
| Student Auth & Profile | Login / Registration / Profile pages | `AuthController`, `UserProfileController`, `UserSkillController`, `UserInterestController` | `users`, `user_profiles`, `user_skills`, `user_interests` | **Real** | **Working** |
| Student Assessment | Assessment / Questionnaire pages | `QuestionnaireController` → `CareerEvidenceService` | `questions`, `question_options`, `question_option_orientations`, `user_questionnaire_answers` | **Real** (`12` active Qs, `48` options, `59` V35 orientations) | **Working** |
| V5 Career Recommendations | Matches / Results pages | `CareerDiscoveryController` → `CareerMatchingEngineV5` | `recommendation_runs`, `career_match_results`, `careers`, `career_skill_requirements` | **Real** (deterministic V5 `config-v5.0`) | **Working** |
| Student Career Details | Career Detail page | `CareerController` → `CareerService` | `careers`, `career_skill_requirements`, `career_external_mappings` | **Real** (`12` careers, `92` reqs) | **Working** |
| Student Market Snapshot | `MarketSnapshot.tsx` | `CareerMarketIntelligenceController` → `MarketIntelligenceService` | `market_observations`, `market_data_sources` | **Real** (`OFFICIAL_RELEASE` US-only; V26 fixtures excluded) | **Working** |
| Student Learning Roadmap | `RoadmapPage` | `RoadmapController`, `LearningResourceController` → `RoadmapService`, `LearningResourceService` | `roadmaps`, `roadmap_milestones`, `roadmap_tasks`, `learning_resources`, `learning_resource_skills`, `roadmap_task_resources` (`0`), `user_resource_interactions` | **Real** (`39` resources via skill fallback; `0` explicit task overrides) | **Working** (note **P4-D5**) |

---

## 5. Supported vs. Unsupported Workflows Matrix

| Workflow | Status | Notes |
|---|---|---|
| Upload/preview/stage O*NET 31.1 & BLS 2025 release files | **SUPPORTED** | Tested via deterministic Python pipelines + Java preview tests |
| Review/approve/bulk-approve staged career records | **SUPPORTED** | Backed by `staged_career_records` and `AdminIngestionController` |
| Publish approved career mappings with faithful confidence & `sourceVersion` | **DEFECTIVE (P4-D1)** | Hardcodes `mappingConfidence("HIGH")` and omits `sourceVersion`/`reviewStatus` |
| Publish approved `staged_skills_json` into `career_skill_requirements` | **UNSUPPORTED / DROPPED (P4-D2)** | Injected repositories are unused |
| Explicit `demoScope` assignment on newly published careers | **UNSUPPORTED (P4-D3)** | Defaults silently to `SECONDARY` |
| Student assessment → V5 matching using DB-backed orientations | **SUPPORTED** | Verified by `AssessmentMappingIntegrityTest` and `V5RepresentativeProfilesValidationTest` |
| Student career detail with honest US-only BLS P25–P75 & openings | **SUPPORTED** | `DEVELOPMENT_FIXTURE` rows excluded |
| Student roadmap task CRUD (`complete`, `move`, `note`, `skip`, `defer`) | **SUPPORTED** | Persisted in backend; resource interactions isolated from mastery |
| Explicit task-level learning resource overrides (`roadmap_task_resources`) | **PARTIAL / UNPOPULATED (P4-D5)** | Table and query exist; `0` rows populated, falls back to skill-level |
| Generic `trigger` endpoint for BLS | **INTENTIONALLY UNSUPPORTED (`501`)** | BLS uses release-file imports only |
| DCS / ESCO / ADZUNA / ILOSTAT operational ingestion | **RETIRED / REMOVED** | Historical DB provenance retained only |

---

## 6. Cross-Journey Validation Scenarios (A–E)

These scenarios are designed to run against isolated `skillpilot_e2e` (Flyway `V36`) — never against active `skillpilot` or `skillpilot_dev`:

| ID | Scenario | Expected End-to-End Result | Current Readiness |
|---|---|---|---|
| **A** | **Admin publishes an eligible career mapping → Student career discovery uses it.** | Stage a record with `confidence = "MEDIUM"` and `sourceVersion = "31.1"` + `staged_skills_json`; approve & publish; verify `career_external_mappings` retains `MEDIUM` / `31.1` / `APPROVED`, `career_skill_requirements` receives staged skills, and `/api/careers/{id}` reflects them. | **BLOCKED by P4-D1 & P4-D2** (fix in Checkpoint B before asserting fidelity) |
| **B** | **Admin publishes valid BLS market data → Student career detail displays it.** | Import BLS OEWS/Projections release into `skillpilot_e2e`; verify `/api/careers/{id}/market` returns `OFFICIAL_RELEASE`, `US` geography, P25/P75 percentiles (not min/max), and excludes `DEVELOPMENT_FIXTURE` V26 rows. | **READY** |
| **C** | **Student changes assessment answers / profile evidence → V5 recommendations update.** | Save baseline recommendation run; update `POST /api/questionnaire/answers` or user skills; call `/api/careers/matches/recalculate`; verify new run differs deterministically and `/api/careers/recommendation-history/compare` shows the delta. | **READY** |
| **D** | **Student creates and updates roadmap tasks → Persisted progress survives reload.** | Generate roadmap; call `complete`, `note`, `move`, `skip`, or `defer` on a task; reload via `GET /api/user/roadmaps/{roadmapId}`; confirm persisted task state and progress percentage; verify resource `OPENED`/`SAVED` does not change completion. | **READY** |
| **E** | **Admin changes/withdraws eligible data → Student availability updates without corrupting history.** | Mark a career inactive or supersede an external mapping (preserving row with historical status); verify active student discovery excludes withdrawn items while historical `recommendation_runs`, `market_observations`, and `career_external_mappings` remain intact. | **READY** (re-verify partial overwrite guard **P4-D3**) |

---

## 7. Prioritized Defects & Recommended Checkpoints B Onward

### Prioritized Defect List
1. **P4-D1 (HIGH):** Fix `CareerMarketPublishingService.publishApprovedRecords(...)` to preserve `rec.getConfidence()`, `sourceVersion` (from `ingestionRun`), `reviewStatus`, and avoid hardcoding `"HIGH"`.
2. **P4-D2 (HIGH):** Implement `staged_skills_json` parsing and safe upsert/staging into `career_skill_requirements` (or remove the unused injected repositories if skill publishing is intentionally separated into a dedicated review step).
3. **P4-D3 (MEDIUM):** Guard against blank/null overwrites of existing `career.description` / `career.category`, and make `demoScope` explicit when publishing new careers.
4. **P4-D5 (LOW):** Document or optionally seed representative `roadmap_task_resources` overrides if task-specific curriculum curation is desired.
5. **P4-D4 (OPERATIONAL):** Active `skillpilot` DB cutover (`V35 → V36` + rehearsed O*NET 31.0 archival SQL) remains a separate, explicitly approved release task.

### Proposed Phase 4 Checkpoints
- **Checkpoint B — Fix `CareerMarketPublishingService` Fidelity (P4-D1, P4-D2, P4-D3):** Patch mapping confidence/provenance preservation, `staged_skills_json` handling, blank-field overwrite guards, and explicit `demoScope`; add focused unit/integration tests.
- **Checkpoint C — Cross-Journey Integration Tests (Scenarios A–E):** Execute automated backend integration tests covering Scenarios A–E against isolated `skillpilot_e2e` (`V36`).
- **Checkpoint D — Expanded Playwright Student & Admin E2E:** Run browser-verified end-to-end journeys (assessment → matches → target → gap → roadmap → reload, plus market provenance & admin publishing) on isolated ports.
- **Checkpoint E — Final Phase 4 Verification & Report:** Run full backend, frontend, Python, and Playwright regression suites; produce `docs/audit/PHASE_4_FINAL_VERIFICATION_REPORT.md` and propose logical commits.

---

## 8. Safety Confirmation

- **Branch / HEAD:** `develop` at `afb360a` (unchanged).
- **No code, migration, or DB edits performed** during Checkpoint A.
- **Active `skillpilot` (`V35`) and `skillpilot_dev`:** untouched.
- **Original `local-data/01_raw/` datasets:** untouched and excluded from Git via `.git/info/exclude`.
- **No commits or pushes performed.**
