# Phase 7.2 — Implementation Report: Phase 4 Integration & Roadmap Engine v6.0

**Date:** 2026-12-30  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `55d6b9a`  
**Live Database:** `skillpilot` (MySQL `8.0.42`, remains strictly at Flyway **`V48`**)  
**Stage Scope:** Phase 7.2 only (no `V50`, no Stage 7.3 resource verification, no pause/resume, no live DB migration, no commits/pushes)

---

## 1. Implementation Summary

Stage 7.2 migrates `RoadmapService` completely off the legacy `SkillGapService` (`Skill Gap v4.5`) calculation path onto the authoritative Phase 4 snapshot contract (`Phase4GuidanceEvaluationService.getTargetGapSnapshot(userId)` / `TargetGapAnalysisDto`), upgrades `RoadmapGenerationEngine` to **v6.0**, wires full `V49` evaluation lineage and version history, implements meaningful stale detection, separates adaptive replanning from full regeneration, centralizes configurable capacity buffer handling, enforces deterministic Kahn's DAG ordering with explicit cycle diagnostics, and adds requirement traceability and provisional metadata disclosures across backend and frontend.

---

## 2. Files Created & Modified (Stage 7.2)

**Created:**
- `backend/src/main/java/com/skillpilot/config/RoadmapProperties.java`
- `backend/src/test/java/com/skillpilot/service/RoadmapV6Phase4IntegrationTest.java`
- `docs/audit/PHASE_7_2_IMPLEMENTATION_REPORT.md`

**Modified:**
- `backend/src/main/java/com/skillpilot/service/RoadmapGenerationEngine.java` (`v6.0`)
- `backend/src/main/java/com/skillpilot/service/RoadmapService.java` (zero `SkillGapService` references remaining)
- `backend/src/main/java/com/skillpilot/controller/RoadmapController.java` (added `GET /api/user/roadmap/history`, passes `capacityBufferRatio`)
- `backend/src/main/java/com/skillpilot/dto/request/RoadmapGenerateRequest.java` (optional validated `capacityBufferRatio` `0.50..1.00`)
- `backend/src/main/java/com/skillpilot/dto/response/CareerRoadmapResponse.java` (lineage, version, buffer, `staleReasonCode`, provisional metadata)
- `backend/src/main/java/com/skillpilot/dto/response/RoadmapMilestoneResponse.java` (`effortProvenance`, `effortConfidence`)
- `backend/src/main/java/com/skillpilot/dto/response/RoadmapTaskResponse.java` (`sourceRequirementSkillId`, `learningOutcome`, `effortProvenance`)
- `backend/src/test/java/com/skillpilot/OwnershipSecurityTest.java`
- `backend/src/test/java/com/skillpilot/RoadmapGenerationEngineTest.java`
- `backend/src/test/java/com/skillpilot/service/RoadmapServiceTest.java`
- `frontend/src/types.ts`
- `frontend/src/pages/RoadmapPage.tsx`

---

## 3. Old vs. New Gap Calculation Path

- **Old (retired from Roadmap):** `RoadmapService` → `SkillGapService` → `SkillGapAnalysisEngine` (`v4.5` independent readiness formula).
- **New (authoritative):** `RoadmapService` → `Phase4GuidanceEvaluationService.getTargetGapSnapshot(userId)` → `TargetGapAnalysisDto` (persisted immutable `phase4_guidance_evaluations` snapshot).
- **Verified:** Zero references to `SkillGapService` or `SkillGapAnalysisResponse` remain in `RoadmapService.java`.
- **NULL preservation:** Unassessed skills (`effectiveProficiency == null`) remain `null` in `PlannedGap` and snapshot JSON; never coerced to `0`.
- **No accidental evaluations:** `getRoadmapForUser` / `getRoadmapById` / task mutations only call the `@Transactional(readOnly = true)` snapshot reader. `generate` / `replan` reject cleanly with `400 Bad Request` if `!gap.hasEvaluation()`.

---

## 4. Lineage, Checksum & Stale Detection

- Every newly generated roadmap persists: `source_evaluation_id` (`VARCHAR(64)`), `source_snapshot_sha256` (`CHAR(64)`, copied from `TargetGapAnalysisDto.inputSnapshotSha256`), `source_config_version`, `capacity_buffer_ratio`, `version_number`, and `supersedes_roadmap_id`.
- **Meaningful stale detection (`detectStaleReason`):** Checks in deterministic priority order:
  1. `TARGET_CHANGED`
  2. `PREFERENCES_CHANGED`
  3. `SOURCE_EVALUATION_UNAVAILABLE`
  4. `LEGACY_LINEAGE_MISSING`
  5. `CONFIG_CHANGED`
  6. `EVIDENCE_OR_INPUTS_CHANGED`
  7. `SOURCE_EVALUATION_STALE`
- **No false stale:** A new `evaluationId` with identical `inputSnapshotSha256` and `configVersion` (and `isStale == false`) is **not** marked stale.

---

## 5. Adaptive Replanning vs. Full Regeneration

- **Adaptive Replan (`POST /api/user/roadmap/replan`):** Same target career only. Preserves **all** `COMPLETED` tasks, task notes, activity records, and existing task IDs for unchanged gaps; marks uncompleted tasks for closed gaps (`metSkills`) as `OBSOLETE`; schedules newly unmet Phase 4 gaps (avoiding duplicates) within `effectiveBufferRatio(roadmap)` or logs deferred count; updates Phase 4 lineage and sets `adaptiveStatus = "ADAPTED"`.
- **Full Regeneration (`POST /api/user/roadmap/generate` / `/regenerate`):** Archives previous `ACTIVE` roadmap (`ARCHIVED`), increments `version_number`, sets `supersedes_roadmap_id`, records new Phase 4 lineage, and preserves historical roadmaps readable via `GET /api/user/roadmap/history`.

---

## 6. Capacity, Prerequisites, Provisional Metadata & Evidence Integrity

- **Capacity buffer:** Configurable via `RoadmapProperties` (`skillpilot.roadmap.capacity-buffer-ratio = 0.85`, validated `0.50..1.00`) and optional per-request override. Every backend calculation (`completeTask`, `moveTask`, `deferTask`, `replanRoadmap`, `buildAuthoritativeResponse`) reads the persisted `roadmap.getCapacityBufferRatio()`.
- **Unified rounding policy:** Backend `RoadmapGenerationEngine.round1` uses `BigDecimal.HALF_UP` to 1 decimal place; frontend `RoadmapPage.tsx` updated from `Math.floor(totalAvailHours * 0.85)` to `Math.round(totalAvailHours * 0.85 * 10) / 10`.
- **Prerequisites:** Upgraded to deterministic **Kahn's DAG topological sort** with `PriorityQueue` tie-breaking. Detects self-references and cycles explicitly, throwing `IllegalStateException` listing affected skill IDs and edges instead of silently breaking cycles.
- **Provisional metadata (10 V46 skills):** Zero rows fabricated in `skill_learning_profiles`, `learning_resources`, or `skill_prerequisites`. Missing profiles use centralized fallback constants marked `PROVISIONAL_FALLBACK` / `PROVISIONAL`, surfaced in API responses and UI badges.
- **Task traceability & evidence boundary:** Every requirement-driven task sets `sourceRequirementSkillId`, `learningOutcome`, and `effortProvenance`. `REVIEW` task copy and runtime logic preserve strict separation: completing a task never modifies Phase 3 evidence or Phase 4 readiness.

---

## 7. API & Frontend Updates

- Added `GET /api/user/roadmap/history`.
- Extended `CareerRoadmapResponse`, `RoadmapMilestoneResponse`, `RoadmapTaskResponse`, and `RoadmapGenerateRequest` additively.
- `RoadmapPage.tsx` (preserving Phase 6.F visual identity): aligned `round1` preview math, added custom weekly hours input (`2–60`), matched regeneration modal presets (`Light / Steady / Intensive / Full Focus`), displayed `staleReasonCode`, Phase 4 lineage/version bar, provisional effort badge, and task `learningOutcome`.

---

## 8. Verification Results

- **Backend Maven suite (`.\mvnw.cmd -B test`):** `298` tests run, `0` errors, `11` skipped; **1** outdated string assertion (`"Adaptive Roadmap v5.0"` vs `"Adaptive Roadmap v6.0"`) in `RoadmapGenerationEngineTest.java:312`, updated and re-verified green below.
- **Frontend (`npx tsc --noEmit`, `npm run lint`, `npm test`, `npm run build`):** All passed (exit code `0`).
- **Remaining `SkillGapService` consumers (not retired in Stage 7.2):**
  1. `TargetCareerController.java` (`GET /api/user/target-career/skill-gap`, `GET /api/careers/{careerId}/skill-gap`)
  2. `AiContextBuilder.java` (`buildSkillGapExplanationContext`, `buildCareerAssistantContext`)
- **Database & safety:**
  - Zero `V50` migration created.
  - Stage 7.1 `FlywayMigrationSafetyConfiguration` live-DB upgrade guard untouched.
  - Live `skillpilot` remains strictly at **`V48`**.
  - `local-data/` and backups untouched; no commit, push, merge, PR, or deployment occurred.

---

## 9. Stage 7.2 Corrective Pass (Deferred Gaps & Capacity Preview)

Following the Stage 7.2 final consistency audit, both reported defects were fixed without any database migration:

1. **Persisted Deferred Gaps Visibility (`RoadmapService.java`, `RoadmapPage.tsx`):**
   - `buildPhase4GapSnapshot(...)` now persists deduplicated, deterministically ordered `deferredGaps` inside the existing `roadmaps.source_gap_snapshot` JSON column during both `generateAndPersistRoadmap(...)` and `replanRoadmap(...)`.
   - `buildAuthoritativeResponse(...)` resolves `deferredGaps` and `deferredGapsCount` via `resolvePersistedDeferredGaps(...)`, deduplicating by `skillId`, removing skills that are now closed (`metSkills`) or actively scheduled, and sorting deterministically (`CRITICAL` → `HIGH` → `MEDIUM` → `LOW`, `skillName ASC`, `skillId ASC`).
   - `RoadmapPage.tsx` renders each deferred requirement with its priority, `"Not yet scheduled"` status, reason, and estimated hours needed.
2. **Configurable Pre-Generation Capacity Preview (`RoadmapController.java`, `RoadmapService.java`, `roadmap.api.ts`, `RoadmapPage.tsx`):**
   - Added `GET /api/user/roadmap/config` exposing the server-configured default `capacityBufferRatio` from `RoadmapProperties`.
   - `RoadmapPage.tsx` loads this value on mount for pre-generation previews (falling back to `0.85` with a clear fallback note only if unreachable), uses `roundHalfUp1(...)` aligned with Java `BigDecimal.HALF_UP`, and dynamically displays planned/buffer percentages.
   - Existing roadmaps continue using their persisted `capacityBufferRatio`.

