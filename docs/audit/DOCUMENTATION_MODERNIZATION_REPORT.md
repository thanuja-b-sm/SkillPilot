# SkillPilot — Documentation Modernization & Developer Onboarding Report

**Date:** 2026-12-27  
**Branch:** `develop`  
**Base HEAD:** `08eaa85` (Phase 4 complete; documentation changes remain uncommitted pending review)  
**Mode:** Documentation & repository hygiene only (zero runtime/migration/V5 changes; no commits or pushes).

---

## 1. Documentation Inventory & Findings

Audited the full tracked documentation tree (`119` Markdown files plus `.gitignore` and `backend/.env.example`):

- **Outdated / misleading docs found:**
  - Root `README.md` still cited `Flyway V1–V33`, static option-ID orientation map, active `DCS`, and retired `BLS`.
  - `docs/README.md` lacked links to Phase 1–4 verification reports and did not follow the clean `architecture / logic / database / api / data-pipeline / development / security / audit` onboarding layout.
  - `backend/.env.example` still contained obsolete DCS commentary and unused `DCS_RELEASE_DIRECTORY` / `DCS_DEFAULT_SERIES` variables.
  - `.gitignore` did not ignore `__pycache__/` or `*.py[cod]`.
- **Historical evidence preserved:**
  - All Phase 0–4 audit reports under `docs/audit/` and all legacy docs under `docs/archive/legacy_v2/` were **preserved intact** and clearly separated from living system documentation.

---

## 2. Files Created & Updated

### Modified Tracked Files (4)
| File | Summary |
|---|---|
| `README.md` | Rebuilt for newcomer onboarding: verified stack/versions, Mermaid architecture diagram, repo layout, prerequisites, PowerShell quick start, admin promotion, URLs/ports, all 4 test suites (exact Phase 4 counts), data pipelines, env var reference, security, troubleshooting, and contributing rules. |
| `docs/README.md` | Rebuilt master documentation index with recommended reading order, living system docs, setup/testing guides, and clearly labeled historical audit records (Phases 0–4 + legacy v2 archive). |
| `backend/.env.example` | Replaced obsolete DCS commentary and unused `DCS_*` variables with accurate O*NET 31.1 & BLS 2025 documentation (placeholders only, zero secrets). |
| `.gitignore` | Added `__pycache__/` and `*.py[cod]` to keep Python pipeline bytecode out of `git status`. |

### New Canonical Documentation Files (7)
| File | Purpose |
|---|---|
| `docs/logic/CAREER_MATCHING_AND_ASSESSMENT.md` | Exact V5 weights (`0.35 / 0.20 / 0.15 / 0.15 / 0.15`), confidence = evidence coverage (not probability), `V35` DB-backed orientations, inactive-question skipping, `@Transactional` publishing rules (P4-D1–D3), Mermaid publish flow, `demo_scope`, and roadmap/resource isolation invariants. |
| `docs/database/SCHEMA_AND_MIGRATIONS.md` | Flyway `V1–V36` lifecycle, destructive guardrails, core table groups, `OFFICIAL_RELEASE` vs quarantined `DEVELOPMENT_FIXTURE`, and E2E schema allowlist (`skillpilot_e2e`, `skillpilot_test`). |
| `docs/api/API_AND_AUTH_OVERVIEW.md` | `SecurityConfig` access matrix, JWT HS512 + BCrypt(12), Swagger UI `/swagger-ui.html`, Student & Admin REST endpoint groups, intentional `501`/`410`/`400` status codes, and known API gaps. |
| `docs/data-pipeline/ONET_AND_BLS_PIPELINE.md` | O*NET 31.1 & BLS May 2025 OEWS / 2025–2035 Projections status, `local-data/` layout & `.git/info/exclude`, `openpyxl` prerequisite, deterministic extraction commands, US-only geography, P25–P75 percentile semantics, CC BY 4.0 attribution, and Mermaid Admin import flow. |
| `docs/development/LOCAL_SETUP_AND_TESTING.md` | Environment separation (local dev / H2 test / isolated `e2e` / production), PowerShell clone-and-run steps, all 4 test commands (with PowerShell `-D` quoting), and production deployment considerations. |
| `docs/security/SECURITY_AND_SECRETS.md` | Secrets hygiene, `.gitignore` & `.git/info/exclude`, JWT/BCrypt/RBAC/maintenance filter, no default admin account, native MySQL backup safety, and production hardening checklist. |
| `docs/audit/DOCUMENTATION_MODERNIZATION_REPORT.md` | This report. |

---

## 3. Technical Facts Verified Against Source

- **Backend versions (`backend/pom.xml`):** Java `17`, Spring Boot `3.2.4`, JJWT `0.12.5`, springdoc-openapi `2.5.0`, Flyway `V1–V36`, `ddl-auto: validate`.
- **Frontend versions (`frontend/package.json`):** React `19.0.1`, TypeScript `~5.8.2`, Vite `6.2.3`, Tailwind CSS `4.1.14`, Playwright `1.66.1`, `node:test` via `tsx`.
- **Local runtime verified:** Node `v24.13.1`, npm `11.8.0`, Java `20.0.2`, Python `3.14.0`.
- **V5 weights (`CareerMatchingEngineV5.java:35-39`):** `WEIGHT_SKILL=0.35`, `WEIGHT_INTEREST=0.20`, `WEIGHT_ORIENTATION=0.15`, `WEIGHT_EXPERIENCE=0.15`, `WEIGHT_EDUCATION=0.15`.
- **Security (`SecurityConfig.java`):** Stateless JWT, `BCryptPasswordEncoder(12)`, `/api/admin/**` requires `ROLE_ADMIN`, `MaintenanceFilter` after JWT auth.
- **No default admin account (`docs/ADMIN_SETUP.md`):** Register normally, then promote via SQL and re-authenticate.
- **Python pipeline deps (`extract_onet.py`, `extract_bls.py`):** Both import `openpyxl` (no `requirements.txt` tracked yet).
- **No Docker Compose tracked:** Documented honestly as not currently tracked.
- **Fresh-clone independence:** Setup instructions require no access to existing `skillpilot`, `skillpilot_dev`, `skillpilot_e2e`, or `local-data/`.

---

## 4. Verification Results

- **Internal Markdown link check** (across `README.md`, `docs/README.md`, and all 6 new canonical docs): **`CHECKED=68 BROKEN=0`**.
- **`git diff --check`:** Clean (zero whitespace issues or conflict markers).
- **`git diff --stat` (tracked modifications):**
  ```text
   .gitignore           |   4 +
   README.md            | 248 ++++++++++++++++++++++++++++++++++++++++++++++-----
   backend/.env.example |  12 ++-
   docs/README.md       | 114 +++++++++++++++--------
   4 files changed, 308 insertions(+), 70 deletions(-)
  ```
- **Hygiene:** `local-data/` remains ignored via `.git/info/exclude`; `__pycache__/` and `*.py[cod]` are now ignored via `.gitignore`. Zero secrets printed or added.
- **Test baseline cited:** Matches verified Phase 4 Checkpoint E results (Backend **290/0/1 skipped**, Python **7/7**, Frontend **48/48 + lint + build**, Playwright **9/9**).

---

## 5. Remaining Minor Gaps

1. **No tracked `requirements.txt`** under `tools/data-pipeline/` (documented `pip install openpyxl`).
2. **No tracked `docker-compose.yml`** for containerized local startup.
3. **API docs gap:** No soft-withdrawal/supersede endpoint on `AdminExternalMappingController` and `demo_scope` omitted from `CareerResponse` (both explicitly documented).
4. **Screenshots:** No curated current Phase 4 UI screenshots were embedded in `README.md` (existing artifact screenshots are historical from earlier phases).

---

## 6. Fresh-Clone Onboarding Verification (2026-12-27)

Created a completely clean isolated clone (`git archive` + `Expand-Archive` overlaid with reviewed uncommitted docs/CI — **zero `.env`, zero `local-data/`, zero `node_modules/`, zero `backend/target/`**) and executed onboarding checks directly against it.

### Critical Fresh-Clone Blocker Caught & Fixed!
- **`.gitignore` bug:** Unanchored `target/` silently ignored **`frontend/src/features/target/useTargetCareer.ts`** (imported by 7 TypeScript files). On any fresh clone or GitHub Actions run, `npm run lint` and `npm run build` failed immediately with `TS2307: Cannot find module './target/useTargetCareer'`.
- **Fix applied:** Changed `target/` to `/target/` in `.gitignore` (keeping `backend/target/` ignored). `frontend/src/features/target/useTargetCareer.ts` is now visible in `git status` and **must be included** in the next commit before pushing to GitHub!

### Fresh-Clone Verification Results
- **Python pipeline tests (`fresh-clone`, NO `local-data/`):**
  - O*NET: `Ran 4 tests in 0.024s — OK (skipped=1)` (`local-data/01_raw/onet not present`)
  - BLS: `Ran 3 tests in 0.001s — OK (skipped=1)` (`local-data BLS raw files not present`)
- **Frontend (`fresh-clone`, after fixing `.gitignore` + copying `useTargetCareer.ts`):**
  - `npm ci`: `added 180 packages` (**PASS**)
  - `npm run lint` (`tsc --noEmit`): **PASS**
  - `npm test`: **48/48 PASS**
  - `npm run build`: **PASS** (`index-DblbIOZB.js 249.22 kB`, `3.27s`)
- **CI Workflow (`fresh-clone/.github/workflows/ci.yml`):**
  - `actionlint v1.7.7`: **`ACTIONLINT_EXIT=0`**
  - `ruamel.yaml` (YAML 1.2): **`YAML_1_2=OK`**
- **Fresh empty MySQL 8 database (verified prior step on `skillpilot_ci_verify_tmp`, default profile, zero `local-data/`):**
  - Flyway `V1–V36`: `36` applied, `0` failed, `55` FKs; `/api/health` → `UP`, `/api/careers` → `12`, `/api/questionnaire` → `12`, `/api/careers/software-engineer/market?geography=US` → `availability=False`.

### Final Fresh-Clone Checklist
- **Can a new developer clone the repository?** Yes — once `frontend/src/features/target/useTargetCareer.ts` is committed.
- **Can they create a new database?** Yes — Flyway `V1–V36` builds everything automatically from an empty MySQL 8 schema.
- **Can they start the application?** Yes — `backend\start-dev.ps1` + `frontend: npm ci && npm run dev`.
- **Can they create and promote local Admin access?** Yes — register at `/register`, promote via SQL (`UPDATE users SET role = 'ADMIN' WHERE email = '...';`), re-authenticate.
- **Can they complete a Student workflow?** Yes — assessment, V5 matching, career details, honest unavailable market state, resources, and roadmap persistence all work with zero private `local-data/`.
- **Can they run automated tests?** Yes — Backend H2 (`mvnw test`), Frontend (`npm run lint && npm test && npm run build`), Python (`skipTest` without `local-data/`), and gated MySQL/Playwright E2E.
- **Optional external data/credentials:** `local-data/` official O*NET 31.1 & BLS 2025 releases, `GEMINI_API_KEY`, `SPRING_MAIL_*`, `ONET_API_KEY`.
- **Required before production deployment:** Choose hosting target/CD secrets, override `JWT_SECRET` (≥ 64 bytes), enable DB SSL, restrict `FRONTEND_ORIGIN`, run verified backup/restore drill, and pin exact GitHub Actions commit SHAs (already done in `.github/workflows/ci.yml`).

---

## 7. Git Status & Restrictions

- **Branch / HEAD:** `develop` at `08eaa85` (unchanged; Phase 4 commits untouched).
- **No commits, pushes, merges, rebases, or amends performed.**
- Ready for review and commit approval (remember to include **`frontend/src/features/target/useTargetCareer.ts`**!).
