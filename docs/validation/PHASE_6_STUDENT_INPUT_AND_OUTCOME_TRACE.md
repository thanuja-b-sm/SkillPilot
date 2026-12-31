# SkillPilot — Phase 6.1 Student Input & Outcome Trace

**Audit Date:** 2026-12-30  
**Branch:** `feat/career-guidance-redesign` @ `4023af4` (uncommitted Phase 4 + Phase 5 work preserved)  
**Baseline:** MySQL `8.0.42`, Flyway `V46`, active dataset `golden-2026.11`, active config `phase4-v1.0` (`suitability-v1`, `readiness-v1`)  
**Mode:** Strictly read-only application audit. Zero code, test, migration, or database changes.

---

## 1. Executive Trace Summary

SkillPilot currently operates **two parallel, decoupled student career pipelines** inside the same SPA:

1. **Legacy V5 Pipeline** (currently the **only** pipeline linked from `frontend/src/components/Header.tsx`):  
   `ProfilePage` + `CareerDiscoveryPage` (5-step wizard) + `QuestionnairePage` → `CareerMatchingEngineV5` (`CareerDiscoveryController`) → `CareerResultsPage` → `TargetCareerSelectionPage` → `SkillGapAnalysisPage` (`SkillGapService`) → `RoadmapPage` (`RoadmapService`).
2. **Phase 3/4 V2 Pipeline** (lazy-loaded routes in `App.tsx`, **unlinked** in `Header.tsx`):  
   `ProfilePage.majorFieldOfStudy` + `ProgressiveAssessmentPage` (`/assessment-v2`) + `SkillEvidencePage` (`/evidence`) → `Phase3StudentProfileQueryService` (read-only snapshot) → `Phase4GuidanceEvaluationService` (`CareerSuitabilityEngine` + `CareerReadinessEngine`) → `GuidancePage` (`/guidance`).

**Critical Architectural Separation Verified:**
- Phase 4 **never** reads legacy `user_skills`, `user_interests`, `questionnaire` answers, or V5 match scores.
- Phase 4 **never** writes to Phase 3 tables, V5 tables, `user_target_careers`, or `roadmaps`.
- Legacy `SkillGapService` and `RoadmapService` **still read exclusively** from `user_target_careers` and legacy `user_skills`.
- Updating `ProfilePage`, completing `/assessment-v2`, or modifying `/evidence` does **NOT** automatically trigger `POST /api/v2/guidance/evaluate`; students must explicitly click **Run Evaluation** on `/guidance`.

---

## 2. Input Classification Taxonomy

| Code | Meaning |
| --- | --- |
| `AUTHORITATIVE_SCORING_INPUT` | Directly consumed by Phase 4 `CareerSuitabilityEngine` or `CareerReadinessEngine` via `Phase3StudentProfileQueryService`. |
| `LEGACY_V5_INPUT` | Consumed by legacy `CareerMatchingEngineV5`, `SkillGapService`, or `RoadmapService`; **ignored** by Phase 4. |
| `EXPLORATORY_PREFERENCE_ONLY` | Collected for student exploration/filtering; not scored by Phase 4. |
| `DISPLAY_OR_PROFILE_ONLY` | Stored on `users` or local UI state for identity/display; not scored by Phase 4. |
| `WORKFLOW_CONTROL` | Controls routing, consent, pagination, sorting, or modal state. |
| `UNUSED_OR_DISCONNECTED` | Captured or supported by backend, but currently unwired in student UI or unconsumed by Phase 4. |

---

## 3. Complete Screen-by-Screen & Field-by-Field Input Matrix

### 3.1 `ProfilePage.tsx` (`PUT /api/user/profile` → `UserProfileController` → `UserProfileService`)
- **Identity (`name`, `title`, `location`, `country`):** `DISPLAY_OR_PROFILE_ONLY`. Triggers background legacy V5 `recalculateCareerMatches()` (`ProfilePage.tsx:246`). Does **not** trigger Phase 4 evaluation.
- **Education (`majorFieldOfStudy`):** `AUTHORITATIVE_SCORING_INPUT` **AND** `LEGACY_V5_INPUT`. Read by `Phase3StudentProfileQueryService.getEvidenceSnapshot()` into `AcademicSnapshot` and passed to `CareerSuitabilityEngine.evaluate()`. Only the 12 core careers have `career_education_profiles`; 16 new Phase 4 careers return `CAREER_EDUCATION_PROFILE_MISSING`.
- **Education (`degreeLevel`, `graduationYear`):** `LEGACY_V5_INPUT` + snapshot metadata (`AcademicSnapshot`). Preserved in `input_snapshot_json` for audit; not scored separately in Phase 4 academic alignment.
- **Education (`institutionName`, `educationStatus`, `education`):** `DISPLAY_OR_PROFILE_ONLY` / `LEGACY_V5_INPUT`.
- **Experience (`employmentStatus`, `currentJobTitle`, `currentIndustry`, `experienceYears`, `relevantExperienceYears`):** `LEGACY_V5_INPUT`. Triggers legacy V5 `recalculateCareerMatches()` (`ProfilePage.tsx:297`). Not consumed by Phase 4.
- **Work preferences (`preferredWorkMode`, `preferredEmploymentType`, `careerGoal`, `careerInterests`):** `LEGACY_V5_INPUT` / `DISPLAY_OR_PROFILE_ONLY`.
- **Notification toggles (`sp_notify_ticket_updates`, `sp_notify_system_announcements`):** `WORKFLOW_CONTROL` (browser `localStorage` only).

### 3.2 `CareerDiscoveryPage.tsx` (Legacy 5-Step Wizard)
- **Step 1 — Interest Domains (`selectedDomains`):** `LEGACY_V5_INPUT` via `interestsApi.update()`.
- **Step 2 — Career Directions (`careerPreferences`: `INTERESTED | MAYBE | DISMISSED`):** `LEGACY_V5_INPUT` via `interestsApi.update()`. Used by `skillsApi.getRelevant(...)` with weights `1.0 / 0.5 / 0.0`.
- **Step 3 — Relevant Skills Preview:** `WORKFLOW_CONTROL` (read-only derived list).
- **Step 4 — Self-Rated Skills (`skillRatings` 0–5):** `LEGACY_V5_INPUT` via `skillsApi.updateUserSkill()`. Writes to legacy `user_skills`, **NOT** Phase 3 `student_skill_evidence`.
- **Step 5 — Embedded `QuestionnairePage`:** `LEGACY_V5_INPUT` via `discoveryApi.submitAnswers()`. Submits all legacy questions and triggers legacy V5 match calculation.

### 3.3 `QuestionnairePage.tsx` (Legacy Assessment)
- **Single/Multiple-choice answers (`questionnaireAnswers`):** `LEGACY_V5_INPUT` via `discoveryApi.submitAnswers()`. Completely independent of Phase 3 `/assessment-v2`.

### 3.4 `ProgressiveAssessmentPage.tsx` (`/assessment-v2`)
- **Informed Consent checkbox:** `WORKFLOW_CONTROL` (`assessmentV2Api.recordConsent()`). Mandatory before starting Level 1.
- **Level 1 Responses (18 RIASEC + 6 work-value items):** `AUTHORITATIVE_SCORING_INPUT` (persisted via `assessmentV2Api.saveResponse()` / `completeSession()` into `student_interest_profiles`). Read by `Phase3StudentProfileQueryService` into `InterestSnapshot`.
- **Level 2 Adaptive Follow-Up Responses (2–12 items):** `AUTHORITATIVE_SCORING_INPUT` when completed; refines current `student_interest_profiles`.
- **Post-completion navigation:** Currently links to `/evidence` in header, but lacks a direct primary CTA to **Run Career Guidance (`/guidance`)** after completing Level 1/Level 2.

### 3.5 `SkillEvidencePage.tsx` (`/evidence`)
- **`skillId`, `proficiencyLevel` (1–5 or `NULL`):** `AUTHORITATIVE_SCORING_INPUT`. Read by `Phase3StudentProfileQueryService` → `CareerReadinessEngine.evaluate()`. `NULL` proficiency is preserved (never converted to `0`).
- **`evidenceSource` (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`):** `AUTHORITATIVE_SCORING_INPUT` (metadata/provenance; **not** an ordinal hierarchy in selection).
- **`verificationStatus` (`UNVERIFIED`, `PENDING_REVIEW`, `VERIFIED`, `REJECTED`):** `AUTHORITATIVE_SCORING_INPUT` for verification summary metrics **only** (`verificationRatePct`, `anyVerifiedRatePct`, `anyVerifiedScoredAssessedCount`, `anyVerifiedArtifactAssessedCount`). **Never** changes effective proficiency or readiness score (editing substantive fields resets status to `UNVERIFIED`).
- **`title`, `description`, `artifactUrl`, `issuer`, `evidenceDate`:** `DISPLAY_OR_PROFILE_ONLY` + provenance; `evidenceDate` participates in deterministic tie-breaking only as defined in Phase 4 `readiness-v1`.

### 3.6 `GuidancePage.tsx` (`/guidance` → `GuidanceV2Controller`)
- **Sort selector (`sortBy`: `suitability | readiness | fulfillment | title`):** `WORKFLOW_CONTROL`. Passed to `GET /api/v2/guidance/careers?sortBy=` and `POST /api/v2/guidance/evaluate?sortBy=`. Backend uses independent `Comparator.nullsLast(Comparator.reverseOrder())`.
- **Category filter (`category` query param on `GET /api/v2/guidance/careers`):** `UNUSED_OR_DISCONNECTED` — supported by `GuidanceV2Controller.java:42`, not yet exposed in `GuidancePage.tsx`.
- **Run Evaluation button:** `WORKFLOW_CONTROL` → triggers `POST /api/v2/guidance/evaluate` which acquires `PESSIMISTIC_WRITE` lock on `users`, evaluates all 28 active careers, persists `input_snapshot_json` + SHA-256 checksum, marks prior rows `is_current = false`.
- **Inspect Detail modal:** `WORKFLOW_CONTROL` → fetches `GET /api/v2/guidance/careers/{careerId}/history`.

### 3.7 `CareerResultsPage.tsx` (Legacy V5)
- **Filter tabs (`all | strong | saved`), search term, history modal:** `WORKFLOW_CONTROL` / `LEGACY_V5_INPUT` (`GET /api/careers/matches`, `POST /api/careers/matches/recalculate`).
- **Set Target button:** Writes `user_target_careers` via `PUT /api/user/target-career`.

### 3.8 `TargetCareerSelectionPage.tsx`, `SkillGapAnalysisPage.tsx`, `RoadmapPage.tsx`
- **`TargetCareerSelectionPage` (`PUT /api/user/target-career`):** Reads legacy `useCareerMatches()` for recommended choices and match summary KPIs. Does **not** read `/api/v2/guidance/careers`.
- **`SkillGapAnalysisPage` (`GET /api/user/target-career/skill-gap`):** Reads `user_target_careers` + legacy `user_skills` via `SkillGapService.computeAnalysis()`. Does **not** read Phase 3 `student_skill_evidence` or Phase 4 `GuidanceEvaluationDto`.
- **`RoadmapPage` (`GET /api/user/roadmap`, `POST /api/user/roadmap/generate`):** Reads `user_target_careers`, legacy `user_skills`, and `SkillGapService`. Does **not** consume Phase 4 evaluations.

---

## 4. Historical Screenshot Reconciliation (7 Student Screens)

The existing workspace artifacts under `screenshots/` contain admin-plane screenshots (`03_admin_overview` through `22_admin_ingestion_mappings_aliases`). For the 7 student screens tracked in Phase 6.1:

| # | Screen | Route / `PageId` | Linked in `Header.tsx`? | Authoritative Source | Phase 6.1 Status |
| --- | --- | --- | --- | --- | --- |
| 1 | Profile | `profile` | Yes (desktop + mobile) | `PUT /api/user/profile` | **Reconciled** — dual-feeds legacy V5 + Phase 4 `majorFieldOfStudy` |
| 2 | Career Discovery (V5) | `discovery` | Yes (desktop + mobile) | `interestsApi`, `skillsApi`, `discoveryApi` | **Reconciled** — legacy V5 only; label clearly during rollout |
| 3 | Career Matches (V5) | `results` | Yes (desktop + mobile) | `GET /api/careers/matches` | **Reconciled** — legacy V5 baseline; untouched |
| 4 | Progressive Assessment (V2) | `assessment-v2` | **No** | `/api/v2/assessment/**` | **Gap (`IMPORTANT`)** — add nav link + post-completion CTAs |
| 5 | Skill Evidence (V2) | `evidence` | **No** | `/api/v2/evidence/**` | **Gap (`IMPORTANT`)** — add nav link + guidance CTA |
| 6 | Career Guidance (V2) | `guidance` | **No** | `/api/v2/guidance/**` | **Gap (`IMPORTANT`)** — add nav link, `category` filter, a11y table |
| 7 | Target / Skill Gap / Roadmap | `target-selection`, `skill-gap`, `roadmap` | Yes (desktop + mobile) | `user_target_careers` + legacy `user_skills` | **Reconciled (Deferred)** — V2 cutover is post-Phase 6 scope |

---

## 5. End-to-End Student Scenarios (A–I)

- **Scenario A — Brand-new guest:** Sees `landing` + `discovery`; protected routes (`profile`, `assessment-v2`, `evidence`, `guidance`, `target-selection`, `skill-gap`, `roadmap`, `support`) gated by `App.tsx:41` / guest empty states.
- **Scenario B — New student, no assessment, no evidence, no major:** Opens `/guidance` → sees empty state; clicks **Run Evaluation** → all 28 careers evaluated with `suitability.score = null` (`Unavailable`), `readiness.readinessScore = null` (`Unassessed` / `NO_SKILL_EVIDENCE` or `UNAVAILABLE_NO_REQUIREMENTS` for the 3 req-less careers). Zero points plotted in 2×2 SVG scatter plot.
- **Scenario C — Student adds `majorFieldOfStudy` only (`Computer Science`):** Must manually click **Run Evaluation** on `/guidance` (saving `ProfilePage` only triggers legacy V5). Core 12 careers produce partial academic-based Suitability; 16 new Phase 4 careers return `CAREER_EDUCATION_PROFILE_MISSING`.
- **Scenario D — Student completes Level 1 (`/assessment-v2`) without evidence:** Must navigate to `/guidance` and click **Run Evaluation**. 21 careers with approved RIASEC profiles produce Suitability scores; 7 core careers remain partial/missing RIASEC. All 28 have `readiness.readinessScore = null`.
- **Scenario E — Student adds unverified scored evidence (`PROJECT`, level 3):** After re-running `/guidance`, Readiness updates deterministically for matching careers. `verificationRatePct = 0%` (unverified does not lower proficiency).
- **Scenario F — Admin verifies evidence:** Verification status changes to `VERIFIED`. Re-running `/guidance` updates `verificationSummary` counts; **readiness score and effective proficiency remain identical** (Phase 4 invariant I4).
- **Scenario G — Student edits verified evidence:** Backend resets `verificationStatus` to `UNVERIFIED`. Re-running `/guidance` reflects new proficiency and reset verification summary.
- **Scenario H — Student compares careers with partial reference data:** `database-administrator`, `database-architect`, `information-security-engineer` (`0` requirements) show `UNAVAILABLE_NO_REQUIREMENTS` / `Unavailable` (never `0%`). `NULL`-last sorting keeps them at the bottom regardless of sort metric.
- **Scenario I — Student clicks Target / Skill Gap / Roadmap after using `/guidance`:** Still reads legacy `user_target_careers` and legacy `user_skills` (NOT Phase 3 `student_skill_evidence`). **Must be clearly communicated or deferred to Phase 7.**

---

## 6. Stale-Result & Recalculation Behavior

- **Trigger model:** **Explicit pull-based** (`POST /api/v2/guidance/evaluate`).
- **What becomes stale after edits:** Updating `majorFieldOfStudy` on `/profile`, completing Level 1/2 on `/assessment-v2`, or adding/editing/archiving evidence on `/evidence` leaves existing `is_current = true` rows in `phase4_guidance_evaluations` representing the **previous snapshot**.
- **Historical safety:** Each row stores immutable `input_snapshot_json` and `input_snapshot_sha256` (`Phase4GuidanceEvaluationService.java:185-232`). Older evaluations remain auditable via `GET /api/v2/guidance/careers/{careerId}/history`.
- **Phase 6 UX mitigation (no backend change):** When redirecting from `/assessment-v2` or `/evidence` to `/guidance`, clearly prompt/allow the student to click **Run Evaluation** so they never mistake a prior snapshot for a freshly recalculated result.

---

## 7. Exact Source References

- `frontend/src/App.tsx` (lines 14–45)
- `frontend/src/components/Header.tsx` (lines 1–304)
- `frontend/src/types.ts` (lines 1–120)
- `frontend/src/pages/ProfilePage.tsx` (lines 240–305)
- `frontend/src/pages/CareerDiscoveryPage.tsx` (lines 1–420)
- `frontend/src/pages/QuestionnairePage.tsx` (lines 1–250)
- `frontend/src/pages/CareerResultsPage.tsx` (lines 1–250)
- `frontend/src/pages/TargetCareerSelectionPage.tsx` (lines 1–250)
- `frontend/src/pages/SkillGapAnalysisPage.tsx` (lines 1–250)
- `frontend/src/pages/RoadmapPage.tsx` (lines 1–250)
- `frontend/src/features/assessment-v2/ProgressiveAssessmentPage.tsx` (lines 1–250)
- `frontend/src/features/assessment-v2/SkillEvidencePage.tsx` (lines 1–250)
- `frontend/src/features/guidance-v2/api.ts` (lines 1–24)
- `frontend/src/features/guidance-v2/GuidancePage.tsx` (lines 1–429)
- `backend/src/main/java/com/skillpilot/controller/UserProfileController.java`
- `backend/src/main/java/com/skillpilot/service/UserProfileService.java`
- `backend/src/main/java/com/skillpilot/controller/CareerDiscoveryController.java`
- `backend/src/main/java/com/skillpilot/controller/TargetCareerController.java`
- `backend/src/main/java/com/skillpilot/service/SkillGapService.java`
- `backend/src/main/java/com/skillpilot/controller/RoadmapController.java`
- `backend/src/main/java/com/skillpilot/service/RoadmapService.java` (lines 1–100)
- `backend/src/main/java/com/skillpilot/service/assessment/Phase3StudentProfileQueryService.java` (lines 1–102)
- `backend/src/main/java/com/skillpilot/controller/guidance/GuidanceV2Controller.java` (lines 1–93)
- `backend/src/main/java/com/skillpilot/service/guidance/Phase4GuidanceEvaluationService.java` (lines 1–250)
