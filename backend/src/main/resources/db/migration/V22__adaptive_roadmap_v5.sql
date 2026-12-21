-- ============================================================================
-- SkillPilot Migration V22: Adaptive Roadmap v5 & Execution Intelligence (Phase 7)
-- V22__adaptive_roadmap_v5.sql
--
-- PURPOSE:
-- Adds gap_fingerprint and adaptive_status to roadmaps.
-- Adds skipped_at to roadmap_tasks for server-authoritative task skipping.
-- ============================================================================

-- 1. ADD ADAPTIVE STATUS AND GAP FINGERPRINT TO ROADMAPS TABLE
ALTER TABLE roadmaps ADD COLUMN gap_fingerprint VARCHAR(128) NULL;
ALTER TABLE roadmaps ADD COLUMN adaptive_status VARCHAR(30) NOT NULL DEFAULT 'ON_TRACK';

-- 2. ADD SKIPPED_AT TO ROADMAP_TASKS TABLE
ALTER TABLE roadmap_tasks ADD COLUMN skipped_at TIMESTAMP NULL;
