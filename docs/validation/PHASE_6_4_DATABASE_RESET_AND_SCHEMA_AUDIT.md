# SkillPilot — Phase 6.4 Database Reset Assessment & V47 Schema Audit

**Status:** AUDIT & PLANNING ONLY — ZERO RESET, ZERO MIGRATION, ZERO DB CHANGES EXECUTED.
**Branch:** `feat/career-guidance-redesign` @ `18ae6d8`
**Live Schema Baseline:** MySQL `8.0.42`, Flyway `V1–V46`, active dataset `golden-2026.11`, config `phase4-v1.0`.
**Pre-Production Context:** SkillPilot has no production student records requiring preservation. A clean student-data reset is explicitly permitted by the owner (subject to independent backup + explicit approval before execution).

---

## 1. Verified Schema Findings (`V1`, `V45`, `V46`)

| Table / Column | Actual SQL Type (Verified) | Constraint / Index | Source Migration |
| --- | --- | --- | --- |
| `users.id` | `VARCHAR(36) NOT NULL` | `PRIMARY KEY` | `V1__initial_schema.sql:19` |
| `careers.id` | `VARCHAR(64) NOT NULL` | `PRIMARY KEY` | `V1__initial_schema.sql` / referenced in `V45` |
| `user_target_careers.id` | `VARCHAR(36) NOT NULL` | `PRIMARY KEY` | `V1__initial_schema.sql:160` |
| `user_target_careers.user_id` | `VARCHAR(36) NOT NULL` | `UNIQUE`, `FK → users(id) ON DELETE CASCADE` | `V1__initial_schema.sql:161,165` |
| `user_target_careers.career_id` | `VARCHAR(64) NOT NULL` | `FK → careers(id) ON DELETE CASCADE` | `V1__initial_schema.sql:162,166` |
| `user_target_careers.selected_at` | `TIMESTAMP NOT NULL` | `DEFAULT CURRENT_TIMESTAMP` | `V1__initial_schema.sql:163` |
| `phase4_guidance_evaluations.id` | `VARCHAR(64) NOT NULL` | `PRIMARY KEY` | `V45__phase4_guidance_evaluations.sql:5` |
| `phase4_guidance_evaluations.active_current_key` | `VARCHAR(130)` (generated) | `UNIQUE (uq_p4_eval_active)` | `V45__phase4_guidance_evaluations.sql:31-35` |
| `phase4_guidance_evaluations.created_at` | `TIMESTAMP NOT NULL` | `DEFAULT CURRENT_TIMESTAMP` | `V45__phase4_guidance_evaluations.sql:33` |

> **Schema Alignment Correction (Phase 6.2 → Phase 6.4):** Earlier draft prose used `DATETIME(6)`. Actual `V1` and `V45` use **`TIMESTAMP`**, and `users.id` / `user_target_careers.id` use **`VARCHAR(36)`** (while `careers.id` and `phase4_guidance_evaluations.id` use **`VARCHAR(64)`**). `V47` below uses the exact verified types.

---

## 2. Revised `V47` Decision & Minimal Additive DDL

**Decision: YES — `V47__authoritative_target_provenance_and_history.sql` is justified**, solely to support provenance and genuine future target-change history under the new architecture (NOT to migrate legacy V5 targets).

```sql
ALTER TABLE user_target_careers
    ADD COLUMN selection_source VARCHAR(32) NOT NULL DEFAULT 'MANUAL_CATALOGUE',
    ADD COLUMN source_evaluation_id VARCHAR(64) NULL,
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    ADD CONSTRAINT fk_utc_source_eval
        FOREIGN KEY (source_evaluation_id) REFERENCES phase4_guidance_evaluations(id)
        ON DELETE SET NULL;

CREATE TABLE user_target_career_history (
    id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    career_id VARCHAR(64) NOT NULL,
    selection_source VARCHAR(32) NOT NULL,
    source_evaluation_id VARCHAR(64) NULL,
    selected_at TIMESTAMP NOT NULL,
    replaced_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_utch_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_utch_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE,
    CONSTRAINT fk_utch_source_eval FOREIGN KEY (source_evaluation_id) REFERENCES phase4_guidance_evaluations(id) ON DELETE SET NULL
);

CREATE INDEX idx_utch_user_selected ON user_target_career_history (user_id, selected_at);
```

- **Note on H2 compatibility:** Use `CURRENT_TIMESTAMP` (MySQL 8 + H2 `MODE=MySQL` compatible) and verify `ON UPDATE CURRENT_TIMESTAMP` in `H2` test before committing.
- **Rollback limitation:** Flyway Community does not auto-undo DDL. Rollback requires restoring the pre-`V47` backup from `local-data/backups/` or executing a manual reverse migration if empty.
- **`FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION`:** Update `"46"` → `"47"`.

---

## 3. Complete Database Table Classification & Reset Assessment

### Category A — Reference & System Data (**MUST PRESERVE**)
Never truncate or clear:
- **Catalogue & Requirements:** `careers`, `career_typical_roles`, `career_prerequisites`, `career_skill_requirements`, `career_orientation_profiles`, `career_education_profiles`, `career_transferable_roles`, `career_aliases`, `skills`, `skill_categories`, `skill_prerequisites`, `skill_learning_profiles`, `learning_resources`, `learning_resource_skills`
- **Market / OKB / Curation Sources:** `career_dataset_versions`, `algorithm_versions`, `matching_configurations`, `career_external_mappings`, `skill_external_mappings`, `data_ingestion_runs`, `staged_career_records`, `market_observations`, `market_skill_demands`, `market_source_metadata`, `okb_dataset_releases`, `okb_raw_source_records`, `okb_source_occupations`, `okb_source_concepts`, `okb_source_occ_concept_rels`, `okb_source_concept_rels`, `okb_source_riasec_profiles`, `okb_occupation_mappings`, `okb_skill_mappings`, `career_riasec_profiles`, `okb_career_publications`, `okb_curation_audit_events`, `staged_skill_proposals`, `staged_career_skill_requirements`
- **Phase 4 Scoring & Governance:** `phase4_scoring_configurations`, `career_work_value_profiles`
- **System & Admin Ops:** `flyway_schema_history`, `system_configs`, `system_maintenance_state`, `database_backups`, `admin_audit_logs`, `system_error_events`, `users` *(rows where `role = 'admin'` / `'ADMIN'` MUST be preserved)*
- **Legacy Question Bank Metadata (retain schema, read-only):** `questions`, `question_options`, `question_skill_mappings`, `question_option_orientations`, `roadmap_templates`, `roadmap_phase_templates`, `roadmap_phase_goals`

### Category B — Phase 3 & Phase 4 Architecture (**PRESERVE STRUCTURE & SEEDED BANKS**)
- **Seeded Assessment Instrument (Preserve rows):** `pg_assessment_versions`, `pg_assessment_items`, `pg_assessment_options`, `pg_adaptive_rules`
- **Student Assessment/Evidence/Evaluation Tables (Schema preserved; rows cleared in optional reset):**
  - `student_skill_evidence_audit` → `student_skill_evidence`
  - `phase4_guidance_evaluations`
  - `pg_assessment_responses` → `pg_assessment_sessions` → `student_interest_profiles`

### Category C — Existing Student / User Data (**SAFE TO RESET IN CLEAN REBUILD**)
Exact child-to-parent deletion order (respecting FKs, preserving `role = 'admin'` / `'ADMIN'` in `users`):

1. **Roadmap children:** `roadmap_task_resources`, `roadmap_activity`, `roadmap_tasks`, `roadmap_milestones`, `roadmap_phases`, `roadmaps`, `user_roadmap_milestones`, `user_roadmaps`
2. **Phase 4 & target children:** `user_target_career_history` *(post-V47)*, `user_target_careers`, `phase4_guidance_evaluations`
3. **Phase 3 children:** `student_skill_evidence_audit`, `student_skill_evidence`, `pg_assessment_responses`, `pg_assessment_sessions`, `student_interest_profiles`
4. **Legacy V5 & interest/skill children:** `recommendation_results`, `recommendation_runs`, `career_match_results`, `user_question_answers`, `user_career_interests`, `user_interest_domains`, `user_skills`, `saved_careers`, `user_resource_interactions`
5. **Ancillary student rows:** `support_ticket_messages`, `support_tickets`, `ai_generation_logs`, `product_events`, `email_verifications`, `password_reset_codes`
6. **Student accounts (optional):** `DELETE FROM users WHERE LOWER(role) <> 'admin';`

### Post-Reset Verification Steps
1. Verify admin login still works.
2. Verify `careers` = `28` active, `skills` = `48`, `career_skill_requirements` = `179`, `career_riasec_profiles` = `21` approved, `phase4_scoring_configurations` = `phase4-v1.0` active.
3. Verify `pg_assessment_versions` / `pg_assessment_items` / `pg_assessment_options` / `pg_adaptive_rules` remain populated.
4. Register one clean test student and walk `Profile → Assessment → Evidence → Guidance → Target → Gap Analysis`.

**Execution Gate:** Reset is **NOT** executed in Phase 6.4. Requires (1) fresh `mysqldump` backup to `local-data/backups/` and (2) explicit owner approval.
