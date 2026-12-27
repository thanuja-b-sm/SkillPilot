-- V31__widen_career_match_result_columns.sql
-- Align career_match_results.confidence_level and scoring_version with JPA @Column(length = 50)
ALTER TABLE career_match_results MODIFY COLUMN confidence_level VARCHAR(50) NOT NULL;
ALTER TABLE career_match_results MODIFY COLUMN scoring_version VARCHAR(50) NOT NULL DEFAULT 'v5.0';
