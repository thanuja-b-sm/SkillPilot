-- ============================================================================
-- SkillPilot Migration V35: DB-Backed Question Option Orientation Mappings
-- V35__question_option_orientation_mappings.sql
--
-- Forward-only, non-destructive migration:
-- Persists the canonical option -> work orientation dimension mappings in the
-- database so scoring is versioned, auditable, and no longer hardcoded in Java.
-- ============================================================================

CREATE TABLE question_option_orientations (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    option_id VARCHAR(64) NOT NULL,
    dimension VARCHAR(40) NOT NULL,
    weight DECIMAL(4,2) NOT NULL DEFAULT 1.00,
    mapping_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_qoo_option FOREIGN KEY (option_id) REFERENCES question_options(id) ON DELETE CASCADE,
    CONSTRAINT uq_qoo_option_dimension UNIQUE (option_id, dimension),
    INDEX idx_qoo_option (option_id),
    INDEX idx_qoo_dimension (dimension)
);

-- Seed canonical v1 mappings matching the 12 active V16 questionnaire items (48 options)
INSERT INTO question_option_orientations (id, option_id, dimension, weight, mapping_version) VALUES
-- Q1: Analytical Problem Solving
('qoo-1-1-a', 'opt-1-1', 'ANALYTICAL', 1.00, 'v1'),
('qoo-1-2-p', 'opt-1-2', 'PEOPLE', 1.00, 'v1'),
('qoo-1-3-e', 'opt-1-3', 'EXPLORATORY', 1.00, 'v1'),
('qoo-1-3-a', 'opt-1-3', 'ANALYTICAL', 1.00, 'v1'),
('qoo-1-4-s', 'opt-1-4', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
-- Q2: Technical Building
('qoo-2-1-sy', 'opt-2-1', 'SYSTEMS', 1.00, 'v1'),
('qoo-2-2-c',  'opt-2-2', 'CREATIVE', 1.00, 'v1'),
('qoo-2-3-sy', 'opt-2-3', 'SYSTEMS', 1.00, 'v1'),
('qoo-2-3-a',  'opt-2-3', 'ANALYTICAL', 1.00, 'v1'),
('qoo-2-4-sy', 'opt-2-4', 'SYSTEMS', 1.00, 'v1'),
-- Q3: Data Interest
('qoo-3-1-a',  'opt-3-1', 'ANALYTICAL', 1.00, 'v1'),
('qoo-3-2-a',  'opt-3-2', 'ANALYTICAL', 1.00, 'v1'),
('qoo-3-3-sy', 'opt-3-3', 'SYSTEMS', 1.00, 'v1'),
('qoo-3-4-c',  'opt-3-4', 'CREATIVE', 1.00, 'v1'),
-- Q4: Creativity & Design
('qoo-4-1-p',  'opt-4-1', 'PEOPLE', 1.00, 'v1'),
('qoo-4-1-c',  'opt-4-1', 'CREATIVE', 1.00, 'v1'),
('qoo-4-2-c',  'opt-4-2', 'CREATIVE', 1.00, 'v1'),
('qoo-4-3-e',  'opt-4-3', 'EXPLORATORY', 1.00, 'v1'),
('qoo-4-4-sy', 'opt-4-4', 'SYSTEMS', 1.00, 'v1'),
-- Q5: Systems Thinking
('qoo-5-1-sy', 'opt-5-1', 'SYSTEMS', 1.00, 'v1'),
('qoo-5-2-sy', 'opt-5-2', 'SYSTEMS', 1.00, 'v1'),
('qoo-5-3-sy', 'opt-5-3', 'SYSTEMS', 1.00, 'v1'),
('qoo-5-4-c',  'opt-5-4', 'CREATIVE', 1.00, 'v1'),
-- Q6: Attention to Detail / Rigor
('qoo-6-1-s',  'opt-6-1', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-6-2-a',  'opt-6-2', 'ANALYTICAL', 1.00, 'v1'),
('qoo-6-3-s',  'opt-6-3', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-6-4-c',  'opt-6-4', 'CREATIVE', 1.00, 'v1'),
-- Q7: Communication & Impact
('qoo-7-1-a',  'opt-7-1', 'ANALYTICAL', 1.00, 'v1'),
('qoo-7-1-p',  'opt-7-1', 'PEOPLE', 1.00, 'v1'),
('qoo-7-2-p',  'opt-7-2', 'PEOPLE', 1.00, 'v1'),
('qoo-7-3-s',  'opt-7-3', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-7-4-s',  'opt-7-4', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
-- Q8: Collaboration & Team Dynamics
('qoo-8-1-p',  'opt-8-1', 'PEOPLE', 1.00, 'v1'),
('qoo-8-2-sy', 'opt-8-2', 'SYSTEMS', 1.00, 'v1'),
('qoo-8-3-sy', 'opt-8-3', 'SYSTEMS', 1.00, 'v1'),
('qoo-8-4-a',  'opt-8-4', 'ANALYTICAL', 1.00, 'v1'),
-- Q9: Experimentation & Research
('qoo-9-1-e',  'opt-9-1', 'EXPLORATORY', 1.00, 'v1'),
('qoo-9-2-e',  'opt-9-2', 'EXPLORATORY', 1.00, 'v1'),
('qoo-9-3-c',  'opt-9-3', 'CREATIVE', 1.00, 'v1'),
('qoo-9-3-e',  'opt-9-3', 'EXPLORATORY', 1.00, 'v1'),
('qoo-9-4-sy', 'opt-9-4', 'SYSTEMS', 1.00, 'v1'),
-- Q10: Structured Execution & Method
('qoo-10-1-s', 'opt-10-1', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-10-2-s', 'opt-10-2', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-10-3-s', 'opt-10-3', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-10-3-c', 'opt-10-3', 'CREATIVE', 1.00, 'v1'),
('qoo-10-4-s', 'opt-10-4', 'STRUCTURED_EXECUTION', 1.00, 'v1'),
('qoo-10-4-a', 'opt-10-4', 'ANALYTICAL', 1.00, 'v1'),
-- Q11: Leadership & Ownership
('qoo-11-1-l', 'opt-11-1', 'LEADERSHIP_OWNERSHIP', 1.00, 'v1'),
('qoo-11-2-l', 'opt-11-2', 'LEADERSHIP_OWNERSHIP', 1.00, 'v1'),
('qoo-11-2-c', 'opt-11-2', 'CREATIVE', 1.00, 'v1'),
('qoo-11-3-l', 'opt-11-3', 'LEADERSHIP_OWNERSHIP', 1.00, 'v1'),
('qoo-11-3-a', 'opt-11-3', 'ANALYTICAL', 1.00, 'v1'),
('qoo-11-4-l', 'opt-11-4', 'LEADERSHIP_OWNERSHIP', 1.00, 'v1'),
('qoo-11-4-sy','opt-11-4', 'SYSTEMS', 1.00, 'v1'),
-- Q12: Intellectual Curiosity / Problem Domain
('qoo-12-1-a', 'opt-12-1', 'ANALYTICAL', 1.00, 'v1'),
('qoo-12-2-a', 'opt-12-2', 'ANALYTICAL', 1.00, 'v1'),
('qoo-12-3-c', 'opt-12-3', 'CREATIVE', 1.00, 'v1'),
('qoo-12-3-p', 'opt-12-3', 'PEOPLE', 1.00, 'v1'),
('qoo-12-4-sy','opt-12-4', 'SYSTEMS', 1.00, 'v1');
