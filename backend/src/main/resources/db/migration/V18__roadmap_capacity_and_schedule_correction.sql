-- ============================================================================
-- SkillPilot Migration V18: Roadmap Capacity & Schedule Correction (Sprint 5.1)
-- V18__roadmap_capacity_and_schedule_correction.sql
--
-- PURPOSE:
-- Aligns hour tracking with precise decimal capacity budgets (e.g. 6.8 hrs/wk, 163.2 hrs budget).
-- Updates estimated_hours and planned_hours to DECIMAL(6,1).
-- Adds weekly_capacity_hours and planning_budget_hours to roadmaps.
-- ============================================================================

-- 1. MODIFY HOUR COLUMNS IN ROADMAP PERSISTENCE HIERARCHY
ALTER TABLE roadmap_tasks MODIFY COLUMN estimated_hours DECIMAL(6,1) NOT NULL;
ALTER TABLE roadmap_milestones MODIFY COLUMN estimated_hours DECIMAL(6,1) NOT NULL;
ALTER TABLE roadmaps MODIFY COLUMN planned_hours DECIMAL(6,1) NOT NULL;

-- 2. ADD CAPACITY MODEL METRICS TO ROADMAPS TABLE
ALTER TABLE roadmaps ADD COLUMN weekly_capacity_hours DECIMAL(4,1) NOT NULL DEFAULT 6.8;
ALTER TABLE roadmaps ADD COLUMN planning_budget_hours DECIMAL(6,1) NOT NULL DEFAULT 163.2;
