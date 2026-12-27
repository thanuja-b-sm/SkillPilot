-- V21__recommendation_versioning_and_intelligence_history.sql
-- SkillPilot V3 Phase 5: Recommendation Versioning & Intelligence History

-- 1. Career Dataset Versions
CREATE TABLE career_dataset_versions (
    id VARCHAR(50) NOT NULL PRIMARY KEY,
    version VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    career_count INT NOT NULL,
    description TEXT,
    published_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Seed Initial Golden Dataset Version
INSERT INTO career_dataset_versions (id, version, name, status, career_count, description, published_at, created_at)
VALUES (
    'golden-2026.10',
    'golden-2026.10',
    'SkillPilot Golden 12-Career Dataset',
    'ACTIVE',
    12,
    'Authoritative golden dataset containing 12 careers with relational orientation expectations, education field relevance mappings, and transferable roles established in Phase 4.',
    '2026-10-06 00:00:00',
    CURRENT_TIMESTAMP
);

-- 2. Algorithm Versions
CREATE TABLE algorithm_versions (
    id VARCHAR(50) NOT NULL PRIMARY KEY,
    version VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    description TEXT,
    released_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Seed Authoritative Algorithm Version v5.0 and Legacy v4.0
INSERT INTO algorithm_versions (id, version, name, status, description, released_at, created_at)
VALUES (
    'v5.0',
    'Deterministic Algorithm v5.0',
    'Multi-Dimensional Evidence-Aware Matching Engine v5.0',
    'ACTIVE',
    'Authoritative multi-dimensional career matching engine evaluating skills, interests, education, experience, work orientation, and evidence coverage.',
    '2026-10-06 00:00:00',
    CURRENT_TIMESTAMP
);

INSERT INTO algorithm_versions (id, version, name, status, description, released_at, created_at)
VALUES (
    'v4.0',
    'Deterministic Algorithm v4.0',
    'Legacy Two-Dimensional Matching Engine v4.0',
    'DEPRECATED',
    'Legacy 70/30 skill and interest formula with arbitrary bonus points.',
    '2026-09-01 00:00:00',
    CURRENT_TIMESTAMP
);

-- 3. Recommendation Runs (Immutable History Unit)
CREATE TABLE recommendation_runs (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    algorithm_version VARCHAR(50) NOT NULL,
    dataset_version VARCHAR(50) NOT NULL,
    config_snapshot LONGTEXT NOT NULL,
    evidence_snapshot LONGTEXT NOT NULL,
    requirements_snapshot LONGTEXT NOT NULL,
    input_fingerprint VARCHAR(64) NOT NULL,
    run_trigger VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL,
    result_count INT NOT NULL DEFAULT 0,
    top_career_id VARCHAR(100),
    top_career_title VARCHAR(100),
    top_fit_score INT,
    top_confidence VARCHAR(50),
    change_type VARCHAR(50),
    changed_dimensions TEXT,
    generated_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_runs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_rec_runs_user_status ON recommendation_runs (user_id, status);
CREATE INDEX idx_rec_runs_user_generated ON recommendation_runs (user_id, generated_at DESC);
CREATE INDEX idx_rec_runs_user_fingerprint ON recommendation_runs (user_id, input_fingerprint);

-- 4. Recommendation Results (Immutable Child Records per Run)
CREATE TABLE recommendation_results (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    run_id VARCHAR(36) NOT NULL,
    career_id VARCHAR(100) NOT NULL,
    career_title VARCHAR(100) NOT NULL,
    rank_position INT NOT NULL,
    fit_score INT NOT NULL,
    fit_label VARCHAR(50) NOT NULL,
    confidence VARCHAR(50) NOT NULL,
    confidence_label VARCHAR(50) NOT NULL,
    recommendation_level VARCHAR(50) NOT NULL,
    dimension_scores TEXT,
    dimension_explanations TEXT,
    confidence_reasons TEXT,
    key_strengths TEXT,
    key_gaps TEXT,
    fit_reason TEXT NOT NULL,
    evidence_coverage DOUBLE NOT NULL,
    skill_coverage DOUBLE NOT NULL,
    assessed_skills_count INT NOT NULL,
    total_required_skills_count INT NOT NULL,
    is_excluded BOOLEAN NOT NULL DEFAULT FALSE,
    user_preference VARCHAR(50),
    algorithm_version VARCHAR(50) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_results_run FOREIGN KEY (run_id) REFERENCES recommendation_runs(id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_results_career FOREIGN KEY (career_id) REFERENCES careers(id)
);

CREATE INDEX idx_rec_res_run_rank ON recommendation_results (run_id, rank_position);
CREATE INDEX idx_rec_res_run_career ON recommendation_results (run_id, career_id);

-- 5. Link CareerMatchResult to RecommendationRun (Optional for backwards-compatible projection)
ALTER TABLE career_match_results ADD COLUMN run_id VARCHAR(36) NULL;
ALTER TABLE career_match_results ADD CONSTRAINT fk_cmr_run FOREIGN KEY (run_id) REFERENCES recommendation_runs(id) ON DELETE SET NULL;
