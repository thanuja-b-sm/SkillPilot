-- ============================================================================
-- SkillPilot Migration V19: Career Evidence & Data Foundation (Phase 3)
-- V19__career_evidence_and_data_foundation.sql
--
-- PURPOSE:
-- Upgrades the data layer to support a canonical, traceable Career Evidence model.
-- Establishes evidence source, confidence, timestamps, and canonical intent states.
-- ============================================================================

-- 1. CANONICAL CAREER INTENT: Migrate DISMISSED to NOT_FOR_ME
UPDATE user_career_interests SET preference = 'NOT_FOR_ME' WHERE preference = 'DISMISSED';

-- 2. USER CAREER INTERESTS: Evidence metadata
ALTER TABLE user_career_interests ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'USER_PROVIDED';
ALTER TABLE user_career_interests ADD COLUMN confidence VARCHAR(16) NOT NULL DEFAULT 'HIGH';

-- 3. USER INTEREST DOMAINS: Evidence metadata & timestamp
ALTER TABLE user_interest_domains ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'USER_PROVIDED';
ALTER TABLE user_interest_domains ADD COLUMN confidence VARCHAR(16) NOT NULL DEFAULT 'HIGH';
ALTER TABLE user_interest_domains ADD COLUMN updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

-- 4. USER SKILLS: Nullable level (unknown vs explicit zero), source, confidence, and verification
ALTER TABLE user_skills MODIFY COLUMN level INT NULL DEFAULT NULL;
ALTER TABLE user_skills ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'SELF_ASSESSMENT';
ALTER TABLE user_skills ADD COLUMN confidence VARCHAR(16) NOT NULL DEFAULT 'MEDIUM';
ALTER TABLE user_skills ADD COLUMN verified_at TIMESTAMP NULL DEFAULT NULL;

-- 5. USER QUESTION ANSWERS: Evidence metadata
ALTER TABLE user_question_answers ADD COLUMN source VARCHAR(32) NOT NULL DEFAULT 'QUESTIONNAIRE';
ALTER TABLE user_question_answers ADD COLUMN confidence VARCHAR(16) NOT NULL DEFAULT 'HIGH';

-- 6. USERS: Education, Experience & Work Preference Evidence Metadata
ALTER TABLE users ADD COLUMN education_source VARCHAR(32) NULL DEFAULT 'USER_PROVIDED';
ALTER TABLE users ADD COLUMN education_confidence VARCHAR(16) NULL DEFAULT 'MEDIUM';
ALTER TABLE users ADD COLUMN education_verified_at TIMESTAMP NULL DEFAULT NULL;
ALTER TABLE users ADD COLUMN experience_source VARCHAR(32) NULL DEFAULT 'USER_PROVIDED';
ALTER TABLE users ADD COLUMN experience_confidence VARCHAR(16) NULL DEFAULT 'MEDIUM';
ALTER TABLE users ADD COLUMN experience_verified_at TIMESTAMP NULL DEFAULT NULL;
ALTER TABLE users ADD COLUMN work_preferences_source VARCHAR(32) NULL DEFAULT 'USER_PROVIDED';
ALTER TABLE users ADD COLUMN work_preferences_confidence VARCHAR(16) NULL DEFAULT 'HIGH';
