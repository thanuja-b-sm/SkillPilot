-- Phase 11: AI Experience Layer Telemetry & Operational Metadata
ALTER TABLE ai_generation_logs ADD COLUMN prompt_version VARCHAR(64) NULL;
ALTER TABLE ai_generation_logs ADD COLUMN model VARCHAR(64) NULL;
ALTER TABLE ai_generation_logs ADD COLUMN context_type VARCHAR(64) NULL;
ALTER TABLE ai_generation_logs ADD COLUMN latency_ms BIGINT NULL;
ALTER TABLE ai_generation_logs ADD COLUMN error_message TEXT NULL;
ALTER TABLE ai_generation_logs ADD COLUMN token_usage INT NULL;
ALTER TABLE ai_generation_logs ADD COLUMN correlation_id VARCHAR(64) NULL;

CREATE INDEX idx_ai_logs_user_created ON ai_generation_logs(user_id, created_at);
CREATE INDEX idx_ai_logs_status_created ON ai_generation_logs(status, created_at);
