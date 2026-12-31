-- ============================================================================
-- SkillPilot Migration V40: OKB Publication Snapshots and Lineage (Option B)
-- V40__okb_publication_snapshots_and_lineage.sql
--
-- Phase 2 Stage E — Additive, backward-compatible columns on
-- okb_career_publications for direct FK traceability, immutable frozen
-- publication snapshots, SHA-256 integrity hashing, and supersede lineage.
-- Preserves V1–V39 untouched. Uses separate ALTER TABLE statements for
-- MySQL 8 + H2 2.2.224 MODE=MySQL parity.
-- ============================================================================

ALTER TABLE okb_career_publications ADD COLUMN riasec_profile_id VARCHAR(64) NULL;
ALTER TABLE okb_career_publications ADD COLUMN snapshot_json LONGTEXT NULL;
ALTER TABLE okb_career_publications ADD COLUMN snapshot_sha256 CHAR(64) NULL;
ALTER TABLE okb_career_publications ADD COLUMN superseded_by_id VARCHAR(64) NULL;

ALTER TABLE okb_career_publications ADD CONSTRAINT fk_okb_cpub_riasec FOREIGN KEY (riasec_profile_id) REFERENCES career_riasec_profiles(id);
ALTER TABLE okb_career_publications ADD CONSTRAINT fk_okb_cpub_superseded FOREIGN KEY (superseded_by_id) REFERENCES okb_career_publications(id);

CREATE INDEX idx_okb_cpub_riasec ON okb_career_publications (riasec_profile_id);
CREATE INDEX idx_okb_cpub_snapshot_sha ON okb_career_publications (snapshot_sha256);
