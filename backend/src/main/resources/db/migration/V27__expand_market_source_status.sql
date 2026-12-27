-- V27__expand_market_source_status.sql
-- Expand status column in market_source_metadata to accommodate AUTHENTICATION_FAILED (21 chars) and future status values
ALTER TABLE market_source_metadata MODIFY COLUMN status VARCHAR(50) NOT NULL DEFAULT 'HEALTHY';
