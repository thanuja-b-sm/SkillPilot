-- =============================================================================
-- V49: Phase 7.1 — Roadmap Phase 4 Lineage, Versioning & Metadata Provenance
-- =============================================================================
-- Strictly additive, backward-compatible migration on top of V48.
-- Verified live MySQL 8.0.42 types (Stage 7.0 INFORMATION_SCHEMA audit):
--   phase4_guidance_evaluations.id                    VARCHAR(64)
--   phase4_guidance_evaluations.input_snapshot_sha256 CHAR(64)
--   careers.id                                        VARCHAR(64)
--   skills.id                                         VARCHAR(64)
--   roadmaps.id                                       VARCHAR(36)
--   roadmaps.user_id                                  VARCHAR(36)
--   roadmaps.target_career_id                         VARCHAR(50) -> widened to VARCHAR(64)
--
-- NO data rows are inserted, updated, or deleted.
-- Existing V5 roadmaps remain valid with NULL Phase 4 lineage.
-- The 10 V46 canonical skills intentionally remain without fabricated
-- skill_learning_profiles rows (explicit PROVISIONAL_FALLBACK in Stage 7.2).
-- Uses separate ALTER TABLE statements for H2 2.2.224 (MODE=MySQL) & MySQL 8.0.42 compatibility.

-- 1. ROADMAP PHASE 4 LINEAGE, CAPACITY BUFFER & VERSIONING
ALTER TABLE roadmaps
    ADD COLUMN source_evaluation_id VARCHAR(64) NULL;

ALTER TABLE roadmaps
    ADD COLUMN source_snapshot_sha256 CHAR(64) NULL;

ALTER TABLE roadmaps
    ADD COLUMN source_config_version VARCHAR(64) NULL;

ALTER TABLE roadmaps
    ADD COLUMN capacity_buffer_ratio DECIMAL(4,2) NOT NULL DEFAULT 0.85;

ALTER TABLE roadmaps
    ADD COLUMN version_number INT NOT NULL DEFAULT 1;

ALTER TABLE roadmaps
    ADD COLUMN supersedes_roadmap_id VARCHAR(36) NULL;

ALTER TABLE roadmaps
    ADD CONSTRAINT fk_roadmaps_source_eval
        FOREIGN KEY (source_evaluation_id) REFERENCES phase4_guidance_evaluations(id)
        ON DELETE SET NULL;

ALTER TABLE roadmaps
    ADD CONSTRAINT fk_roadmaps_supersedes
        FOREIGN KEY (supersedes_roadmap_id) REFERENCES roadmaps(id)
        ON DELETE SET NULL;

CREATE INDEX idx_roadmaps_source_eval ON roadmaps (source_evaluation_id);

-- 2. WIDEN roadmaps.target_career_id VARCHAR(50) -> VARCHAR(64) TO MATCH careers.id
ALTER TABLE roadmaps
    DROP FOREIGN KEY fk_roadmaps_career;

ALTER TABLE roadmaps
    MODIFY COLUMN target_career_id VARCHAR(64) NOT NULL;

ALTER TABLE roadmaps
    ADD CONSTRAINT fk_roadmaps_career
        FOREIGN KEY (target_career_id) REFERENCES careers(id)
        ON DELETE CASCADE;

-- 3. SKILL LEARNING PROFILE PROVENANCE & CONFIDENCE (NO FABRICATED ROWS)
-- Supported provenance values: CURATED_V17, SME_REVIEWED, PROVISIONAL_DEFAULT
-- Supported confidence values: HIGH, MEDIUM, LOW, PROVISIONAL
ALTER TABLE skill_learning_profiles
    ADD COLUMN provenance VARCHAR(32) NOT NULL DEFAULT 'CURATED_V17';

ALTER TABLE skill_learning_profiles
    ADD COLUMN confidence VARCHAR(20) NOT NULL DEFAULT 'MEDIUM';

-- 4. ROADMAP TASK TRACEABILITY (NULLABLE FOR HISTORICAL TASKS)
ALTER TABLE roadmap_tasks
    ADD COLUMN source_requirement_skill_id VARCHAR(64) NULL;

ALTER TABLE roadmap_tasks
    ADD COLUMN learning_outcome VARCHAR(500) NULL;

ALTER TABLE roadmap_tasks
    ADD COLUMN effort_provenance VARCHAR(32) NULL;

ALTER TABLE roadmap_tasks
    ADD CONSTRAINT fk_tasks_source_req_skill
        FOREIGN KEY (source_requirement_skill_id) REFERENCES skills(id)
        ON DELETE SET NULL;

CREATE INDEX idx_tasks_source_req_skill ON roadmap_tasks (source_requirement_skill_id);
