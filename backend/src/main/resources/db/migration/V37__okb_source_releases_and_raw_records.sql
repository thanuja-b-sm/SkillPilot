-- ============================================================================
-- SkillPilot Migration V37: OKB Source Releases and Raw Source Records
-- V37__okb_source_releases_and_raw_records.sql
--
-- Phase 2 Stage A — Occupational Knowledge Base Foundation (Layer 1).
-- Forward-only, additive migration. Does not alter any existing V1–V36 tables.
-- ============================================================================

-- 1. DATASET RELEASES (immutable release registry keyed by provider + version + checksum)
CREATE TABLE okb_dataset_releases (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    provider VARCHAR(32) NOT NULL,
    version VARCHAR(64) NOT NULL,
    sha256_checksum CHAR(64) NOT NULL,
    source_uri VARCHAR(500) NULL,
    release_date DATE NULL,
    import_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    record_count INT NULL,
    error_message TEXT NULL,
    imported_by VARCHAR(64) NULL,
    imported_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_okb_release_identity UNIQUE (provider, version, sha256_checksum),
    INDEX idx_okb_release_provider_status (provider, import_status)
);

-- 2. RAW SOURCE RECORDS (append-only ledger; preserves EVERY imported row including duplicates)
CREATE TABLE okb_raw_source_records (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL,
    source_file VARCHAR(255) NOT NULL,
    source_row_number INT NOT NULL,
    entity_kind VARCHAR(32) NOT NULL,
    external_id VARCHAR(255) NOT NULL,
    payload_sha256 CHAR(64) NOT NULL,
    raw_payload_json LONGTEXT NOT NULL,
    resolution_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    canonical_entity_id VARCHAR(64) NULL,
    quarantine_reason VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_okb_raw_release FOREIGN KEY (release_id) REFERENCES okb_dataset_releases(id),
    CONSTRAINT uq_okb_raw_file_row UNIQUE (release_id, source_file, source_row_number),
    INDEX idx_okb_raw_lookup (release_id, external_id, payload_sha256),
    INDEX idx_okb_raw_status (release_id, resolution_status),
    INDEX idx_okb_raw_canonical (canonical_entity_id)
);
