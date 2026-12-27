# Database Schema & Flyway Migrations (`V1–V36`)

Last verified: **2026-12-27** against `backend/src/main/resources/db/migration/` and JPA entities.

---

## 1. Migration Overview

SkillPilot uses **MySQL 8+** in development/E2E/production (`spring.jpa.hibernate.ddl-auto: validate`) and **H2** (MySQL compatibility mode) in unit tests. Flyway runs automatically on startup (`baseline-on-migrate: false`, `validate-on-migrate: true`).

| Range | Purpose |
|---|---|
| `V1–V9` | Initial schema, seeded master data, scoring version, roadmap tracking, password reset codes |
| `V10–V17` | Legacy table cleanup, email verification, skill categories, golden dataset reset, roadmap rebuild *(guarded by fail-closed preflight for unsafe populated upgrades)* |
| `V18–V25` | Roadmap capacity, career evidence foundation, V5 metadata, recommendation versioning, adaptive roadmap v5, learning resources, admin governance |
| `V26–V31` | Career market intelligence (includes historical synthetic `V26` observations), AI telemetry, product analytics, widened ops/match columns |
| `V32–V33` | Backup manifest/restore verification, truthful source status & backup version |
| `V34` | Phase 1 data trust: `careers.demo_scope`, `V26` fixture quarantine (`DEVELOPMENT_FIXTURE`), crosswalk `review_status` & `mapping_rationale`, BLS active / DCS deferred / legacy retired |
| `V35` | DB-backed `question_option_orientations` (59 rows across 48 options) |
| `V36` | Phase 3 career crosswalk reconstruction: superseded erroneous V26 codes, preserved retired `ESCO` rows as `HISTORICAL_RETIRED_PROVIDER`, added verified/provisional O*NET 31.1 & BLS SOC mappings |

> **Rule:** Never edit an already-applied migration (`V1–V36`). Always add a new sequential file (`V37__...sql`).

---

## 2. Core Table Groups

| Domain | Tables |
|---|---|
| **Identity & Profile** | `users`, `user_skills`, `user_career_interests`, `user_interest_domains`, `email_verifications`, `password_reset_codes` |
| **Catalog & Taxonomy** | `careers`, `career_typical_roles`, `career_prerequisites`, `career_aliases`, `career_external_mappings`, `career_skill_requirements`, `career_orientation_profiles`, `career_education_profiles`, `career_transferable_roles`, `skills`, `skill_categories`, `skill_external_mappings`, `skill_learning_profiles`, `skill_prerequisites` |
| **Assessment & Matching** | `questions`, `question_options`, `question_option_orientations`, `question_skill_mappings`, `user_question_answers`, `matching_configurations`, `algorithm_versions`, `career_match_results`, `recommendation_runs`, `recommendation_results`, `saved_careers`, `user_target_careers` |
| **Market Intelligence** | `market_source_metadata`, `market_observations`, `market_skill_demands` |
| **Ingestion & Versioning** | `data_ingestion_runs`, `staged_career_records`, `career_dataset_versions` |
| **Roadmap & Resources** | `roadmaps`, `roadmap_phases`, `roadmap_milestones`, `roadmap_tasks`, `roadmap_activity`, `learning_resources`, `learning_resource_skills`, `roadmap_task_resources`, `user_resource_interactions` |
| **Operations & Support** | `admin_audit_logs`, `database_backups`, `system_configs`, `system_error_events`, `system_maintenance_state`, `support_tickets`, `support_ticket_messages`, `ai_generation_logs`, `product_events` |

---

## 3. Data Classification & Isolation

- **`market_observations.data_classification`:**
  - `OFFICIAL_RELEASE` — imported from official BLS release files (served to students).
  - `DEVELOPMENT_FIXTURE` — quarantined synthetic `V26` rows (excluded from live official views).
- **Allowed E2E test schemas:** `application-e2e.yml` allows only `skillpilot_e2e` and `skillpilot_test` (`skillpilot.testing.allowed-databases`). `CrossJourneyValidationIntegrationTest` enforces this catalog check before running any query.
- **Safety preflight:** `FlywayMigrationSafetyConfiguration` inspects the target schema before Flyway executes and refuses unsafe populated legacy upgrades.

See [Safe Database Upgrade Guide](../setup/SAFE_DATABASE_UPGRADE_GUIDE.md) and [Backup and Restore Guide](../setup/BACKUP_AND_RESTORE_GUIDE.md) for operational procedures.
