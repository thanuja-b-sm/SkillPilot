-- Phase 4 Stage 4.A: Immutable historical guidance evaluations with full input snapshot replay.
-- Additive migration; V1-V43 remain untouched.

CREATE TABLE phase4_guidance_evaluations (
    id                                      VARCHAR(64)   NOT NULL,
    user_id                                 VARCHAR(64)   NOT NULL,
    career_id                               VARCHAR(64)   NOT NULL,
    config_version                          VARCHAR(64)   NOT NULL,
    suitability_version                     VARCHAR(64)   NOT NULL,
    readiness_version                       VARCHAR(64)   NOT NULL,
    academic_alias_version                  VARCHAR(64)   NOT NULL,
    interest_profile_id                     VARCHAR(64)   NULL,
    career_riasec_profile_id                VARCHAR(64)   NULL,
    career_riasec_source_scale              VARCHAR(32)   NULL,
    okb_publication_id                      VARCHAR(64)   NULL,
    career_work_values_version              VARCHAR(64)   NULL,
    career_requirements_snapshot_sha256     CHAR(64)      NOT NULL,
    input_snapshot_json                     LONGTEXT      NOT NULL,
    input_snapshot_sha256                   CHAR(64)      NOT NULL,
    suitability_score                       DECIMAL(5,2)  NULL,
    suitability_coverage_pct                DECIMAL(5,2)  NOT NULL,
    suitability_confidence                  VARCHAR(32)   NOT NULL,
    readiness_score                         DECIMAL(5,2)  NULL,
    conservative_fulfillment_score          DECIMAL(5,2)  NULL,
    readiness_band                          VARCHAR(32)   NOT NULL,
    skill_coverage_pct                      DECIMAL(5,2)  NULL,
    verification_rate_pct                   DECIMAL(5,2)  NULL,
    any_verified_rate_pct                   DECIMAL(5,2)  NULL,
    detail_json                             LONGTEXT      NOT NULL,
    is_current                              BOOLEAN       NOT NULL DEFAULT TRUE,
    active_current_key                      VARCHAR(130)  GENERATED ALWAYS AS (
        CASE WHEN is_current = TRUE THEN CONCAT(user_id, ':', career_id) ELSE NULL END
    ),
    created_at                              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_p4_eval_active UNIQUE (active_current_key),
    CONSTRAINT fk_p4_eval_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_p4_eval_career FOREIGN KEY (career_id) REFERENCES careers(id),
    CONSTRAINT fk_p4_eval_interest_prof FOREIGN KEY (interest_profile_id) REFERENCES student_interest_profiles(id),
    CONSTRAINT fk_p4_eval_career_riasec FOREIGN KEY (career_riasec_profile_id) REFERENCES career_riasec_profiles(id),
    CONSTRAINT fk_p4_eval_okb_pub FOREIGN KEY (okb_publication_id) REFERENCES okb_career_publications(id)
);

CREATE INDEX idx_p4_eval_user_current ON phase4_guidance_evaluations (user_id, is_current);
CREATE INDEX idx_p4_eval_user_career_created ON phase4_guidance_evaluations (user_id, career_id, created_at);
