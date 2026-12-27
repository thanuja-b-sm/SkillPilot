-- V32's archive-format identifier is longer than its original column definition.
ALTER TABLE database_backups MODIFY COLUMN format_version VARCHAR(50) NULL;

-- Seed metadata from V26 represented assumed reachability, not an observed import.
UPDATE market_source_metadata
SET status = 'DATASET_NOT_IMPORTED',
    current_release = '31.1',
    last_attempt_at = NULL,
    last_success_at = NULL,
    last_failure_at = NULL,
    last_error = 'Historical seed status was not backed by a verified dataset import.',
    is_configured = FALSE
WHERE source = 'ONET';

UPDATE market_source_metadata
SET status = 'DATASET_NOT_IMPORTED',
    last_attempt_at = NULL,
    last_success_at = NULL,
    last_failure_at = NULL,
    last_error = 'DCS data must be imported with release and geography provenance; no live API adapter is configured.',
    is_configured = FALSE
WHERE source = 'DCS';

UPDATE market_source_metadata
SET status = 'RETIRED',
    last_attempt_at = NULL,
    last_success_at = NULL,
    last_failure_at = NULL,
    last_error = 'Inactive provider. Historical observations and source attribution are retained.',
    is_configured = FALSE
WHERE source IN ('ESCO', 'BLS', 'ADZUNA', 'ILOSTAT');
