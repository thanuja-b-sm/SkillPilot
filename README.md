# SkillPilot

**SkillPilot** is a student career guidance and career intelligence platform built as a **Java 17 / Spring Boot 3.2.4** + **React 19 / TypeScript / Vite** modular monolith backed by **MySQL 8** and **Flyway (`V1–V36`)**.

Last verified: **2026-12-27** (baseline commit `08eaa85` on `develop`).

---

## Core Capabilities

### Student Experience
- **Account & Profile:** Registration, login (JWT HS512 + BCrypt strength 12), profile, skills, interests, education, and experience.
- **Career Assessment:** 12 seeded questions / 48 options with DB-backed work-orientation mappings (`V35` `question_option_orientations`); inactive questions are excluded from scoring.
- **Deterministic Career Matching (`CareerMatchingEngineV5`):** Weighted fit calculation (`config-v5.0`) separate from heuristic evidence coverage/confidence (confidence is **not** statistical probability).
- **Recommendation History:** Persisted `recommendation_runs` and `recommendation_results` with run comparison.
- **Career Details & Market Intelligence:** Published occupational skill requirements alongside official U.S. **BLS** May 2025 OEWS wages (25th/50th/75th percentiles — never min/max) and 2025–2035 employment projections (openings distinct from growth). Synthetic `V26` development fixtures are quarantined and excluded from live official views; missing data renders honestly as unavailable.
- **Skill Gaps, Learning Resources & Adaptive Roadmap:** Server-computed gaps, persisted roadmaps/phases/milestones/tasks, notes, progress tracking, and isolated resource interactions (`OPENED` / `SAVED` never mutate task completion or skill proficiency).

### Admin Experience
- **4-Group Control Plane (14 Workspaces):**
  - **Catalog:** Careers & Roles, Skills & Taxonomy, Assessments, Learning Resources.
  - **Data:** Data Ingestion & Releases (O*NET 31.1 & BLS file imports only), Dataset Integrity.
  - **Operations:** Platform Overview, User Directory, Support Queue, Database/Backup & Ops, Audit Trail.
  - **Intelligence:** Product Analytics, Matching Engine, AI Experience (optional Gemini layer).
- **Reviewed Ingestion & Faithful Publishing:** Preview → validate → stage → review/approve → publish with `@Transactional` rollback safety, preserved mapping confidence (`HIGH`/`MEDIUM`/`LOW`), `sourceVersion`, `reviewStatus`, validated `staged_skills_json` publishing, protection against blank overwrites, and immediate post-publish Admin UI refresh.

---

## Technology Stack

| Layer | Technology | Version / Notes |
|---|---|---|
| Backend | Java / Spring Boot | Java **17+**, Spring Boot **3.2.4**, Spring Security, JPA/Hibernate (`ddl-auto: validate`) |
| Security | JJWT / BCrypt | JJWT **0.12.5** (HS512), `BCryptPasswordEncoder(12)` |
| API Docs | springdoc-openapi | **2.5.0** (`/swagger-ui.html`, `/v3/api-docs`) |
| Database | MySQL / Flyway | MySQL **8+**, Flyway **V1–V36** (H2 used for backend unit tests) |
| Frontend | React / TypeScript / Vite | React **19.0.1**, TypeScript **~5.8.2**, Vite **6.2.3**, Tailwind CSS **4.1.14**, Express dev server |
| Browser E2E | Playwright | **1.66.1** (isolated `skillpilot_e2e` schema) |
| Data Pipelines | Python | Python **3.10+** with `openpyxl` (O*NET 31.1 & BLS 2025 deterministic extractors) |

---

## Architecture Overview

```mermaid
flowchart LR
    Student[Student Browser] --> FE[React 19 + Vite / Express<br/>:3000]
    Admin[Admin Browser] --> FE
    FE -->|/api/*| BE[Spring Boot 3.2.4 API<br/>:8080]
    BE --> Security[JWT HS512 + RBAC<br/>MaintenanceFilter]
    Security --> Services[Matching V5 / Roadmap /<br/>Market / Publishing Services]
    Services --> DB[(MySQL 8<br/>Flyway V1-V36)]
    Pipelines[Python Pipelines<br/>tools/data-pipeline/] -->|Import-Ready CSV/TSV| Admin
    BE -.->|Optional| Gemini[Google Gemini API]
    BE -.->|Optional| SMTP[SMTP / Brevo]
```

See [System Architecture](docs/architecture/SYSTEM_ARCHITECTURE.md) and [Career Matching & Assessment Logic](docs/logic/CAREER_MATCHING_AND_ASSESSMENT.md) for deeper details.

---

## Repository Structure

```text
skillpilot/
├── backend/
│   ├── src/main/java/com/skillpilot/   # Controllers, services, entities, repositories, security
│   ├── src/main/resources/
│   │   ├── application.yml             # Main runtime config (env-driven)
│   │   ├── application-e2e.yml         # Isolated E2E test profile (skillpilot_e2e / skillpilot_test)
│   │   └── db/migration/               # Flyway V1–V36 SQL migrations
│   ├── src/test/                       # Unit tests (H2) + gated MySQL E2E integration tests
│   ├── .env.example                    # Safe environment variable template (no secrets)
│   ├── mvnw / mvnw.cmd                 # Maven Wrapper
│   └── start-dev.ps1                   # Windows PowerShell dev startup script
├── frontend/
│   ├── src/                            # React 19 UI, API clients, admin workspaces, __tests__
│   ├── e2e/                            # Playwright specs (including cross-user publishing E2E)
│   ├── .env.example                    # Frontend env template
│   └── package.json                    # Scripts: dev, build, lint, test, test:e2e
├── tools/data-pipeline/
│   ├── onet/                           # Deterministic O*NET 31.1 extractor + unit tests
│   └── bls/                            # Deterministic BLS 2025 extractor + unit tests
├── scripts/e2e/                        # E2E database bootstrap helper (review allowlist before use)
└── docs/                               # Current architecture, logic, DB, API, pipeline & audit history
```

---

## Prerequisites

- **JDK 17+** (verified with Java 17/20)
- **Node.js 18+** & **npm** (verified with Node v24.13.1 / npm 11.8.0)
- **MySQL 8+** (with `mysqldump` / `mysql` on `PATH` if using Admin backup/restore features)
- **Python 3.10+** and `openpyxl` (`pip install openpyxl`) — only required if running the O*NET / BLS extraction pipelines

---

## Quick Start (Local Development — Windows PowerShell)

### 1. Clone and configure environment files

```powershell
Copy-Item backend\.env.example backend\.env
Copy-Item frontend\.env.example frontend\.env
```

Edit `backend\.env` and set your local values:
- `DB_USERNAME` and `DB_PASSWORD` for your local MySQL 8 instance.
- `JWT_SECRET` (generate a strong random secret ≥ 64 bytes; never commit `.env`).

> **Database safety:** On first startup against a fresh MySQL schema, Flyway runs `V1–V36` automatically (`createDatabaseIfNotExist=true` in the default URL). Never point the app at an existing valuable database without a verified backup; the Flyway preflight guard intentionally blocks unsafe legacy upgrades.

### 2. Start the backend (`http://localhost:8080`)

```powershell
cd backend
.\start-dev.ps1
```

### 3. Start the frontend (`http://localhost:3000`)

```powershell
cd frontend
npm install
npm run dev
```

### 4. Create an admin account (optional)

SkillPilot does **not** seed a default shared admin account or password. To create an admin locally:
1. Register a normal user at `http://localhost:3000/register`.
2. Promote the account in your local database:
   ```sql
   UPDATE users SET role = 'ADMIN' WHERE email = 'your-admin-email@example.com';
   ```
3. Sign out and sign back in so your JWT reflects `ADMIN`.

### Default Development URLs

| Service | URL |
|---|---|
| Frontend | `http://localhost:3000` |
| Backend API | `http://localhost:8080` |
| Health Check | `http://localhost:8080/api/health` |
| Swagger UI / OpenAPI | `http://localhost:8080/swagger-ui.html` / `/v3/api-docs` |

---

## Running Automated Tests

### Backend unit & H2 integration tests
```powershell
cd backend
.\mvnw.cmd test
```

### Backend cross-journey tests against isolated MySQL 8 (`skillpilot_e2e`)
```powershell
# Only ever run against allowlisted skillpilot_e2e or skillpilot_test!
$env:E2E_DB_URL = "jdbc:mysql://localhost:3306/skillpilot_e2e?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
cd backend
.\mvnw.cmd test "-Dskillpilot.run.e2e.db.tests=true" "-Dtest=CrossJourneyValidationIntegrationTest"
```

### Frontend lint, unit tests, and production build
```powershell
cd frontend
npm run lint     # tsc --noEmit
npm test         # node:test via tsx (48 tests)
npm run build    # vite build + esbuild server bundle
```

### Python data pipeline unit tests
```powershell
Push-Location tools\data-pipeline\onet; python -B -m unittest test_extract_onet.py -v; Pop-Location
Push-Location tools\data-pipeline\bls;  python -B -m unittest test_extract_bls.py -v;  Pop-Location
```

### Playwright browser E2E
```powershell
# Requires isolated backend (e2e profile on skillpilot_e2e) and built frontend.
# See docs/testing/PLAYWRIGHT_E2E_GUIDE.md for isolated port configuration.
cd frontend
npx playwright test
```

> **Latest verified counts (Phase 4 final verification, 2026-12-27):** Backend **290 run / 0 failed / 1 skipped** (`TestGeminiSdkDirect`), Python **7/7**, Frontend **48/48**, Playwright **9/9**.

---

## External Data Pipelines (O*NET 31.1 & BLS 2025)

Raw official datasets are **not** committed to Git. Place downloaded official releases under `local-data/01_raw/` (locally excluded via `.git/info/exclude`), then run the deterministic extractors and import the validated outputs via **Admin → Data Ingestion & Releases**.

See [O*NET & BLS Data Pipeline Guide](docs/data-pipeline/ONET_AND_BLS_PIPELINE.md) for source files, `openpyxl` setup, SHA-256 manifests, and US-only geography rules.

---

## Environment Variable Reference

Key variables defined in `backend/.env.example`:

| Variable | Default / Example | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/skillpilot?...` | MySQL 8 JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / *(empty)* | Database credentials |
| `JWT_SECRET` | *(required in prod)* | HS512 signing key (≥ 64 bytes) |
| `JWT_EXPIRATION_MS` | `86400000` | JWT lifetime (24h) |
| `PORT` | `8080` | Backend HTTP port |
| `FRONTEND_ORIGIN` | `http://localhost:3000` | Allowed CORS origin |
| `SCHEDULING_ENABLED` | `true` | Background scheduled tasks |
| `SKILLPILOT_BACKUP_DIRECTORY` | `backups` | Native MySQL backup output dir |
| `MYSQLDUMP_PATH` / `MYSQL_PATH` | `mysqldump` / `mysql` | CLI paths for backup/restore |
| `GEMINI_ENABLED` / `GEMINI_API_KEY` | `false` / *(empty)* | Optional Gemini AI explanations |
| `SPRING_MAIL_*` | `smtp-relay.brevo.com:587` | Optional SMTP for email verification/reset |
| `ONET_API_KEY` | *(empty)* | Optional O*NET API connectivity probe |

Never commit `.env`, API keys, database dumps, or raw datasets.

---

## Security & Known Limitations

- **Secrets:** Always load via environment variables or local `.env` (ignored by `.gitignore`). Rotate any credential that was ever exposed.
- **US Market Scope:** BLS statistics represent the **United States** reference market only. Do **not** extrapolate US wages or growth projections to Sri Lanka or global markets. Sri Lanka DCS is **deferred**; ESCO, Adzuna, and ILOSTAT are **retired**.
- **Mapping withdrawal:** `AdminExternalMappingController` currently supports create/update (`POST`) and hard delete (`DELETE`); there is no soft-withdraw/supersede API endpoint yet.
- **`demo_scope` visibility:** Student-facing `CareerResponse` DTO does not expose `demo_scope` (tracked in DB for catalog curation).
- **Docker:** No production `docker-compose.yml` is currently tracked in the repository.

---

## Troubleshooting

- **Backend fails Flyway preflight on startup:** You are pointing at a populated legacy schema with an unsupported upgrade path. Use a fresh schema (or see [Safe Database Upgrade Guide](docs/setup/SAFE_DATABASE_UPGRADE_GUIDE.md)).
- **`start-dev.ps1` says `.env` not found:** Copy `backend\.env.example` to `backend\.env` and populate `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`.
- **Port `8080` or `3000` already in use:** Change `PORT` in `backend/.env` or stop the conflicting process.
- **Python `ModuleNotFoundError: openpyxl`:** Run `pip install openpyxl`.
- **Python `unittest` cannot import `extract_onet`:** Run the test command from inside `tools/data-pipeline/onet/` or `tools/data-pipeline/bls/`.

---

## Detailed Documentation

Start at the **[Documentation Index](docs/README.md)** for:
- [System Architecture](docs/architecture/SYSTEM_ARCHITECTURE.md)
- [Career Matching & Assessment Logic](docs/logic/CAREER_MATCHING_AND_ASSESSMENT.md)
- [Database Schema & Migrations (V1–V36)](docs/database/SCHEMA_AND_MIGRATIONS.md)
- [API & Authentication Overview](docs/api/API_AND_AUTH_OVERVIEW.md)
- [O*NET & BLS Data Pipeline Guide](docs/data-pipeline/ONET_AND_BLS_PIPELINE.md)
- [Local Setup & Testing Guide](docs/development/LOCAL_SETUP_AND_TESTING.md)
- [Security & Secrets Guide](docs/security/SECURITY_AND_SECRETS.md)

## CI/CD

GitHub Actions CI is defined in [`.github/workflows/ci.yml`](.github/workflows/ci.yml) and runs on pushes and pull requests to `main` and `develop`:
- **Backend Unit & H2 Tests** (Java 17, `./mvnw -B test`, no live Gemini key required)
- **Backend MySQL 8 Flyway V1–V36 & Cross-Journey E2E** (disposable `mysql:8.0` container running `CrossJourneyValidationIntegrationTest`)
- **Frontend Lint, Unit Tests & Build** (Node 22, `npm ci`, `npm run lint`, `npm test`, `npm run build`)
- **Python O*NET & BLS Pipeline Tests** (Python 3.12, `tools/data-pipeline/requirements.txt`; real-data tests skip cleanly without `local-data/`)
- **Playwright Browser E2E** (disposable MySQL 8, built backend jar + `frontend/dist`, failure report/trace artifact upload)

No deployment destination or CD secrets are configured in this repository yet; CD integration points are documented in [Repository Cleanup & CI/CD Report](docs/audit/REPOSITORY_CLEANUP_CI_CD_REPORT.md).

## Contributing

1. Branch from `develop` using descriptive names (`feat/...`, `fix/...`, `docs/...`).
2. Keep migrations strictly sequential (`V37+`); never edit applied Flyway migrations `V1–V36`.
3. Never commit `.env`, raw datasets under `local-data/`, database dumps, or `__pycache__/`.
4. Run the relevant backend, frontend, Python, and Playwright checks before opening a PR.
