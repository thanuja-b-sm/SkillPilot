# SkillPilot — Phase 3 Checkpoint F: External Data & Application Reality Cleanup

Last updated: 2026-12-27
Branch: `develop` | Base HEAD: `751ba5a` | Schema: Flyway `V36` | Status: **CHECKPOINT F COMPLETE — Awaiting Review Before Checkpoint G**

---

## 1. Obsolete Operational Functionality Removed

| Target | Action Taken | Historical Provenance |
|---|---|---|
| `SriLankaDcsMarketAdapter.java` | **Deleted** unused Spring bean class | All `DCS` rows in `market_observations` & `market_source_metadata` preserved untouched |
| `CareerIngestionPipelineService.java` & `MarketSourceHealthService.java` | Removed `SriLankaDcsMarketAdapter` field/constructor injection | `DCS` remains handled as `DEFERRED`; `ADZUNA`, `ESCO`, `ILOSTAT` remain `RETIRED` |
| `application.yml` & `application-e2e.yml` | Removed unused `dcs:` YAML configuration block | Clean config; only `ONET` & `BLS` active |
| `DataIngestionCenterWorkspace.tsx` | Removed **`Test Optional API`** button & **`Retired Providers (Historical Provenance Only)`** museum cards (`ADZUNA`, `DCS`, `ESCO`, `ILOSTAT`) | Operational UI focuses solely on real `ONET` & `BLS` file-import workflows (chunk shrank `39.34 kB → 36.93 kB`) |
| `admin-journey.spec.ts` | Updated assertions to confirm museum cards and optional API button have count `0` | Matches simplified UI |
| `MarketProviderIntegrationTest.java` | Replaced `SriLankaDcsMarketAdapter` parser test with `dcsDeferredCannotBeUsedAsActive()` | Verifies `DCS` cannot be previewed or configured as active |

---

## 2. Preserved Legitimate Functionality

- **O*NET 31.1** file-import workflow (`preview → stage → review → publish`).
- **BLS May 2025 OEWS & 2025–2035 Employment Projections** file-import workflow (`US`-only).
- **`CareerMatchingEngineV5`**, assessment scoring rules, `V35` orientation mappings, and `V36` crosswalk reconstruction.
- **All historical `V26` `market_observations` (`26` rows)** and `ESCO` provenance (`5` rows).

---

## 3. Non-Destructive Archival Procedure for Stale `3,224` `O*NET 31.0` Rows (Not Applied to Active DB)

Run **only** during a separately approved active `skillpilot` maintenance cutover (after taking a verified backup):

```sql
-- Supersede stale duplicate O*NET 31.0 PENDING_REVIEW staged records without deleting audit history
UPDATE staged_career_records scr
JOIN data_ingestion_runs dir ON scr.ingestion_run_id = dir.id
SET scr.review_status = 'SUPERSEDED',
    scr.validation_issues = COALESCE(scr.validation_issues, 'Superseded by Phase 2 O*NET 31.1 release import.')
WHERE scr.source = 'ONET'
  AND scr.review_status = 'PENDING_REVIEW'
  AND dir.source_version LIKE '31.0%';
```

---

## 4. Verification Results

- **Backend tests (`BlsMarketAdapterTest`, `BlsRealReleasePreviewTest`, `OnetRealReleasePreviewTest`, `CareerCrosswalkValidationTest`, `MarketProviderIntegrationTest`):** **`20/20 PASS`** (`0` failures, `0` errors).
- **Frontend `npm run lint` (`tsc --noEmit`):** **PASS.**
- **Frontend `npm test`:** **`44/44` passed (7 suites).**
- **Frontend `npm run build`:** **PASS** (`249.22 kB` / `74.97 kB` gzip; `DataIngestionCenterWorkspace` shrank `39.34 → 36.93 kB`).
- Active `skillpilot` DB untouched; **no commits or pushes performed**.

---

## 5. Ready for Checkpoint G?

Please confirm to proceed with **Checkpoint G — Final Integration, Regression Testing & Verification Report** (full backend Maven suite, full frontend/Python verification, Playwright E2E suite against isolated `127.0.0.1:3002 → 8081` verifying the new simplified Data Ingestion UI, `docs/audit/PHASE_3_FINAL_VERIFICATION_REPORT.md`, and proposed logical commit groups).
