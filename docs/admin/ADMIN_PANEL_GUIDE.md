# Admin Panel Guide (Major Update 2)

## Access and Boundaries

All `/api/admin/**` endpoints enforce `ROLE_ADMIN` in Spring Security. The frontend control plane (`AdminShell`) organizes all 14 existing workspaces into **four collapsible groups**:

- **Catalog:** Careers & Roles, Skills & Taxonomy, Assessments, Learning Resources
- **Data:** Data Ingestion & Releases (O*NET & Sri Lanka DCS), Dataset Integrity
- **Operations:** Platform Overview, User Directory, Support Queue, Database/Backup & Ops, Audit Trail
- **Intelligence:** Product Analytics, Matching Engine, AI Experience

See [ADMIN_NAVIGATION_ARCHITECTURE.md](ADMIN_NAVIGATION_ARCHITECTURE.md) for deep links and workspace metadata.

## Operational Controls

- **Database Safety:** Live read-only migration status (`GET /api/admin/operations/database-safety`) shown on both Platform Overview and Operations.
- **Database Backups:** `COMPLETED` means the native MySQL ZIP archive and SHA-256 checksum succeeded. `RESTORE_VERIFIED` appears only after an isolated restore into a generated `sp_restore_check_*` schema passes table counts, Flyway version, FK integrity, and connectivity checks.
- **Data Ingestion:** Only **O*NET** and **Sri Lanka DCS** are active. Use **Release Import (`Preview -> Stage`)** with explicit **Dev Fixture** labeling for synthetic test datasets. Retired providers (`ESCO`, `BLS`, `ADZUNA`, `ILOSTAT`) remain read-only historical provenance.
