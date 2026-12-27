# SkillPilot — Repository Hygiene, CI/CD Foundation & Database Reproducibility Report

**Date:** 2026-12-27  
**Branch:** `develop`  
**Base HEAD:** `08eaa85` (uncommitted documentation modernization + hygiene/CI changes; no commits or pushes)  
**Active Databases:** `skillpilot`, `skillpilot_dev`, and existing `skillpilot_e2e` — **completely untouched**

---

## 1. Repository Cleanup Inventory & Removals

Full file-level classification is recorded in [REPOSITORY_HYGIENE_AUDIT.md](file:///C:/Users/USER/Desktop/dump/skillpilot/docs/audit/REPOSITORY_HYGIENE_AUDIT.md).

- **Confirmed obsolete files removed:** **None** (no tracked `.log`, `.tmp`, `.bak`, or `.dump` files exist; zero uncertain deletions performed).
- **Uncertain files retained pending owner approval:**
  - `backend/src/test/resources/fixtures/dcs_invalid_foreign.csv`
  - `backend/src/test/resources/fixtures/dcs_sample_lk.csv`
  - `backend/src/test/resources/fixtures/onet_sample_release.tsv`
  *(Zero grep references in `backend/src/`; retained because DCS is deferred and `onet_sample_release.tsv` may still be useful for manual demos.)*
- **All tests preserved:**
  - Backend Java (`290` tests incl. `CareerMarketPublishingServiceTest` & `CrossJourneyValidationIntegrationTest`)
  - Frontend `node:test` (`48` tests incl. `admin.ui-consistency.test.ts`)
  - Python `unittest` (`7` tests; real-data checks call `self.skipTest(...)` when `local-data/` is absent)
  - Playwright E2E (`9` tests across 5 specs)
- **Generated files ignored:** `.gitignore` ignores `.env*` (except `*.env.example`), `target/`, `backend/backups/`, `frontend/node_modules/`, `frontend/dist/`, `frontend/playwright-report/`, `frontend/test-results/`, `__pycache__/`, and `*.py[cod]`. `local-data/` remains excluded via `.git/info/exclude`.

---

## 2. Database Reproducibility Findings

### What an Empty MySQL 8 Database Receives After Flyway `V1–V36`
A completely empty MySQL 8 database migrated by Flyway `V1–V36` **is immediately usable for local development without any private database dump or `local-data/` files**:
- `12` careers (`10` `PRIMARY_DEMO` + `2` `RETAINED_OUT_OF_SCOPE`)
- `38` skills & skill categories
- `92` `career_skill_requirements`
- `12` active assessment questions / `48` options / `59` `V35` `question_option_orientations`
- Reconstructed `V36` `career_external_mappings` & `career_aliases`
- `39` `learning_resources`
- `market_source_metadata` (`ONET` active, `BLS` active `DATASET_NOT_IMPORTED`, `DCS` deferred, `ESCO`/`ADZUNA`/`ILOSTAT` retired)
- Quarantined `V26` synthetic observations (`data_classification = 'DEVELOPMENT_FIXTURE'`, excluded from live official views)

### What Is Intentionally NOT in a Fresh Clone
- **Zero default user/admin accounts** in default/production profiles (`docs/ADMIN_SETUP.md`). Register normally and promote via SQL locally.
- **Zero `OFFICIAL_RELEASE` BLS market observations** — official datasets remain outside Git (`local-data/`). The application runs cleanly and renders honest `Unavailable` / `DATASET_NOT_IMPORTED` states until an Admin imports official O*NET 31.1 / BLS 2025 release files.
- **`TestFixtureBootstrap.java`** runs **strictly** under `@Profile("e2e")` after passing `SafeTestEnvironmentGuard.assertSafeTestDatabase(...)` (`skillpilot_e2e` / `skillpilot_test`), seeding 3 E2E accounts idempotently (`if (userRepository.existsByEmail(email)) return;`).

Because Flyway `V1–V36` + `TestFixtureBootstrap` (`e2e` only) are already complete, idempotent, and free of private `local-data/` dependencies, **no unnecessary new migration or automatic production seeder was added.**

---

## 3. GitHub Actions CI Foundation

Added [`.github/workflows/ci.yml`](file:///C:/Users/USER/Desktop/dump/skillpilot/.github/workflows/ci.yml) (`permissions: contents: read`, concurrency cancellation, pinned `v4`/`v5` actions, no secrets exposed):

| Job | Stack / Services | Verification Performed |
|---|---|---|
| `backend-unit` | JDK 17 (`temurin`), Maven cache | `./mvnw -B test` (H2, `GEMINI_ENABLED=false`) |
| `backend-mysql-e2e` | JDK 17 + disposable `mysql:8.0` service (`skillpilot_e2e`) | `CrossJourneyValidationIntegrationTest` (Flyway `V1–V36`, real MySQL rollback, publishing fidelity, market provenance, V5, roadmap) |
| `frontend` | Node 22, npm cache | `npm ci`, `npm run lint`, `npm test`, `npm run build`, uploads `frontend-dist` artifact |
| `python-pipelines` | Python 3.12, pip cache (`tools/data-pipeline/requirements.txt`) | `test_extract_onet.py` & `test_extract_bls.py` (real-data tests skip cleanly without `local-data/`) |
| `playwright-e2e` | JDK 17 + Node 22 + disposable `mysql:8.0` (`needs: [backend-unit, frontend]`) | Installs Chromium, builds backend jar, downloads `frontend-dist`, starts isolated backend `:8080` & production frontend `:3000` (`cwd=frontend`), runs `npx playwright test`, uploads report/traces/logs on failure |
| `ci-status` | `ubuntu-latest` (`if: always()`, `needs: [all 5 jobs]`) | Fails the workflow if any required job failed, was cancelled, or was skipped |

*(Static validation complete — **no GitHub Actions runtime run has occurred yet**.)*

### 6.2.1 Final Static Validation & Immutable Action Pinning (2026-12-27)
- **`actionlint v1.7.7`** (temporary binary in scratch dir, zero project deps added): **`ACTIONLINT_EXIT=0`** — zero errors, zero warnings.
- **YAML 1.2 parser (`ruamel.yaml` in scratch dir):** **`YAML_1_2_PARSE=OK`**, name `SkillPilot CI`, permissions `{'contents': 'read'}`, jobs `['backend-unit', 'backend-mysql-e2e', 'frontend', 'python-pipelines', 'playwright-e2e', 'ci-status']`.
- **All 6 third-party actions pinned to official immutable commit SHAs** (resolved directly via `git ls-remote` from `github.com/actions/*`, zero version tags left unpinned):
  - `actions/checkout@11d5960a326750d5838078e36cf38b85af677262 # v4`
  - `actions/setup-java@cf277c60eb25467037889841efdb72551f06f6c3 # v4`
  - `actions/setup-node@49933ea5288caeca8642d1e84afbd3f7d6820020 # v4`
  - `actions/setup-python@a26af69be951a213d495a4c3e4e4022e16d87065 # v5`
  - `actions/upload-artifact@ea165f8d65b6e75b540449e92b4886f43607fa02 # v4`
  - `actions/download-artifact@d3f86a106a0bac45b974a628896c90dbdf5c8093 # v4`
- **`ci-status` aggregator verified:** Checks every job result individually against `"success"`; any `failure`, `cancelled`, or `skipped` result causes `exit 1`.

---

## 4. CD Readiness & Provider-Dependent Integration Points

No hosting provider, container registry, or production secrets are currently configured in this repository. Therefore, **no fake deployment job was created.**

Ready-to-wire CD architecture once a target host is chosen:
1. Build immutable artifacts from CI (`backend/target/*.jar` and `frontend/dist`).
2. Configure separate GitHub **Environments** (`staging`, `production`) with required reviewers and environment-scoped secrets (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `FRONTEND_ORIGIN`, optional `GEMINI_*` / `SPRING_MAIL_*` / `ONET_API_KEY`).
3. Run verified backup before applying any new Flyway migration (`V37+`).
4. Deploy backend & frontend behind HTTPS, verify `GET /api/health`, and retain prior artifacts for rollback.

---

## 5. Configuration Files Added / Updated

| File | Change |
|---|---|
| `.gitattributes` *(new)* | Normalizes LF for source/SQL/YAML/Markdown/`mvnw` and CRLF for `*.ps1`/`*.cmd`/`*.bat`; marks binaries properly. |
| `tools/data-pipeline/requirements.txt` *(new)* | Pins `openpyxl>=3.1.2,<4.0.0` for reproducible local & CI Python installs. |
| `.github/workflows/ci.yml` *(new)* | 5-job CI workflow (backend H2, backend MySQL 8 E2E, frontend, Python pipelines, Playwright E2E). |
| `README.md` *(updated)* | Added CI/CD summary linking `.github/workflows/ci.yml` and this report. |
| `docs/data-pipeline/ONET_AND_BLS_PIPELINE.md` *(updated)* | Updated Python prerequisite to `pip install -r tools/data-pipeline/requirements.txt`. |
| `docs/audit/REPOSITORY_HYGIENE_AUDIT.md` *(new)* | Full hygiene classification inventory. |
| `docs/audit/REPOSITORY_CLEANUP_CI_CD_REPORT.md` *(new)* | This report. |

*(Also preserved all uncommitted Documentation Modernization changes from the previous step: `.gitignore`, `backend/.env.example`, `docs/README.md`, `docs/{logic,database,api,data-pipeline,development,security}/*`, `DOCUMENTATION_MODERNIZATION_REPORT.md`.)*

---

## 6. Final Audit Verification & Real Evidence (2026-12-27)

### 6.1 Git Inventory & Phase 4 Commit Integrity
- **Branch / HEAD:** `develop` at `08eaa85` (all 4 Phase 4 commits verified unchanged: `126b908`, `28b1588`, `8907fce`, `08eaa85`).
- **Sensitive/generated files ignored (`git check-ignore -v`):**
  - `local-data/` → `.git/info/exclude:8:/local-data/`
  - `backend/.env` & `frontend/.env` → `.gitignore:6:.env`
  - `tools/data-pipeline/onet/__pycache__/` → `.gitignore:60:__pycache__/`
- **Tracked diff:** `.gitignore`, `README.md`, `backend/.env.example`, `docs/README.md` (`+319 / -70`).
- **Untracked new files:** `.gitattributes`, `.github/workflows/ci.yml`, `tools/data-pipeline/requirements.txt`, `docs/{api,data-pipeline,database,development,logic,security}/*`, `docs/audit/{DOCUMENTATION_MODERNIZATION_REPORT,REPOSITORY_HYGIENE_AUDIT,REPOSITORY_CLEANUP_CI_CD_REPORT}.md`.

### 6.2 CI Workflow Audit — Two Real Defects Caught & Fixed
Line-by-line inspection of `.github/workflows/ci.yml` against `frontend/server.ts` discovered and fixed two bugs before the first GitHub Actions run:
1. **Hardcoded port & proxy target:** `frontend/server.ts` hardcodes `PORT = 3000` and proxies `/api` to `http://localhost:8080` (ignoring `API_ORIGIN`). Updated `playwright-e2e` to start the backend jar explicitly (`backend/target/skillpilot-backend-0.0.1-SNAPSHOT.jar`) on `--server.port=8080` and pass `E2E_API_BASE_URL: http://127.0.0.1:8080`.
2. **`NODE_ENV=production` & working directory:** `frontend/server.ts` serves `path.join(process.cwd(), "dist")` only when `NODE_ENV === "production"`. Updated startup command to `(cd frontend && NODE_ENV=production node dist/server.js > /tmp/frontend.log 2>&1 &)` plus a readiness `curl` check against `http://127.0.0.1:3000/`.
- **YAML/structure check:** `235` lines, zero tab characters. Neither `actionlint` nor `PyYAML` is installed locally; final GitHub Actions schema check will run on first push.

### 6.3 Empty Disposable MySQL 8 Database Verification (`skillpilot_ci_verify_tmp`)
Created a brand-new empty schema `skillpilot_ci_verify_tmp`, booted the **default** Spring Boot profile on port `8089` (**no `e2e` seeding, no `local-data/`**), verified live APIs and MySQL counts, stopped the daemon (`PORT_8089_RELEASED`), and dropped the temporary schema:
- **Live HTTP APIs:**
  - `GET /api/health` → `{"service":"SkillPilot Academic Career Intelligence Backend API","version":"v3.0-spring","status":"UP"}`
  - `GET /api/careers` → **`12`**
  - `GET /api/questionnaire` → **`12`**
  - `GET /api/careers/software-engineer/market?geography=US` → **`availability=False`** (honest — zero `OFFICIAL_RELEASE` rows imported yet; `26` `V26` `DEVELOPMENT_FIXTURE` rows quarantined!)
- **MySQL 8 verification:**
  - `flyway_schema_history`: **`36` applied, max version `36`, `0` failed migrations**
  - `careers`: **`12`** (`10` `PRIMARY_DEMO`, `2` `RETAINED_OUT_OF_SCOPE`)
  - `skills`: **`38`**
  - `career_skill_requirements`: **`92`**
  - `questions`: **`12`** / `question_options`: **`48`** / `question_option_orientations`: **`59`**
  - `learning_resources`: **`39`**
  - `career_external_mappings`: **`40`**
  - `market_observations`: **`26`** (`DEVELOPMENT_FIXTURE` only)
  - `users`: **`0`** (no default/shared admin password seeded)
  - Foreign keys (`information_schema.KEY_COLUMN_USAGE`): **`55`**

### 6.4 Fixture Reference Audit & Recommendations (Not Deleted)
All three files under `backend/src/test/resources/fixtures/` have **zero code/test references** and are cited only in `docs/testing/TEST_ACCOUNTS_AND_FIXTURES.md`:
- `onet_sample_release.tsv` → **Recommend RETAIN** (useful manual O*NET preview/demo fixture).
- `dcs_sample_lk.csv` → **Recommend RETAIN (or remove if owner wants zero DCS artifacts)** (DCS is deferred).
- `dcs_invalid_foreign.csv` → **Recommend RETAIN (or remove with `dcs_sample_lk.csv`)**.

### 6.5 Verification & Safety Summary
- **Prior Phase 4 test baseline (zero runtime code changed since `08eaa85`):** Backend **290/0/1 skipped**, Python **7/7**, Frontend **48/48 + lint + build**, Playwright **9/9**.
- **Existing local databases (`skillpilot`, `skillpilot_dev`, `skillpilot_e2e`):** untouched.
- **No commits, pushes, merges, rebases, amends, or deployments performed.**
- **Wait for owner approval** before committing or pushing these changes.
