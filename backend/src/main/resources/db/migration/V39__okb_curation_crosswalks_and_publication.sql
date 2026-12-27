-- ============================================================================
-- SkillPilot Migration V39: OKB Curation, Revisioned Crosswalks & Publication
-- V39__okb_curation_crosswalks_and_publication.sql
--
-- Phase 2 Stage A — Occupational Knowledge Base Foundation (Layers 3–5).
-- Uses ANSI CASE WHEN stored generated columns for MySQL 8 + H2 MODE=MySQL
-- parity, enforcing at most one active approved/published revision while
-- retaining unlimited historical revisions.
--
-- Forward-only, additive migration. References existing careers(id) and
-- skills(id) without altering any existing V1–V36 table or data.
-- ============================================================================

-- 1. REVISIONED OCCUPATION CROSSWALK MAPPINGS
CREATE TABLE okb_occupation_mappings (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    mapping_key VARCHAR(128) NOT NULL,
    revision_number INT NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    career_id VARCHAR(64) NOT NULL,
    source_occ_id VARCHAR(64) NULL,
    provider VARCHAR(32) NOT NULL,
    external_id VARCHAR(255) NOT NULL,
    source_version VARCHAR(64) NULL,
    mapping_type VARCHAR(32) NOT NULL DEFAULT 'DIRECT',
    confidence VARCHAR(24) NOT NULL DEFAULT 'MEDIUM',
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    rationale TEXT NULL,
    legacy_mapping_id VARCHAR(36) NULL,
    reviewed_by VARCHAR(64) NULL,
    reviewed_at TIMESTAMP NULL,
    superseded_by_id VARCHAR(64) NULL,
    active_approved_key VARCHAR(128) GENERATED ALWAYS AS (
        CASE WHEN is_current = TRUE AND review_status = 'APPROVED' THEN mapping_key ELSE NULL END
    ),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_omap_career FOREIGN KEY (career_id) REFERENCES careers(id),
    CONSTRAINT fk_okb_omap_source_occ FOREIGN KEY (source_occ_id) REFERENCES okb_source_occupations(id),
    CONSTRAINT fk_okb_omap_superseded FOREIGN KEY (superseded_by_id) REFERENCES okb_occupation_mappings(id),
    CONSTRAINT uq_okb_omap_key_rev UNIQUE (mapping_key, revision_number),
    CONSTRAINT uq_okb_omap_active_approved UNIQUE (active_approved_key),
    INDEX idx_okb_omap_career_status (career_id, is_current, review_status),
    INDEX idx_okb_omap_provider_ext (provider, external_id),
    INDEX idx_okb_omap_legacy (legacy_mapping_id)
);

-- 2. REVISIONED SKILL CROSSWALK MAPPINGS
CREATE TABLE okb_skill_mappings (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    mapping_key VARCHAR(128) NOT NULL,
    revision_number INT NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    skill_id VARCHAR(64) NOT NULL,
    source_concept_id VARCHAR(64) NULL,
    provider VARCHAR(32) NOT NULL,
    external_id VARCHAR(255) NOT NULL,
    source_version VARCHAR(64) NULL,
    mapping_type VARCHAR(32) NOT NULL DEFAULT 'DIRECT',
    confidence VARCHAR(24) NOT NULL DEFAULT 'MEDIUM',
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    rationale TEXT NULL,
    reviewed_by VARCHAR(64) NULL,
    reviewed_at TIMESTAMP NULL,
    superseded_by_id VARCHAR(64) NULL,
    active_approved_key VARCHAR(128) GENERATED ALWAYS AS (
        CASE WHEN is_current = TRUE AND review_status = 'APPROVED' THEN mapping_key ELSE NULL END
    ),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_smap_skill FOREIGN KEY (skill_id) REFERENCES skills(id),
    CONSTRAINT fk_okb_smap_source_concept FOREIGN KEY (source_concept_id) REFERENCES okb_source_concepts(id),
    CONSTRAINT fk_okb_smap_superseded FOREIGN KEY (superseded_by_id) REFERENCES okb_skill_mappings(id),
    CONSTRAINT uq_okb_smap_key_rev UNIQUE (mapping_key, revision_number),
    CONSTRAINT uq_okb_smap_active_approved UNIQUE (active_approved_key),
    INDEX idx_okb_smap_skill_status (skill_id, is_current, review_status),
    INDEX idx_okb_smap_provider_ext (provider, external_id)
);

-- 3. CURATED CAREER RIASEC PROFILES (explicit provenance; never silently averages composite sources)
CREATE TABLE career_riasec_profiles (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    career_id VARCHAR(64) NOT NULL,
    revision_number INT NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT TRUE,
    r_score DECIMAL(5,2) NOT NULL,
    i_score DECIMAL(5,2) NOT NULL,
    a_score DECIMAL(5,2) NOT NULL,
    s_score DECIMAL(5,2) NOT NULL,
    e_score DECIMAL(5,2) NOT NULL,
    c_score DECIMAL(5,2) NOT NULL,
    derivation_method VARCHAR(32) NOT NULL,
    source_riasec_refs_json LONGTEXT NULL,
    curator_rationale TEXT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    approved_by VARCHAR(64) NULL,
    approved_at TIMESTAMP NULL,
    active_approved_career VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN is_current = TRUE AND review_status = 'APPROVED' THEN career_id ELSE NULL END
    ),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_crp_career FOREIGN KEY (career_id) REFERENCES careers(id),
    CONSTRAINT uq_crp_career_rev UNIQUE (career_id, revision_number),
    CONSTRAINT uq_crp_active_approved UNIQUE (active_approved_career),
    INDEX idx_crp_career_status (career_id, is_current, review_status)
);

-- 4. INDEPENDENT CAREER PUBLICATION LIFECYCLE
CREATE TABLE okb_career_publications (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    career_id VARCHAR(64) NOT NULL,
    revision_number INT NOT NULL,
    publication_status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    is_current_published BOOLEAN NOT NULL DEFAULT FALSE,
    rationale TEXT NULL,
    actor_id VARCHAR(64) NULL,
    published_at TIMESTAMP NULL,
    withdrawn_at TIMESTAMP NULL,
    active_published_career VARCHAR(64) GENERATED ALWAYS AS (
        CASE WHEN publication_status = 'PUBLISHED' AND is_current_published = TRUE THEN career_id ELSE NULL END
    ),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_cpub_career FOREIGN KEY (career_id) REFERENCES careers(id),
    CONSTRAINT uq_okb_cpub_career_rev UNIQUE (career_id, revision_number),
    CONSTRAINT uq_okb_cpub_active_published UNIQUE (active_published_career),
    INDEX idx_okb_cpub_career_status (career_id, publication_status)
);

-- 5. IMMUTABLE OKB CURATION AUDIT TRAIL
CREATE TABLE okb_curation_audit_events (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(64) NULL,
    previous_state VARCHAR(64) NULL,
    new_state VARCHAR(64) NULL,
    rationale TEXT NULL,
    metadata_json LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_okb_audit_entity (entity_type, entity_id, created_at),
    INDEX idx_okb_audit_action (action_type, created_at)
);
