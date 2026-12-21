-- SkillPilot Migration V13: Cleanup Deprecated User Profile Columns
-- Removes fields identified as having no product consumer in v3:
-- date_of_birth, target_focus, bio, certifications, portfolio_url

ALTER TABLE users DROP COLUMN date_of_birth;
ALTER TABLE users DROP COLUMN target_focus;
ALTER TABLE users DROP COLUMN bio;
ALTER TABLE users DROP COLUMN certifications;
ALTER TABLE users DROP COLUMN portfolio_url;
