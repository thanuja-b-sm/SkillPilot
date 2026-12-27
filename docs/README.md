# SkillPilot Documentation Index

Last updated: **2026-12-27** (baseline: `develop` at `08eaa85`, Flyway `V1–V36`).

> **Source of truth:** Current runtime behavior is defined by the source code, Flyway migrations, configuration, and tests. Historical audit reports under `docs/audit/` and `docs/archive/legacy_v2/` are preserved as contemporaneous evidence — do **not** treat older counts or architecture statements as current without verifying against source.

---

## Recommended Reading Order (New Developers)

1. [Root README](../README.md) — overview, stack, quick start, and test commands.
2. [Local Setup & Testing](development/LOCAL_SETUP_AND_TESTING.md) — verified clone-and-run guide (Windows PowerShell), test profiles, and troubleshooting.
3. [System Architecture](architecture/SYSTEM_ARCHITECTURE.md) — modular monolith structure and runtime boundaries.
4. [Career Matching & Assessment Logic](logic/CAREER_MATCHING_AND_ASSESSMENT.md) — V5 weights, DB-backed orientations, publishing invariants, and roadmap behavior.
5. [Database Schema & Migrations](database/SCHEMA_AND_MIGRATIONS.md) — Flyway `V1–V36`, key tables, and data classification.
6. [API & Authentication Overview](api/API_AND_AUTH_OVERVIEW.md) — `SecurityConfig`, JWT/RBAC, and endpoint groups.
7. [O*NET & BLS Data Pipeline Guide](data-pipeline/ONET_AND_BLS_PIPELINE.md) — deterministic extraction, staging, review, publishing, and US-only market semantics.
8. [Security & Secrets](security/SECURITY_AND_SECRETS.md) — credential hygiene, backup safety, and deployment checklist.

---

## Current System Documentation

### Architecture
- [System Architecture](architecture/SYSTEM_ARCHITECTURE.md)
- [Assessment and Matching Architecture](architecture/ASSESSMENT_AND_MATCHING_ARCHITECTURE.md)
- [Data Integration Architecture](architecture/DATA_INTEGRATION_ARCHITECTURE.md)
- [Data Provenance and Source Health](architecture/DATA_PROVENANCE_AND_SOURCE_HEALTH.md)
- [Database Safety and Recovery](architecture/DATABASE_SAFETY_AND_RECOVERY.md)
- [External Data Import Guide](architecture/EXTERNAL_DATA_IMPORT_GUIDE.md)

### Business Logic
- [Career Matching, Assessment, Publishing & Roadmap Logic](logic/CAREER_MATCHING_AND_ASSESSMENT.md)
- [Question Bank and Mappings](data/QUESTION_BANK_AND_MAPPING.md)

### Database
- [Schema, Entities & Flyway Migrations (V1–V36)](database/SCHEMA_AND_MIGRATIONS.md)
- [Safe Database Upgrade Guide](setup/SAFE_DATABASE_UPGRADE_GUIDE.md)
- [Backup and Restore Guide](setup/BACKUP_AND_RESTORE_GUIDE.md)

### API & Security
- [API & Authentication Overview](api/API_AND_AUTH_OVERVIEW.md)
- [Security & Secrets Guide](security/SECURITY_AND_SECRETS.md)

### Data Pipelines
- [O*NET 31.1 & BLS 2025 Data Pipeline Guide](data-pipeline/ONET_AND_BLS_PIPELINE.md)

### Development, Admin & Testing
- [Local Setup & Testing Guide](development/LOCAL_SETUP_AND_TESTING.md)
- [Admin Setup](ADMIN_SETUP.md)
- [Admin Panel Guide](admin/ADMIN_PANEL_GUIDE.md)
- [Admin Navigation Architecture](admin/ADMIN_NAVIGATION_ARCHITECTURE.md)
- [Test Environment Setup](testing/TEST_ENVIRONMENT_SETUP.md)
- [Test Accounts and Fixtures](testing/TEST_ACCOUNTS_AND_FIXTURES.md)
- [Playwright E2E Guide](testing/PLAYWRIGHT_E2E_GUIDE.md)
- [E2E Test Coverage](testing/E2E_TEST_COVERAGE.md)

---

## Historical Audit & Verification Records

These documents are preserved as historical evidence of each milestone and are **not** living specifications:

### Phase 4 — Data-to-Product & Publishing Fidelity
- [Phase 4 Final Verification Report](audit/PHASE_4_FINAL_VERIFICATION_REPORT.md)
- [Phase 4 Checkpoints A–D.1](audit/) (`PHASE_4_CHECKPOINT_A` through `PHASE_4_CHECKPOINT_D1`)

### Phase 3 — Career, Assessment & Reality Cleanup
- [Phase 3 Final Verification Report](audit/PHASE_3_FINAL_VERIFICATION_REPORT.md)
- [Phase 3 Checkpoints A–F](audit/) (`PHASE_3_CHECKPOINT_A` through `PHASE_3_CHECKPOINT_F`)

### Phase 2 — O*NET 31.1 & BLS 2025 Data Foundation
- [Phase 2 Final Verification Report](audit/PHASE_2_FINAL_VERIFICATION_REPORT.md)
- [Phase 2 Checkpoints A–E](audit/) (`PHASE_2_CHECKPOINT_A` through `PHASE_2_CHECKPOINT_E`)

### Phase 1 — Data Trust & V34/V35 Foundation
- [Phase 1 Final Verification Report](audit/PHASE_1_FINAL_VERIFICATION_REPORT.md)
- [Phase 1 Completion Report](audit/PHASE_1_COMPLETION_REPORT.md)
- [Phase 1 Baseline and Execution Report](audit/PHASE_1_BASELINE_AND_EXECUTION_REPORT.md)

### Phase 0 & Earlier Historical Records
- [Phase 0 Discovery Report](audit/PHASE_0_DISCOVERY_REPORT.md)
- [Algorithm & Business Logic Audit](audit/ALGORITHM_AND_BUSINESS_LOGIC_AUDIT.md)
- [Database & Question Bank Audit](audit/DATABASE_AND_QUESTION_BANK_AUDIT.md)
- [Student & Admin UX Audit](audit/STUDENT_AND_ADMIN_UX_AUDIT.md)
- [AI & Integration Readiness](audit/AI_AND_INTEGRATION_READINESS.md)
- [Security, Backup & Deployment Audit](audit/SECURITY_BACKUP_AND_DEPLOYMENT_AUDIT.md)
- [Major Update 1 & 2 Reports](audit/) (`MAJOR_UPDATE_1_*`, `MAJOR_UPDATE_2_*`)
- [Database Recovery Historical Guide (V1–V31 context)](DATABASE_RECOVERY.md)
- [Legacy v2 Archive](archive/legacy_v2/README.md)
