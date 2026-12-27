-- ============================================================================
-- SkillPilot Migration V38: OKB Canonical Source Entities and Relationships
-- V38__okb_canonical_source_entities.sql
--
-- Phase 2 Stage A — Occupational Knowledge Base Foundation (Layer 2).
-- Forward-only, additive migration. Strict UNIQUE(release_id, external_id)
-- guarantees unambiguous canonical references independent of raw duplicates.
-- ============================================================================

-- 1. CANONICAL SOURCE OCCUPATIONS (O*NET 31.1 & ESCO v1.2.1)
CREATE TABLE okb_source_occupations (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL,
    external_id VARCHAR(255) NOT NULL,
    canonical_raw_id VARCHAR(64) NOT NULL,
    preferred_label VARCHAR(500) NOT NULL,
    alt_labels_json LONGTEXT NULL,
    description LONGTEXT NULL,
    classification_code VARCHAR(64) NULL,
    classification_scheme VARCHAR(64) NULL,
    source_status VARCHAR(64) NULL,
    job_zone INT NULL,
    source_modified_at VARCHAR(64) NULL,
    source_attributes_json LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_socc_release FOREIGN KEY (release_id) REFERENCES okb_dataset_releases(id),
    CONSTRAINT fk_okb_socc_raw FOREIGN KEY (canonical_raw_id) REFERENCES okb_raw_source_records(id),
    CONSTRAINT uq_okb_socc_release_ext UNIQUE (release_id, external_id),
    INDEX idx_okb_socc_class_code (classification_code),
    INDEX idx_okb_socc_release_status (release_id, source_status)
);

-- 2. CANONICAL SOURCE CONCEPTS (skills, competences, knowledge, unspecified)
CREATE TABLE okb_source_concepts (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL,
    external_id VARCHAR(255) NOT NULL,
    canonical_raw_id VARCHAR(64) NOT NULL,
    preferred_label VARCHAR(500) NOT NULL,
    alt_labels_json LONGTEXT NULL,
    description LONGTEXT NULL,
    concept_kind VARCHAR(32) NOT NULL DEFAULT 'UNSPECIFIED',
    source_concept_type VARCHAR(128) NULL,
    reuse_level VARCHAR(64) NULL,
    source_status VARCHAR(64) NULL,
    is_digital_skill BOOLEAN NOT NULL DEFAULT FALSE,
    source_modified_at VARCHAR(64) NULL,
    source_attributes_json LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_scon_release FOREIGN KEY (release_id) REFERENCES okb_dataset_releases(id),
    CONSTRAINT fk_okb_scon_raw FOREIGN KEY (canonical_raw_id) REFERENCES okb_raw_source_records(id),
    CONSTRAINT uq_okb_scon_release_ext UNIQUE (release_id, external_id),
    INDEX idx_okb_scon_kind_reuse (concept_kind, reuse_level),
    INDEX idx_okb_scon_release_digital (release_id, is_digital_skill)
);

-- 3. SOURCE OCCUPATION-TO-CONCEPT RELATIONSHIPS
CREATE TABLE okb_source_occ_concept_rels (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL,
    source_occ_id VARCHAR(64) NOT NULL,
    source_concept_id VARCHAR(64) NOT NULL,
    relation_type VARCHAR(32) NOT NULL DEFAULT 'UNSPECIFIED',
    onet_importance DECIMAL(5,2) NULL,
    onet_level DECIMAL(5,2) NULL,
    source_attributes_json LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_ocr_release FOREIGN KEY (release_id) REFERENCES okb_dataset_releases(id),
    CONSTRAINT fk_okb_ocr_occ FOREIGN KEY (source_occ_id) REFERENCES okb_source_occupations(id),
    CONSTRAINT fk_okb_ocr_concept FOREIGN KEY (source_concept_id) REFERENCES okb_source_concepts(id),
    CONSTRAINT uq_okb_ocr_unique UNIQUE (release_id, source_occ_id, source_concept_id),
    INDEX idx_okb_ocr_concept (source_concept_id),
    INDEX idx_okb_ocr_rel_type (release_id, relation_type)
);

-- 4. SOURCE CONCEPT-TO-CONCEPT RELATIONSHIPS (hierarchy, broader/narrower, skill-skill)
CREATE TABLE okb_source_concept_rels (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL,
    from_concept_id VARCHAR(64) NOT NULL,
    to_concept_id VARCHAR(64) NOT NULL,
    relation_type VARCHAR(64) NOT NULL,
    source_attributes_json LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_ccr_release FOREIGN KEY (release_id) REFERENCES okb_dataset_releases(id),
    CONSTRAINT fk_okb_ccr_from FOREIGN KEY (from_concept_id) REFERENCES okb_source_concepts(id),
    CONSTRAINT fk_okb_ccr_to FOREIGN KEY (to_concept_id) REFERENCES okb_source_concepts(id),
    CONSTRAINT uq_okb_ccr_unique UNIQUE (release_id, from_concept_id, to_concept_id, relation_type),
    INDEX idx_okb_ccr_to (to_concept_id),
    INDEX idx_okb_ccr_rel_type (release_id, relation_type)
);

-- 5. VERBATIM SOURCE RIASEC PROFILES (immutable O*NET occupational interest vectors)
CREATE TABLE okb_source_riasec_profiles (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL,
    source_occ_id VARCHAR(64) NOT NULL,
    r_score DECIMAL(5,2) NULL,
    i_score DECIMAL(5,2) NULL,
    a_score DECIMAL(5,2) NULL,
    s_score DECIMAL(5,2) NULL,
    e_score DECIMAL(5,2) NULL,
    c_score DECIMAL(5,2) NULL,
    scale_name VARCHAR(64) NULL,
    date_updated VARCHAR(32) NULL,
    source_raw_id VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_srp_release FOREIGN KEY (release_id) REFERENCES okb_dataset_releases(id),
    CONSTRAINT fk_okb_srp_occ FOREIGN KEY (source_occ_id) REFERENCES okb_source_occupations(id),
    CONSTRAINT fk_okb_srp_raw FOREIGN KEY (source_raw_id) REFERENCES okb_raw_source_records(id),
    CONSTRAINT uq_okb_srp_release_occ UNIQUE (release_id, source_occ_id)
);
