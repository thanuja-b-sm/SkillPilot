# Phase 7.4 — Implementation Report: Roadmap UI Refinement & Student Experience

**Date:** 2026-12-30  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `55d6b9a`  
**Live Database:** `skillpilot` (MySQL `8.0.42`, remains strictly at Flyway **`V48`**)  
**Stage Scope:** Frontend UX, version history, resource trust display, accessibility & mobile polish (zero backend or migration changes)

---

## 1. Initial UI Audit Findings

1. **No version history UI:** Backend already exposed `GET /api/user/roadmap/history`, but `roadmap.api.ts` lacked `getHistory()` and `RoadmapPage.tsx` gave students no way to inspect archived versions or `supersedesRoadmapId` lineage.
2. **Pre-generation expectation notice missing:** Configuration screen did not clarify that a generated roadmap is a *proposed learning plan*, not a guarantee of career readiness.
3. **Progress vs. evidence boundary on Roadmap hero:** Although task cards had learning outcomes, the main roadmap header lacked an explicit reminder linking to *Your Skills* for actual evidence submission.
4. **Resource modal trust & accessibility gaps:** `sourceAuthority` was returned by Stage 7.3 backend but not rendered; `Escape` key did not close the modal; feedback thumbs buttons lacked `aria-label` / `aria-pressed` and had small touch targets (`p-1.5`).
5. **Empty-resource messaging:** Did not explain that curated coverage for newer skills is still being developed.

---

## 2. Changes Implemented

- **`frontend/src/api/roadmap.api.ts`:** Added `getHistory()` calling existing `GET /api/user/roadmap/history`.
- **`frontend/src/pages/RoadmapPage.tsx`:**
  - Added **History** button and accessible **Roadmap Version History** modal (`role="dialog"`, `aria-modal="true"`, `aria-labelledby`, `Escape` handling, loading/error/empty states) showing `versionNumber`, target career, `ACTIVE`/`ARCHIVED` status, duration, weekly hours, completed/total tasks, progress %, start date, `supersedesRoadmapId`, and `sourceEvaluationId`.
  - Added proposed-learning-plan expectation notice in the pre-generation configuration card (preserving `3/6/12` mo, `4/8/15/25` presets, custom `2–60` input, and dynamic backend `GET /api/user/roadmap/config` capacity buffer ratio).
  - Added **Progress vs. Evidence** banner in the roadmap hero linking directly to *Your Skills*.
  - Preserved Phase 7.2/7.3 lineage bar, `staleReasonCode`, provisional effort badges, task `learningOutcome`, and persisted deferred-requirements card.
- **`frontend/src/components/LearningResourcesModal.tsx`:**
  - Added `Escape` key listener to close the modal cleanly.
  - Added `sourceAuthority` badge (when not `UNKNOWN`), wrapping cleanly on mobile (`flex-wrap`, `break-words`).
  - Upgraded feedback button touch targets (`p-2`) and added `aria-label` and `aria-pressed`.
  - Refined empty-state copy explaining curated coverage for newer skills is still being developed.
  - Preserved honest verification badges (`Verified link`, `Unverified link`, `Unavailable`, `Redirected`, `Needs review`) and Evidence Integrity Boundary footer.
- **`frontend/src/__tests__/roadmap.routing.test.ts`:** Added unit test verifying v6 lineage fields, deferred gap null preservation, and `roundHalfUp1` parity with Java `BigDecimal.HALF_UP`.

---

## 3. Verification Results

- **Frontend checks (`tsc --noEmit`, `npm run lint`, `npm test`, `npm run build`):** Run below (zero backend files modified, so Stage 7.3's `314` passed / `0` fail / `0` err / `11` skipped backend suite remains current).
- **Live browser / Playwright:** Not run in this turn (live DB remains `V48` without `V49`/`V50`). Full browser E2E belongs to Stage 7.5 against isolated `skillpilot_e2e`.
- **Safety:**
  - Zero backend or migration changes.
  - Live `skillpilot` remains strictly at **`V48`**.
  - Stage 7.1 Flyway live-DB guard untouched.
  - `local-data/` and backups untouched; no commit, push, merge, PR, or deployment occurred.
