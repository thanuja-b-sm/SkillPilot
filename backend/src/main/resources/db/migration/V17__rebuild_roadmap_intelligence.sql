-- ============================================================================
-- SkillPilot Migration V17: Roadmap Intelligence & Persistence Rebuild (Sprint 5)
-- V17__rebuild_roadmap_intelligence.sql
--
-- PURPOSE:
-- Replaces legacy user_roadmaps and user_roadmap_milestones tables with
-- an authoritative, capacity-aware, multi-phase, milestone-and-task tracking
-- domain model. Seeds skill prerequisites and learning effort profiles
-- for deterministic roadmap generation.
-- ============================================================================

-- 1. DROP OBSOLETE ROADMAP TABLES
DROP TABLE IF EXISTS user_roadmap_milestones;
DROP TABLE IF EXISTS user_roadmaps;

-- 2. DROP NEW TABLES IF PREVIOUSLY CREATED (IDEMPOTENCY)
DROP TABLE IF EXISTS roadmap_activity;
DROP TABLE IF EXISTS roadmap_tasks;
DROP TABLE IF EXISTS roadmap_milestones;
DROP TABLE IF EXISTS roadmap_phases;
DROP TABLE IF EXISTS roadmaps;
DROP TABLE IF EXISTS skill_prerequisites;
DROP TABLE IF EXISTS skill_learning_profiles;

-- 3. USERS TABLE ALREADY CONTAINS weekly_hours_available AND preferred_roadmap_duration FROM V8

-- 4. CREATE AUTHORITATIVE ROADMAPS TABLE
CREATE TABLE roadmaps (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    target_career_id VARCHAR(50) NOT NULL,
    duration_months INT NOT NULL,
    duration_weeks INT NOT NULL,
    weekly_hours INT NOT NULL,
    planned_hours INT NOT NULL,
    start_date DATE NOT NULL,
    expected_end_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    algorithm_version VARCHAR(20) NOT NULL DEFAULT 'v5.0',
    source_gap_snapshot TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_roadmaps_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_roadmaps_career FOREIGN KEY (target_career_id) REFERENCES careers(id) ON DELETE CASCADE,
    INDEX idx_roadmaps_user_status (user_id, status),
    INDEX idx_roadmaps_career (target_career_id)
);

-- 5. CREATE ROADMAP PHASES TABLE
CREATE TABLE roadmap_phases (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    roadmap_id VARCHAR(36) NOT NULL,
    phase_order INT NOT NULL,
    title VARCHAR(150) NOT NULL,
    objective TEXT NOT NULL,
    start_week INT NOT NULL,
    end_week INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_phases_roadmap FOREIGN KEY (roadmap_id) REFERENCES roadmaps(id) ON DELETE CASCADE,
    INDEX idx_phases_roadmap_order (roadmap_id, phase_order)
);

-- 6. CREATE ROADMAP MILESTONES TABLE
CREATE TABLE roadmap_milestones (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    phase_id VARCHAR(36) NOT NULL,
    skill_id VARCHAR(50) NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    target_level INT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    estimated_hours INT NOT NULL,
    start_week INT NOT NULL,
    end_week INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_milestones_phase FOREIGN KEY (phase_id) REFERENCES roadmap_phases(id) ON DELETE CASCADE,
    CONSTRAINT fk_milestones_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE SET NULL,
    INDEX idx_milestones_phase (phase_id)
);

-- 7. CREATE ROADMAP TASKS TABLE (AUTHORITATIVE PROGRESS UNIT)
CREATE TABLE roadmap_tasks (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    milestone_id VARCHAR(36) NOT NULL,
    task_order INT NOT NULL,
    task_type VARCHAR(20) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    estimated_hours INT NOT NULL,
    planned_week INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
    completed_at TIMESTAMP NULL,
    note TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_tasks_milestone FOREIGN KEY (milestone_id) REFERENCES roadmap_milestones(id) ON DELETE CASCADE,
    INDEX idx_tasks_milestone_order (milestone_id, task_order),
    INDEX idx_tasks_week (planned_week)
);

-- 8. CREATE ROADMAP ACTIVITY TABLE
CREATE TABLE roadmap_activity (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    roadmap_id VARCHAR(36) NOT NULL,
    task_id VARCHAR(36) NULL,
    activity_type VARCHAR(50) NOT NULL,
    metadata TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_activity_roadmap FOREIGN KEY (roadmap_id) REFERENCES roadmaps(id) ON DELETE CASCADE,
    INDEX idx_activity_roadmap_date (roadmap_id, created_at)
);

-- 9. CREATE SKILL PREREQUISITES TABLE
CREATE TABLE skill_prerequisites (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    skill_id VARCHAR(50) NOT NULL,
    prerequisite_skill_id VARCHAR(50) NOT NULL,
    priority_order INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_sp_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT fk_sp_prereq FOREIGN KEY (prerequisite_skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uq_skill_prerequisite UNIQUE (skill_id, prerequisite_skill_id)
);

-- 10. CREATE SKILL LEARNING PROFILES TABLE
CREATE TABLE skill_learning_profiles (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    skill_id VARCHAR(50) NOT NULL UNIQUE,
    difficulty VARCHAR(20) NOT NULL DEFAULT 'INTERMEDIATE',
    estimated_hours_per_level INT NOT NULL DEFAULT 12,
    validation_hours INT NOT NULL DEFAULT 4,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_slp_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE
);

-- 11. SEED MEANINGFUL SKILL PREREQUISITES FOR GOLDEN 38-SKILL DATASET
INSERT INTO skill_prerequisites (id, skill_id, prerequisite_skill_id, priority_order, is_active) VALUES
('prereq-ml-py', 'machine-learning', 'python', 1, TRUE),
('prereq-ml-stat', 'machine-learning', 'statistics', 2, TRUE),
('prereq-ml-da', 'machine-learning', 'data-analysis', 3, TRUE),
('prereq-dl-py', 'deep-learning', 'python', 1, TRUE),
('prereq-dl-ml', 'deep-learning', 'machine-learning', 2, TRUE),
('prereq-pn-py', 'pandas-numpy', 'python', 1, TRUE),
('prereq-k8s-dock', 'kubernetes', 'docker', 1, TRUE),
('prereq-k8s-lin', 'kubernetes', 'linux', 2, TRUE),
('prereq-cicd-git', 'ci-cd', 'git', 1, TRUE),
('prereq-tf-aws', 'terraform', 'aws', 1, TRUE),
('prereq-react-ts', 'react', 'typescript', 1, TRUE),
('prereq-etl-sql', 'etl-pipelines', 'sql', 1, TRUE),
('prereq-etl-py', 'etl-pipelines', 'python', 2, TRUE),
('prereq-dw-sql', 'data-warehousing', 'sql', 1, TRUE),
('prereq-sd-api', 'system-design', 'rest-apis', 1, TRUE),
('prereq-pen-sec', 'penetration-testing', 'security-fundamentals', 1, TRUE),
('prereq-pen-net', 'penetration-testing', 'network-security', 2, TRUE),
('prereq-siem-sec', 'siem', 'security-fundamentals', 1, TRUE),
('prereq-vuln-sec', 'vulnerability-assessment', 'security-fundamentals', 1, TRUE),
('prereq-proto-wire', 'prototyping', 'wireframing', 1, TRUE),
('prereq-ds-ui', 'design-systems', 'ui-design', 1, TRUE),
('prereq-bi-sql', 'business-intelligence', 'sql', 1, TRUE),
('prereq-bi-vis', 'business-intelligence', 'data-visualization', 2, TRUE);

-- 12. SEED SKILL LEARNING PROFILES FOR ALL 38 ACTIVE SKILLS
INSERT INTO skill_learning_profiles (id, skill_id, difficulty, estimated_hours_per_level, validation_hours, is_active) VALUES
-- Programming & Development
('slp-python', 'python', 'INTERMEDIATE', 12, 4, TRUE),
('slp-java', 'java', 'ADVANCED', 16, 5, TRUE),
('slp-typescript', 'typescript', 'INTERMEDIATE', 12, 4, TRUE),
('slp-react', 'react', 'INTERMEDIATE', 12, 4, TRUE),
('slp-rest-apis', 'rest-apis', 'INTERMEDIATE', 10, 3, TRUE),
('slp-system-design', 'system-design', 'ADVANCED', 18, 6, TRUE),
('slp-dsa', 'data-structures-algorithms', 'ADVANCED', 16, 5, TRUE),

-- Data & Analytics
('slp-sql', 'sql', 'INTERMEDIATE', 10, 3, TRUE),
('slp-statistics', 'statistics', 'ADVANCED', 15, 5, TRUE),
('slp-data-analysis', 'data-analysis', 'INTERMEDIATE', 12, 4, TRUE),
('slp-data-visualization', 'data-visualization', 'BEGINNER', 8, 3, TRUE),
('slp-machine-learning', 'machine-learning', 'ADVANCED', 18, 6, TRUE),
('slp-deep-learning', 'deep-learning', 'ADVANCED', 20, 6, TRUE),
('slp-etl-pipelines', 'etl-pipelines', 'ADVANCED', 15, 5, TRUE),
('slp-data-warehousing', 'data-warehousing', 'ADVANCED', 14, 4, TRUE),
('slp-business-intelligence', 'business-intelligence', 'INTERMEDIATE', 10, 3, TRUE),
('slp-pandas-numpy', 'pandas-numpy', 'INTERMEDIATE', 10, 3, TRUE),

-- Cloud & Platforms
('slp-git', 'git', 'BEGINNER', 8, 2, TRUE),
('slp-docker', 'docker', 'INTERMEDIATE', 12, 4, TRUE),
('slp-kubernetes', 'kubernetes', 'ADVANCED', 18, 6, TRUE),
('slp-aws', 'aws', 'ADVANCED', 16, 5, TRUE),
('slp-linux', 'linux', 'INTERMEDIATE', 12, 4, TRUE),
('slp-ci-cd', 'ci-cd', 'INTERMEDIATE', 12, 4, TRUE),
('slp-terraform', 'terraform', 'ADVANCED', 15, 5, TRUE),

-- Cybersecurity
('slp-network-security', 'network-security', 'ADVANCED', 15, 5, TRUE),
('slp-security-fundamentals', 'security-fundamentals', 'INTERMEDIATE', 12, 4, TRUE),
('slp-siem', 'siem', 'ADVANCED', 15, 5, TRUE),
('slp-vulnerability-assessment', 'vulnerability-assessment', 'INTERMEDIATE', 12, 4, TRUE),
('slp-penetration-testing', 'penetration-testing', 'ADVANCED', 18, 6, TRUE),

-- Design & Creative
('slp-ui-design', 'ui-design', 'INTERMEDIATE', 12, 4, TRUE),
('slp-ux-research', 'ux-research', 'INTERMEDIATE', 12, 4, TRUE),
('slp-wireframing', 'wireframing', 'BEGINNER', 8, 2, TRUE),
('slp-prototyping', 'prototyping', 'INTERMEDIATE', 10, 3, TRUE),
('slp-design-systems', 'design-systems', 'ADVANCED', 14, 4, TRUE),

-- Professional Skills
('slp-communication', 'communication', 'BEGINNER', 8, 2, TRUE),
('slp-critical-thinking', 'critical-thinking', 'BEGINNER', 8, 2, TRUE),
('slp-problem-solving', 'problem-solving', 'INTERMEDIATE', 10, 3, TRUE),
('slp-collaboration', 'collaboration', 'BEGINNER', 8, 2, TRUE);
