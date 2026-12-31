# Phase 7.5 — E2E Validation & Release Readiness Report

**Date:** 2026-12-30  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `55d6b9a`  
**Isolated E2E Database:** `skillpilot_e2e` (MySQL `8.0.42`, Flyway **`V50`**)  
**Protected Live Database:** `skillpilot` (MySQL `8.0.42`, remains strictly at Flyway **`V48`**)  
**Dedicated E2E Ports:** Backend `8081` (`e2e` profile) · Frontend `3002`

---

## 1. Conclusion

**READY WITH DOCUMENTED LIMITATIONS**

All Phase 7 backend, frontend, migration (`V49`, `V50` on isolated `skillpilot_e2e`), security (`http-verifier-v2`, AI URL validation, task/skill consistency, live-DB Flyway guard), and browser E2E (`phase7-roadmap.spec.ts`) checks passed. Live `skillpilot` remains safely untouched at `V48` pending explicit owner authorization for **Stage 7.6**.

---

## 2. E2E Environment & Migration Results

- `scripts/e2e/start-e2e.ps1`: Activates `SPRING_PROFILES_ACTIVE=e2e`, clears `DB_URL` and `FLYWAY_ALLOW_LIVE_UPGRADE`, redacts credentials, verifies `SELECT DATABASE() == 'skillpilot_e2e'`, and starts backend on port `8081`.
- `backend/src/main/resources/application-e2e.yml`: Defaults `server.port: ${E2E_PORT:8081}` and `skillpilot.cors.allowed-origin: ${E2E_FRONTEND_ORIGIN:http://127.0.0.1:3002}`.
- `frontend/server.ts`: Added optional backward-compatible env overrides `FRONTEND_PORT` (default `3000`) and `BACKEND_ORIGIN` (default `http://localhost:8080`).
- `frontend/playwright.config.ts`: Default `baseURL` updated to `http://127.0.0.1:3002`.
- **`skillpilot_e2e` migration result:** Migrated cleanly through `V48` → `V49` → **`V50`** (`success = 1`).
- **Live `skillpilot` DB:** Confirmed untouched at **`V48`**.

---

## 3. Defects Found & Fixed During Stage 7.5 Browser E2E

| # | Defect | Root Cause | Fix | Verification |
|---|---|---|---|---|
| 1 | `Roadmap Version History` modal did not close on `Escape` when focus was outside the modal div | `onKeyDown` was attached to the dialog `<div>` instead of `window` | Added `useEffect` `window.addEventListener('keydown', ...)` when `isHistoryOpen` is `true` in `RoadmapPage.tsx` | Passed in `phase7-roadmap.spec.ts` |
| 2 | Horizontal overflow on `390×844` mobile viewport in `RoadmapPage.tsx` | Outer active roadmap container lacked `overflow-x-hidden` | Added `overflow-x-hidden` to outer wrapper in `RoadmapPage.tsx:688` | Passed in `phase7-roadmap.spec.ts` |
| 3 | `frontend/server.ts` hardcoded port `3000` and backend `http://localhost:8080` | No env overrides for isolated E2E ports | Added `FRONTEND_PORT` and `BACKEND_ORIGIN` env overrides with unchanged defaults | Verified on `3002 → 8081` |

---

## 4. Automated Test Results

| Suite | Result | Notes |
|---|---|---|
| Backend full Maven (`.\mvnw.cmd -B test`, Stage 7.3) | **`314` run, `0` fail, `0` err, `11` skipped** (`BUILD SUCCESS`) | Zero backend code changed in Stage 7.4/7.5 |
| Frontend TypeScript (`tsc --noEmit`) | **PASS** | Clean |
| Frontend unit tests (`npm test -- --run`) | **`56/56` passed, `0` failed** | Includes new Stage 7.4 v6 lineage/rounding test |
| Frontend production build (`npm run build`) | **PASS** | `vite build` + `esbuild server.ts` |
| Playwright `e2e/phase7-roadmap.spec.ts` | **`1/1` passed (`12.4s`)** | Full journey on isolated `skillpilot_e2e` (`V50`): login → Phase 4 eval → target → roadmap v6.0 → lineage → History modal + `Escape` → LearningResourcesModal honest `Unverified link` badge (zero false `Verified link`) → Evidence Integrity notice → Phase 4 readiness unchanged → regenerate (`versionNumber >= 2`, `supersedesRoadmapId`) → mobile `390×844` no overflow |
| Playwright `e2e/phase6g-skills-lifecycle.spec.ts` | **`1/1` passed (`4.5s`)** | Passed against `V50` E2E stack |
| Playwright `e2e/phase4-guidance.spec.ts` (admin test) | **`1/1` passed (`2.0s`)** | Passed against `V50` E2E stack |
| Playwright `e2e/phase6-unified-journey.spec.ts` | **Functional flow passed**; failed only on strict console assertion for Vite HMR dev WebSocket (`ws://127.0.0.1:24678`) | Pre-existing dev-server HMR artifact, unrelated to Stage 7 |
| Playwright `e2e/phase4-guidance.spec.ts` (student test) | **Pre-existing assertion mismatch**: expects `"Readiness on Assessed Skills"` vs Phase 6.F renamed label `"Current Skills Readiness"` | Unrelated to Stage 7; left unchanged per scope |

---

## 5. Known Limitations (Documented Honestly)

1. **10 `V46` canonical ICT skills** (`automated-testing`, `digital-forensics`, `embedded-hardware-systems`, `it-governance`, `it-service-management`, `networking-fundamentals`, `operating-systems-admin`, `requirements-engineering`, `technical-documentation`, `telecom-systems`) intentionally have `0` curated learning profiles, prerequisites, and resources. Roadmap Engine v6.0 handles them with explicit `PROVISIONAL_FALLBACK` / `PROVISIONAL` provenance.
2. **Resource HTTP verification:** `0` resources have been live-HTTP-checked yet (`39 ACTIVE UNVERIFIED`, `1 ARCHIVED UNVERIFIED` on `skillpilot_e2e`). `http-verifier-v2` enforces pinned sockets, `Proxy.NO_PROXY`, TLS SNI/hostname verification, and bounded DNS executor (note: native OS DNS lookup inside `InetAddress.getAllByName` cannot always be forcibly interrupted on timeout).
3. **Remaining `SkillGapService` (`v4.5`) consumers:** `TargetCareerController.java` and `AiContextBuilder.java` (skill-gap explanation + assistant summary) remain to be migrated/retired in a separate authorized cleanup.
4. **Live `skillpilot` database:** Still at **`V48`**. Applying `V49` and `V50` to live `skillpilot` is reserved for **Stage 7.6** (requires verified backup, explicit owner authorization, and post-migration integrity check).

---

## 6. Final Safety Verification

- E2E services stopped cleanly; ports `8081` and `3002` released.
- `skillpilot_e2e` verified at **`V50`**; live `skillpilot` verified strictly at **`V48`**.
- `git diff --check`: clean.
- `local-data/`, backups, and git history untouched (no commit, push, merge, PR, or deployment).
- Ready to stop and await explicit owner authorization for **Stage 7.6** (or commits).
