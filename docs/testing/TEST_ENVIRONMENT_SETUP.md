# Safe Test Environment Setup Guide

## Database Isolation

Automated E2E and QA verification uses a dedicated isolated MySQL schema (`skillpilot_e2e` or `skillpilot_test`) activated **only** via the explicit Spring profile `e2e` (`backend/src/main/resources/application-e2e.yml`).

`SafeTestEnvironmentGuard` **fails closed** before seeding or resetting if:
- `skillpilot.testing.allow-reset` is `false`.
- The active schema is in the protected list (`skillpilot`, `skillpilot_dev`, `skillpilot_prod`, `production`, `mysql`, etc.).
- The active schema is not explicitly listed in `skillpilot.testing.allowed-databases` (`skillpilot_e2e,skillpilot_test`).

## Reset & Bootstrap Commands (Windows PowerShell)

1. **Reset the isolated E2E schema:**
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\e2e\setup-e2e-db.ps1 -Schema skillpilot_e2e
   ```
2. **Start the backend under the `e2e` profile:**
   ```powershell
   Push-Location backend
   .\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=e2e
   ```
   Flyway validates and migrates `V1 → V33`, and `TestFixtureBootstrap` idempotently seeds the isolated E2E accounts.
3. **Start the frontend:**
   ```powershell
   Push-Location frontend
   npm run dev
   ```
4. **Never** run `setup-e2e-db.ps1` or `--spring.profiles.active=e2e` against `skillpilot` or `skillpilot_dev`.
