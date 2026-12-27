# Major Update 2 Progress Checklist

Branch: `feature/major-update-2-admin-data-e2e`  
Base: `feature/major-update-1-platform-stability` (`64b6c9a`)

## Completed & Verified

- [x] Branch safety verified; created `feature/major-update-2-admin-data-e2e` cleanly from `feature/major-update-1-platform-stability`.
- [x] Safe isolated test environment (`application-e2e.yml`, `SafeTestEnvironmentGuard`, `TestFixtureBootstrap`, `scripts/e2e/setup-e2e-db.ps1`, synthetic fixtures under `backend/src/test/resources/fixtures/`, `SafeTestEnvironmentGuardTest` 3/3 pass).
- [x] Complete 4-group admin navigation redesign (`Catalog`, `Data`, `Operations`, `Intelligence`) in `AdminShell.tsx` with expand/collapse, breadcrumbs, mobile drawer, live badges (no static fake counts), and URL deep-linking (`?workspace=<key>`).
- [x] Enhanced `AdminOverviewWorkspace.tsx` with live Database Safety & honest backup/restore status.
- [x] Enhanced `MarketSourceHealthService` & `MarketSourceHealthResponse` with live DB-derived freshness, published/pending/failed counts, latest imported release, acquisition mode, and recommended actions.
- [x] Improved student-facing provenance wording in `MarketSnapshot.tsx`.
- [x] Route-level and admin-workspace `React.lazy()` code splitting (`App.tsx`, `AdminDashboardPage.tsx`): initial JS bundle reduced from `906.97 kB` → **`249.14 kB`** minified (**-72.5%**), gzip `194.71 kB` → **`74.93 kB`** (**-61.5%**), zero Vite chunk warnings.
- [x] Playwright + Chromium installed; **7/7 real browser E2E tests passed** against isolated `skillpilot_e2e` MySQL 8.0 stack.
- [x] Fixed real deep-link query stripping bug in `AppContext.tsx` discovered by Playwright.
- [x] Full backend Maven suite: **255 run, 0 failures, 0 errors, 1 skipped (`TestGeminiSdkDirect`)**.
- [x] Protected active `skillpilot` database confirmed untouched at Flyway `31`.
- [x] Complete MU2 documentation created and updated.
