-- Phase 3 Stage 3.A: Level 3 Orthogonal Student Skill Evidence & Audit Schema (Additive V43)
-- Completely independent of legacy user_skills during Phase 3 (zero writes to user_skills).

CREATE TABLE student_skill_evidence (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    skill_id VARCHAR(64) NOT NULL,
    proficiency_level INT NULL,
    evidence_source VARCHAR(32) NOT NULL,
    verification_status VARCHAR(24) NOT NULL DEFAULT 'UNVERIFIED',
    title VARCHAR(200) NOT NULL,
    description TEXT NULL,
    artifact_url VARCHAR(500) NULL,
    issuer VARCHAR(150) NULL,
    evidence_date DATE NULL,
    verified_by VARCHAR(64) NULL,
    verified_at DATETIME NULL,
    verification_rationale TEXT NULL,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sse_prof_range CHECK (proficiency_level IS NULL OR (proficiency_level >= 0 AND proficiency_level <= 5)),
    CONSTRAINT fk_sse_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_sse_skill FOREIGN KEY (skill_id) REFERENCES skills(id)
);
CREATE INDEX idx_sse_user_skill_arch ON student_skill_evidence (user_id, skill_id, is_archived);
CREATE INDEX idx_sse_verif_arch ON student_skill_evidence (verification_status, is_archived);

CREATE TABLE student_skill_evidence_audit (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    evidence_id VARCHAR(64) NOT NULL,
    action_type VARCHAR(32) NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    previous_status VARCHAR(24) NULL,
    new_status VARCHAR(24) NULL,
    rationale TEXT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ssea_evidence FOREIGN KEY (evidence_id) REFERENCES student_skill_evidence(id)
);
CREATE INDEX idx_ssea_evidence_time ON student_skill_evidence_audit (evidence_id, created_at);
