-- ============================================================================
-- SkillPilot Migration V20: Career Matching Engine v5 Metadata (Phase 4)
-- V20__career_matching_v5_metadata.sql
--
-- PURPOSE:
-- Establishes career master metadata for the multi-dimensional v5 matching engine:
-- 1. career_orientation_profiles: Expected work orientation profiles (7 canonical dimensions)
-- 2. career_education_profiles: Relevant degree fields and relevance tiers
-- 3. career_transferable_roles: Transferable job titles, relevance scores, and rationales
-- ============================================================================

-- 1. CAREER ORIENTATION PROFILES
CREATE TABLE IF NOT EXISTS career_orientation_profiles (
    id VARCHAR(64) NOT NULL,
    career_id VARCHAR(64) NOT NULL,
    dimension VARCHAR(50) NOT NULL,
    expected_score DOUBLE NOT NULL,
    importance_weight DOUBLE NOT NULL DEFAULT 1.0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_cop_career_dim UNIQUE (career_id, dimension),
    CONSTRAINT fk_cop_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE
);

-- 2. CAREER EDUCATION PROFILES
CREATE TABLE IF NOT EXISTS career_education_profiles (
    id VARCHAR(64) NOT NULL,
    career_id VARCHAR(64) NOT NULL,
    field_of_study VARCHAR(100) NOT NULL,
    relevance_tier VARCHAR(20) NOT NULL,
    relevance_score DOUBLE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_cep_career_field UNIQUE (career_id, field_of_study),
    CONSTRAINT fk_cep_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE
);

-- 3. CAREER TRANSFERABLE ROLES
CREATE TABLE IF NOT EXISTS career_transferable_roles (
    id VARCHAR(64) NOT NULL,
    career_id VARCHAR(64) NOT NULL,
    role_title VARCHAR(150) NOT NULL,
    relevance_score DOUBLE NOT NULL,
    transfer_rationale VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_ctr_career_role UNIQUE (career_id, role_title),
    CONSTRAINT fk_ctr_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE
);

-- ============================================================================
-- SEED DATA: 12 ACTIVE GOLDEN CAREERS
-- ============================================================================

-- ----------------------------------------------------------------------------
-- A. WORK ORIENTATION PROFILES (7 CANONICAL DIMENSIONS PER CAREER)
-- ----------------------------------------------------------------------------
INSERT INTO career_orientation_profiles (id, career_id, dimension, expected_score, importance_weight) VALUES
-- software-engineer
('cop-se-1', 'software-engineer', 'SYSTEMS', 80.0, 1.3),
('cop-se-2', 'software-engineer', 'ANALYTICAL', 75.0, 1.2),
('cop-se-3', 'software-engineer', 'STRUCTURED_EXECUTION', 65.0, 1.0),
('cop-se-4', 'software-engineer', 'EXPLORATORY', 50.0, 0.8),
('cop-se-5', 'software-engineer', 'PEOPLE', 40.0, 0.7),
('cop-se-6', 'software-engineer', 'CREATIVE', 45.0, 0.7),
('cop-se-7', 'software-engineer', 'LEADERSHIP_OWNERSHIP', 50.0, 0.8),

-- backend-developer
('cop-be-1', 'backend-developer', 'SYSTEMS', 85.0, 1.4),
('cop-be-2', 'backend-developer', 'ANALYTICAL', 75.0, 1.2),
('cop-be-3', 'backend-developer', 'STRUCTURED_EXECUTION', 70.0, 1.1),
('cop-be-4', 'backend-developer', 'EXPLORATORY', 45.0, 0.7),
('cop-be-5', 'backend-developer', 'PEOPLE', 35.0, 0.6),
('cop-be-6', 'backend-developer', 'CREATIVE', 35.0, 0.6),
('cop-be-7', 'backend-developer', 'LEADERSHIP_OWNERSHIP', 50.0, 0.8),

-- frontend-developer
('cop-fe-1', 'frontend-developer', 'CREATIVE', 75.0, 1.3),
('cop-fe-2', 'frontend-developer', 'SYSTEMS', 70.0, 1.1),
('cop-fe-3', 'frontend-developer', 'PEOPLE', 60.0, 1.0),
('cop-fe-4', 'frontend-developer', 'STRUCTURED_EXECUTION', 60.0, 0.9),
('cop-fe-5', 'frontend-developer', 'EXPLORATORY', 55.0, 0.9),
('cop-fe-6', 'frontend-developer', 'ANALYTICAL', 50.0, 0.8),
('cop-fe-7', 'frontend-developer', 'LEADERSHIP_OWNERSHIP', 50.0, 0.8),

-- data-analyst
('cop-da-1', 'data-analyst', 'ANALYTICAL', 85.0, 1.4),
('cop-da-2', 'data-analyst', 'STRUCTURED_EXECUTION', 75.0, 1.2),
('cop-da-3', 'data-analyst', 'PEOPLE', 60.0, 1.0),
('cop-da-4', 'data-analyst', 'SYSTEMS', 55.0, 0.9),
('cop-da-5', 'data-analyst', 'EXPLORATORY', 50.0, 0.8),
('cop-da-6', 'data-analyst', 'CREATIVE', 40.0, 0.7),
('cop-da-7', 'data-analyst', 'LEADERSHIP_OWNERSHIP', 50.0, 0.8),

-- data-scientist
('cop-ds-1', 'data-scientist', 'ANALYTICAL', 90.0, 1.5),
('cop-ds-2', 'data-scientist', 'EXPLORATORY', 80.0, 1.3),
('cop-ds-3', 'data-scientist', 'SYSTEMS', 65.0, 1.0),
('cop-ds-4', 'data-scientist', 'STRUCTURED_EXECUTION', 60.0, 0.9),
('cop-ds-5', 'data-scientist', 'PEOPLE', 50.0, 0.8),
('cop-ds-6', 'data-scientist', 'CREATIVE', 50.0, 0.8),
('cop-ds-7', 'data-scientist', 'LEADERSHIP_OWNERSHIP', 55.0, 0.8),

-- data-engineer
('cop-de-1', 'data-engineer', 'SYSTEMS', 85.0, 1.4),
('cop-de-2', 'data-engineer', 'ANALYTICAL', 75.0, 1.2),
('cop-de-3', 'data-engineer', 'STRUCTURED_EXECUTION', 75.0, 1.2),
('cop-de-4', 'data-engineer', 'EXPLORATORY', 50.0, 0.8),
('cop-de-5', 'data-engineer', 'PEOPLE', 40.0, 0.7),
('cop-de-6', 'data-engineer', 'CREATIVE', 35.0, 0.6),
('cop-de-7', 'data-engineer', 'LEADERSHIP_OWNERSHIP', 50.0, 0.8),

-- machine-learning-engineer
('cop-mle-1', 'machine-learning-engineer', 'ANALYTICAL', 90.0, 1.4),
('cop-mle-2', 'machine-learning-engineer', 'SYSTEMS', 85.0, 1.3),
('cop-mle-3', 'machine-learning-engineer', 'EXPLORATORY', 75.0, 1.2),
('cop-mle-4', 'machine-learning-engineer', 'STRUCTURED_EXECUTION', 65.0, 1.0),
('cop-mle-5', 'machine-learning-engineer', 'PEOPLE', 40.0, 0.7),
('cop-mle-6', 'machine-learning-engineer', 'CREATIVE', 45.0, 0.7),
('cop-mle-7', 'machine-learning-engineer', 'LEADERSHIP_OWNERSHIP', 55.0, 0.8),

-- cloud-devops-engineer
('cop-cde-1', 'cloud-devops-engineer', 'SYSTEMS', 90.0, 1.5),
('cop-cde-2', 'cloud-devops-engineer', 'STRUCTURED_EXECUTION', 80.0, 1.3),
('cop-cde-3', 'cloud-devops-engineer', 'ANALYTICAL', 65.0, 1.0),
('cop-cde-4', 'cloud-devops-engineer', 'LEADERSHIP_OWNERSHIP', 60.0, 0.9),
('cop-cde-5', 'cloud-devops-engineer', 'EXPLORATORY', 50.0, 0.8),
('cop-cde-6', 'cloud-devops-engineer', 'PEOPLE', 45.0, 0.7),
('cop-cde-7', 'cloud-devops-engineer', 'CREATIVE', 35.0, 0.6),

-- cybersecurity-analyst
('cop-csa-1', 'cybersecurity-analyst', 'STRUCTURED_EXECUTION', 85.0, 1.4),
('cop-csa-2', 'cybersecurity-analyst', 'SYSTEMS', 80.0, 1.3),
('cop-csa-3', 'cybersecurity-analyst', 'ANALYTICAL', 80.0, 1.3),
('cop-csa-4', 'cybersecurity-analyst', 'LEADERSHIP_OWNERSHIP', 60.0, 0.9),
('cop-csa-5', 'cybersecurity-analyst', 'EXPLORATORY', 55.0, 0.8),
('cop-csa-6', 'cybersecurity-analyst', 'PEOPLE', 45.0, 0.7),
('cop-csa-7', 'cybersecurity-analyst', 'CREATIVE', 35.0, 0.6),

-- ui-ux-designer
('cop-uud-1', 'ui-ux-designer', 'CREATIVE', 90.0, 1.5),
('cop-uud-2', 'ui-ux-designer', 'PEOPLE', 80.0, 1.3),
('cop-uud-3', 'ui-ux-designer', 'EXPLORATORY', 70.0, 1.1),
('cop-uud-4', 'ui-ux-designer', 'STRUCTURED_EXECUTION', 55.0, 0.8),
('cop-uud-5', 'ui-ux-designer', 'ANALYTICAL', 50.0, 0.8),
('cop-uud-6', 'ui-ux-designer', 'SYSTEMS', 45.0, 0.7),
('cop-uud-7', 'ui-ux-designer', 'LEADERSHIP_OWNERSHIP', 55.0, 0.8),

-- bi-analyst
('cop-bia-1', 'bi-analyst', 'ANALYTICAL', 80.0, 1.3),
('cop-bia-2', 'bi-analyst', 'STRUCTURED_EXECUTION', 75.0, 1.2),
('cop-bia-3', 'bi-analyst', 'PEOPLE', 70.0, 1.2),
('cop-bia-4', 'bi-analyst', 'SYSTEMS', 55.0, 0.9),
('cop-bia-5', 'bi-analyst', 'CREATIVE', 50.0, 0.8),
('cop-bia-6', 'bi-analyst', 'EXPLORATORY', 45.0, 0.7),
('cop-bia-7', 'bi-analyst', 'LEADERSHIP_OWNERSHIP', 55.0, 0.8),

-- ai-solutions-engineer
('cop-ase-1', 'ai-solutions-engineer', 'SYSTEMS', 80.0, 1.3),
('cop-ase-2', 'ai-solutions-engineer', 'ANALYTICAL', 80.0, 1.3),
('cop-ase-3', 'ai-solutions-engineer', 'EXPLORATORY', 75.0, 1.2),
('cop-ase-4', 'ai-solutions-engineer', 'STRUCTURED_EXECUTION', 65.0, 1.0),
('cop-ase-5', 'ai-solutions-engineer', 'PEOPLE', 60.0, 1.0),
('cop-ase-6', 'ai-solutions-engineer', 'LEADERSHIP_OWNERSHIP', 60.0, 0.9),
('cop-ase-7', 'ai-solutions-engineer', 'CREATIVE', 55.0, 0.8);

-- ----------------------------------------------------------------------------
-- B. CAREER EDUCATION PROFILES
-- ----------------------------------------------------------------------------
INSERT INTO career_education_profiles (id, career_id, field_of_study, relevance_tier, relevance_score) VALUES
-- software-engineer
('cep-se-1', 'software-engineer', 'Computer Science', 'PRIMARY', 1.0),
('cep-se-2', 'software-engineer', 'Software Engineering', 'PRIMARY', 1.0),
('cep-se-3', 'software-engineer', 'Computer Engineering', 'PRIMARY', 1.0),
('cep-se-4', 'software-engineer', 'Information Technology', 'TRANSFERABLE', 0.85),
('cep-se-5', 'software-engineer', 'Mathematics', 'TRANSFERABLE', 0.80),
('cep-se-6', 'software-engineer', 'Electrical Engineering', 'TRANSFERABLE', 0.80),
('cep-se-7', 'software-engineer', 'Physics', 'TRANSFERABLE', 0.75),

-- backend-developer
('cep-be-1', 'backend-developer', 'Computer Science', 'PRIMARY', 1.0),
('cep-be-2', 'backend-developer', 'Software Engineering', 'PRIMARY', 1.0),
('cep-be-3', 'backend-developer', 'Information Systems', 'TRANSFERABLE', 0.85),
('cep-be-4', 'backend-developer', 'Information Technology', 'TRANSFERABLE', 0.85),
('cep-be-5', 'backend-developer', 'Mathematics', 'TRANSFERABLE', 0.80),

-- frontend-developer
('cep-fe-1', 'frontend-developer', 'Computer Science', 'PRIMARY', 1.0),
('cep-fe-2', 'frontend-developer', 'Software Engineering', 'PRIMARY', 1.0),
('cep-fe-3', 'frontend-developer', 'Web Development', 'PRIMARY', 1.0),
('cep-fe-4', 'frontend-developer', 'Human Computer Interaction', 'PRIMARY', 0.95),
('cep-fe-5', 'frontend-developer', 'Information Technology', 'TRANSFERABLE', 0.85),
('cep-fe-6', 'frontend-developer', 'Graphic Design', 'TRANSFERABLE', 0.75),
('cep-fe-7', 'frontend-developer', 'Digital Media', 'TRANSFERABLE', 0.75),

-- data-analyst
('cep-da-1', 'data-analyst', 'Statistics', 'PRIMARY', 1.0),
('cep-da-2', 'data-analyst', 'Mathematics', 'PRIMARY', 1.0),
('cep-da-3', 'data-analyst', 'Data Science', 'PRIMARY', 1.0),
('cep-da-4', 'data-analyst', 'Economics', 'TRANSFERABLE', 0.85),
('cep-da-5', 'data-analyst', 'Business Analytics', 'PRIMARY', 0.95),
('cep-da-6', 'data-analyst', 'Computer Science', 'TRANSFERABLE', 0.85),
('cep-da-7', 'data-analyst', 'Finance', 'TRANSFERABLE', 0.80),
('cep-da-8', 'data-analyst', 'Information Systems', 'TRANSFERABLE', 0.80),

-- data-scientist
('cep-ds-1', 'data-scientist', 'Data Science', 'PRIMARY', 1.0),
('cep-ds-2', 'data-scientist', 'Statistics', 'PRIMARY', 1.0),
('cep-ds-3', 'data-scientist', 'Computer Science', 'PRIMARY', 1.0),
('cep-ds-4', 'data-scientist', 'Applied Mathematics', 'PRIMARY', 1.0),
('cep-ds-5', 'data-scientist', 'Physics', 'TRANSFERABLE', 0.85),
('cep-ds-6', 'data-scientist', 'Computational Biology', 'TRANSFERABLE', 0.80),
('cep-ds-7', 'data-scientist', 'Quantitative Economics', 'TRANSFERABLE', 0.80),

-- data-engineer
('cep-de-1', 'data-engineer', 'Computer Science', 'PRIMARY', 1.0),
('cep-de-2', 'data-engineer', 'Software Engineering', 'PRIMARY', 1.0),
('cep-de-3', 'data-engineer', 'Computer Engineering', 'PRIMARY', 1.0),
('cep-de-4', 'data-engineer', 'Information Technology', 'TRANSFERABLE', 0.85),
('cep-de-5', 'data-engineer', 'Data Science', 'TRANSFERABLE', 0.85),
('cep-de-6', 'data-engineer', 'Database Administration', 'TRANSFERABLE', 0.85),
('cep-de-7', 'data-engineer', 'Mathematics', 'TRANSFERABLE', 0.80),

-- machine-learning-engineer
('cep-mle-1', 'machine-learning-engineer', 'Computer Science', 'PRIMARY', 1.0),
('cep-mle-2', 'machine-learning-engineer', 'Artificial Intelligence', 'PRIMARY', 1.0),
('cep-mle-3', 'machine-learning-engineer', 'Data Science', 'PRIMARY', 1.0),
('cep-mle-4', 'machine-learning-engineer', 'Applied Mathematics', 'PRIMARY', 1.0),
('cep-mle-5', 'machine-learning-engineer', 'Computational Science', 'TRANSFERABLE', 0.85),
('cep-mle-6', 'machine-learning-engineer', 'Electrical Engineering', 'TRANSFERABLE', 0.85),
('cep-mle-7', 'machine-learning-engineer', 'Statistics', 'TRANSFERABLE', 0.85),

-- cloud-devops-engineer
('cep-cde-1', 'cloud-devops-engineer', 'Computer Science', 'PRIMARY', 1.0),
('cep-cde-2', 'cloud-devops-engineer', 'Information Technology', 'PRIMARY', 1.0),
('cep-cde-3', 'cloud-devops-engineer', 'Cloud Computing', 'PRIMARY', 1.0),
('cep-cde-4', 'cloud-devops-engineer', 'Computer Systems Engineering', 'PRIMARY', 1.0),
('cep-cde-5', 'cloud-devops-engineer', 'Cybersecurity', 'TRANSFERABLE', 0.85),
('cep-cde-6', 'cloud-devops-engineer', 'Software Engineering', 'TRANSFERABLE', 0.85),
('cep-cde-7', 'cloud-devops-engineer', 'Electrical Engineering', 'TRANSFERABLE', 0.80),
('cep-cde-8', 'cloud-devops-engineer', 'Telecommunications', 'TRANSFERABLE', 0.75),

-- cybersecurity-analyst
('cep-csa-1', 'cybersecurity-analyst', 'Cybersecurity', 'PRIMARY', 1.0),
('cep-csa-2', 'cybersecurity-analyst', 'Information Assurance', 'PRIMARY', 1.0),
('cep-csa-3', 'cybersecurity-analyst', 'Computer Science', 'PRIMARY', 1.0),
('cep-csa-4', 'cybersecurity-analyst', 'Information Technology', 'PRIMARY', 1.0),
('cep-csa-5', 'cybersecurity-analyst', 'Computer Engineering', 'TRANSFERABLE', 0.85),
('cep-csa-6', 'cybersecurity-analyst', 'Network Administration', 'TRANSFERABLE', 0.85),
('cep-csa-7', 'cybersecurity-analyst', 'Criminology & Cyber Crime', 'TRANSFERABLE', 0.75),

-- ui-ux-designer
('cep-uud-1', 'ui-ux-designer', 'Human Computer Interaction', 'PRIMARY', 1.0),
('cep-uud-2', 'ui-ux-designer', 'Graphic Design', 'PRIMARY', 1.0),
('cep-uud-3', 'ui-ux-designer', 'UI/UX Design', 'PRIMARY', 1.0),
('cep-uud-4', 'ui-ux-designer', 'Interaction Design', 'PRIMARY', 1.0),
('cep-uud-5', 'ui-ux-designer', 'Digital Arts', 'TRANSFERABLE', 0.85),
('cep-uud-6', 'ui-ux-designer', 'Psychology', 'TRANSFERABLE', 0.85),
('cep-uud-7', 'ui-ux-designer', 'Web Development', 'TRANSFERABLE', 0.80),
('cep-uud-8', 'ui-ux-designer', 'Communications', 'TRANSFERABLE', 0.70),

-- bi-analyst
('cep-bia-1', 'bi-analyst', 'Business Intelligence', 'PRIMARY', 1.0),
('cep-bia-2', 'bi-analyst', 'Business Analytics', 'PRIMARY', 1.0),
('cep-bia-3', 'bi-analyst', 'Information Systems', 'PRIMARY', 1.0),
('cep-bia-4', 'bi-analyst', 'Statistics', 'TRANSFERABLE', 0.85),
('cep-bia-5', 'bi-analyst', 'Economics', 'TRANSFERABLE', 0.85),
('cep-bia-6', 'bi-analyst', 'Finance', 'TRANSFERABLE', 0.80),
('cep-bia-7', 'bi-analyst', 'Computer Science', 'TRANSFERABLE', 0.80),
('cep-bia-8', 'bi-analyst', 'Business Administration', 'TRANSFERABLE', 0.75),

-- ai-solutions-engineer
('cep-ase-1', 'ai-solutions-engineer', 'Computer Science', 'PRIMARY', 1.0),
('cep-ase-2', 'ai-solutions-engineer', 'Software Engineering', 'PRIMARY', 1.0),
('cep-ase-3', 'ai-solutions-engineer', 'Artificial Intelligence', 'PRIMARY', 1.0),
('cep-ase-4', 'ai-solutions-engineer', 'Information Systems', 'TRANSFERABLE', 0.85),
('cep-ase-5', 'ai-solutions-engineer', 'Data Science', 'TRANSFERABLE', 0.85),
('cep-ase-6', 'ai-solutions-engineer', 'Electrical Engineering', 'TRANSFERABLE', 0.80);

-- ----------------------------------------------------------------------------
-- C. CAREER TRANSFERABLE ROLES
-- ----------------------------------------------------------------------------
INSERT INTO career_transferable_roles (id, career_id, role_title, relevance_score, transfer_rationale) VALUES
-- software-engineer
('ctr-se-1', 'software-engineer', 'Backend Developer', 0.90, 'Direct backend system architecture and database design experience'),
('ctr-se-2', 'software-engineer', 'Frontend Developer', 0.85, 'Direct application development and software craftsmanship'),
('ctr-se-3', 'software-engineer', 'Full Stack Developer', 0.95, 'Comprehensive software engineering and systems development skills'),
('ctr-se-4', 'software-engineer', 'Systems Analyst', 0.75, 'Transferable logical decomposition and technical specification skills'),
('ctr-se-5', 'software-engineer', 'QA Engineer', 0.75, 'Software testing, automation scripting, and code inspection background'),

-- backend-developer
('ctr-be-1', 'backend-developer', 'Software Engineer', 0.90, 'Core programming, data structures, and architecture experience'),
('ctr-be-2', 'backend-developer', 'Full Stack Developer', 0.85, 'Server-side routing, API creation, and database integration background'),
('ctr-be-3', 'backend-developer', 'Systems Administrator', 0.65, 'Server management and operational environment familiarity'),
('ctr-be-4', 'backend-developer', 'DevOps Engineer', 0.75, 'Service deployment, containerization, and networking awareness'),

-- frontend-developer
('ctr-fe-1', 'frontend-developer', 'Web Designer', 0.75, 'Visual layout and CSS styling background'),
('ctr-fe-2', 'frontend-developer', 'UI Designer', 0.75, 'Component design and layout structure familiarity'),
('ctr-fe-3', 'frontend-developer', 'Full Stack Developer', 0.85, 'Direct client-side JavaScript and component architecture experience'),
('ctr-fe-4', 'frontend-developer', 'Graphic Designer', 0.65, 'Visual layout, color theory, and responsive asset preparation'),

-- data-analyst
('ctr-da-1', 'data-analyst', 'BI Analyst', 0.90, 'Direct dashboard creation, metric tracking, and analytical reporting'),
('ctr-da-2', 'data-analyst', 'Business Analyst', 0.80, 'Strong requirement decomposition and data-driven insight delivery'),
('ctr-da-3', 'data-analyst', 'Financial Analyst', 0.75, 'Quantitative spreadsheet modeling and trend forecasting background'),
('ctr-da-4', 'data-analyst', 'Operations Analyst', 0.70, 'Process metrics tracking and quantitative problem decomposition'),

-- data-scientist
('ctr-ds-1', 'data-scientist', 'Data Analyst', 0.80, 'Solid statistical analysis, data cleaning, and reporting foundation'),
('ctr-ds-2', 'data-scientist', 'Machine Learning Engineer', 0.90, 'Direct algorithmic modeling, feature engineering, and evaluation'),
('ctr-ds-3', 'data-scientist', 'Quantitative Analyst', 0.85, 'Strong mathematical modeling and statistical forecasting rigor'),
('ctr-ds-4', 'data-scientist', 'Research Scientist', 0.80, 'Transferable empirical analysis and experimental methodology'),
('ctr-ds-5', 'data-scientist', 'BI Analyst', 0.70, 'Relevant data exploration and business metric modeling background'),

-- data-engineer
('ctr-de-1', 'data-engineer', 'Database Administrator', 0.85, 'Direct database management, schema design, and query optimization'),
('ctr-de-2', 'data-engineer', 'Data Analyst', 0.75, 'Transferable SQL, metric modeling, and analytics pipeline experience'),
('ctr-de-3', 'data-engineer', 'Backend Developer', 0.80, 'Strong data structures, API, and server pipeline development skills'),
('ctr-de-4', 'data-engineer', 'BI Developer', 0.80, 'Direct ETL pipeline construction and data warehouse modeling experience'),
('ctr-de-5', 'data-engineer', 'Systems Administrator', 0.65, 'Server management and storage infrastructure familiarity'),

-- machine-learning-engineer
('ctr-mle-1', 'machine-learning-engineer', 'Data Scientist', 0.85, 'Strong algorithmic modeling, feature engineering, and mathematics'),
('ctr-mle-2', 'machine-learning-engineer', 'Software Engineer', 0.85, 'Production code delivery, distributed systems, and API design'),
('ctr-mle-3', 'machine-learning-engineer', 'Backend Developer', 0.80, 'High-performance API and microservice backend experience'),
('ctr-mle-4', 'machine-learning-engineer', 'Research Engineer', 0.80, 'Model experimentation, prototype implementation, and benchmarking'),

-- cloud-devops-engineer
('ctr-cde-1', 'cloud-devops-engineer', 'Systems Administrator', 0.85, 'Strong operational systems and Linux infrastructure background'),
('ctr-cde-2', 'cloud-devops-engineer', 'Linux Administrator', 0.90, 'Direct Linux server environment and shell automation experience'),
('ctr-cde-3', 'cloud-devops-engineer', 'Network Engineer', 0.75, 'Relevant networking protocols and infrastructure knowledge'),
('ctr-cde-4', 'cloud-devops-engineer', 'Software Engineer', 0.80, 'Transferable programming and application lifecycle experience'),
('ctr-cde-5', 'cloud-devops-engineer', 'Site Reliability Engineer', 0.95, 'Directly aligned reliability, monitoring, and automation experience'),
('ctr-cde-6', 'cloud-devops-engineer', 'IT Support Specialist', 0.60, 'Foundational infrastructure troubleshooting and technical operations'),

-- cybersecurity-analyst
('ctr-csa-1', 'cybersecurity-analyst', 'Network Administrator', 0.80, 'Deep understanding of network topography, routing, and firewalls'),
('ctr-csa-2', 'cybersecurity-analyst', 'Systems Administrator', 0.75, 'Server access controls, OS hardening, and patch management'),
('ctr-csa-3', 'cybersecurity-analyst', 'IT Specialist', 0.60, 'Security awareness, endpoint management, and incident triage'),
('ctr-csa-4', 'cybersecurity-analyst', 'Security Auditor', 0.85, 'Compliance frameworks, vulnerability assessments, and risk control'),

-- ui-ux-designer
('ctr-uud-1', 'ui-ux-designer', 'Product Designer', 0.95, 'Comprehensive user research, interaction design, and prototyping'),
('ctr-uud-2', 'ui-ux-designer', 'Graphic Designer', 0.75, 'Visual hierarchy, typography, and vector asset design'),
('ctr-uud-3', 'ui-ux-designer', 'Frontend Developer', 0.70, 'User interaction, layout accessibility, and design system awareness'),
('ctr-uud-4', 'ui-ux-designer', 'UX Researcher', 0.85, 'Qualitative user interviews, usability testing, and persona creation'),

-- bi-analyst
('ctr-bia-1', 'bi-analyst', 'Data Analyst', 0.85, 'Direct SQL query authoring and analytical data wrangling'),
('ctr-bia-2', 'bi-analyst', 'Business Analyst', 0.80, 'Stakeholder management, requirement gathering, and process KPIs'),
('ctr-bia-3', 'bi-analyst', 'Financial Analyst', 0.75, 'Executive reporting, variance analysis, and dashboard modeling'),
('ctr-bia-4', 'bi-analyst', 'Marketing Analyst', 0.70, 'Campaign metrics, customer segmentation, and performance tracking'),

-- ai-solutions-engineer
('ctr-ase-1', 'ai-solutions-engineer', 'Software Engineer', 0.85, 'Application development and modular API integration background'),
('ctr-ase-2', 'ai-solutions-engineer', 'Full Stack Developer', 0.80, 'End-to-end web architecture and AI service consumption'),
('ctr-ase-3', 'ai-solutions-engineer', 'Machine Learning Engineer', 0.85, 'Model capability comprehension, prompting, and deployment'),
('ctr-ase-4', 'ai-solutions-engineer', 'Solutions Architect', 0.80, 'Client technical consulting, systems integration, and cloud patterns');
