# SkillPilot Documentation Index

Last reviewed: 2026-12-27.

## Source of truth

Actual source code defines runtime behavior. Flyway migrations define schema evolution. Tests show exercised cases, not every user journey. Environment and deployment configuration define runtime settings. This index and the current architecture/data guides explain verified behavior and limits. Previous milestone reports and archived documents are historical references, not current specifications.

## Current architecture and data

- [System architecture](architecture/SYSTEM_ARCHITECTURE.md)
- [Assessment and matching](architecture/ASSESSMENT_AND_MATCHING_ARCHITECTURE.md)
- [Question bank and mappings](data/QUESTION_BANK_AND_MAPPING.md)
- [Data provenance and source health](architecture/DATA_PROVENANCE_AND_SOURCE_HEALTH.md)
- [External data import guide](architecture/EXTERNAL_DATA_IMPORT_GUIDE.md)
- [Data integration architecture](architecture/DATA_INTEGRATION_ARCHITECTURE.md)
- [Database safety and recovery](architecture/DATABASE_SAFETY_AND_RECOVERY.md)

## Setup and operation

- [Admin setup](ADMIN_SETUP.md)
- [Admin panel guide](admin/ADMIN_PANEL_GUIDE.md)
- [Admin navigation architecture](admin/ADMIN_NAVIGATION_ARCHITECTURE.md)
- [Safe database upgrade](setup/SAFE_DATABASE_UPGRADE_GUIDE.md)
- [Backup and restore](setup/BACKUP_AND_RESTORE_GUIDE.md)
- [Database recovery historical guide](DATABASE_RECOVERY.md) — V1–V31 context; use current safety guide for V33.

## Testing

- [Test environment setup](testing/TEST_ENVIRONMENT_SETUP.md)
- [Test accounts and fixtures](testing/TEST_ACCOUNTS_AND_FIXTURES.md)
- [Playwright E2E guide](testing/PLAYWRIGHT_E2E_GUIDE.md)
- [E2E test coverage](testing/E2E_TEST_COVERAGE.md)

## Phase 0 source-backed audit

- [Discovery report](audit/PHASE_0_DISCOVERY_REPORT.md)
- [Algorithm and business logic audit](audit/ALGORITHM_AND_BUSINESS_LOGIC_AUDIT.md)
- [Database and question bank audit](audit/DATABASE_AND_QUESTION_BANK_AUDIT.md)
- [Student and admin UX audit](audit/STUDENT_AND_ADMIN_UX_AUDIT.md)
- [AI and integration readiness](audit/AI_AND_INTEGRATION_READINESS.md)
- [Security, backup and deployment audit](audit/SECURITY_BACKUP_AND_DEPLOYMENT_AUDIT.md)
- [Gap analysis](audit/PHASE_0_GAP_ANALYSIS.md)
- [Documentation migration inventory](audit/PHASE_0_DOCUMENTATION_MIGRATION.md)
- [Proposed Phase 1 plan](audit/PHASE_1_IMPLEMENTATION_PLAN.md)

## Historical reports

- [Major Update 1 implementation report](audit/MAJOR_UPDATE_1_IMPLEMENTATION_REPORT.md)
- [Major Update 2 implementation report](audit/MAJOR_UPDATE_2_IMPLEMENTATION_REPORT.md)
- [Earlier full system audit](audit/SKILLPILOT_FULL_SYSTEM_AUDIT.md)
- [Legacy v2 documentation archive](archive/legacy_v2/README.md)

Historical reports are preserved as contemporaneous records. Their test counts, architecture assertions and completion claims must not be assumed current without source/runtime verification.
