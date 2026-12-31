# SkillPilot — Admin Configuration Deprecation Cleanup Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Committed Baseline:** `86a4758`  
**Database Schema:** Local MySQL 8.0.42 (`skillpilot`, Flyway `V52` — untouched)

## 1. Summary

Removed the disconnected legacy `/api/admin/config` endpoints, underlying `SystemConfig` JPA entity/repository/DTOs, and unused frontend admin hooks (`useAdminDashboard.ts`, `useAdminMasterData.ts`) identified in [GUIDANCE_CONFIGURATION_AUDIT_AND_MODERNIZATION_REPORT.md](file:///C:/Users/USER/Desktop/dump/skillpilot/docs/audit/GUIDANCE_CONFIGURATION_AUDIT_AND_MODERNIZATION_REPORT.md).

No active Guidance Configuration, Phase 4 evaluation, Roadmap v7.0, or Admin Dashboard functionality depended on the removed code.

## 2. Files Deleted

### Backend
- `backend/src/main/java/com/skillpilot/entity/SystemConfig.java`
- `backend/src/main/java/com/skillpilot/repository/SystemConfigRepository.java`
- `backend/src/main/java/com/skillpilot/dto/request/SystemConfigUpdateRequest.java`
- `backend/src/main/java/com/skillpilot/dto/response/SystemConfigResponse.java`

### Frontend
- `frontend/src/features/admin/useAdminDashboard.ts`
- `frontend/src/features/admin/useAdminMasterData.ts`

## 3. Files Updated

- `backend/src/main/java/com/skillpilot/controller/AdminSystemConfigController.java` — removed `GET /api/admin/config` and `PUT /api/admin/config`. Retained `GET /api/admin/stats` and `GET /api/admin/system/mail-health`.
- `backend/src/main/java/com/skillpilot/service/SystemConfigService.java` — removed `systemConfigRepository`, `getCurrentConfig()`, `updateConfig()`, `getOrCreateActiveConfig()`, and `toResponse()`. Retained `getSystemHealth()` (used by `AdminMasterDataController` `/api/admin/health-check` and `AdminDiagnosticsTest`) and `getDashboardStats()` (now backed by `Phase4ScoringConfigurationRepository`).
- `frontend/src/features/index.ts` — removed dead `useAdminDashboard` re-export.
- `frontend/src/api/admin.api.ts` — removed `getConfig()`, `updateConfig()`, `getStats()`, and unused `SystemConfig` import.
- `frontend/src/types.ts` — removed unused `SystemConfig` interface.

## 4. Remaining Dependencies Retained Intentionally

- `SystemConfigService.getSystemHealth()` → consumed by `AdminMasterDataController` (`GET /api/admin/health-check`) and `AdminDiagnosticsTest`.
- `SystemConfigService.getDashboardStats()` → consumed by `AdminSystemConfigController` (`GET /api/admin/stats`), reports active Phase 4 versions.
- `AdminSystemConfigController.getMailHealth()` → `GET /api/admin/system/mail-health` diagnostics endpoint.
- Active admin configuration now lives strictly in:
  - Phase 4 Guidance Configuration (`AdminGuidanceController` → `Phase4GuidanceEvaluationService` → `phase4_scoring_configurations`)
  - Roadmap v7.0 read-only global default (`RoadmapProperties` via `GET /api/admin/guidance/summary` & `GET /api/user/roadmap/config`).

## 5. Unresolved Database Cleanup (NOT Executed)

No tables or columns were dropped, altered, or migrated. Before dropping either table in a future owner-approved migration, verify there are no external scripts, SQL reports, or foreign-key constraints referencing them:

- `system_configs` — no JPA entity or repository remains in application code (JPA repository count dropped from 73 to 72).
- `matching_configurations` — no JPA entity or repository remains in application code.

## 6. Verification Results

| Check | Command | Result |
|---|---|---|
| Backend full test suite | `.\mvnw.cmd -B test` | **PASS** (`325` run, `0` failures, `0` errors, `11` skipped, `BUILD SUCCESS`) |
| Frontend lint | `npm run lint` (`tsc --noEmit`) | **PASS** (`exit 0`) |
| Frontend unit tests | `npm test -- --run` | **PASS** (`56/56` passed, `0` failed, `0` skipped) |
| Frontend build | `npm run build` | **PASS** (`exit 0`, `3.68s`) |
| Diff hygiene | `git diff --check` | **PASS** (`exit 0`) |

## 7. Governance Confirmations

- Zero DB tables/columns dropped; zero Flyway migrations created or executed.
- All 10 student accounts and admin accounts untouched.
- `local-data/`, `.git/info/exclude`, and `D:\AI\Ollama\models` untouched.
- No commits, pushes, merges, or deployments performed.
