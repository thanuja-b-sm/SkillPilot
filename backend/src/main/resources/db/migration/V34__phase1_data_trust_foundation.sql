-- ============================================================================
-- SkillPilot Migration V34: Phase 1 Data Trust Foundation
-- V34__phase1_data_trust_foundation.sql
--
-- Forward-only, non-destructive migration:
-- 1. Adds explicit demonstration-scope metadata on careers (retaining all 12 careers;
--    marking the 10 approved roles PRIMARY_DEMO and ui-ux-designer / bi-analyst
--    RETAINED_OUT_OF_SCOPE without deletion or deactivation).
-- 2. Adds explicit data_classification and is_synthetic_fixture columns on
--    market_observations and quarantines V26 seeded sample rows as DEVELOPMENT_FIXTURE
--    while preserving historical rows and source attribution.
-- 3. Adds review_status and mapping_rationale columns on career_external_mappings
--    and flags shared/unreviewed V26 O*NET mappings honestly instead of HIGH certainty.
-- 4. Updates market_source_metadata to reflect Phase 1 external data strategy:
--    - ONET: active (taxonomy, release-file import)
--    - BLS: reactivated as DATASET_NOT_IMPORTED (US-only OEWS & Projections release-file import)
--    - DCS: DEFERRED from initial ten-career demonstration (history preserved)
--    - ESCO, ADZUNA, ILOSTAT: remain RETIRED
-- ============================================================================

-- 1. Explicit demonstration scope on careers (no deletions, no deactivation)
ALTER TABLE careers
    ADD COLUMN demo_scope VARCHAR(32) NOT NULL DEFAULT 'SECONDARY';

UPDATE careers
SET demo_scope = 'PRIMARY_DEMO'
WHERE id IN (
    'software-engineer',
    'backend-developer',
    'frontend-developer',
    'data-analyst',
    'data-scientist',
    'data-engineer',
    'machine-learning-engineer',
    'cloud-devops-engineer',
    'cybersecurity-analyst',
    'ai-solutions-engineer'
);

UPDATE careers
SET demo_scope = 'RETAINED_OUT_OF_SCOPE'
WHERE id IN ('ui-ux-designer', 'bi-analyst');

-- 2. Explicit provenance classification and fixture quarantine on market_observations
ALTER TABLE market_observations
    MODIFY COLUMN confidence VARCHAR(32) NOT NULL DEFAULT 'INSUFFICIENT_DATA';

ALTER TABLE market_observations
    ADD COLUMN data_classification VARCHAR(40) NOT NULL DEFAULT 'UNVERIFIED';

ALTER TABLE market_observations
    ADD COLUMN is_synthetic_fixture BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE market_observations
SET data_classification = 'DEVELOPMENT_FIXTURE',
    is_synthetic_fixture = TRUE,
    confidence = 'INSUFFICIENT_DATA'
WHERE id LIKE 'mo-cld-%'
   OR id LIKE 'mo-swe-%'
   OR id LIKE 'mo-dsc-%';

-- 3. Crosswalk review status and rationale on career_external_mappings
ALTER TABLE career_external_mappings
    ADD COLUMN review_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW';

ALTER TABLE career_external_mappings
    ADD COLUMN mapping_rationale VARCHAR(500) NULL;

-- Flag shared/ambiguous V26 O*NET codes honestly
UPDATE career_external_mappings
SET mapping_confidence = 'LOW',
    review_status = 'AMBIGUOUS_SHARED_CODE',
    mapping_rationale = 'V26 seeded 15-1252.00 (Software Developers) for both software-engineer and backend-developer. Requires explicit crosswalk review.'
WHERE id IN ('cem-swe-onet', 'cem-bed-onet');

UPDATE career_external_mappings
SET mapping_confidence = 'LOW',
    review_status = 'AMBIGUOUS_SHARED_CODE',
    mapping_rationale = 'V26 seeded 15-1254.00 (Web Developers) for both cloud-devops-engineer and frontend-developer. Cloud/DevOps mapping requires correction and review.'
WHERE id IN ('cem-cld-onet', 'cem-fed-onet');

UPDATE career_external_mappings
SET mapping_confidence = 'LOW',
    review_status = 'AMBIGUOUS_SHARED_CODE',
    mapping_rationale = 'V26 seeded 15-2051.01 (Business Intelligence Analysts) for both data-analyst and bi-analyst. Requires explicit crosswalk review.'
WHERE id IN ('cem-dan-onet', 'cem-bia-onet');

UPDATE career_external_mappings
SET review_status = 'PENDING_REVIEW',
    mapping_rationale = 'Seeded in V26; pending verification against an official ingested O*NET 31.1 release.'
WHERE source = 'ONET'
  AND review_status = 'PENDING_REVIEW'
  AND mapping_rationale IS NULL;

-- 4. Update provider lifecycle states for Phase 1 strategy
UPDATE market_source_metadata
SET status = 'DATASET_NOT_IMPORTED',
    is_configured = TRUE,
    coverage_geographies = 'US',
    last_error = 'BLS reactivated with release-file import pipeline (OEWS and Employment Projections, US geography only). No official release file imported yet.',
    updated_at = CURRENT_TIMESTAMP
WHERE source = 'BLS';

UPDATE market_source_metadata
SET status = 'DEFERRED',
    is_configured = FALSE,
    last_error = 'Deferred from Phase 1 ten-career demonstration. Historical provenance preserved.',
    updated_at = CURRENT_TIMESTAMP
WHERE source = 'DCS';
