# Local Setup & Testing Guide

Last verified: **2026-12-27** on Windows PowerShell 5.1.

---

## 1. Environment Separation

| Environment | Database | Spring Profile | Purpose |
|---|---|---|---|
| **Local Development** | `skillpilot` (or your own fresh schema) | *(default)* | Day-to-day coding and UI work |
| **Backend Unit Tests** | In-memory H2 (`MODE=MySQL`) | `test` | Fast isolated CI/local tests (`mvnw test`) |
| **E2E / Cross-Journey** | `skillpilot_e2e` or `skillpilot_test` | `e2e` | Gated MySQL 8 integration tests & Playwright browser E2E |
| **Production** | Managed MySQL 8+ with verified backups | *(custom)* | Env-injected secrets, HTTPS, restricted CORS, `ddl-auto: validate` |

> Never point the `e2e` profile or `scripts/e2e/setup-e2e-db.ps1` at a database containing valuable data.

---

## 2. Fresh Local Development Setup (Windows PowerShell)

### Step 1 — Prerequisites
- **JDK 17+** (`java -version`)
- **Node.js 18+** and **npm** (`node --version; npm --version`)
- **MySQL 8+** running locally on `localhost:3306`
- *(Optional)* **Python 3.10+** + `pip install openpyxl` for data extraction pipelines

### Step 2 — Create local `.env` files
```powershell
Copy-Item backend\.env.example backend\.env
Copy-Item frontend\.env.example frontend\.env
```
Update `backend\.env`:
- `DB_URL` — defaults to `jdbc:mysql://localhost:3306/skillpilot?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` (change the schema name if you want a separate fresh local DB).
- `DB_USERNAME` / `DB_PASSWORD` — your local MySQL credentials.
- `JWT_SECRET` — strong random secret (≥ 64 bytes).

### Step 3 — Start backend (`:8080`)
```powershell
cd backend
.\start-dev.ps1
```
Flyway automatically applies `V1–V36` on a fresh schema, and Hibernate validates every entity against the schema.

### Step 4 — Start frontend (`:3000`)
```powershell
cd frontend
npm install
npm run dev
```

### Step 5 — Optional admin promotion
See [Admin Setup](../ADMIN_SETUP.md) — register a normal user at `/register`, then run `UPDATE users SET role = 'ADMIN' WHERE email = '...';` and sign in again.

---

## 3. Running All Automated Tests

### Backend (H2 unit & integration tests)
```powershell
cd backend
.\mvnw.cmd test
```

### Backend (gated real MySQL 8 cross-journey integration tests)
```powershell
# PowerShell requires quoting -D properties containing dots
$env:E2E_DB_URL = "jdbc:mysql://localhost:3306/skillpilot_e2e?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
cd backend
.\mvnw.cmd test "-Dskillpilot.run.e2e.db.tests=true" "-Dtest=CrossJourneyValidationIntegrationTest"
```
To run all backend tests including `CrossJourneyValidationIntegrationTest`:
```powershell
.\mvnw.cmd test "-Dskillpilot.run.e2e.db.tests=true"
```

### Frontend
```powershell
cd frontend
npm run lint     # tsc --noEmit
npm test         # tsx --test src/__tests__/*.test.ts (node:test)
npm run build    # vite build + esbuild server bundle
```

### Python pipelines
```powershell
Push-Location tools\data-pipeline\onet; python -B -m unittest test_extract_onet.py -v; Pop-Location
Push-Location tools\data-pipeline\bls;  python -B -m unittest test_extract_bls.py -v;  Pop-Location
```

### Playwright E2E
```powershell
cd frontend
$env:E2E_BASE_URL = "http://127.0.0.1:3002"
$env:E2E_API_BASE_URL = "http://127.0.0.1:8081"
npx playwright test
```
See [Playwright E2E Guide](../testing/PLAYWRIGHT_E2E_GUIDE.md) for isolated server setup details.

---

## 4. Production Deployment Considerations

- **No `docker-compose.yml` is currently tracked**; deploy the built Spring Boot JAR (`backend/mvnw.cmd package -DskipTests`) and frontend bundle (`frontend/dist`) behind HTTPS.
- Set `JWT_SECRET`, `DB_*`, `FRONTEND_ORIGIN` (exact HTTPS origin), and `SPRING_MAIL_*` via your deployment secret manager — never rely on dev defaults.
- Keep `GEMINI_ENABLED=false` unless you supply a valid `GEMINI_API_KEY`.
- Always take and verify a MySQL backup before applying any new Flyway migration.
