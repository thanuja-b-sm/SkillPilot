-- Phase 3 Stage 3.A: Progressive Assessment & Interest Profiling Schema (Additive V41)
-- Preserves V1-V40, legacy questionnaire, user_skills, V5 matching, and Roadmap tables untouched.

ALTER TABLE users ADD COLUMN academic_year INT NULL;
ALTER TABLE users ADD COLUMN assessment_consent_at DATETIME NULL;

CREATE TABLE pg_assessment_versions (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    version_code VARCHAR(64) NOT NULL,
    title VARCHAR(150) NOT NULL,
    instrument_status VARCHAR(24) NOT NULL,
    is_exploratory BOOLEAN NOT NULL DEFAULT TRUE,
    disclaimer_text TEXT NOT NULL,
    published_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_pg_ver_code UNIQUE (version_code)
);

CREATE TABLE pg_assessment_items (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    version_id VARCHAR(64) NOT NULL,
    item_code VARCHAR(64) NOT NULL,
    level VARCHAR(16) NOT NULL,
    construct_domain VARCHAR(32) NOT NULL,
    dimension_code VARCHAR(24) NOT NULL,
    prompt_text TEXT NOT NULL,
    response_format VARCHAR(24) NOT NULL,
    scoring_direction VARCHAR(16) NOT NULL DEFAULT 'POSITIVE',
    reverse_scored BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_pg_item_ver_code UNIQUE (version_id, item_code),
    CONSTRAINT fk_pg_item_ver FOREIGN KEY (version_id) REFERENCES pg_assessment_versions(id)
);
CREATE INDEX idx_pg_items_ver_level ON pg_assessment_items (version_id, level, display_order);

CREATE TABLE pg_assessment_options (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    item_id VARCHAR(64) NOT NULL,
    option_code VARCHAR(32) NOT NULL,
    label VARCHAR(150) NOT NULL,
    numeric_value INT NOT NULL,
    dimension_weights_json TEXT NULL,
    display_order INT NOT NULL,
    CONSTRAINT uq_pg_opt_item_code UNIQUE (item_id, option_code),
    CONSTRAINT fk_pg_opt_item FOREIGN KEY (item_id) REFERENCES pg_assessment_items(id)
);

CREATE TABLE pg_adaptive_rules (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    version_id VARCHAR(64) NOT NULL,
    rule_code VARCHAR(64) NOT NULL,
    priority INT NOT NULL,
    trigger_type VARCHAR(32) NOT NULL,
    condition_json TEXT NOT NULL,
    description TEXT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_pg_rule_ver_code UNIQUE (version_id, rule_code),
    CONSTRAINT fk_pg_rule_ver FOREIGN KEY (version_id) REFERENCES pg_assessment_versions(id)
);
CREATE INDEX idx_pg_rules_ver_prio ON pg_adaptive_rules (version_id, is_active, priority);

CREATE TABLE pg_assessment_sessions (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    version_id VARCHAR(64) NOT NULL,
    level VARCHAR(16) NOT NULL,
    parent_session_id VARCHAR(64) NULL,
    status VARCHAR(24) NOT NULL,
    assigned_item_codes_json TEXT NOT NULL,
    triggered_rule_codes_json TEXT NULL,
    answered_count INT NOT NULL DEFAULT 0,
    total_assigned_count INT NOT NULL,
    idempotency_key VARCHAR(64) NULL,
    started_at DATETIME NOT NULL,
    last_activity_at DATETIME NOT NULL,
    completed_at DATETIME NULL,
    CONSTRAINT uq_pg_sess_user_idem UNIQUE (user_id, idempotency_key),
    CONSTRAINT fk_pg_sess_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_pg_sess_ver FOREIGN KEY (version_id) REFERENCES pg_assessment_versions(id),
    CONSTRAINT fk_pg_sess_parent FOREIGN KEY (parent_session_id) REFERENCES pg_assessment_sessions(id)
);
CREATE INDEX idx_pg_sess_user_level_status ON pg_assessment_sessions (user_id, level, status);

CREATE TABLE pg_assessment_responses (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL,
    item_id VARCHAR(64) NOT NULL,
    option_id VARCHAR(64) NOT NULL,
    numeric_value INT NOT NULL,
    answered_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT uq_pg_resp_sess_item UNIQUE (session_id, item_id),
    CONSTRAINT fk_pg_resp_sess FOREIGN KEY (session_id) REFERENCES pg_assessment_sessions(id),
    CONSTRAINT fk_pg_resp_item FOREIGN KEY (item_id) REFERENCES pg_assessment_items(id),
    CONSTRAINT fk_pg_resp_opt FOREIGN KEY (option_id) REFERENCES pg_assessment_options(id)
);

CREATE TABLE student_interest_profiles (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    session_id VARCHAR(64) NOT NULL,
    version_id VARCHAR(64) NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    is_exploratory BOOLEAN NOT NULL DEFAULT TRUE,
    r_score DECIMAL(5,2) NULL,
    i_score DECIMAL(5,2) NULL,
    a_score DECIMAL(5,2) NULL,
    s_score DECIMAL(5,2) NULL,
    e_score DECIMAL(5,2) NULL,
    c_score DECIMAL(5,2) NULL,
    dimension_coverage_json TEXT NOT NULL,
    work_values_json TEXT NULL,
    overall_coverage_pct DECIMAL(5,2) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sip_session UNIQUE (session_id),
    CONSTRAINT fk_sip_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_sip_sess FOREIGN KEY (session_id) REFERENCES pg_assessment_sessions(id),
    CONSTRAINT fk_sip_ver FOREIGN KEY (version_id) REFERENCES pg_assessment_versions(id)
);
CREATE INDEX idx_sip_user_current ON student_interest_profiles (user_id, is_current);
