-- =============================================================================
-- V47: Authoritative Career Target Provenance & History
-- =============================================================================
-- Strictly additive migration. Preserves all reference data, Phase 3/4 tables,
-- and existing user_target_careers rows (defaulted to 'MANUAL_CATALOGUE').
-- Verified types from V1 (users.id VARCHAR(36), user_target_careers.id VARCHAR(36),
-- careers.id VARCHAR(64), TIMESTAMP) and V45 (phase4_guidance_evaluations.id VARCHAR(64)).
-- Uses separate ALTER TABLE statements for H2 2.2.224 (MODE=MySQL) & MySQL 8.0.42 compatibility.

ALTER TABLE user_target_careers
    ADD COLUMN selection_source VARCHAR(32) NOT NULL DEFAULT 'MANUAL_CATALOGUE';

ALTER TABLE user_target_careers
    ADD COLUMN source_evaluation_id VARCHAR(64) NULL;

ALTER TABLE user_target_careers
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE user_target_careers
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
