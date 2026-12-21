-- SkillPilot Migration V14: Add Structured User Interests & Career Preferences
-- Replaces unindexed free-text careerInterests with structured, relational tables.

CREATE TABLE user_interest_domains (
    id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    domain VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_user_interest_domain_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_user_interest_domain UNIQUE (user_id, domain),
    INDEX idx_user_interest_domains_user_id (user_id)
);

CREATE TABLE user_career_interests (
    id VARCHAR(36) NOT NULL,
    user_id VARCHAR(36) NOT NULL,
    career_id VARCHAR(64) NOT NULL,
    preference VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_user_career_interest_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_career_interest_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE,
    CONSTRAINT uq_user_career_interest UNIQUE (user_id, career_id),
    INDEX idx_user_career_interests_user_id (user_id),
    INDEX idx_user_career_interests_career_id (career_id)
);
