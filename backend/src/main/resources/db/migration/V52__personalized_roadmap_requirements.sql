-- =============================================================================
-- V52: Phase 8.4 — Personalized Roadmap Requirements & Feasibility Metadata
-- =============================================================================
-- Strictly additive migration on top of V51.
-- Existing roadmaps (V5 / v6.0) remain completely intact and readable with NULL
-- values for the new optional personalization columns.
-- Uses separate ALTER TABLE statements for H2 2.2.224 (MODE=MySQL) & MySQL 8.0.42.

ALTER TABLE roadmaps
    ADD COLUMN starting_level VARCHAR(24) NULL;

ALTER TABLE roadmaps
    ADD COLUMN desired_level VARCHAR(24) NULL;

ALTER TABLE roadmaps
    ADD COLUMN personal_instructions TEXT NULL;

ALTER TABLE roadmaps
    ADD COLUMN structured_preferences_json TEXT NULL;

ALTER TABLE roadmaps
    ADD COLUMN feasibility_status VARCHAR(24) NULL;

ALTER TABLE roadmaps
    ADD COLUMN estimated_required_hours DECIMAL(6,1) NULL;

ALTER TABLE roadmaps
    ADD COLUMN planning_rationale TEXT NULL;

CREATE INDEX idx_roadmaps_feasibility ON roadmaps (feasibility_status);
