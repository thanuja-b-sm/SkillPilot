# Major Update 1 Progress Checklist

Branch: `feature/major-update-1-platform-stability`  
Base: `recovery/october-2026-integration` at `56d6290ec6b33410a76b8c36bc6658be78bec1b3`

## Completed & Verified

- [x] **Workstream A (Database Migration Safety):** Complete V1–V33 migration risk matrix; hardened `FlywayMigrationSafetyConfiguration` to check V10, V12 (users + legacy career columns + templates), V13 (dropped user profile columns), V15 (`skills.category`), V16 (user + catalog wiped tables), V17 (roadmap + `skill_prerequisites` + `skill_learning_profiles`), unmanaged schemas, failed Flyway history, and missing applied scripts. Fixed `"VV10"` message typo. Added read-only `GET /api/admin/operations/database-safety`.
- [x] **Workstream B (MySQL Migration Rehearsals):**
  - Fresh disposable MySQL 8.0 install (`V1 → V33`): `56` tables, `54` foreign keys, `UP_TO_DATE`.
  - Populated `V15` disposable MySQL schema (`skillpilot_qa_mu1_upgrade_20261227`): blocked cleanly before `V16`; `version=15` and `user_skills=1` preserved.
  - Protected active `skillpilot` schema remained untouched at Flyway `31` before and after drills.
  - 10/10 automated preflight scenarios passing in `FlywayMigrationSafetyConfigurationTest`.
- [x] **Workstream C (Genuine Native Backup & Isolated Restore):**
  - Fixed critical `DatabaseBackupService.runNative(...)` stdout/stdin bug where `mysqldump` previously attempted to read `sqlFile` as stdin instead of writing stdout.
  - Added `safeError()` redaction fix (avoiding `StringIndexOutOfBoundsException` when shortened), `ReentrantLock` restore concurrency guard, strict ZIP entry path-traversal rejection, streaming size bound, regex schema-name allowlist, `foreignKeyCount` manifest metadata & check, and post-restore core table connectivity checks.
  - Verified live on disposable MySQL 8.0: `POST /api/admin/operations/backups` (`COMPLETED`, `skillpilot-mysql-zip-v1`, `32,949 bytes`, no `filepath` exposed) → `GET /download` (`SHA-256` exact match) → `POST /verify-restore` (**`RESTORE_VERIFIED`**, `0` leftover `sp_restore_check_*` schemas).
  - 5/5 automated archive/security tests passing in `DatabaseBackupServiceTest`.
- [x] **Workstream D & E (External Data Integration Consolidation):**
  - Removed retired HTTP adapter beans: `BlsMarketAdapter`, `AdzunaMarketAdapter`, `EscoIngestionAdapter`.
  - Removed active `bls:`/`adzuna:` config blocks from `application.yml` and `backend/.env.example`; added clean `onet:` and `dcs:` placeholders.
  - Consolidated active providers strictly to **O*NET** (taxonomy) and **Sri Lanka DCS** (local LK labour-market context).
  - Removed fabricated `"Specialist 1..120"` O*NET generator and hard-coded DCS single-career stub.
  - Implemented `ExternalDataProvider` contract, real O*NET TSV/CSV release parser (`SOC` validation, dedupe, skills/aliases), real DCS LK-only CSV/TSV release parser (rejects non-`LK` geography and invalid date ranges), unified read-only `preview` + explicit `stage` workflow, and `DEVELOPMENT_FIXTURE` labeling.
  - Blocked `apply=true` shortcut on `AdminMarketImportController` upload/preview endpoints.
  - Updated `MarketSourceScheduler` to check active providers (`ONET`, `DCS`) only.
  - Preserved all historical market observations and provenance (`V26` untouched; `V33` marks retired sources `RETIRED`).
  - Added `ResponseStatusException` handler in `GlobalExceptionHandler` so retired endpoints return proper HTTP `410 Gone` instead of `500`.
- [x] **Workstream F (Career Engine Integration):** Deterministic `CareerMatchingEngineV5` confirmed independent of market services; `MarketIntelligenceService` derives `primarySource` from actual observation metadata and never substitutes foreign vacancies into `LK`.
- [x] **Workstream G (Admin Usability):** Added Database Safety & Migration Compatibility card in `SystemOperationsWorkspace`, truthful backup colors/error details in `AdminOverviewWorkspace` and `SystemOperationsWorkspace`, active (`O*NET`, `DCS`) vs retired provider separation + unified `Preview → Stage` release import UI in `DataIngestionCenterWorkspace`, and updated labels in `AiControlWorkspace` and `MarketSnapshot`.
- [x] **Automated Test & Build Verification:**
  - Backend `.\mvnw.cmd test`: **252 run, 0 failures, 0 errors, 1 skipped (`TestGeminiSdkDirect`)**.
  - Frontend `npm test`: **44/44 passed (7 suites)**.
  - Frontend `npm run lint` (`tsc --noEmit`): **PASS**.
  - Frontend `npm run build`: **PASS** (`906.97 kB` minified / `194.71 kB` gzip JS; Vite >500 kB chunk warning).

## Known Scope Limits / Operational Follow-Ups

- Automatic backup scheduling, retention policies, off-host backup replication, and full active-database cutover drills are not yet implemented.
- Live external O*NET API credentials (`ONET_API_KEY`) and real downloaded O*NET / DCS release files have not yet been supplied/imported.
- Browser E2E automation was not re-run in this session (API-level live MySQL drills + automated unit/integration suites executed).
- Full 4-group admin navigation redesign (`Catalog`, `Data`, `Operations`, `Intelligence`) remains deferred outside Major Update 1 stability scope.
- Leftover QA schemas (`$schema`, `skillpilot_qa_mu1_fresh_20261227`, `skillpilot_qa_mu1_upgrade_20261227`) were preserved untouched for operator hygiene review.
