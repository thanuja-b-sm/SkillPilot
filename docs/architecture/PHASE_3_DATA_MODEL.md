# SkillPilot — Phase 3 Data Model (Additive `V41–V43`)

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline Schema:** Flyway `V1–V40` (zero modifications to `V1–V40`)
**Status:** Design specification only (no migrations created).

---

## 1. Migration Sequence Overview

All migrations are **forward-only, additive**, MySQL `8.0.42` + H2 `MODE=MySQL` compatible (ANSI SQL `CASE WHEN`, `@JdbcTypeCode(SqlTypes.VARCHAR)` on enums, zero `AFTER` clauses).

| Migration | Purpose | Tables Created / Altered |
|---|---|---|
| **`V41__progressive_assessment_schema.sql`** | Versioned instruments, sessions, responses, adaptive rules, interest profiles, consent/year fields on `users` | `ALTER users` (`academic_year`, `assessment_consent_at`); CREATE `pg_assessment_versions`, `pg_assessment_items`, `pg_assessment_options`, `pg_adaptive_rules`, `pg_assessment_sessions`, `pg_assessment_responses`, `student_interest_profiles` |
| **`V42__seed_progressive_assessment_v1.sql`** | Original exploratory SkillPilot v1 item bank (non-IP, balanced across all 6 RIASEC dimensions) | Seed `pg_assessment_versions` (`sp-discovery-v1`), Level 1 items + Level 2 adaptive follow-ups, options, and deterministic `pg_adaptive_rules` |
| **`V43__student_skill_evidence_schema.sql`** | Orthogonal Level 3 evidence & verification audit model | CREATE `student_skill_evidence`, `student_skill_evidence_audit` |

> **Isolation guarantee:** Legacy `questions`, `question_options`, `question_option_orientations`, `user_question_answers`, `user_skills`, `career_external_mappings`, and all `V37–V40` OKB tables remain **100% unchanged**.

---

## 2. Entity & Relationship Diagram

```mermaid
erDiagram
    users ||--o{ pg_assessment_sessions : starts
    pg_assessment_versions ||--o{ pg_assessment_items : contains
    pg_assessment_items ||--o{ pg_assessment_options : offers
    pg_assessment_versions ||--o{ pg_adaptive_rules : defines
    pg_assessment_versions ||--o{ pg_assessment_sessions : administered_in
    pg_assessment_sessions ||--o{ pg_assessment_responses : records
    pg_assessment_items ||--o{ pg_assessment_responses : answered_by
    pg_assessment_sessions ||--o| student_interest_profiles : produces
    users ||--o{ student_interest_profiles : owns
    users ||--o{ student_skill_evidence : submits
    skills ||--o{ student_skill_evidence : evidenced_for
    student_skill_evidence ||--o{ student_skill_evidence_audit : audited_by
```

---

## 3. Detailed Table Definitions

### 3.1 Additive `users` Columns (`V41`)
- `academic_year INT NULL` — university study year (e.g., `1..6`, optional).
- `assessment_consent_at DATETIME NULL` — explicit informed-consent timestamp recorded before first Level 1 submission.

### 3.2 `pg_assessment_versions`
- `id VARCHAR(64) PK` (e.g., `sp-discovery-v1`)
- `version_code VARCHAR(64) NOT NULL UNIQUE`
- `title VARCHAR(150) NOT NULL`
- `instrument_status VARCHAR(24) NOT NULL` — `DRAFT | PUBLISHED | RETIRED`
- `is_exploratory BOOLEAN NOT NULL DEFAULT TRUE`
- `disclaimer_text TEXT NOT NULL` — mandatory exploratory guidance disclaimer
- `published_at DATETIME NULL`, `created_at DATETIME NOT NULL`, `updated_at DATETIME NOT NULL`
- **Invariant:** Published versions are immutable; editing any item requires a new version row.

### 3.3 `pg_assessment_items`
- `id VARCHAR(64) PK`
- `version_id VARCHAR(64) NOT NULL FK → pg_assessment_versions(id)`
- `item_code VARCHAR(64) NOT NULL` (`UQ(version_id, item_code)`)
- `level VARCHAR(16) NOT NULL` — `LEVEL_1 | LEVEL_2`
- `construct_domain VARCHAR(32) NOT NULL` — `RIASEC | WORK_VALUE`
- `dimension_code VARCHAR(16) NOT NULL` — `R | I | A | S | E | C` (for `RIASEC`) or value code (e.g., `AUTONOMY`, `COLLABORATION`, `STABILITY`, `IMPACT`, `CREATIVITY`, `TECHNICAL_DEPTH`)
- `prompt_text TEXT NOT NULL` — original SkillPilot wording (zero O*NET IP items)
- `response_format VARCHAR(24) NOT NULL` — `LIKERT_5 | SINGLE_CHOICE`
- `display_order INT NOT NULL`
- `is_active BOOLEAN NOT NULL DEFAULT TRUE`

### 3.4 `pg_assessment_options`
- `id VARCHAR(64) PK`
- `item_id VARCHAR(64) NOT NULL FK → pg_assessment_items(id)`
- `option_code VARCHAR(32) NOT NULL` (`UQ(item_id, option_code)`)
- `label VARCHAR(150) NOT NULL`
- `numeric_value INT NOT NULL` — `0..4` for `LIKERT_5` (`Strongly Dislike = 0` .. `Strongly Like = 4`)
- `dimension_weights_json TEXT NULL` — optional JSON map for `SINGLE_CHOICE` items; `NULL` for pure `LIKERT_5` items (weighted directly onto parent item's `dimension_code`)
- `display_order INT NOT NULL`

### 3.5 `pg_adaptive_rules`
- `id VARCHAR(64) PK`
- `version_id VARCHAR(64) NOT NULL FK → pg_assessment_versions(id)`
- `rule_code VARCHAR(64) NOT NULL` (`UQ(version_id, rule_code)`)
- `priority INT NOT NULL` — deterministic evaluation order (`ASC`)
- `trigger_type VARCHAR(32) NOT NULL` — `TOP_DIMENSION_TIE | LOW_COVERAGE_DIMENSION | HIGH_AMBIGUITY_SPREAD`
- `condition_json TEXT NOT NULL` — structured threshold parameters (e.g., `{"spreadThreshold": 0.15, "maxDimensions": 3}`)
- `target_item_codes_json TEXT NOT NULL` — ordered JSON array of `LEVEL_2` `item_code`s to activate (never repeats already-answered `LEVEL_1` items)
- `is_active BOOLEAN NOT NULL DEFAULT TRUE`

### 3.6 `pg_assessment_sessions`
- `id VARCHAR(64) PK`
- `user_id VARCHAR(36) NOT NULL FK → users(id)`
- `version_id VARCHAR(64) NOT NULL FK → pg_assessment_versions(id)`
- `level VARCHAR(16) NOT NULL` — `LEVEL_1 | LEVEL_2`
- `parent_session_id VARCHAR(64) NULL FK → pg_assessment_sessions(id)` — links a `LEVEL_2` session to its originating `LEVEL_1` session
- `status VARCHAR(24) NOT NULL` — `IN_PROGRESS | COMPLETED | ABANDONED | SUPERSEDED`
- `assigned_item_codes_json TEXT NOT NULL` — exact deterministic item queue presented to the student (immutable once assigned!)
- `answered_count INT NOT NULL DEFAULT 0`
- `total_assigned_count INT NOT NULL`
- `idempotency_key VARCHAR(64) NULL` (`UQ(user_id, idempotency_key)`)
- `started_at DATETIME NOT NULL`, `last_activity_at DATETIME NOT NULL`, `completed_at DATETIME NULL`
- `IDX(user_id, level, status)`

### 3.7 `pg_assessment_responses`
- `id VARCHAR(64) PK`
- `session_id VARCHAR(64) NOT NULL FK → pg_assessment_sessions(id)`
- `item_id VARCHAR(64) NOT NULL FK → pg_assessment_items(id)`
- `option_id VARCHAR(64) NOT NULL FK → pg_assessment_options(id)`
- `numeric_value INT NOT NULL` — snapshot of selected option value at answer time
- `answered_at DATETIME NOT NULL`, `updated_at DATETIME NOT NULL`
- `UQ(session_id, item_id)` — guarantees exactly one latest response per item inside a session (safe upsert while `IN_PROGRESS`, frozen once `COMPLETED`)

### 3.8 `student_interest_profiles`
- `id VARCHAR(64) PK`
- `user_id VARCHAR(36) NOT NULL FK → users(id)`
- `session_id VARCHAR(64) NOT NULL UNIQUE FK → pg_assessment_sessions(id)`
- `version_id VARCHAR(64) NOT NULL FK → pg_assessment_versions(id)`
- `is_current BOOLEAN NOT NULL DEFAULT TRUE`
- `is_exploratory BOOLEAN NOT NULL DEFAULT TRUE`
- `r_score DECIMAL(5,2) NULL`, `i_score DECIMAL(5,2) NULL`, `a_score DECIMAL(5,2) NULL`, `s_score DECIMAL(5,2) NULL`, `e_score DECIMAL(5,2) NULL`, `c_score DECIMAL(5,2) NULL` — normalized `0.00–100.00` **over each dimension's answered defined scale**, `NULL` when dimension completion threshold is not met (**never coerced to `0`!**)
- `dimension_coverage_json TEXT NOT NULL` — answered/expected item counts per dimension (`{"R":{"answered":3,"total":3},"I":...}`)
- `work_values_json TEXT NULL` — normalized work-value preferences (`NULL` if omitted)
- `overall_coverage_pct DECIMAL(5,2) NOT NULL`
- `created_at DATETIME NOT NULL`
- `IDX(user_id, is_current)`

### 3.9 `student_skill_evidence` (`V43`) — Orthogonal Readiness Evidence
- `id VARCHAR(64) PK`
- `user_id VARCHAR(36) NOT NULL FK → users(id)`
- `skill_id VARCHAR(64) NOT NULL FK → skills(id)`
- `proficiency_level INT NULL` — `NULL` (`UNASSESSED`) or explicit `0..5` (**DB `CHECK` constraint `proficiency_level IS NULL OR proficiency_level BETWEEN 0 AND 5`**)
- `evidence_source VARCHAR(32) NOT NULL` — `SELF_REPORT | COURSEWORK | PRACTICAL_ASSESSMENT | PROJECT | EMPLOYMENT | CERTIFICATION` (categorical, **NOT** ordinal!)
- `verification_status VARCHAR(24) NOT NULL DEFAULT 'UNVERIFIED'` — `UNVERIFIED | PARTIALLY_VERIFIED | VERIFIED`
- `title VARCHAR(200) NOT NULL`
- `description TEXT NULL`
- `artifact_url VARCHAR(500) NULL` — optional repo/credential/portfolio link (URL-validated; no binary uploads in Phase 3)
- `issuer VARCHAR(150) NULL` — institution, employer, or credential body
- `evidence_date DATE NULL`
- `verified_by VARCHAR(64) NULL`
- `verified_at DATETIME NULL`
- `verification_rationale TEXT NULL`
- `is_archived BOOLEAN NOT NULL DEFAULT FALSE` — soft-archive preserves audit trail
- `created_at DATETIME NOT NULL`, `updated_at DATETIME NOT NULL`
- `IDX(user_id, skill_id, is_archived)`, `IDX(verification_status, is_archived)`

### 3.10 `student_skill_evidence_audit` (`V43`)
- `id VARCHAR(64) PK`
- `evidence_id VARCHAR(64) NOT NULL FK → student_skill_evidence(id)`
- `action_type VARCHAR(32) NOT NULL` — `CREATED | UPDATED | VERIFICATION_CHANGED | ARCHIVED`
- `actor_id VARCHAR(64) NOT NULL`
- `previous_status VARCHAR(24) NULL`, `new_status VARCHAR(24) NULL`
- `rationale TEXT NULL`, `created_at DATETIME NOT NULL`
- `IDX(evidence_id, created_at)`
