# Admin Panel Guide

## Access and boundaries

The admin API is protected by Spring Security role checks. Use an account whose effective backend role is `ADMIN`; the email address alone does not grant access. The frontend's admin route and navigation improve usability but are not an authorization boundary. A 401 means the session is missing or expired; a 403 means the authenticated account lacks the role.

## Workspaces

| Workspace | Purpose | Primary actions |
|---|---|---|
| Platform Overview | Operational summary | Review health signals and refresh the overview |
| Product Intelligence | Usage and product metrics | Inspect available aggregate indicators |
| Intelligence / Matching | Career matching configuration | Inspect matching configuration and results |
| AI Experience | AI feature configuration/status | Review configuration and provider status |
| Assessment | Assessment content | Review assessment questions and configuration |
| Learning Catalog | Learning resources | Search and maintain learning resources |
| User Directory | Account administration | Search users and review account/profile state |
| Support Queue | User support requests | Review and update ticket state |
| Operations & Safety | Runtime operations and backups | Inspect operational status; create and verify database backups |
| Audit Trail | Administrative activity | Review recorded audit events |
| Careers & Roles | Career master data | Inspect and maintain career records and mappings |
| Skills | Skills and relationships | Inspect and maintain skills and graph relationships |
| Dataset Integrity | Data quality | Review detected integrity issues |
| Data Ingestion Center | Source status and reviewed imports | Inspect source states, validate imports, stage and review records |

The current navigation still presents these as two long lists. Grouping them into Catalog, Data, Operations and Intelligence is a planned UX improvement; it is not yet implemented.

## Data ingestion

Automated O*NET and ESCO catalog discovery is not a verified production capability. The old trigger endpoint could route source names into hard-coded sample catalogs; it now returns `501 Not Implemented` rather than recording synthetic data as a successful external import. The validated CSV path remains the available reviewed import workflow. Confirm source, release, geography, dates, attribution, validation results and staged changes before publishing.

## Database backups

Use Operations → Backups to create a native MySQL ZIP backup. `COMPLETED` means the export and checksum succeeded. Use **Verify restore** with the explicit isolated-restore confirmation to test the archive in a generated schema. `RESTORE_VERIFIED` means schema inventory, row counts, Flyway version and foreign-key references passed. See [Backup and Restore Guide](../setup/BACKUP_AND_RESTORE_GUIDE.md). Automatic schedules, retention and a production cutover runbook are not present.

## Safe operating practice

- Review the affected records and confirmation text before a destructive or bulk action.
- Recheck affected student-facing views after changing master data.
- Keep source releases and import metadata with each reviewed dataset.
- Treat health as evidence of the specific check performed; a configured provider is not proof of an import, and historical rows do not prove current availability.
- Do not use the UI as a substitute for database backups and a tested recovery plan.
