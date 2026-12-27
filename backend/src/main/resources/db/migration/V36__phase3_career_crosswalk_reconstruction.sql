-- ============================================================================
-- SkillPilot Migration V36: Phase 3 Career & Occupation Crosswalk Reconstruction
-- V36__phase3_career_crosswalk_reconstruction.sql
--
-- Forward-only, non-destructive migration:
-- - Preserves all historical V26 rows (marks superseded/retired rows explicitly; zero deletes).
-- - Corrects erroneous V26 O*NET codes:
--     * machine-learning-engineer: 15-2099.01 (Bioinformatics Technicians) -> SUPERSEDED_INCORRECT_CODE
--     * cloud-devops-engineer: 15-1254.00 (Web Developers) -> SUPERSEDED_INCORRECT_CODE
-- - Adds evidence-based O*NET 31.1 and BLS 6-digit SOC crosswalk entries with honest
--   review_status, mapping_confidence, and rationale (no forced 1:1 mappings).
-- - Marks historical ESCO rows as HISTORICAL_RETIRED_PROVIDER (preserved for audit).
-- ============================================================================

-- 1. Preserve historical ESCO mappings with truthful lifecycle status
UPDATE career_external_mappings
SET review_status = 'HISTORICAL_RETIRED_PROVIDER',
    mapping_rationale = 'Historical V26 ESCO mapping preserved for audit provenance; ESCO is retired.'
WHERE source = 'ESCO';

-- 2. Supersede definitively incorrect V26 O*NET codes (do NOT delete)
UPDATE career_external_mappings
SET mapping_confidence = 'LOW',
    review_status = 'SUPERSEDED_INCORRECT_CODE',
    mapping_rationale = 'Superseded in Phase 3: O*NET 31.1 15-2099.01 is Bioinformatics Technicians, not Machine Learning Engineer.'
WHERE id = 'cem-mle-onet';

UPDATE career_external_mappings
SET mapping_confidence = 'LOW',
    review_status = 'SUPERSEDED_INCORRECT_CODE',
    mapping_rationale = 'Superseded in Phase 3: O*NET 31.1 15-1254.00 is Web Developers, not Cloud / DevOps Engineer.'
WHERE id = 'cem-cld-onet';

-- 3. Update verified single & shared O*NET 31.1 mappings honestly
UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'HIGH', review_status = 'VERIFIED_AGAINST_31_1',
    mapping_rationale = 'Direct match to O*NET 31.1 15-1252.00 (Software Developers).'
WHERE id = 'cem-swe-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'MEDIUM', review_status = 'PENDING_REVIEW',
    mapping_rationale = 'Specialization sharing O*NET 31.1 15-1252.00 (Software Developers) with software-engineer.'
WHERE id = 'cem-bed-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'MEDIUM', review_status = 'VERIFIED_AGAINST_31_1',
    mapping_rationale = 'Maps to O*NET 31.1 15-1254.00 (Web Developers); separated from cloud-devops-engineer.'
WHERE id = 'cem-fed-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'HIGH', review_status = 'VERIFIED_AGAINST_31_1',
    mapping_rationale = 'Direct match to O*NET 31.1 15-1212.00 (Information Security Analysts).'
WHERE id = 'cem-sec-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'HIGH', review_status = 'VERIFIED_AGAINST_31_1',
    mapping_rationale = 'Direct match to O*NET 31.1 15-2051.00 (Data Scientists).'
WHERE id = 'cem-dsc-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'MEDIUM', review_status = 'PENDING_REVIEW',
    mapping_rationale = 'Primary O*NET 31.1 mapping for data-engineer (Database Architects); paired with 15-1243.01.'
WHERE id = 'cem-deng-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'MEDIUM', review_status = 'PENDING_REVIEW',
    mapping_rationale = 'Shared with bi-analyst; paired with 15-2041.00 (Statisticians) for data-analyst.'
WHERE id = 'cem-dan-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'LOW', review_status = 'PENDING_REVIEW',
    mapping_rationale = 'Composite role with no standalone O*NET 31.1 code; spans 15-1221.00 and 15-1252.00.'
WHERE id = 'cem-ais-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'HIGH', review_status = 'VERIFIED_AGAINST_31_1',
    mapping_rationale = 'Direct match to O*NET 31.1 15-1255.00 (Web and Digital Interface Designers). Retained out of demo scope.'
WHERE id = 'cem-uxd-onet';

UPDATE career_external_mappings
SET source_version = '31.1', mapping_confidence = 'HIGH', review_status = 'VERIFIED_AGAINST_31_1',
    mapping_rationale = 'Direct match to O*NET 31.1 15-2051.01 (Business Intelligence Analysts). Retained out of demo scope.'
WHERE id = 'cem-bia-onet';

-- 4. Insert legitimate one-to-many O*NET 31.1 crosswalks
INSERT INTO career_external_mappings (id, career_id, source, external_id, source_version, mapping_confidence, review_status, mapping_rationale, created_at, updated_at) VALUES
('cem-mle-onet-1221', 'machine-learning-engineer', 'ONET', '15-1221.00', '31.1', 'LOW', 'PENDING_REVIEW', 'Replaces erroneous V26 15-2099.01; nearest research-engineering O*NET 31.1 code.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-mle-onet-2051', 'machine-learning-engineer', 'ONET', '15-2051.00', '31.1', 'LOW', 'PENDING_REVIEW', 'Replaces erroneous V26 15-2099.01; secondary ML/data-science O*NET 31.1 code.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-cld-onet-129908', 'cloud-devops-engineer', 'ONET', '15-1299.08', '31.1', 'MEDIUM', 'PENDING_REVIEW', 'Replaces erroneous V26 15-1254.00; Computer Systems Engineers/Architects.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-cld-onet-1244', 'cloud-devops-engineer', 'ONET', '15-1244.00', '31.1', 'MEDIUM', 'PENDING_REVIEW', 'Replaces erroneous V26 15-1254.00; Network and Computer Systems Administrators.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-deng-onet-124301', 'data-engineer', 'ONET', '15-1243.01', '31.1', 'MEDIUM', 'PENDING_REVIEW', 'Secondary O*NET 31.1 code (Data Warehousing Specialists) for data-engineer.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dan-onet-2041', 'data-analyst', 'ONET', '15-2041.00', '31.1', 'MEDIUM', 'PENDING_REVIEW', 'Secondary O*NET 31.1 code (Statisticians) for data-analyst.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-ais-onet-1252', 'ai-solutions-engineer', 'ONET', '15-1252.00', '31.1', 'LOW', 'PENDING_REVIEW', 'Secondary O*NET 31.1 code (Software Developers) for composite AI Solutions Engineer.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- 5. Insert evidence-based BLS 6-digit SOC crosswalks (OEWS May 2025 / Projections 2025-2035)
INSERT INTO career_external_mappings (id, career_id, source, external_id, source_version, mapping_confidence, review_status, mapping_rationale, created_at, updated_at) VALUES
('cem-swe-bls-1252', 'software-engineer', 'BLS', '15-1252', 'NEM-2025', 'HIGH', 'VERIFIED', 'Exact BLS SOC match: Software Developers.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-bed-bls-1252', 'backend-developer', 'BLS', '15-1252', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_SHARED_SOC', 'Shares BLS SOC 15-1252 (Software Developers) with software-engineer.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-fed-bls-1254', 'frontend-developer', 'BLS', '15-1254', 'NEM-2025', 'HIGH', 'VERIFIED', 'Direct BLS SOC match: Web Developers.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-sec-bls-1212', 'cybersecurity-analyst', 'BLS', '15-1212', 'NEM-2025', 'HIGH', 'VERIFIED', 'Exact BLS SOC match: Information Security Analysts.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dsc-bls-2051', 'data-scientist', 'BLS', '15-2051', 'NEM-2025', 'HIGH', 'VERIFIED', 'Exact BLS SOC match: Data Scientists.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-deng-bls-1243', 'data-engineer', 'BLS', '15-1243', 'NEM-2025', 'HIGH', 'VERIFIED', 'O*NET 15-1243.00 and 15-1243.01 roll up to BLS SOC 15-1243.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dan-bls-2051', 'data-analyst', 'BLS', '15-2051', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'No standalone Data Analyst SOC; references 15-2051 (Data Scientists).', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-dan-bls-2041', 'data-analyst', 'BLS', '15-2041', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'No standalone Data Analyst SOC; references 15-2041 (Statisticians).', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-mle-bls-1221', 'machine-learning-engineer', 'BLS', '15-1221', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'Provisional BLS SOC (Computer and Information Research Scientists).', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-mle-bls-2051', 'machine-learning-engineer', 'BLS', '15-2051', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'Provisional BLS SOC (Data Scientists).', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-cld-bls-1299', 'cloud-devops-engineer', 'BLS', '15-1299', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'Provisional BLS SOC (Computer Occupations, All Other).', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-cld-bls-1244', 'cloud-devops-engineer', 'BLS', '15-1244', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'Provisional BLS SOC (Network and Computer Systems Administrators).', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-ais-bls-1221', 'ai-solutions-engineer', 'BLS', '15-1221', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'Composite role referencing 15-1221.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-ais-bls-1252', 'ai-solutions-engineer', 'BLS', '15-1252', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_ONE_TO_MANY', 'Composite role referencing 15-1252.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-uxd-bls-1255', 'ui-ux-designer', 'BLS', '15-1255', 'NEM-2025', 'HIGH', 'VERIFIED', 'Exact BLS SOC match: Web and Digital Interface Designers.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
('cem-bia-bls-2051', 'bi-analyst', 'BLS', '15-2051', 'NEM-2025', 'MEDIUM', 'PROVISIONAL_SHARED_SOC', 'O*NET 15-2051.01 rolls up to BLS SOC 15-2051.', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);
