-- ============================================================================
-- SkillPilot Migration V26: Career Market Intelligence (Phase 10)
-- V26__career_market_intelligence.sql
--
-- PURPOSE:
-- 1. External Identity & Crosswalk Mappings (O*NET, ESCO, BLS, ILOSTAT)
-- 2. Career Aliases & Alternate Titles for Normalization
-- 3. Data Ingestion Runs Registry & Audit
-- 4. Staging & Review Layer for Discovered/Updated Occupations
-- 5. Immutable Market Observations (Salary, Demand, Employment, Growth)
-- 6. Market Skill Demand Aggregations
-- 7. External Market Source Metadata, Health & Attribution
-- ============================================================================

-- 1. CAREER EXTERNAL MAPPINGS
CREATE TABLE career_external_mappings (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    career_id VARCHAR(64) NOT NULL,
    source VARCHAR(32) NOT NULL,
    external_id VARCHAR(100) NOT NULL,
    source_version VARCHAR(50) NULL,
    mapping_confidence VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cem_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE,
    CONSTRAINT uq_career_source_ext UNIQUE (career_id, source, external_id),
    INDEX idx_cem_source_ext (source, external_id),
    INDEX idx_cem_career (career_id)
);

-- 2. SKILL EXTERNAL MAPPINGS
CREATE TABLE skill_external_mappings (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    skill_id VARCHAR(64) NOT NULL,
    source VARCHAR(32) NOT NULL,
    external_id VARCHAR(150) NOT NULL,
    source_version VARCHAR(50) NULL,
    mapping_confidence VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_sem_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uq_skill_source_ext UNIQUE (skill_id, source, external_id),
    INDEX idx_sem_source_ext (source, external_id),
    INDEX idx_sem_skill (skill_id)
);

-- 3. CAREER ALIASES (Alternate Job Titles for Normalization)
CREATE TABLE career_aliases (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    career_id VARCHAR(64) NOT NULL,
    alias_title VARCHAR(150) NOT NULL,
    source VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ca_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE,
    CONSTRAINT uq_career_alias UNIQUE (career_id, alias_title),
    INDEX idx_ca_alias (alias_title),
    INDEX idx_ca_career (career_id)
);

-- 4. DATA INGESTION RUNS
CREATE TABLE data_ingestion_runs (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    source VARCHAR(32) NOT NULL,
    source_version VARCHAR(50) NULL,
    trigger_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    record_count INT NOT NULL DEFAULT 0,
    new_count INT NOT NULL DEFAULT 0,
    updated_count INT NOT NULL DEFAULT 0,
    unchanged_count INT NOT NULL DEFAULT 0,
    rejected_count INT NOT NULL DEFAULT 0,
    review_count INT NOT NULL DEFAULT 0,
    published_count INT NOT NULL DEFAULT 0,
    error_count INT NOT NULL DEFAULT 0,
    checksum VARCHAR(64) NULL,
    error_log TEXT NULL,
    created_by VARCHAR(100) NOT NULL DEFAULT 'system',
    INDEX idx_dir_source (source),
    INDEX idx_dir_status (status),
    INDEX idx_dir_started (started_at DESC)
);

-- 5. STAGED CAREER RECORDS (Staging & Review Layer)
CREATE TABLE staged_career_records (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    ingestion_run_id VARCHAR(36) NOT NULL,
    source VARCHAR(32) NOT NULL,
    source_external_id VARCHAR(100) NOT NULL,
    source_title VARCHAR(150) NOT NULL,
    proposed_career_id VARCHAR(64) NULL,
    proposed_title VARCHAR(150) NOT NULL,
    proposed_category VARCHAR(100) NOT NULL,
    proposed_description TEXT NOT NULL,
    change_type VARCHAR(20) NOT NULL DEFAULT 'NEW',
    review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING_REVIEW',
    mapping_status VARCHAR(20) NOT NULL DEFAULT 'UNMAPPED',
    confidence VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
    staged_skills_json LONGTEXT NULL,
    staged_aliases_json TEXT NULL,
    diff_summary_json TEXT NULL,
    validation_issues TEXT NULL,
    reviewed_by VARCHAR(100) NULL,
    reviewed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_scr_run FOREIGN KEY (ingestion_run_id) REFERENCES data_ingestion_runs(id) ON DELETE CASCADE,
    INDEX idx_scr_run (ingestion_run_id),
    INDEX idx_scr_review (review_status),
    INDEX idx_scr_source_ext (source, source_external_id),
    INDEX idx_scr_change (change_type)
);

-- 6. MARKET OBSERVATIONS (Immutable Historical Labor Market Data)
CREATE TABLE market_observations (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    career_id VARCHAR(64) NOT NULL,
    source VARCHAR(32) NOT NULL,
    source_external_id VARCHAR(100) NULL,
    source_version VARCHAR(50) NULL,
    metric_type VARCHAR(50) NOT NULL,
    numeric_value DOUBLE NULL,
    text_value TEXT NULL,
    unit VARCHAR(50) NULL,
    currency VARCHAR(10) NULL,
    geography VARCHAR(50) NOT NULL DEFAULT 'GLOBAL',
    period_start DATE NULL,
    period_end DATE NULL,
    sample_size BIGINT NULL,
    coverage VARCHAR(50) NULL,
    methodology VARCHAR(150) NULL,
    confidence VARCHAR(16) NOT NULL DEFAULT 'HIGH',
    is_projection BOOLEAN NOT NULL DEFAULT FALSE,
    retrieved_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_mo_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE,
    INDEX idx_mo_career_lookup (career_id, metric_type, geography, retrieved_at DESC),
    INDEX idx_mo_source (source, retrieved_at DESC),
    INDEX idx_mo_metric (metric_type, geography)
);

-- 7. MARKET SKILL DEMANDS (Skill In-Demand Observations by Occupation)
CREATE TABLE market_skill_demands (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    career_id VARCHAR(64) NOT NULL,
    skill_id VARCHAR(64) NULL,
    skill_name VARCHAR(100) NOT NULL,
    request_count INT NOT NULL DEFAULT 0,
    demand_share DOUBLE NOT NULL DEFAULT 0.0,
    geography VARCHAR(50) NOT NULL DEFAULT 'GLOBAL',
    period_start DATE NULL,
    period_end DATE NULL,
    source VARCHAR(32) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_msd_career FOREIGN KEY (career_id) REFERENCES careers(id) ON DELETE CASCADE,
    CONSTRAINT fk_msd_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE SET NULL,
    INDEX idx_msd_career (career_id, geography, demand_share DESC),
    INDEX idx_msd_skill (skill_id)
);

-- 8. MARKET SOURCE METADATA & HEALTH
CREATE TABLE market_source_metadata (
    source VARCHAR(32) NOT NULL PRIMARY KEY,
    display_name VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'HEALTHY',
    current_release VARCHAR(50) NULL,
    license_type VARCHAR(100) NOT NULL,
    terms_url VARCHAR(255) NOT NULL,
    attribution_text TEXT NOT NULL,
    coverage_geographies VARCHAR(200) NOT NULL,
    last_attempt_at TIMESTAMP NULL,
    last_success_at TIMESTAMP NULL,
    last_failure_at TIMESTAMP NULL,
    last_error TEXT NULL,
    failure_count INT NOT NULL DEFAULT 0,
    next_scheduled_refresh TIMESTAMP NULL,
    refresh_cadence VARCHAR(50) NOT NULL DEFAULT 'MONTHLY',
    is_configured BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================================
-- SEED INITIAL DATA: Sources, Golden Career Crosswalks, Aliases & Observations
-- ============================================================================

-- A. Sources Metadata & Licensing Attribution
INSERT INTO market_source_metadata (
    source, display_name, status, current_release, license_type, terms_url, attribution_text,
    coverage_geographies, last_attempt_at, last_success_at, refresh_cadence, is_configured, updated_at
) VALUES
(
    'ONET', 'O*NET Occupational Information Network', 'HEALTHY', '31.0 (August 2026)',
    'CC BY 4.0 / USDOL-ETA', 'https://www.onetcenter.org/license_portal.html',
    'O*NET™ is a trademark of the U.S. Department of Labor, Employment and Training Administration (USDOL/ETA). Used under CC BY 4.0 license.',
    'US, GLOBAL', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'QUARTERLY', TRUE, CURRENT_TIMESTAMP
),
(
    'ESCO', 'European Skills, Competences, Qualifications and Occupations', 'HEALTHY', 'v1.2.1',
    'European Commission Open Data', 'https://ec.europa.eu/esco/portal/licence',
    'European Commission ESCO classification v1.2.1. Free for commercial and non-commercial reuse.',
    'EU, GLOBAL', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'QUARTERLY', TRUE, CURRENT_TIMESTAMP
),
(
    'BLS', 'U.S. Bureau of Labor Statistics', 'HEALTHY', 'OES & Projections 2025-2035',
    'U.S. Public Domain', 'https://www.bls.gov/bls/linksite.htm',
    'Data source: U.S. Bureau of Labor Statistics Occupational Employment and Wage Statistics (OEWS). Public domain federal records.',
    'US', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'ANNUAL', TRUE, CURRENT_TIMESTAMP
),
(
    'ILOSTAT', 'International Labour Organization ILOSTAT Database', 'HEALTHY', '2026 Baseline',
    'ILO Open Data Licence', 'https://ilostat.ilo.org/data/terms-of-use/',
    'ILOSTAT database, International Labour Organization. Standardized international labor market indicators.',
    'GLOBAL, LK, US, EU', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'BI_ANNUAL', TRUE, CURRENT_TIMESTAMP
),
(
    'DCS', 'Sri Lanka Department of Census and Statistics', 'HEALTHY', 'Labour Force Survey 2026 Q2',
    'Official Government Open Statistics', 'http://www.statistics.gov.lk',
    'Department of Census and Statistics, Sri Lanka. Sri Lanka Labour Force Survey (LFS) official quarterly reports.',
    'LK', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'QUARTERLY', TRUE, CURRENT_TIMESTAMP
),
(
    'ADZUNA', 'Adzuna Labor Market API', 'HEALTHY', 'v1.0 Live API',
    'Commercial Data Feed Agreement', 'https://developer.adzuna.com',
    'Job vacancy counts and salary analytics supplied by Adzuna Labor Market Data Feed.',
    'US, UK, GLOBAL', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'DAILY', TRUE, CURRENT_TIMESTAMP
);

-- B. Crosswalk External Mappings for the 12 Golden Careers
INSERT INTO career_external_mappings (id, career_id, source, external_id, source_version, mapping_confidence, created_at, updated_at) VALUES
('cem-cld-onet', 'cloud-devops-engineer', 'ONET', '15-1254.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-cld-esco', 'cloud-devops-engineer', 'ESCO', 'http://data.europa.eu/esco/occupation/2512.1', '1.2.1', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-swe-onet', 'software-engineer', 'ONET', '15-1252.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-swe-esco', 'software-engineer', 'ESCO', 'http://data.europa.eu/esco/occupation/2512.2', '1.2.1', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dsc-onet', 'data-scientist', 'ONET', '15-2051.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dsc-esco', 'data-scientist', 'ESCO', 'http://data.europa.eu/esco/occupation/2120.1', '1.2.1', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-mle-onet', 'machine-learning-engineer', 'ONET', '15-2099.01', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-mle-esco', 'machine-learning-engineer', 'ESCO', 'http://data.europa.eu/esco/occupation/2120.2', '1.2.1', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-ais-onet', 'ai-solutions-engineer', 'ONET', '15-1221.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-deng-onet', 'data-engineer', 'ONET', '15-1243.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-bed-onet', 'backend-developer', 'ONET', '15-1252.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-fed-onet', 'frontend-developer', 'ONET', '15-1254.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-sec-onet', 'cybersecurity-analyst', 'ONET', '15-1212.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-sec-esco', 'cybersecurity-analyst', 'ESCO', 'http://data.europa.eu/esco/occupation/2529.1', '1.2.1', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dan-onet', 'data-analyst', 'ONET', '15-2051.01', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-bia-onet', 'bi-analyst', 'ONET', '15-2051.01', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-uxd-onet', 'ui-ux-designer', 'ONET', '15-1255.00', '31.0', 'HIGH', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- C. Career Aliases for Title Normalization
INSERT INTO career_aliases (id, career_id, alias_title, source, created_at) VALUES
('ca-1', 'cloud-devops-engineer', 'Site Reliability Engineer', 'ONET_ALT_TITLE', CURRENT_TIMESTAMP),
('ca-2', 'cloud-devops-engineer', 'Cloud Infrastructure Engineer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-3', 'cloud-devops-engineer', 'Platform Operations Engineer', 'ESCO_ALT_LABEL', CURRENT_TIMESTAMP),
('ca-4', 'software-engineer', 'Software Developer', 'ONET_ALT_TITLE', CURRENT_TIMESTAMP),
('ca-5', 'software-engineer', 'Application Programmer', 'ESCO_ALT_LABEL', CURRENT_TIMESTAMP),
('ca-6', 'software-engineer', 'Systems Developer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-7', 'data-scientist', 'Applied Data Scientist', 'MANUAL', CURRENT_TIMESTAMP),
('ca-8', 'data-scientist', 'Quantitative Analyst', 'ONET_ALT_TITLE', CURRENT_TIMESTAMP),
('ca-9', 'machine-learning-engineer', 'ML Ops Engineer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-10', 'machine-learning-engineer', 'Deep Learning Engineer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-11', 'data-engineer', 'Big Data Developer', 'ONET_ALT_TITLE', CURRENT_TIMESTAMP),
('ca-12', 'backend-developer', 'Server-Side Developer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-13', 'frontend-developer', 'Web UI Developer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-14', 'cybersecurity-analyst', 'Information Security Officer', 'ONET_ALT_TITLE', CURRENT_TIMESTAMP),
('ca-15', 'cybersecurity-analyst', 'SOC Analyst', 'MANUAL', CURRENT_TIMESTAMP),
('ca-16', 'data-analyst', 'Analytics Specialist', 'MANUAL', CURRENT_TIMESTAMP),
('ca-17', 'ui-ux-designer', 'Product Designer', 'MANUAL', CURRENT_TIMESTAMP),
('ca-18', 'ui-ux-designer', 'Interaction Designer', 'ONET_ALT_TITLE', CURRENT_TIMESTAMP);

-- D. Initial Authoritative Market Observations for Golden Careers (LK, US, GLOBAL)
-- 1. Cloud / DevOps Engineer
INSERT INTO market_observations (id, career_id, source, metric_type, numeric_value, text_value, unit, currency, geography, period_start, period_end, sample_size, coverage, methodology, confidence, is_projection, retrieved_at, created_at) VALUES
('mo-cld-1', 'cloud-devops-engineer', 'DCS', 'MEDIAN_SALARY', 350000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 450, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-2', 'cloud-devops-engineer', 'DCS', 'SALARY_RANGE_LOW', 220000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 450, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-3', 'cloud-devops-engineer', 'DCS', 'SALARY_RANGE_HIGH', 600000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 450, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-4', 'cloud-devops-engineer', 'DCS', 'EMPLOYMENT_COUNT', 8200.0, NULL, 'PERSONS', NULL, 'LK', '2026-01-01', '2026-06-30', 450, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-5', 'cloud-devops-engineer', 'DCS', 'EMPLOYMENT_TREND', 14.5, 'RISING', 'PERCENT', NULL, 'LK', '2025-06-30', '2026-06-30', 450, 'NATIONAL', 'OBSERVED_YEAR_OVER_YEAR', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-6', 'cloud-devops-engineer', 'BLS', 'MEDIAN_SALARY', 132000.0, NULL, 'CURRENCY_ANNUAL', 'USD', 'US', '2025-01-01', '2025-12-31', 28500, 'NATIONAL', 'BLS_OEWS_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-7', 'cloud-devops-engineer', 'BLS', 'PROJECTED_GROWTH', 21.0, 'RISING', 'PERCENT', NULL, 'US', '2025-01-01', '2035-12-31', NULL, 'NATIONAL', 'BLS_10YR_EMPLOYMENT_PROJECTIONS', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-8', 'cloud-devops-engineer', 'BLS', 'PROJECTED_ANNUAL_OPENINGS', 41200.0, NULL, 'OPENINGS_PER_YEAR', NULL, 'US', '2025-01-01', '2035-12-31', NULL, 'NATIONAL', 'BLS_10YR_OPENINGS_PROJECTION', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-cld-9', 'cloud-devops-engineer', 'ADZUNA', 'CURRENT_JOB_POSTINGS', 14500.0, 'RISING', 'VACANCIES', NULL, 'US', '2026-09-01', '2026-09-30', 14500, 'NATIONAL', 'LIVE_JOB_FEED_INDEX', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 2. Software Engineer
INSERT INTO market_observations (id, career_id, source, metric_type, numeric_value, text_value, unit, currency, geography, period_start, period_end, sample_size, coverage, methodology, confidence, is_projection, retrieved_at, created_at) VALUES
('mo-swe-1', 'software-engineer', 'DCS', 'MEDIAN_SALARY', 280000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 1200, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-2', 'software-engineer', 'DCS', 'SALARY_RANGE_LOW', 180000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 1200, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-3', 'software-engineer', 'DCS', 'SALARY_RANGE_HIGH', 500000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 1200, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-4', 'software-engineer', 'DCS', 'EMPLOYMENT_COUNT', 38500.0, NULL, 'PERSONS', NULL, 'LK', '2026-01-01', '2026-06-30', 1200, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-5', 'software-engineer', 'DCS', 'EMPLOYMENT_TREND', 11.2, 'RISING', 'PERCENT', NULL, 'LK', '2025-06-30', '2026-06-30', 1200, 'NATIONAL', 'OBSERVED_YEAR_OVER_YEAR', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-6', 'software-engineer', 'BLS', 'MEDIAN_SALARY', 130160.0, NULL, 'CURRENCY_ANNUAL', 'USD', 'US', '2025-01-01', '2025-12-31', 95000, 'NATIONAL', 'BLS_OEWS_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-7', 'software-engineer', 'BLS', 'PROJECTED_GROWTH', 17.0, 'RISING', 'PERCENT', NULL, 'US', '2025-01-01', '2035-12-31', NULL, 'NATIONAL', 'BLS_10YR_EMPLOYMENT_PROJECTIONS', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-8', 'software-engineer', 'BLS', 'PROJECTED_ANNUAL_OPENINGS', 140000.0, NULL, 'OPENINGS_PER_YEAR', NULL, 'US', '2025-01-01', '2035-12-31', NULL, 'NATIONAL', 'BLS_10YR_OPENINGS_PROJECTION', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-swe-9', 'software-engineer', 'ADZUNA', 'CURRENT_JOB_POSTINGS', 52300.0, 'RISING', 'VACANCIES', NULL, 'US', '2026-09-01', '2026-09-30', 52300, 'NATIONAL', 'LIVE_JOB_FEED_INDEX', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 3. Data Scientist
INSERT INTO market_observations (id, career_id, source, metric_type, numeric_value, text_value, unit, currency, geography, period_start, period_end, sample_size, coverage, methodology, confidence, is_projection, retrieved_at, created_at) VALUES
('mo-dsc-1', 'data-scientist', 'DCS', 'MEDIAN_SALARY', 320000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 280, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-2', 'data-scientist', 'DCS', 'SALARY_RANGE_LOW', 200000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 280, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-3', 'data-scientist', 'DCS', 'SALARY_RANGE_HIGH', 550000.0, NULL, 'CURRENCY_MONTHLY', 'LKR', 'LK', '2026-01-01', '2026-06-30', 280, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-4', 'data-scientist', 'DCS', 'EMPLOYMENT_COUNT', 4100.0, NULL, 'PERSONS', NULL, 'LK', '2026-01-01', '2026-06-30', 280, 'NATIONAL', 'DCS_LABOUR_FORCE_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-5', 'data-scientist', 'DCS', 'EMPLOYMENT_TREND', 16.8, 'RISING', 'PERCENT', NULL, 'LK', '2025-06-30', '2026-06-30', 280, 'NATIONAL', 'OBSERVED_YEAR_OVER_YEAR', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-6', 'data-scientist', 'BLS', 'MEDIAN_SALARY', 108020.0, NULL, 'CURRENCY_ANNUAL', 'USD', 'US', '2025-01-01', '2025-12-31', 34000, 'NATIONAL', 'BLS_OEWS_SURVEY', 'HIGH', FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-7', 'data-scientist', 'BLS', 'PROJECTED_GROWTH', 36.0, 'RISING', 'PERCENT', NULL, 'US', '2025-01-01', '2035-12-31', NULL, 'NATIONAL', 'BLS_10YR_EMPLOYMENT_PROJECTIONS', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('mo-dsc-8', 'data-scientist', 'BLS', 'PROJECTED_ANNUAL_OPENINGS', 20800.0, NULL, 'OPENINGS_PER_YEAR', NULL, 'US', '2025-01-01', '2035-12-31', NULL, 'NATIONAL', 'BLS_10YR_OPENINGS_PROJECTION', 'HIGH', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- E. Initial Market Skill Demands
INSERT INTO market_skill_demands (id, career_id, skill_id, skill_name, request_count, demand_share, geography, source, created_at) VALUES
('msd-1', 'cloud-devops-engineer', 'aws', 'AWS', 12400, 0.85, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-2', 'cloud-devops-engineer', 'docker', 'Docker', 11200, 0.77, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-3', 'cloud-devops-engineer', 'kubernetes', 'Kubernetes', 10800, 0.74, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-4', 'cloud-devops-engineer', 'ci-cd', 'CI/CD Pipelines', 9800, 0.67, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-5', 'cloud-devops-engineer', 'linux', 'Linux Administration', 8900, 0.61, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-6', 'software-engineer', 'python', 'Python', 28500, 0.71, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-7', 'software-engineer', 'java', 'Java', 25400, 0.63, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-8', 'software-engineer', 'sql', 'SQL', 24100, 0.60, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-9', 'software-engineer', 'git', 'Git Version Control', 21800, 0.54, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-10', 'data-scientist', 'python', 'Python', 19800, 0.88, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-11', 'data-scientist', 'sql', 'SQL', 16200, 0.72, 'US', 'ADZUNA', CURRENT_TIMESTAMP),
('msd-12', 'data-scientist', 'machine-learning', 'Machine Learning', 15100, 0.67, 'US', 'ADZUNA', CURRENT_TIMESTAMP);
