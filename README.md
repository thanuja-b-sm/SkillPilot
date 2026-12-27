# SkillPilot

SkillPilot is a student career-planning application with profile and assessment inputs, deterministic career matching, skill-gap analysis, learning roadmaps, resources, support and an administrator workspace. The current repository is a Java/Spring Boot + React/TypeScript modular monolith. Some surfaces and algorithms are implemented and tested; official market-data import, validated career mappings and complete student browser journey still need work.

## Current implementation snapshot

- Backend: Java 17, Spring Boot 3.2, Spring Security/JWT, Spring Data JPA and Flyway V1–V33.
- Frontend: React 19, TypeScript, Vite and an Express development proxy.
- Database: MySQL runtime configuration; H2 backend tests. Migrations V10/V12/V13/V15/V16/V17 include destructive behavior guarded by a fail-closed preflight for identified cases. The guard blocks unsafe populated upgrades; it is not a general legacy migration.
- Matching: deterministic V5 weighted fit and separate heuristic evidence confidence.
- Assessment: 12 seeded questions / 48 options; answers produce orientation scores through a static option-ID map. Database question-skill mappings are not currently consumed by matching.
- Current seeded master data: 12 careers and 38 skills. V26 also contains historical synthetic market observations; do not treat them as verified provider imports.
- Admin: 14 workspaces in Catalog, Data, Operations and Intelligence groups.
- Integrations: optional Gemini, configured SMTP, O*NET/DCS release-file import workflows. ESCO, BLS, Adzuna and ILOSTAT are retired from active provider calls. No official dataset is claimed imported by default.

## Local development

Use JDK 17+, Node 18+, MySQL 8+, and Maven Wrapper. Copy backend/frontend environment examples to local `.env` files and set local secrets. Never commit `.env` or print secret values.

Backend (loads `backend/.env`):

```powershell
cd backend
.\start-dev.ps1
```

Frontend:

```powershell
cd frontend
npm install
npm run dev
```

Default development ports are backend 8080 and frontend 3000. Do not point the application at a valuable populated schema without a verified backup and compatibility review. The Flyway preflight may intentionally stop startup.

## Safe verification

Backend tests use the test profile/H2:

```powershell
cd backend
.\mvnw.cmd test
```

Frontend checks:

```powershell
cd frontend
npm test
npm run lint
npm run build
```

Playwright E2E uses the explicitly allowlisted `skillpilot_e2e` database and E2E profile. The setup script drops/recreates that schema; inspect the allowlist and target first. Do not run it against a default-profile app or any database containing valuable data.

## Documentation

Start at [Documentation index](docs/README.md). Current source-backed architecture, algorithm, database, UX, AI, security and Phase 0 findings are linked there. `docs/archive/legacy_v2/` and older milestone audit reports are preserved as historical evidence, not current specifications. Code, migrations, tests and runtime configuration determine actual behavior.
