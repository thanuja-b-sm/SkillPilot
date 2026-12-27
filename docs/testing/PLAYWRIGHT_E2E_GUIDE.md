# Playwright E2E Guide

## Configuration

- Config: `frontend/playwright.config.ts`
- Specs: `frontend/e2e/`
  - `student-journey.spec.ts` — unauthenticated gate, invalid login, student login, protected routes, reload persistence, student admin block.
  - `admin-journey.spec.ts` — 4-group navigation, deep-link reload (`/admin?workspace=ingestion`), O*NET fixture preview & staging, Database Safety & Backups, Support Queue, Audit Trail.
  - `authorization.spec.ts` — backend API `401`/`403`, cross-user support ticket isolation, `410 Gone` retired provider checks, DCS foreign geography rejection.
  - `responsive.spec.ts` — desktop (`1280×800`), tablet (`768×1024`), mobile (`390×844`) navigation drawer and horizontal overflow checks.

## Execution

```powershell
# 1. Reset isolated E2E MySQL schema
powershell -ExecutionPolicy Bypass -File scripts\e2e\setup-e2e-db.ps1 -Schema skillpilot_e2e

# 2. Start backend with e2e profile on port 8080 and frontend on port 3000

# 3. Run Playwright E2E suite
Push-Location frontend
npx playwright test
```

Failure screenshots and traces are automatically retained under `frontend/test-results/` and the HTML report under `frontend/playwright-report/`.
