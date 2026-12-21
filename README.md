# SkillPilot — Career Intelligence, Labor Market & Adaptive Roadmap Platform

SkillPilot is a full-stack career intelligence platform combining deterministic multi-dimensional career matching (v5.0), skill-gap diagnostics, DAG-aware adaptive roadmaps, governed learning resources, labor-market data ingestion (O*NET, ESCO, BLS, Adzuna, Sri Lanka DCS), an administrative governance control plane, and an optional Gemini AI explanation layer.

---

## Repository Structure

```
skillpilot/
├── frontend/       → React 19 + Vite + TypeScript SPA & Express API proxy (port 3000)
├── backend/        → Spring Boot 3.2 REST API (Java 17, Flyway V1–V31, MySQL 8+ / H2 test)
├── docs/           → Active v3 docs, database recovery guide, and archived v2 docs
├── start.ps1       → Launch backend & frontend dev servers together on Windows
└── .gitignore
```

---

## Prerequisites

| Requirement | Version |
| :--- | :--- |
| Java Development Kit (JDK) | **17+** (target bytecode release 17) |
| Apache Maven | **3.8.x+** (or `backend\mvnw.cmd`) |
| Node.js | **18.x+** |
| MySQL Server | **8.0+** (`localhost:3306`, schema `skillpilot`) |

---

## Configuration & Environment Variables

Copy `backend/.env.example` to `backend/.env` and `frontend/.env.example` to `frontend/.env`. Never commit `.env` files or secrets to Git.

### Backend (`backend/.env` or process environment)

| Variable | Purpose | Required / Default |
| :--- | :--- | :--- |
| `DB_URL` | JDBC URL (`skillpilot` schema) | Defaults to `jdbc:mysql://localhost:3306/skillpilot?...` |
| `DB_USERNAME` | Database username | Defaults to `root` |
| `DB_PASSWORD` | Database password | **Required** (empty default) |
| `JWT_SECRET` | HMAC-SHA512 JWT signing secret (>= 64 bytes in prod) | **Set strong secret** (dev fallback exists in `application.yml`) |
| `JWT_EXPIRATION_MS` | Token lifetime in ms | `86400000` (24h) |
| `PORT` | Spring Boot HTTP port | `8080` |
| `FRONTEND_ORIGIN` | Allowed CORS origin | `http://localhost:3000` |
| `SCHEDULING_ENABLED` | Enables `MarketSourceScheduler` cron jobs | `true` (`false` in `test` profile) |
| `GEMINI_ENABLED` | Enable live Gemini API calls (`com.google.genai`) | `false` |
| `GEMINI_API_KEY` | Google Gemini API key | Optional (required if `GEMINI_ENABLED=true`) |
| `GEMINI_MODEL` | Gemini model ID | `gemini-3.8-flash` |
| `SPRING_MAIL_HOST` / `PORT` / `USERNAME` / `PASSWORD` / `FROM_EMAIL` | Brevo / SMTP mail settings for verification & password reset | Optional (defaults to `smtp-relay.brevo.com:587`) |
| `ONET_API_KEY` / `ONET_BASE_URL` | O*NET Web Services v2 (`https://api-v2.onetcenter.org`) | Optional; falls back to curated O*NET 31.0 bulk catalog when API fails/unconfigured |
| `BLS_API_KEY` / `BLS_BASE_URL` | U.S. BLS Public Data API v2 | Optional (`https://api.bls.gov/publicAPI/v2/timeseries/data/`) |
| `ADZUNA_APP_ID` / `ADZUNA_APP_KEY` / `ADZUNA_BASE_URL` | Adzuna Jobs API credentials | Optional (`https://api.adzuna.com/v1/api`) |

### Frontend (`frontend/.env`)

- `APP_URL`: Optional origin URL (defaults to `http://localhost:3000`). Express (`frontend/server.ts`) proxies all `/api/*` requests directly to `http://localhost:8080`. AI requests go through Spring Boot `/api/ai/*` rather than the frontend server.

---

## Running Locally

### Option 1 — Unified Windows Launcher

Set `DB_PASSWORD` and `JWT_SECRET` in your PowerShell session, then run from repository root:

```powershell
.\start.ps1
```

### Option 2 — Manual Backend + Frontend

**Backend (reads `backend/.env`):**

```powershell
cd backend
.\start-dev.ps1
```

On startup, Flyway automatically executes migrations **`V1` through `V31`** to build the full relational schema and seed the authoritative golden dataset (`Careers`, `Skills`, prerequisites DAG, questionnaire, orientation/education profiles, learning resources, matching config, and market metadata). No default admin password is seeded; see [`docs/ADMIN_SETUP.md`](./docs/ADMIN_SETUP.md) for promoting a registered user to admin.

**Frontend:**

```bash
cd frontend
npm install
npm run dev
```

Application UI is available at `http://localhost:3000`, backend health endpoint at `http://localhost:8080/api/health`.

---

## Database Migrations & Recovery

See [`docs/DATABASE_RECOVERY.md`](./docs/DATABASE_RECOVERY.md) for:
- Comparison of October 7 SQL backups vs Flyway `V1`–`V31`
- Schema evolution summary (`V12`–`V31`)
- Clean provisioning and selective data-recovery procedures

---

## Verification Commands

**Backend (`mvn test` runs isolated H2 in MySQL compatibility mode via `application-test.yml`):**

```powershell
cd backend
mvn test
```

> Live external tests (`TestGeminiSdkDirect` and live provider endpoints) are gated behind `RUN_LIVE_AI_TEST=true` and real API credentials; unit/integration tests use WireMock/MockRestServiceServer/H2 isolation and do not touch development MySQL.

**Frontend:**

```bash
cd frontend
npx tsc --noEmit
npm run test
npm run build
```

---

## Key Architecture & Documentation

- [`docs/WORKING_BASELINE_V3.md`](./docs/WORKING_BASELINE_V3.md) — Core deterministic engine rules
- [`docs/DATABASE_RECOVERY.md`](./docs/DATABASE_RECOVERY.md) — Migration & SQL backup recovery guide
- [`docs/ADMIN_SETUP.md`](./docs/ADMIN_SETUP.md) — Promoting an admin account safely
- [`docs/archive/legacy_v2/`](./docs/archive/legacy_v2/) — Historical v2 architecture and phase notes
