-- Backup records must distinguish file creation from a successful isolated restore.
ALTER TABLE database_backups MODIFY COLUMN status VARCHAR(30) NOT NULL DEFAULT 'QUEUED';
ALTER TABLE database_backups ADD COLUMN format_version VARCHAR(20) NULL;
ALTER TABLE database_backups ADD COLUMN application_version VARCHAR(50) NULL;
ALTER TABLE database_backups ADD COLUMN schema_version VARCHAR(20) NULL;
ALTER TABLE database_backups ADD COLUMN manifest_json LONGTEXT NULL;
ALTER TABLE database_backups ADD COLUMN restore_verified_at TIMESTAMP NULL;
ALTER TABLE database_backups ADD COLUMN verification_database VARCHAR(64) NULL;
ALTER TABLE database_backups ADD COLUMN verification_error VARCHAR(1000) NULL;

-- Historical records represented data-only SQL exports, not restore-verified backups.
UPDATE database_backups SET status = 'COMPLETED' WHERE status = 'VERIFIED';
