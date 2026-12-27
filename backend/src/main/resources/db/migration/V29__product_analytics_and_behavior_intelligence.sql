-- V29__product_analytics_and_behavior_intelligence.sql
-- SkillPilot V3 Phase 12: Canonical Product Analytics & Behavior Intelligence Event Store

CREATE TABLE IF NOT EXISTS product_events (
    id VARCHAR(36) NOT NULL,
    event_name VARCHAR(64) NOT NULL,
    event_version INT NOT NULL DEFAULT 1,
    user_id VARCHAR(36) NULL,
    session_id VARCHAR(64) NULL,
    occurred_at TIMESTAMP NOT NULL,
    received_at TIMESTAMP NOT NULL,
    source VARCHAR(32) NOT NULL,
    feature VARCHAR(32) NOT NULL,
    entity_type VARCHAR(64) NULL,
    entity_id VARCHAR(64) NULL,
    properties_json TEXT NULL,
    idempotency_key VARCHAR(128) NULL,
    schema_version VARCHAR(16) NOT NULL DEFAULT 'v1.0',
    correlation_id VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_product_events PRIMARY KEY (id),
    INDEX idx_pe_user_time (user_id, occurred_at),
    INDEX idx_pe_event_time (event_name, occurred_at),
    INDEX idx_pe_feature_time (feature, occurred_at),
    INDEX idx_pe_entity (entity_type, entity_id),
    INDEX idx_pe_occurred_at (occurred_at),
    INDEX idx_pe_idempotency (idempotency_key)
);
