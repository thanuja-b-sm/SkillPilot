# SkillPilot — Obsolete Feature Removal & Admin Modernization Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Committed Baseline:** `86a4758`  
**Database Schema:** Local MySQL 8.0.42 (`skillpilot`, Flyway `V52` — untouched)

## 1. Summary of Decisions

Every obsolete V5 matching feature was **removed completely** (no "Legacy" or "Historical" V5 section retained in the UI) or **migrated** to the authoritative Phase 4 / Adaptive Roadmap Engine v7.0 architecture.

| Component | Decision | Action Taken |
|---|---|---|
| `MatchingConfigWorkspace.tsx` | **REMOVE** | Deleted file; removed `'matching'` nav entry, route, lazy import, state, API calls, and types. |
| `AdminShell.tsx` header Engine badge | **REBUILD** | Now reads `systemHealth?.activeConfigVersion` from Phase 4 instead of retired V5 `activeConfig?.version`. |
| `AdminOverviewWorkspace.tsx` | **REBUILD** | Displays Phase 4 (`suitability-v1 / readiness-v1`) and `Adaptive Roadmap v7.0`; removed unused `activeConfig` destructuring; links to `guidance-config`. |
| `AdminGuidanceConfigWorkspace.tsx` | **CLEANUP** | Removed reference to "Legacy V5 matching configuration". Label simplified to **Guidance Config**. |
| `AssessmentWorkspace.tsx` | **CLEANUP** | Removed "legacy" phrasing; clarified that active profiling uses Phase 3 progressive assessments and Phase 4 evaluations. |
| `SystemOperationsService.java` | **REBUILD** | Replaced `MatchingConfigGovernanceService` with `Phase4ScoringConfigurationRepository.findFirstByIsActiveTrue()` to report authoritative `activeConfigVersion` and `activeAlgorithmVersion`. |
| Retired V5 backend classes & tests | **REMOVE** | Deleted controller, entity, repository, service, engine, explainer, and 4 obsolete V5 test classes. |

## 2. Files Deleted

### Frontend
- `frontend/src/features/admin/workspaces/MatchingConfigWorkspace.tsx`

### Backend (main)
- `backend/src/main/java/com/skillpilot/controller/AdminMatchingConfigController.java`
- `backend/src/main/java/com/skillpilot/entity/MatchingConfiguration.java`
- `backend/src/main/java/com/skillpilot/repository/MatchingConfigurationRepository.java`
- `backend/src/main/java/com/skillpilot/service/MatchingConfigGovernanceService.java`
- `backend/src/main/java/com/skillpilot/service/matching/CareerMatchingEngineV5.java`
- `backend/src/main/java/com/skillpilot/service/matching/CareerRecommendationExplainer.java`

### Backend (tests)
- `backend/src/test/java/com/skillpilot/MatchingConfigGovernanceServiceTest.java`
- `backend/src/test/java/com/skillpilot/matching/CareerMatchingEngineV5Test.java`
- `backend/src/test/java/com/skillpilot/service/matching/CareerMatchingEngineV5BenchmarkTest.java`
- `backend/src/test/java/com/skillpilot/service/matching/V5RepresentativeProfilesValidationTest.java`

## 3. Files Updated

- `frontend/src/features/admin/components/AdminShell.tsx` — removed `'matching'` workspace key/nav item; renamed `Guidance Config (Phase 4)` → `Guidance Config`; header `Engine:` now binds to `systemHealth?.activeConfigVersion`.
- `frontend/src/pages/AdminDashboardPage.tsx` — removed lazy import and render branch for `MatchingConfigWorkspace`.
- `frontend/src/features/admin/hooks/useAdminCenter.ts` — removed `activeConfig`, `configHistory`, `isLoadingConfig`, `refreshConfig`, `publishConfig`.
- `frontend/src/api/admin.api.ts` — removed `getMatchingConfig` and `publishMatchingConfig`.
- `frontend/src/features/admin/types/admin.types.ts` — removed `MatchingConfigData` and `MatchingConfigPublishPayload`.
- `frontend/src/features/admin/workspaces/AdminOverviewWorkspace.tsx` — removed unused `activeConfig` destructuring.
- `frontend/src/features/admin/workspaces/AdminGuidanceConfigWorkspace.tsx` — removed "Legacy V5" wording.
- `frontend/src/features/admin/workspaces/AssessmentWorkspace.tsx` — removed "legacy" wording.
- `backend/src/main/java/com/skillpilot/service/SystemOperationsService.java` — migrated health telemetry from `MatchingConfigGovernanceService` to `Phase4ScoringConfigurationRepository`.
- `backend/src/test/java/com/skillpilot/service/market/MarketProviderIntegrationTest.java` — removed obsolete reflection assertion referencing `CareerMatchingEngineV5`.

## 4. Obsolete Database Structures (Reported Only — NOT Dropped)

No database migrations were created or executed, and no tables or columns were dropped. The following table is now unreferenced by application code and can be dropped in a future owner-approved migration:

- `matching_configurations` (previously mapped by deleted `MatchingConfiguration` entity).

## 5. Known Catalogue Limitation (Preserved)

- `database-architect` and `database-administrator` still have `0` rows in `career_skill_requirements`, so student #10 (`nuwan.db@example.test`) has `0` seeded evidence rows. No requirements were fabricated.

## 6. Verification Results

| Check | Command | Result |
|---|---|---|
| Frontend lint | `npm run lint` (`tsc --noEmit`) | **PASS** (`exit 0`) |
| Frontend unit tests | `npm test -- --run` | **PASS** (`56/56` passed, `0` failed, `0` skipped) |
| Frontend build | `npm run build` | **PASS** (`exit 0`, `3.33s`, zero `MatchingConfigWorkspace` chunks) |
| Diff hygiene | `git diff --check` | **PASS** (`exit 0`) |
| Backend full test suite | `.\mvnw.cmd -B test` | **PASS** (`318` run, `0` failures, `0` errors, `11` skipped, `BUILD SUCCESS`) |

## 7. Governance Confirmations

- Zero DB tables/columns dropped; zero Flyway migrations executed.
- All 10 student accounts and admin accounts preserved untouched.
- `local-data/`, `.git/info/exclude`, and `D:\AI\Ollama\models` untouched.
- No commits, pushes, merges, or deployments performed.
- **Note:** Restart the live backend daemon on port `8080` to pick up the updated `SystemOperationsService` health version reporting (`phase4-v1.0` instead of V5).
