# SkillPilot — Phase 8.3: Regression & Compatibility Report

**Date:** 2026-12-30  
**Branch:** `feat/career-guidance-redesign`  
**Phase 7 Checkpoint:** `1b29001` (`phase-7-complete`)  
**Live Database:** `skillpilot` — Flyway **`V51`** (untouched)

---

## 1. Stale Playwright Tests Fixed

1. **`frontend/e2e/phase6-unified-journey.spec.ts`:**
   - **Cause:** Dev-server Vite HMR WebSocket log messages (`[vite]` / `WebSocket`) triggered the generic console-error assertion despite a passing functional flow.
   - **Fix:** Filter `[vite]` and `websocket` dev-server transport noise while continuing to fail on all genuine application JS/runtime errors and all `>= 500` API responses.
2. **`frontend/e2e/phase4-guidance.spec.ts`:**
   - **Cause:** Asserted legacy Phase 4 column label `"Readiness on Assessed Skills"` (replaced by `"Current Skills Readiness"` in Phase 6.F) and visible `guidance-scatter-plot` (collapsed by default in Phase 6.F UX).
   - **Fix:** Updated assertion to `"Current Skills Readiness"` and checked `guidance-comparison-table` visibility while preserving all non-blended score, sort, modal, and responsive checks.

---

## 2. Dead Code Retirement (`SkillGapAnalysisEngine`)

- `git grep -n "SkillGapAnalysisEngine" backend/src/` confirmed **zero** runtime, controller, repository, or indirect consumers.
- Removed `backend/src/main/java/com/skillpilot/service/SkillGapAnalysisEngine.java` and `backend/src/test/java/com/skillpilot/SkillGapAnalysisEngineTest.java`.
- Verified `git grep -n "SkillGapAnalysisEngine" backend/src/` returns exit `1` (zero matches).

---

## 3. API Compatibility After Stage 8.1

- `/api/user/target-career/skill-gap` (`@Deprecated`) → delegates to `Phase4GuidanceEvaluationService.getTargetGapSnapshot(userId)`.
- `/api/careers/{careerId}/skill-gap` (`@Deprecated`) → delegates to `Phase4GuidanceEvaluationService.getCurrentForCareer(userId, careerId)`.
- Canonical student endpoints remain `/api/v2/guidance/target/gap` and `/api/v2/guidance/careers/{careerId}`.

---

## 4. Schema Check: `skill_learning_profiles.skill_id`

- Live `skillpilot` (`V51`): `skill_learning_profiles.skill_id` is `varchar(50)`, `skills.id` is `varchar(64)`.
- Current max `skills.id` length in live data is **`26`**.
- **Decision:** **No cosmetic widening performed.** Widening is not technically justified and avoids unnecessary DDL risk.
