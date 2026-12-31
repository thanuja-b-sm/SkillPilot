# SkillPilot — Phase 8.1: Legacy `SkillGapService` Retirement Report

**Date:** 2026-12-30  
**Branch:** `feat/career-guidance-redesign`  
**Phase 7 Checkpoint Commit:** `1b29001` (`phase-7-complete`)

---

## 1. Objective

Complete the migration away from legacy `SkillGapService` (`v4.5`) so **Phase 4 (`Phase4GuidanceEvaluationService`)** is the single authoritative source for suitability, readiness, and skill-gap information across the entire runtime backend.

---

## 2. Audit of Prior References

| File | Role | Disposition |
|---|---|---|
| `TargetCareerController.java` | Injected `SkillGapService` on `/api/user/target-career/skill-gap` & `/api/careers/{careerId}/skill-gap` | **Migrated** to `Phase4GuidanceEvaluationService` (`@Deprecated` aliases) |
| `AiContextBuilder.java` | Injected `SkillGapService` in `buildSkillGapExplanationContext` & `buildCareerAssistantContext` | **Migrated** to `Phase4GuidanceEvaluationService` |
| `SkillGapService.java` | Legacy bridge class | **Deleted** (zero runtime consumers remain) |
| `SkillGapServiceTest.java` | Test for deleted `SkillGapService` | **Deleted** |
| `AiContextBuilderTest.java` | Mocked `SkillGapService` | **Updated** + added 2 NULL-honesty tests |
| `AiStage73IntegrityTest.java` | Mocked `SkillGapService` | **Updated** |
| `SkillGapAnalysisEngine.java` & `SkillGapAnalysisEngineTest.java` | Pure algorithmic helper (zero Spring runtime consumers) | Retained unreferenced (no active controller/service injects it) |

---

## 3. Migration Details

### A. `TargetCareerController.java`
- Replaced `SkillGapService` injection with `Phase4GuidanceEvaluationService`.
- `GET /api/user/target-career/skill-gap` (`@Deprecated`) → delegates to `phase4GuidanceEvaluationService.getTargetGapSnapshot(securityUser.getId())` returning `Phase4Dtos.TargetGapAnalysisDto` (canonical replacement: `GET /api/v2/guidance/target/gap`).
- `GET /api/careers/{careerId}/skill-gap` (`@Deprecated`) → delegates to `Phase4Dtos.GuidanceEvaluationDto.from(phase4GuidanceEvaluationService.getCurrentForCareer(securityUser.getId(), careerId))` (canonical replacement: `GET /api/v2/guidance/careers/{careerId}`).
- Zero frontend consumers relied on the old `SkillGapAnalysisResponse` contract. Auth, ownership, stale evaluation flags, and `NULL` unassessed values are preserved.

### B. `AiContextBuilder.java`
- Removed `SkillGapService` dependency completely.
- `buildSkillGapExplanationContext(userId, careerId, skillId)` now uses `guidanceEvaluationService.getCurrentForCareer(...)` (when `careerId` is given) or `guidanceEvaluationService.getTargetGapSnapshot(userId)` (for target career). Preserves `currentLevel = null` when unassessed (never coerced to `0`).
- `buildCareerAssistantContext(userId, question, history)` now reads `guidanceEvaluationService.getTargetGapSnapshot(userId)` and formats unassessed skills as `"Unassessed"` (never `"L0"`).

---

## 4. Verification

- `git grep -n "SkillGapService" backend/src/` → **zero** runtime/import/test references remain (only 2 Javadoc notes in `TargetCareerController.java`).
- Added unit tests in `AiContextBuilderTest.java`:
  - `skillGapContextPreservesNullForUnassessed` (`currentLevel` remains `null`).
  - `careerAssistantContextDoesNotCoerceNullToZero` (never outputs `L0`).
- Maven test results are recorded in [PHASE_8_COMBINED_EXECUTION_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_8_COMBINED_EXECUTION_REPORT.md).
