# Security & Secrets Guide

Last verified: **2026-12-27** against `SecurityConfig.java`, `application.yml`, `.gitignore`, and `backend/.env.example`.

---

## 1. Secrets & Repository Hygiene

- **Never commit** `.env`, API keys, database dumps, backup ZIPs, raw datasets (`local-data/`), or `__pycache__/`.
- `.gitignore` excludes `.env`, `.env.*` (keeping `*.env.example` tracked), `backend/backups/`, build outputs, logs, Playwright artifacts, and Python bytecode (`__pycache__/`, `*.py[cod]`).
- `local-data/` is excluded locally via `.git/info/exclude`.
- When scripting PowerShell/CI test runs, load credentials into process environment variables only — never print secret values to logs or commit them in scripts.
- Rotate any credential (`JWT_SECRET`, `DB_PASSWORD`, `GEMINI_API_KEY`, `SPRING_MAIL_PASSWORD`, `ONET_API_KEY`) immediately if it is ever exposed.

---

## 2. Authentication & Authorization Controls

- **Password storage:** `BCryptPasswordEncoder(12)`.
- **JWT tokens:** HS512 via JJWT `0.12.5`; default expiration `86400000` ms (24 hours). **Override `JWT_SECRET` in every non-local environment** (the `application.yml` fallback exists strictly for local dev convenience).
- **RBAC enforcement:** All `/api/admin/**` routes require `ROLE_ADMIN`; student-owned resources (`/api/user/**`, support tickets) enforce ownership checks in backend services.
- **No default shared admin account:** Fresh databases do not seed a hardcoded admin login/password. Promote an admin explicitly via SQL after registration.
- **Maintenance mode:** `MaintenanceFilter` runs after JWT authentication to protect maintenance windows while allowing admin access.

---

## 3. Backup & Database Safety

- Admin native MySQL backup/restore executes `mysqldump` / `mysql` with configurable executable paths (`MYSQLDUMP_PATH`, `MYSQL_PATH`) and process timeout (`BACKUP_PROCESS_TIMEOUT_SECONDS`).
- `SKILLPILOT_BACKUP_DIRECTORY` (`backups` by default) is ignored by Git (`backend/backups/`).
- Do **not** run destructive operations or E2E reset scripts against production or valuable development databases.
- Always follow [Safe Database Upgrade Guide](../setup/SAFE_DATABASE_UPGRADE_GUIDE.md) and [Backup and Restore Guide](../setup/BACKUP_AND_RESTORE_GUIDE.md).

---

## 4. Production Hardening Checklist

- [ ] Strong unique `JWT_SECRET` (≥ 64 random bytes) injected via secret manager.
- [ ] Database SSL enabled (`useSSL=true` in `DB_URL`) and least-privilege DB user (not `root`).
- [ ] `FRONTEND_ORIGIN` restricted to exact production HTTPS domain.
- [ ] `spring.jpa.hibernate.ddl-auto` kept at `validate`.
- [ ] Automated off-host backups verified with an isolated restore drill.
- [ ] Optional third-party keys (`GEMINI_API_KEY`, `ONET_API_KEY`, `SPRING_MAIL_*`) scoped minimally and rotated periodically.
