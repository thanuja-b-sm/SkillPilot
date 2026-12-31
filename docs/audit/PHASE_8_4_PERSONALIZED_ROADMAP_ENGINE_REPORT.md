# SkillPilot — Phase 8.4: Personalized Roadmap Engine (`v7.0`) Report

**Date:** 2026-12-30  
**Branch:** `feat/career-guidance-redesign`  
**Phase 7 Checkpoint:** `1b29001` (`phase-7-complete`)  
**Live Database:** `skillpilot` — Flyway **`V51`** (`V52` **NOT** applied to live)

---

## 1. Root Problem Addressed

Prior `Adaptive Roadmap v6.0` built the exact same fixed task mix (`0.25 LEARN / 0.25 PRACTICE / 0.35 BUILD / 0.15 REVIEW`) regardless of duration, weekly capacity, desired proficiency goal, or learning preferences. It also lacked feasibility classification and left `REVIEW` tasks unsplit — which could silently drop entire milestones on light schedules (`4 hrs/wk`).

## 2. Architecture (`Adaptive Roadmap v7.0` — Inside Existing Engine)

No duplicate engine was created. We evolved `RoadmapGenerationEngine` + `RoadmapService` with one cohesive deterministic helper:
- **`backend/src/main/java/com/skillpilot/service/RoadmapPersonalizationPlanner.java`**
  - **Starting level (`deriveStartingLevel`):** Derived strictly from actual Phase 4 evidence. Returns **`UNASSESSED`** when no evidence exists (never assumes `BEGINNER`).
  - **Desired proficiency (`resolveTargetLevel`):** Supports `BEGINNER`, `INTERMEDIATE`, `ADVANCED`, `VERY_ADVANCED`. Never mutates Phase 4 evidence or treats the goal as existing proficiency.
  - **Natural-language preference parsing (`parseInstructions`):** 100% deterministic (zero AI dependency; works identically with `GEMINI_ENABLED=false`). Extracts: `HANDS_ON_PROJECTS`, `FUNDAMENTALS_FIRST`, `EMPHASIZE_TESTING`, `LIGHT_WEEKDAY_CHUNKS`, `JOB_READY_PORTFOLIO`.
  - **Material differentiation (`computeTaskMix`):**
    - `3m` (`INTENSIVE_SPRINT` / `FOCUSED_SPRINT`): compact essential-first execution (`depthMult = 0.90`).
    - `6m` (`STEADY_TRACK` / `ACCELERATED_TRACK`): balanced project & validation integration (`depthMult = 1.00`).
    - `12m` (`EXTENDED_LIGHT_TRACK` / `DEEP_MASTERY_TRACK`): deeper projects & consolidation/review (`depthMult = 1.20`).
  - **Capacity-safe bin-packing:** For light schedules (`weeklyEffectiveCapacity <= 4.0`), `maxTaskHours = max(1.0, round1(weeklyEffectiveCapacity / 2.0))` so ~2 balanced tasks pack cleanly into each week instead of wasting 40%+ capacity.
  - **`REVIEW`-task splitting fix:** All 4 task types (`LEARN`, `PRACTICE`, `BUILD`, `REVIEW`) now split cleanly via `splitHoursIntoChunks(..., maxTaskHours, ...)`.
  - **Feasibility classification (`assessFeasibility`):**
    - `REALISTIC`: `required <= planningBudget`
    - `STRETCHED`: `planningBudget < required <= planningBudget * 1.25`
    - `NOT_FEASIBLE`: `required > planningBudget * 1.25` — never silently lowers desired goal; reports concrete `suggestedDurationMonths` and `suggestedWeeklyHours`.
  - **Student-facing `planningRationale`:** Explains baseline, goal, pacing, scheduled/deferred milestones, feasibility, matched preferences, and provisional metadata warnings.

## 3. Database Changes (`V52` — Disposable Only)

- **File:** `backend/src/main/resources/db/migration/V52__personalized_roadmap_requirements.sql`
- **Strictly additive columns on `roadmaps`** (all nullable for existing V5/v6.0 compatibility):
  - `starting_level VARCHAR(24)`
  - `desired_level VARCHAR(24)`
  - `personal_instructions TEXT`
  - `structured_preferences_json TEXT`
  - `feasibility_status VARCHAR(24)` (+ `idx_roadmaps_feasibility`)
  - `estimated_required_hours DECIMAL(6,1)`
  - `planning_rationale TEXT`
- **Disposable MySQL `8.0.42` test (`skillpilot_v52_scratch`, cloned from live `V51` then dropped):**
  - Exit **`0`**, `4/4` existing roadmaps preserved & readable with `NULL` personalization fields, `185/185` tasks preserved, `48` profiles, `57` resources, all `7` columns + index verified.
  - Live `skillpilot` re-verified untouched at **`V51`**.

## 4. Frontend & Demo UX

- **`frontend/src/pages/RoadmapPage.tsx`:**
  - Redesigned **Regenerate Roadmap** modal: Desired Proficiency Level selector (`Beginner` / `Intermediate` / `Advanced` / `Very Advanced` with clear descriptions), Duration (`3`/`6`/`12` months), Weekly Capacity presets + custom `2–60` input, optional Personal Instructions textarea, live Requirements Summary, preserved archive warning.
  - New **Personalization Summary** card (`Start`, `Goal`, `Feasibility` badge, `Est. required` hrs, applied preference chips, `planningRationale`).
  - Added **Print Summary** button (`window.print()`) with `print:hidden` classes on interactive controls.
- **`frontend/src/api/roadmap.api.ts`** & **`frontend/src/types.ts`:** Extended cleanly with optional v7.0 personalization fields.
- **`docs/DEMO_WALKTHROUGH.md`:** Repeatable 10-step university demonstration guide.

## 5. Key Test Evidence

- `RoadmapPersonalizationV7Test` (`5/5` passed):
  - Proves `3m/15h` (`INTENSIVE_SPRINT`), `6m/8h` (`STEADY_TRACK`), and `12m/4h` (`EXTENDED_LIGHT_TRACK`) produce **materially different** `pacingProfile`, `plannedHours`, `weeklyCapacityHours`, and `REVIEW`/consolidation hours.
  - Verifies deterministic preference parsing (`hands-on` vs `fundamentals`), `UNASSESSED` preservation, `PROVISIONAL_FALLBACK`, `NOT_FEASIBLE` honesty, and all 4 desired levels + invalid level rejection.
- Full clean Maven suite, frontend checks, and Playwright status are recorded in [PHASE_8_FINAL_COMPLETION_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_8_FINAL_COMPLETION_REPORT.md).
