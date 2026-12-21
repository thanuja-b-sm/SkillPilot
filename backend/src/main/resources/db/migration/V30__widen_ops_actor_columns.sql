-- V30__widen_ops_actor_columns.sql
-- Widen actor email columns in operational tables so full admin emails never fail length constraints
ALTER TABLE system_maintenance_state MODIFY COLUMN updated_by VARCHAR(150) NULL;
ALTER TABLE database_backups MODIFY COLUMN created_by VARCHAR(150) NOT NULL;
