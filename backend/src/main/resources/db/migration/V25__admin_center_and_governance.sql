-- ============================================================================
-- SkillPilot Migration V25: Admin Center & Master Data Governance (Phase 9)
-- V25__admin_center_and_governance.sql
--
-- PURPOSE:
-- 1. Versioned Matching Intelligence Configuration
-- 2. Support Ticket & Message System
-- 3. Administrative Audit Logging
-- 4. Operational System Error Events
-- 5. Database Backup Registry
-- 6. System Maintenance State
-- ============================================================================

-- 0. USER ACTIVE STATUS
ALTER TABLE users ADD COLUMN is_active BOOLEAN NOT NULL DEFAULT TRUE;

-- 1. MATCHING CONFIGURATIONS
CREATE TABLE matching_configurations (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    version VARCHAR(50) NOT NULL UNIQUE,
    algorithm_version VARCHAR(50) NOT NULL DEFAULT 'Deterministic Algorithm v5.0',
    skill_weight DECIMAL(5,3) NOT NULL DEFAULT 0.350,
    interest_weight DECIMAL(5,3) NOT NULL DEFAULT 0.200,
    orientation_weight DECIMAL(5,3) NOT NULL DEFAULT 0.150,
    experience_weight DECIMAL(5,3) NOT NULL DEFAULT 0.150,
    education_weight DECIMAL(5,3) NOT NULL DEFAULT 0.150,
    threshold_strong_fit INT NOT NULL DEFAULT 80,
    threshold_good_fit INT NOT NULL DEFAULT 65,
    threshold_possible_fit INT NOT NULL DEFAULT 50,
    min_evidence_threshold INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    published_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_mc_status (status),
    INDEX idx_mc_version (version)
);

-- Seed Initial Matching Configuration (Authoritative Algorithm v5.0 Weights & Thresholds)
INSERT INTO matching_configurations (
    id, version, algorithm_version,
    skill_weight, interest_weight, orientation_weight, experience_weight, education_weight,
    threshold_strong_fit, threshold_good_fit, threshold_possible_fit, min_evidence_threshold,
    status, published_at, created_at
) VALUES (
    'config-v5.0', 'config-v5.0', 'Deterministic Algorithm v5.0',
    0.350, 0.200, 0.150, 0.150, 0.150,
    80, 65, 50, 0,
    'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
);

-- 2. SUPPORT TICKETS
CREATE TABLE support_tickets (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    ticket_number VARCHAR(20) NOT NULL UNIQUE,
    user_id VARCHAR(36) NOT NULL,
    category VARCHAR(50) NOT NULL,
    subject VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    assigned_admin_id VARCHAR(36) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_st_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_st_user (user_id),
    INDEX idx_st_status (status),
    INDEX idx_st_priority (priority)
);

-- 3. SUPPORT TICKET MESSAGES
CREATE TABLE support_ticket_messages (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    ticket_id VARCHAR(36) NOT NULL,
    sender_id VARCHAR(36) NOT NULL,
    sender_role VARCHAR(20) NOT NULL,
    message TEXT NOT NULL,
    is_internal_note BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_stm_ticket FOREIGN KEY (ticket_id) REFERENCES support_tickets(id) ON DELETE CASCADE,
    INDEX idx_stm_ticket (ticket_id)
);

-- 4. ADMIN AUDIT LOGS
CREATE TABLE admin_audit_logs (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    actor_id VARCHAR(36) NOT NULL,
    actor_email VARCHAR(100) NOT NULL,
    action VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NULL,
    before_summary TEXT NULL,
    after_summary TEXT NULL,
    result VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    ip_address VARCHAR(50) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_aal_entity (entity_type, entity_id),
    INDEX idx_aal_actor (actor_id),
    INDEX idx_aal_created (created_at)
);

-- 5. SYSTEM ERROR EVENTS (Operational Error Center)
CREATE TABLE system_error_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    http_status INT NOT NULL,
    error_code VARCHAR(50) NOT NULL,
    endpoint VARCHAR(255) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    error_type VARCHAR(100) NOT NULL,
    safe_message TEXT NOT NULL,
    stack_trace_snippet TEXT NULL,
    user_id VARCHAR(36) NULL,
    is_resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolved_at TIMESTAMP NULL,
    resolved_by VARCHAR(36) NULL,
    INDEX idx_see_status (http_status),
    INDEX idx_see_resolved (is_resolved),
    INDEX idx_see_timestamp (timestamp)
);

-- 6. DATABASE BACKUP REGISTRY
CREATE TABLE database_backups (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    filename VARCHAR(255) NOT NULL,
    filepath VARCHAR(500) NOT NULL,
    size_bytes BIGINT NOT NULL,
    checksum_sha256 VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'VERIFIED',
    created_by VARCHAR(36) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_db_backups_created (created_at)
);

-- 7. SYSTEM MAINTENANCE STATE
CREATE TABLE system_maintenance_state (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    is_maintenance_mode BOOLEAN NOT NULL DEFAULT FALSE,
    maintenance_message VARCHAR(500) NULL,
    updated_by VARCHAR(36) NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO system_maintenance_state (id, is_maintenance_mode, maintenance_message, updated_by, updated_at)
VALUES (
    'system-maintenance-singleton',
    FALSE,
    'SkillPilot is currently undergoing scheduled platform maintenance. Please check back shortly.',
    'system',
    CURRENT_TIMESTAMP
);
