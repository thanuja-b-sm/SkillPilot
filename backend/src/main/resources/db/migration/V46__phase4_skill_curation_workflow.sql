-- =============================================================================
-- V46: Phase 4 Independent Skill & Career-Skill Requirement Curation Workflow
-- =============================================================================
-- Additive, non-destructive staging tables enabling independent admin review
-- of proposed canonical skill additions and career-to-skill requirements
-- BEFORE anything enters authoritative `skills` or `career_skill_requirements`.
-- Compatible with MySQL 8.0.42 and H2 2.2.224 (MODE=MySQL).

CREATE TABLE staged_skill_proposals (
    id                      VARCHAR(64)  NOT NULL,
    proposed_skill_id       VARCHAR(64)  NOT NULL,
    name                    VARCHAR(100) NOT NULL,
    category_id             VARCHAR(64)  NOT NULL,
    definition              TEXT         NOT NULL,
    related_skill_ids_json  TEXT         NULL,
    source_provider         VARCHAR(32)  NOT NULL DEFAULT 'ONET',
    source_version          VARCHAR(32)  NOT NULL DEFAULT '31.1',
    evidence_json           TEXT         NULL,
    rationale               TEXT         NULL,
    review_status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING_REVIEW',
    review_note             TEXT         NULL,
    reviewed_by             VARCHAR(100) NULL,
    reviewed_at             DATETIME     NULL,
    published_at            DATETIME     NULL,
    created_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_staged_skill_proposals PRIMARY KEY (id),
    CONSTRAINT uq_ssp_proposed_skill_id UNIQUE (proposed_skill_id),
    CONSTRAINT fk_ssp_category FOREIGN KEY (category_id) REFERENCES skill_categories (id),
    CONSTRAINT chk_ssp_review_status CHECK (review_status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_ssp_review_status ON staged_skill_proposals (review_status);

CREATE TABLE staged_career_skill_requirements (
    id                       VARCHAR(64)  NOT NULL,
    career_id                VARCHAR(64)  NOT NULL,
    staged_career_record_id  VARCHAR(36)  NULL,
    skill_id                 VARCHAR(64)  NOT NULL,
    is_new_skill_proposal    BOOLEAN      NOT NULL DEFAULT FALSE,
    proposed_required_level  INT          NOT NULL,
    proposed_is_essential    BOOLEAN      NOT NULL DEFAULT FALSE,
    source_provider          VARCHAR(32)  NOT NULL DEFAULT 'ONET',
    source_version           VARCHAR(32)  NOT NULL DEFAULT '31.1',
    evidence_json            TEXT         NULL,
    rationale                TEXT         NULL,
    review_status            VARCHAR(20)  NOT NULL DEFAULT 'PENDING_REVIEW',
    review_note              TEXT         NULL,
    reviewed_by              VARCHAR(100) NULL,
    reviewed_at              DATETIME     NULL,
    published_at             DATETIME     NULL,
    created_at               DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at               DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_staged_career_skill_reqs PRIMARY KEY (id),
    CONSTRAINT uq_scsr_career_skill UNIQUE (career_id, skill_id),
    CONSTRAINT fk_scsr_staged_career FOREIGN KEY (staged_career_record_id) REFERENCES staged_career_records (id),
    CONSTRAINT chk_scsr_level CHECK (proposed_required_level BETWEEN 1 AND 5),
    CONSTRAINT chk_scsr_review_status CHECK (review_status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_scsr_review_status ON staged_career_skill_requirements (review_status);
CREATE INDEX idx_scsr_career_id ON staged_career_skill_requirements (career_id);
CREATE INDEX idx_scsr_skill_id ON staged_career_skill_requirements (skill_id);
