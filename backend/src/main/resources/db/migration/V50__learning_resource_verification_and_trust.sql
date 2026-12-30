-- =============================================================================
-- V50: Phase 7.3 — Learning Resource Verification Lifecycle & Trust Provenance
-- =============================================================================
-- Strictly additive migration on top of V49.
-- Existing rows in learning_resources had last_verified_at populated by seed/syntax
-- normalization without any real HTTP check; they honestly default to UNVERIFIED.
-- Existing feedback / interaction records are preserved untouched.
-- Uses separate ALTER TABLE statements for H2 2.2.224 (MODE=MySQL) & MySQL 8.0.42 compatibility.

ALTER TABLE learning_resources
    ADD COLUMN verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED';

ALTER TABLE learning_resources
    ADD COLUMN verification_method VARCHAR(32) NOT NULL DEFAULT 'NONE';

ALTER TABLE learning_resources
    ADD COLUMN last_verification_attempt_at TIMESTAMP NULL;

ALTER TABLE learning_resources
    ADD COLUMN last_http_status INT NULL;

ALTER TABLE learning_resources
    ADD COLUMN final_canonical_url VARCHAR(500) NULL;

ALTER TABLE learning_resources
    ADD COLUMN verification_failure_reason VARCHAR(500) NULL;

ALTER TABLE learning_resources
    ADD COLUMN verifier_version VARCHAR(32) NULL;

ALTER TABLE learning_resources
    ADD COLUMN source_authority VARCHAR(40) NOT NULL DEFAULT 'CURATED_REFERENCE';

CREATE INDEX idx_lr_verification_status ON learning_resources (verification_status);
