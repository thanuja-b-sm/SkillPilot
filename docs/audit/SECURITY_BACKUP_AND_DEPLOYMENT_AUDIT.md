# Security, Backup and Deployment Audit

Last reviewed: 2026-12-27. No security configuration, secret, or production database was changed.

## Security findings

- Spring Security/JWT (`SecurityConfig`, JWT filter, `SecurityUser`) protects APIs; admin controllers use role checks and selected E2E tests verify anonymous 401, student 403, and cross-user support isolation. This is not a complete per-endpoint authorization audit.
- Passwords are encoded through Spring Security `PasswordEncoder`; registration, verification, forgot/reset paths have tests. The default JWT secret in `application.yml` is a development literal and production startup does not visibly fail closed when it is used. Deployment must require a strong environment secret.
- CORS is environment-configured with a localhost default. Production must set exact allowed origins and TLS at the ingress.
- No global rate-limiting implementation was found for auth, AI, uploads or admin import endpoints. Add edge/app throttling before public exposure.
- DTO validation and JPA parameter binding reduce common injection risk; no raw SQL input concatenation was found in examined services, but a complete static security scan was not run.
- Admin activity is recorded through audit services for several operations. Verify all sensitive admin mutations, retention, immutability and actor attribution.
- Ingestion parsers accept operator-provided CSV/TSV and trust an operator-supplied release label/fixture flag; they do not verify signatures/download provenance.
- AI logs persist prompt/response snippets. Define data minimization and retention before live user AI.
- CORS, JWT, mail and provider settings are environment-backed. `.env.example` includes no real credential. Avoid logging error messages originating from provider SDKs if they can echo submitted data.
- No source findings here constitute a penetration test. CSRF is generally not relevant to stateless bearer-token API use, but cookie/session deployment assumptions should be confirmed.

## Backup and restore

Current `DatabaseBackupService` uses native `mysqldump`, a ZIP with `database.sql` and manifest, SHA-256 checksums, database/schema/app versions, and isolated restore verification using a generated schema and native mysql client. Download response omits internal path. V32 demotes old `VERIFIED` backups to `COMPLETED`; V33 widens format version and updates source states. The E2E database has schema 33.

Not implemented or not verified in this Phase 0: automatic backup schedule, retention/deletion policy, off-host replication, encryption-at-rest policy, restore-to-active cutover, post-restore application login/workflow check, operational alerting, and a completed authenticated native restore drill. A prior Major Update 1 report notes a native backup attempt exposed a format width bug; code/migration fixed it, but Phase 0 did not complete a fresh restore test. Do not treat this as production recoverability evidence.

## Database safety

Flyway validation and a read-only preflight run before migrate. The preflight blocks unmanaged non-empty databases, failed/incompatible history, and selected populated destructive V10/V12/V13/V15/V16/V17 cases. It does not produce a data-preserving migration for these databases and only knows explicitly enumerated destructive versions. Fresh install and current-schema startup are separately testable. Never bypass a block with baseline/repair without a reviewed recovery plan.

## Deployment and operations

The repository has Windows launch scripts, Maven Wrapper, npm scripts, env templates and local MySQL assumptions. No Dockerfile/Compose or production deployment manifest was found in root inventory. Application defaults include MySQL on localhost, app port 8080, and frontend dev server 3000. Use a managed MySQL with backups, TLS, least-privilege app account, secret manager, restricted admin network, structured logs and health/metrics monitoring for deployment. Scheduling is enabled by default in the main profile; verify each scheduled task against current source/lifecycle before production.

## Readiness decision

Local development and QA are supportable. Internal demo is possible if market observations and fixture imports are plainly labeled. Do not onboard real users or rely on restore until migration compatibility, secrets, rate limits, source data provenance and an authenticated recovery drill are closed.
