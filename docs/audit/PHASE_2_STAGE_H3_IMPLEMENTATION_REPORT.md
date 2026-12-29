# SkillPilot — Phase 2, Stage H.3 Cross-Stack Regression Report

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `05075a4` (`feat(okb): implement safe legacy mapping backfill`)
**Schema Baseline:** Flyway `V1–V40` (zero migration files modified)
**Assessment:** **`PASS`** *(zero regressions across backend, MySQL 8, Python pipelines, frontend, and all 9 Playwright E2E tests after fixing the `phase4-cross-journey.spec.ts` approval-response race)*

---

## 1. Cross-Stack Test Results

| Stack | Exact Command | Result | Totals |
|---|---|---|---|
| **Backend Maven (H2)** | `cd backend; .\mvnw.cmd -B test` | **`BUILD SUCCESS`** (`7m 30s`) | **`335` run, `0` failures, `0` errors, `15` skipped** *(opt-in MySQL/env tests; all `8/8` MySQL suites passed `14/14` in H.2)* |
| **Python OKB** | `Push-Location tools\data-pipeline; python -m unittest discover -s okb -p "test_*.py" -v` | **`OK`** (`1.5s`) | **`10/10` passed** |
| **Python O*NET** | `python -m unittest discover -s tools/data-pipeline/onet -p "test_*.py" -v` | **`OK`** (`24.4s`) | **`4/4` passed** |
| **Python BLS** | `python -m unittest discover -s tools/data-pipeline/bls -p "test_*.py" -v` | **`OK`** (`4.9s`) | **`3/3` passed** |
| **Frontend Lint** | `cd frontend; npm run lint` (`tsc --noEmit`) | **`EXIT 0`** | Clean (zero type errors) |
| **Frontend Unit Tests** | `cd frontend; npm test` (`tsx --test src/__tests__/*.test.ts`) | **`EXIT 0`** | **`48/48` passed, `0` failed** |
| **Frontend Build** | `cd frontend; npm run build` | **`EXIT 0`** (`1m 15s`) | Vite bundle + `dist/server.js` built cleanly |
| **Playwright E2E (re-run after fix)** | `npx playwright test --reporter=list` (`E2E_BASE_URL=http://127.0.0.1:3002`, `E2E_API_BASE_URL=http://127.0.0.1:8081`) | **`EXIT 0`** (`1.1m`) | **`9/9` passed, `0` failed** *(targeted `phase4-cross-journey.spec.ts`: `2/2` passed in `12.4s`)* |

---

## 2. Playwright E2E Coverage & Environment Isolation

- **Backend:** Packaged `backend/target/skillpilot-backend-0.0.1-SNAPSHOT.jar` launched with `SPRING_PROFILES_ACTIVE=e2e`, `GEMINI_ENABLED=false`, `FRONTEND_ORIGIN=http://127.0.0.1:3002`, `--server.port=8081`.
- **Database:** Isolated `skillpilot_e2e` on `MySQL 8.0.42`. Pre-existing version was `36`; Flyway cleanly upgraded it to `40`:
  ```text
  Database safety preflight: product=MySQL 8.0.42, schema=skillpilot_e2e, flywayHistory=true, currentVersion=36, pendingCount=4, status=UPGRADE_ALLOWED
  Successfully applied 4 migrations to schema `skillpilot_e2e` (V37, V38, V39, V40)
  ```
- **Frontend proxy:** Temporary scratch script (`e2e_proxy.mjs` outside repository) serving `frontend/dist` on `127.0.0.1:3002` and proxying `/api` → `http://127.0.0.1:8081` (zero edits to `frontend/server.ts`).
- **Active DBs untouched:** `skillpilot` and `skillpilot_dev` were never accessed.

### Per-Test Results
| # | Spec | Result |
|---:|---|---|
| 1 | `admin-journey.spec.ts` — admin navigates 4 groups, deep-links ingestion, tests O*NET/DCS, checks ops/backups | **PASS** (`28.9s`) |
| 2 | `authorization.spec.ts` — anonymous blocked, student forbidden on admin/backup/ingestion, retired return 410 | **PASS** (`5.9s`) |
| 3 | `phase4-cross-journey.spec.ts` — invalid O*NET row shows validation errors and is not accepted | **PASS** (`9.0s`) |
| 4 | `phase4-cross-journey.spec.ts` — admin publishes controlled O*NET career + Python skill via UI → student sees it | **PASS** (`8.9s`) *(after `waitForResponse` fix below)* |
| 5 | `responsive.spec.ts` — admin shell responsive check (desktop) | **PASS** (`2.1s`) |
| 6 | `responsive.spec.ts` — admin shell responsive check (tablet) | **PASS** (`1.6s`) |
| 7 | `responsive.spec.ts` — admin shell responsive check (mobile) | **PASS** (`1.8s`) |
| 8 | `student-journey.spec.ts` — unauthenticated user sees home and cannot enter admin control plane | **PASS** (`785ms`) |
| 9 | `student-journey.spec.ts` — student login, invalid credentials error, profile persistence, and logout | **PASS** (`3.9s`) |

---

## 3. Playwright Timing-Race Correction (Authorized & Verified)

- **File modified:** `frontend/e2e/phase4-cross-journey.spec.ts` (lines 74–84)
- **Root cause (initial run):** `toContainText(/approved|APPROVED/i)` matched pre-existing `"approved"` text on the page immediately, allowing `POST /api/admin/ingestion/publish` to fire in the exact same millisecond (`22:41:49.597`) as `APPROVE`:
  ```text
  2026-12-29T22:41:49.597+05:30  INFO 5404 ... Admin [admin.e2e@skillpilot.test] performed [APPROVE] on staged career record [8a0f57e7-f019-4ea7-b7b7-645024f0521b: P4D Browser Role 288273]
  2026-12-29T22:41:49.597+05:30  WARN 5404 ... Bad request at [/api/admin/ingestion/publish]: No approved staged records found to publish. Please review and approve staged records first.
  ```
- **Exact correction applied:** Wrapped the `Approve` click in `Promise.all([adminPage.waitForResponse(...), p4dRow.getByRole('button', { name: /^Approve$/i }).click()])` matching `POST /api/admin/ingestion/staged/`, asserted `expect(approveResp.ok()).toBeTruthy()`, and waited for `Record marked as APPROVE` before clicking `Promote & Publish Approved Records`. Zero arbitrary sleeps added.
- **Re-run results (isolated `127.0.0.1:3002`/`8081`, `skillpilot_e2e` at `V40`):**
  - `npx playwright test e2e/phase4-cross-journey.spec.ts --reporter=list`: **`2 passed (12.4s)` (`TARGETED_EXIT=0`)**
  - `npx playwright test --reporter=list`: **`9 passed (1.1m)` (`FULL_EXIT=0`)**
  - Final cleanup: `PORTS_STILL_LISTENING=[]`.

---

## 4. Environment Cleanup Confirmation

- Both test-started processes (backend on `8081`, proxy on `3002`) were stopped.
- Final port verification: **`PORTS_AFTER_CLEANUP=[]`**.
- Note: Existing `skillpilot_e2e` database was preserved (not dropped, since it pre-existed at `V36`) and is now at `V40`.
- Active `skillpilot` and `skillpilot_dev` databases were never touched.

---

## 5. Strict Boundaries Confirmed

- Only the authorized test-synchronization fix in `frontend/e2e/phase4-cross-journey.spec.ts` was made during H.3 (zero production-code edits).
- Zero commits, pushes, merges, PRs, deployments, or H.4 work performed.
- All H.1 and H.2 changes remain preserved and uncommitted.
- `local-data/` remains excluded via `.git/info/exclude`.

Stopped after H.3. Awaiting owner review and explicit authorization before beginning H.4.
