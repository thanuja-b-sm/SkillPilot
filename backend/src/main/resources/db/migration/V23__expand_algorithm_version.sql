-- Expand algorithm_version column to 50 characters to accommodate 'Adaptive Roadmap v5.0'
ALTER TABLE roadmaps MODIFY COLUMN algorithm_version VARCHAR(50) NOT NULL DEFAULT 'Adaptive Roadmap v5.0';
