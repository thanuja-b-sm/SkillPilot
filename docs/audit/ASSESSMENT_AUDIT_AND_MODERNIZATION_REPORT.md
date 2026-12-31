# SkillPilot — Assessment Module Audit & Modernization Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Committed Baseline:** `86a4758`  
**Database Schema:** Local MySQL 8.0.42 (`skillpilot`, Flyway `V52` — untouched)

## 1. Executive Summary

SkillPilot contained **two separate assessment systems**:
1. **Authoritative Phase 3 Progressive Assessment** (`pg_assessment_versions`, `pg_assessment_items`, `pg_assessment_options`, `pg_adaptive_rules`, `pg_assessment_sessions`, `pg_assessment_responses`, `student_interest_profiles`, `student_skill_evidence`) — actively used by students (`ProgressiveAssessmentPage.tsx`, `SkillEvidencePage.tsx`) and feeding Phase 4 (`CareerSuitabilityEngine`, `CareerReadinessEngine`).
2. **Disconnected Legacy Questionnaire Bank** (`Question`, `QuestionOption`, `QuestionSkillMapping`) — previously shown in the Admin **Assessments** workspace (`AssessmentWorkspace.tsx`), with **zero active student callers** and **zero effect on Phase 3, Phase 4, or Roadmap v7.0**.

The Admin **Assessments** workspace has been rebuilt to inspect real **Phase 3 Progressive Assessment** versions, Level 1 & Level 2 items, adaptive branching rules, and live session telemetry — with a direct link to **Evidence Verification**.

## 2. Architecture & Data Flow

### Authoritative Student → Phase 3 → Phase 4 Flow
1. **Consent & Versioning:** `ProgressiveAssessmentService` requires explicit informed consent before starting a session against the active `PUBLISHED` `PgAssessmentVersion`.
2. **Level 1 Discovery:** Student answers core `RIASEC` and `WORK_VALUE` items (Likert 1–5). Dimensions with `< 2/3` Level 1 responses remain `NULL` (never coerced to `0`).
3. **Adaptive Level 2 Sequencing (`AdaptiveBranchingEngine`):** Evaluates active `PgAdaptiveRule` rows in ascending `priority` order:
   - `LOW_COVERAGE_DIMENSION`: triggers only for exact `2/3` Level 1 responses (never `0/3` or `1/3`).
   - `TOP_DIMENSION_TIE`: triggers when top 2 eligible dimensions are within `maxGapPoints` (`<= 5.0`).
   - `HIGH_AMBIGUITY_SPREAD`: triggers when top 3 eligible dimensions span `<= maxTop3SpreadPoints` (`<= 10.0`).
   - Deduplicates target item codes, excludes already-answered Level 1 items, and caps at `MAX_LEVEL_2_ITEMS = 12`.
4. **Profile & Idempotency:** Sessions support `idempotencyKey` and resume existing `IN_PROGRESS` sessions per level. Completed sessions produce immutable `StudentInterestProfile` records (`is_current=true`). Completed Level 1 profiles remain current if Level 2 is declined/abandoned.
5. **Phase 4 Integration:**
   - `Phase4GuidanceEvaluationService` reads Phase 3 strictly read-only via `Phase3StudentProfileQueryService`.
   - `StudentInterestProfile` (RIASEC + Work Values) feeds **Career Suitability** (`CareerSuitabilityEngine`).
   - `StudentSkillEvidence` (with explicit `evidenceSource` and `verificationStatus`) feeds **Career Readiness** (`CareerReadinessEngine`).
   - Discovery responses **never** create verified skill evidence or alter skill proficiency.

## 3. Outdated Functionality Discovered & Actions Taken

| Component | Finding | Action |
|---|---|---|
| `AssessmentWorkspace.tsx` (old) | Managed disconnected legacy `Question` / `QuestionOption` / `QuestionSkillMapping` tables that students never take and Phase 4 never reads. | **REBUILT** around real Phase 3 endpoints (`/api/admin/assessment/overview`, `/versions`, `/versions/{id}/details`). |
| `AdminShell.tsx` `Assessments` nav badge | Displayed `questions.length` from the legacy unused question table. | **REMOVED** misleading badge; updated description to reflect Phase 3 inspection. |
| `AdminPhase3Controller` | Only exposed `GET /api/admin/assessment/versions` (summary only — no item, rule, or session overview inspection). | **EXTENDED** with read-only `GET /api/admin/assessment/overview` and `GET /api/admin/assessment/versions/{versionId}/details`. |
| Legacy `Question` / `QuestionOption` / `QuestionSkillMapping` entities & `QuestionnaireService` | Still referenced by `SystemConfigService.getSystemHealth()`, `DatasetIntegrityService`, `SkillService`, and `AdminDiagnosticsTest`. | **RETAINED** safely to preserve existing diagnostics tests and database tables; no schema changes or data deletions performed. |

## 4. Files Changed

### Backend
- `backend/src/main/java/com/skillpilot/dto/v2/Phase3Dtos.java` — added `AdminAssessmentOverviewDto`, `AdminAssessmentItemDto`, `AdminAdaptiveRuleDto`, `AdminVersionDetailDto`.
- `backend/src/main/java/com/skillpilot/controller/v2/AdminPhase3Controller.java` — added `GET /api/admin/assessment/overview` and `GET /api/admin/assessment/versions/{versionId}/details` (`ROLE_ADMIN`, read-only).

### Frontend
- `frontend/src/features/assessment-v2/types.ts` — added matching Phase 3 admin overview/detail TypeScript interfaces.
- `frontend/src/features/assessment-v2/api.ts` — added `adminPhase3Api.getAssessmentOverview()` and `adminPhase3Api.getVersionDetails(versionId)`.
- `frontend/src/features/admin/workspaces/AssessmentWorkspace.tsx` — rebuilt as the Phase 3 Progressive Assessment inspector (KPI overview, version selector, Level 1/2 & domain filterable items, ascending-priority adaptive rules, explicit Suitability vs Evidence boundary, direct navigation to Evidence Verification).
- `frontend/src/features/admin/components/AdminShell.tsx` — removed legacy `questions.length` badge and updated description.
- `frontend/src/pages/AdminDashboardPage.tsx` — passed `onNavigate` to `AssessmentWorkspace`.

### Added
- `docs/audit/ASSESSMENT_AUDIT_AND_MODERNIZATION_REPORT.md`

### Deleted
- None in this pass.

## 5. Verification Results

| Check | Command | Result |
|---|---|---|
| Backend full test suite | `.\mvnw.cmd -B test` | **PASS** (`325` run, `0` failures, `0` errors, `11` skipped, `BUILD SUCCESS`) |
| Frontend lint | `npm run lint` (`tsc --noEmit`) | **PASS** (`exit 0`) |
| Frontend unit tests | `npm test -- --run` | **PASS** (`56/56` passed, `0` failed, `0` skipped) |
| Frontend build | `npm run build` | **PASS** (`exit 0`, `2.69s`) |
| Diff hygiene | `git diff --check` | **PASS** (`exit 0`) |

## 6. Remaining Limitations & Decisions Requiring Approval

- **Read-only Phase 3 authoring:** Published Phase 3 assessment versions, items, and adaptive rules are intentionally immutable for historical reproducibility and checksum integrity. Creating/publishing new versions via UI is not yet implemented (would require explicit owner design approval).
- **Legacy questionnaire backend cleanup:** `Question`, `QuestionOption`, `QuestionSkillMapping`, and their CRUD routes in `AdminMasterDataController` remain until `SystemConfigService.getSystemHealth()`, `DatasetIntegrityService`, and `AdminDiagnosticsTest` are explicitly migrated away from them in a future approved task.
- **No database tables dropped, altered, or migrated.** No commits, pushes, merges, or deployments performed. All student/admin accounts, `local-data/`, `.git/info/exclude`, and Ollama models remain untouched.
