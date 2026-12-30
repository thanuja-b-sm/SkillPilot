-- =============================================================================
-- V48: Retire Obsolete Legacy V5 Student Matching, Interest & Skill Tables
-- =============================================================================
-- Verified pre-V48 backup:
--   local-data/backups/skillpilot_pre_v48_20261230_172916.sql
--   SHA-256: 57CB1365F55EF02552E5435F118312CC1FB3EA9FA6514A1FEDC43ACE62D996EE
-- All 7 tables verified empty (0 rows) on live skillpilot and unreferenced
-- by any Phase 3, Phase 4, OKB, Admin, Ask SkillPilot, or Roadmap entity.
-- Internal FKs dropped in child-to-parent order:
--   recommendation_results -> recommendation_runs
--   career_match_results   -> recommendation_runs
-- ROLLBACK NOTE: Destructive DDL cannot be undone automatically by Flyway Community.
-- Restore from the verified pre-V48 backup if rollback is ever required.

DROP TABLE IF EXISTS recommendation_results;
DROP TABLE IF EXISTS career_match_results;
DROP TABLE IF EXISTS recommendation_runs;
DROP TABLE IF EXISTS user_question_answers;
DROP TABLE IF EXISTS user_career_interests;
DROP TABLE IF EXISTS user_interest_domains;
DROP TABLE IF EXISTS user_skills;
