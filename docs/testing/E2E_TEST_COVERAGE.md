# E2E Test Coverage Report (Major Update 2)

Executed via Playwright (`Chromium 161`, `1280×800`, `768×1024`, `390×844`) against the real Spring Boot `e2e` backend (`skillpilot_e2e` MySQL 8.0) and React Vite dev server (`http://127.0.0.1:3000`).

## Latest Run Summary

- **Result:** **7 passed, 0 failed** (`1.6m`, exit code `0`).

| Spec | Test | Status | Evidence / Checks |
|---|---|---|---|
| `e2e/admin-journey.spec.ts` | Admin 4-Group Redesign & Data E2E | **PASS** (`30.3s`) | 4 groups (`Catalog`, `Data`, `Operations`, `Intelligence`) visible, `?workspace=ingestion` deep-link survives reload, Active vs Retired providers separated, O*NET `DEVELOPMENT_FIXTURE` preview & stage, Database Safety `UP_TO_DATE`, Backups UI, Support Queue, Audit Trail |
| `e2e/authorization.spec.ts` | Backend Auth & Retired-Provider Checks | **PASS** (`6.6s`) | Anon `401`, Student `403` on `/database-safety`, `/backups`, `/ingestion/sources`, `/users`, cross-user support ticket isolation (`403`/`404`), `UP_TO_DATE` DB safety, `410 Gone` on `BLS`/`ESCO`, DCS foreign `US` rejection |
| `e2e/responsive.spec.ts` | Desktop (`1280×800`) | **PASS** (`11.4s`) | 4-group sidebar visible, zero horizontal overflow |
| `e2e/responsive.spec.ts` | Tablet (`768×1024`) | **PASS** (`10.9s`) | 4-group sidebar visible, zero horizontal overflow |
| `e2e/responsive.spec.ts` | Mobile (`390×844`) | **PASS** (`12.3s`) | Slide-over drawer opens/closes cleanly, zero horizontal overflow |
| `e2e/student-journey.spec.ts` | Unauthenticated Gate | **PASS** (`3.5s`) | Home visible, `/admin` shows access gate |
| `e2e/student-journey.spec.ts` | Student Login, Persistence & Admin Block | **PASS** (`20.2s`) | Invalid login rejected, valid login succeeds, `/profile` shows student email, `/support` survives reload, `/admin` denied/redirected |

## Real Bug Discovered & Fixed by Playwright

- **`AppContext.tsx` deep-link query stripping:** Reloading `/admin?workspace=ingestion` stripped `?workspace=ingestion` back to `/admin` during `navigateTo('admin', { replace: true })`. Fixed to preserve `window.location.search`.
