# SkillPilot — Repository Hygiene Audit

**Date:** 2026-12-27  
**Branch:** `develop` (`08eaa85` + uncommitted documentation modernization)  
**Mode:** Read-only classification (zero uncertain deletions performed).

---

## Classification Summary

| Category | Examples / Paths | Action Taken |
|---|---|---|
| **1. Required source & tests** | `backend/src/main/**`, `backend/src/test/**` (290 tests incl. `CareerMarketPublishingServiceTest`, `CrossJourneyValidationIntegrationTest`), `frontend/src/**`, `frontend/src/__tests__/*.test.ts` (48 tests), `frontend/e2e/*.spec.ts` (9 tests), `backend/src/main/resources/db/migration/V1–V36` | **Preserved** |
| **2. Required dev tools & CI config** | `backend/mvnw`, `backend/mvnw.cmd`, `backend/.mvn/`, `backend/start-dev.ps1`, `scripts/e2e/setup-e2e-db.ps1`, `tools/data-pipeline/{onet,bls}/extract_*.py`, `tools/data-pipeline/{onet,bls}/test_extract_*.py`, `tools/data-pipeline/requirements.txt` (added), `.gitattributes` (added), `.github/workflows/ci.yml` (added), `frontend/package-lock.json` | **Preserved / Added** |
| **3. Historical documentation / evidence** | `docs/audit/*` (Phases 0–4 reports, `MAJOR_UPDATE_1_*`, `MAJOR_UPDATE_2_*`), `docs/archive/legacy_v2/*`, `docs/DATABASE_RECOVERY.md` | **Preserved** (clearly separated in `docs/README.md`) |
| **4. Generated files (ignored)** | `backend/target/`, `backend/backups/`, `frontend/node_modules/`, `frontend/dist/`, `frontend/playwright-report/`, `frontend/test-results/`, `tools/data-pipeline/**/__pycache__/`, `*.py[cod]`, `local-data/` (`.git/info/exclude`) | **Ignored** via `.gitignore` & `.git/info/exclude` |
| **5. Confirmed obsolete files safe to remove** | *(None deleted without owner review — repo contains no tracked `.log`, `.tmp`, `.bak`, or `.dump` files.)* | **None removed** |
| **6. Uncertain files requiring owner approval** | `backend/src/test/resources/fixtures/dcs_invalid_foreign.csv`, `backend/src/test/resources/fixtures/dcs_sample_lk.csv`, `backend/src/test/resources/fixtures/onet_sample_release.tsv` (zero grep references in `backend/src/`) | **Retained pending owner decision** (DCS is deferred; `onet_sample_release.tsv` may still be useful for manual preview demos) |

---

## Notable Hygiene Observations

- **No tracked secrets, `.env`, database dumps, or raw datasets.**
- **`backend/src/main/java/com/skillpilot/testing/TestFixtureBootstrap.java`** is strictly gated behind `@Profile("e2e")` and `SafeTestEnvironmentGuard.assertSafeTestDatabase(...)` (`skillpilot_e2e` / `skillpilot_test`) — zero automatic seeding in default/production profiles.
- **No tracked `docker-compose.yml` or hosting provider config:** CD integration points are documented in `REPOSITORY_CLEANUP_CI_CD_REPORT.md` without inventing fake deployment targets or secrets.
- **Python pipeline tests are CI-safe:** Both `test_extract_onet.py` and `test_extract_bls.py` call `self.skipTest(...)` when private `local-data/01_raw/` files are absent.
