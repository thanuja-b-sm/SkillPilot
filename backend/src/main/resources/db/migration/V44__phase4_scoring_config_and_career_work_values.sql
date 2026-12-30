-- Phase 4 Stage 4.A: Versioned scoring configurations and optional career work-value profiles.
-- Additive migration; V1-V43 remain untouched.

CREATE TABLE phase4_scoring_configurations (
    id                                  VARCHAR(64)    NOT NULL,
    config_version                      VARCHAR(64)    NOT NULL,
    suitability_version                 VARCHAR(64)    NOT NULL,
    readiness_version                   VARCHAR(64)    NOT NULL,
    academic_alias_version              VARCHAR(64)    NOT NULL,
    riasec_weight                       DECIMAL(5,3)   NOT NULL,
    work_values_weight                  DECIMAL(5,3)   NOT NULL,
    academic_weight                     DECIMAL(5,3)   NOT NULL,
    riasec_weight_floor                 DECIMAL(5,2)   NOT NULL DEFAULT 20.00,
    elevation_warning_spread_threshold  DECIMAL(5,2)   NOT NULL DEFAULT 10.00,
    essential_skill_multiplier          DECIMAL(4,2)   NOT NULL DEFAULT 1.50,
    status                              VARCHAR(24)    NOT NULL DEFAULT 'DRAFT',
    is_active                           BOOLEAN        NOT NULL DEFAULT FALSE,
    published_by                        VARCHAR(64)    NULL,
    published_at                        TIMESTAMP      NULL,
    rationale                           TEXT           NULL,
    active_config_guard                 VARCHAR(32)    GENERATED ALWAYS AS (
        CASE WHEN is_active = TRUE THEN 'SINGLE_ACTIVE_CONFIG' ELSE NULL END
    ),
    created_at                          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_p4_cfg_version UNIQUE (config_version),
    CONSTRAINT uq_p4_cfg_single_active UNIQUE (active_config_guard)
);

-- Seed approved initial Phase 4 configuration (weights sum strictly to 1.000)
INSERT INTO phase4_scoring_configurations (
    id, config_version, suitability_version, readiness_version, academic_alias_version,
    riasec_weight, work_values_weight, academic_weight,
    riasec_weight_floor, elevation_warning_spread_threshold, essential_skill_multiplier,
    status, is_active, published_by, published_at, rationale
) VALUES (
    'p4cfg-v1-0', 'phase4-v1.0', 'suitability-v1', 'readiness-v1', 'academic-aliases-v1.0',
    0.550, 0.200, 0.250,
    20.00, 10.00, 1.50,
    'ACTIVE', TRUE, 'SYSTEM_SEED', CURRENT_TIMESTAMP,
    'Owner-approved Phase 4 Stage 4.0 initial deterministic scoring configuration.'
);

-- Optional curated career work-value reference table (intentionally empty until credible mappings exist)
CREATE TABLE career_work_value_profiles (
    id              VARCHAR(64)   NOT NULL,
    career_id       VARCHAR(64)   NOT NULL,
    value_code      VARCHAR(32)   NOT NULL,
    target_score    DECIMAL(5,2)  NOT NULL,
    review_status   VARCHAR(32)   NOT NULL DEFAULT 'PENDING_REVIEW',
    source_note     VARCHAR(500)  NULL,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_cwvp_career_value UNIQUE (career_id, value_code),
    CONSTRAINT fk_cwvp_career FOREIGN KEY (career_id) REFERENCES careers(id),
    CONSTRAINT chk_cwvp_target_range CHECK (target_score >= 0.00 AND target_score <= 100.00)
);
