# SkillPilot — Guidance Configuration Audit & Modernization Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Committed Baseline:** `86a4758`  
**Database Schema:** Local MySQL 8.0.42 (`skillpilot`, Flyway `V52` — untouched)

## 1. Executive Summary

This audit traced **Guidance Configuration** end-to-end across the Admin UI, REST APIs, DTOs, services, repositories, Phase 4 scoring engines (`CareerSuitabilityEngine`, `CareerReadinessEngine`), Roadmap v7.0 (`RoadmapProperties`, `RoadmapService`, `RoadmapGenerationEngine`, `RoadmapPersonalizationPlanner`), and legacy `SystemConfigService`.

Every active Phase 4 setting is genuinely consumed by the authoritative engines. Three concrete defects were identified and fixed:
1. Operator-precedence and missing range/blank validation bug in `Phase4GuidanceEvaluationService.publishNewConfig()`.
2. Hardcoded obsolete V5 version strings (`"Deterministic Algorithm v5.0"`, `"config-v5.0"`) in `SystemConfigService.getDashboardStats()`.
3. Hardcoded work-value curation status, missing Roadmap v7.0 global config visibility, raw `apiClient.post` bypass, and missing live field validation/unsaved-state UX in `AdminGuidanceConfigWorkspace.tsx`.

## 2. Existing Configuration Inventory & Findings

### A. Phase 4 Scoring Configuration (`phase4_scoring_configurations`)

| Setting | Default | Stored In | Backend Consumer | Actually Affects Output? | Status |
|---|---|---|---|---|---|
| `riasecWeight` | `0.550` | `phase4_scoring_configurations.riasec_weight` | `CareerSuitabilityEngine.evaluate()` | Yes (dynamic renormalization weight) | Active & Verified |
| `workValuesWeight` | `0.200` | `phase4_scoring_configurations.work_values_weight` | `CareerSuitabilityEngine.evaluate()` | Conditional (only when approved `career_work_value_profiles` exist; currently 0 rows) | Active & Honestly Surfaced |
| `academicWeight` | `0.250` | `phase4_scoring_configurations.academic_weight` | `CareerSuitabilityEngine.evaluate()` | Yes (field-of-study match weight) | Active & Verified |
| `riasecWeightFloor` | `20.00` | `phase4_scoring_configurations.riasec_weight_floor` | `CareerSuitabilityEngine.evaluateRiasec()` | Yes (`max(floor, careerScore)`) | Active & Verified |
| `elevationWarningSpreadThreshold` | `10.00` | `phase4_scoring_configurations.elevation_warning_spread_threshold` | `CareerSuitabilityEngine.computeElevationWarning()` | Yes (strict `<` flat-profile warning) | Active & Verified |
| `essentialSkillMultiplier` | `1.50` | `phase4_scoring_configurations.essential_skill_multiplier` | `CareerReadinessEngine.evaluate()` | Yes (readiness score & gap urgency; verified by unit test) | Active & Verified |
| `configVersion` / `suitabilityVersion` / `readinessVersion` / `academicAliasVersion` | `phase4-v1.0` / `suitability-v1` / `readiness-v1` / `academic-aliases-v1.0` | `phase4_scoring_configurations` | `Phase4GuidanceEvaluationService`, `SystemOperationsService`, `SystemConfigService` | Yes (persisted in evaluation snapshots + SHA-256 checksum) | Immutable & Verified |

### B. Roadmap v7.0 Configuration (`RoadmapProperties` & `RoadmapPersonalizationPlanner`)

| Parameter | Scope | Stored / Defined | Consumer | Notes |
|---|---|---|---|---|
| `skillpilot.roadmap.capacity-buffer-ratio` | **Global default** (`0.85`, range `0.50–1.00`) | `RoadmapProperties` (env/YAML) | `RoadmapService.generateAndPersistRoadmap()`, `GET /api/user/roadmap/config`, `GET /api/admin/guidance/summary` | Now surfaced read-only in Guidance Configuration UI |
| `durationMonths`, `weeklyHours`, `desiredLevel`, `personalInstructions`, per-request `capacityBufferRatio` | **Student-specific** | Per-roadmap DB row (`roadmaps`) | `RoadmapService` / `RoadmapGenerationEngine` / `RoadmapPersonalizationPlanner` | Intentionally excluded from global admin settings |
| `PROVISIONAL_FALLBACK_HOURS_PER_LEVEL` (`12`), `PROVISIONAL_FALLBACK_VALIDATION_HOURS` (`4`) | Code constant | `RoadmapGenerationEngine` | `RoadmapGenerationEngine` | Used only when `skill_learning_profiles` row is missing |

### C. Obsolete / Legacy Settings Found

| Endpoint / Table | Current Consumer | Status |
|---|---|---|
| `GET/PUT /api/admin/config` (`AdminSystemConfigController` → `SystemConfigService` → `system_configs`) | **None in active UI or Phase 4/Roadmap v7.0** (only dead `useAdminDashboard.ts` / `useAdminMasterData.ts`) | Reported for separate deprecation/drop approval; **not dropped** |
| `SystemConfigService.getDashboardStats()` hardcoded `v5.0` strings | `GET /api/admin/stats` | **FIXED** — now reads active `Phase4ScoringConfiguration` |

## 3. Frontend-to-Backend Dependency Map

```
AdminGuidanceConfigWorkspace.tsx
  ├── adminGuidanceApi.listConfigs()    ──▶ GET  /api/admin/guidance/configs
  │                                          └── Phase4GuidanceEvaluationService.listConfigs()
  │                                              └── Phase4ScoringConfigurationRepository
  ├── adminGuidanceApi.getSummary()     ──▶ GET  /api/admin/guidance/summary   [NEW]
  │                                          ├── Phase4GuidanceEvaluationService.getRuntimeSummary()
  │                                          │   ├── Phase4ScoringConfigurationRepository
  │                                          │   ├── CareerRepository / CareerRiasecProfileRepository
  │                                          │   └── CareerWorkValueProfileRepository
  │                                          └── RoadmapProperties (capacityBufferRatio, min/max)
  └── adminGuidanceApi.publishConfig()  ──▶ POST /api/admin/guidance/configs
                                             └── Phase4GuidanceEvaluationService.publishNewConfig()
                                                 ├── Strict weight sum == 1.000 & full range validation [FIXED]
                                                 └── Atomically supersedes prior ACTIVE version
```

## 4. Defects Fixed / Functionality Rebuilt

1. **`Phase4GuidanceEvaluationService.java`:**
   - Fixed operator-precedence bug on weight-sum validation (`&&` / `||`) and enforced strict `|sum - 1.000| <= 0.0001`.
   - Added service-level range checks for `riasecWeight`, `workValuesWeight`, `academicWeight` (`[0, 1]`), `riasecWeightFloor` (`[0, 100]`), `elevationWarningSpreadThreshold` (`[0, 100]`), `essentialSkillMultiplier` (`[1.00, 5.00]`), plus non-blank `configVersion` and `rationale`.
   - Added `getRuntimeSummary(RoadmapProperties)` returning real DB counts (active careers, approved RIASEC profiles, approved/total work-value rows) and live Roadmap v7.0 `capacityBufferRatio`.
2. **`Phase4Dtos.java` & `AdminGuidanceController.java`:**
   - Added `GuidanceRuntimeSummaryDto` and `GET /api/admin/guidance/summary` (`ROLE_ADMIN`).
3. **`SystemConfigService.java`:**
   - Replaced hardcoded `"Deterministic Algorithm v5.0"` and `"config-v5.0"` in `getDashboardStats()` with active `Phase4ScoringConfiguration` values (or `"Unavailable"`).
4. **`frontend/src/features/guidance-v2/types.ts` & `api.ts`:**
   - Added `GuidanceRuntimeSummaryDto`, `PublishGuidanceConfigRequest`, `adminGuidanceApi.getSummary()`, and `adminGuidanceApi.publishConfig()`.
5. **`frontend/src/features/admin/workspaces/AdminGuidanceConfigWorkspace.tsx`:**
   - Rebuilt around real backend state: engine attribution (`Suitability` vs `Readiness`), exact per-setting explanations, real work-value/RIASEC DB coverage counts, read-only Roadmap v7.0 global defaults card, clear global-vs-student separation, live validation for every field, `UNSAVED CHANGES` / `MATCHES ACTIVE` badge, and explicit immutability notice on publish.

## 5. Removed Functionality

- Removed raw `apiClient.post('/api/admin/guidance/configs', ...)` bypass in `AdminGuidanceConfigWorkspace.tsx` (now uses `adminGuidanceApi.publishConfig`).
- Removed hardcoded `"Work-value career profiles: Optional (not yet curated / empty)"` copy (now driven by real DB counts from `/api/admin/guidance/summary`).
- Removed hardcoded `"Deterministic Algorithm v5.0"` / `"config-v5.0"` strings from `SystemConfigService.getDashboardStats()`.
- *(Prior uncommitted pass already deleted `MatchingConfigWorkspace.tsx`, `'matching'` nav entry, and retired V5 backend classes.)*

## 6. Files Changed / Added

### Modified
- `backend/src/main/java/com/skillpilot/dto/guidance/Phase4Dtos.java`
- `backend/src/main/java/com/skillpilot/service/guidance/Phase4GuidanceEvaluationService.java`
- `backend/src/main/java/com/skillpilot/controller/guidance/AdminGuidanceController.java`
- `backend/src/main/java/com/skillpilot/service/SystemConfigService.java`
- `frontend/src/features/guidance-v2/types.ts`
- `frontend/src/features/guidance-v2/api.ts`
- `frontend/src/features/admin/workspaces/AdminGuidanceConfigWorkspace.tsx`

### Added
- `backend/src/test/java/com/skillpilot/guidance/Phase4GuidanceConfigValidationTest.java`
- `docs/audit/GUIDANCE_CONFIGURATION_AUDIT_AND_MODERNIZATION_REPORT.md`

### Deleted
- None in this pass (all V5 matching deletions were completed in the prior uncommitted pass).

## 7. Verification Results

| Check | Command | Result |
|---|---|---|
| Backend targeted tests (`AdminDiagnosticsTest`, `Phase4GuidanceApiH2Test`, `Phase4GuidanceConfigValidationTest`, `Phase4ScoringEnginesTest`, `RoadmapV6Phase4IntegrationTest`) | `.\mvnw.cmd -B test "-Dtest=..."` | **PASS** (`26` run, `0` failures, `0` errors, `0` skipped, `BUILD SUCCESS`) |
| Frontend lint | `npm run lint` (`tsc --noEmit`) | **PASS** (`exit 0`) |
| Frontend unit tests | `npm test -- --run` | **PASS** (`56/56` passed, `0` failed, `0` skipped) |
| Frontend build | `npm run build` | **PASS** (`exit 0`, `3.78s`) |
| Whitespace hygiene | `git diff --check` | **PASS** (`exit 0`) |

### Behavioral Proof
- `Phase4GuidanceConfigValidationTest.changingEssentialMultiplierChangesReadinessScore()` verifies that raising `essentialSkillMultiplier` from `1.00` to `3.00` strictly lowers the computed readiness score when an essential skill is below required level.
- `Phase4GuidanceConfigValidationTest.publishValidConfigSupersedesPreviousActiveConfig()` verifies atomic superseding of the previous active config.
- `Phase4GuidanceConfigValidationTest.publishRejectsNonStrictWeightSum()` and `publishRejectsNegativeWeightsAndOutOfRangeThresholds()` confirm strict validation prevents invalid configurations from being persisted.

## 8. Remaining Limitations & Separate DB Approval Items

- **`career_work_value_profiles`:** Curating approved career work-value profiles remains separate data work; until rows are approved, `workValuesWeight` is dynamically renormalized out of suitability calculations (now explicitly surfaced in the UI).
- **Separate DB cleanup (NOT executed):**
  - `matching_configurations` table (unreferenced after V5 matching removal).
  - `system_configs` table & deprecated `GET/PUT /api/admin/config` + dead hooks `useAdminDashboard.ts` / `useAdminMasterData.ts`.
  - No tables/columns were dropped and no Flyway migrations were created or executed.
- **No commits or pushes performed.** All 10 student accounts, admin accounts, `local-data/`, `.git/info/exclude`, and `D:\AI\Ollama\models` remain untouched.
