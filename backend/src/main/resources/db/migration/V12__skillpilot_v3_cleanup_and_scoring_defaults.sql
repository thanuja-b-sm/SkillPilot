-- SkillPilot v3 baseline cleanup. Prior migrations remain immutable.
UPDATE system_configs
SET technical_weight = 0.650,
    questionnaire_weight = 0.350,
    essential_skill_penalty = 0.150,
    minimum_match_threshold = 55,
    updated_at = CURRENT_TIMESTAMP
WHERE is_active = TRUE;

-- Legacy market fields were unsourced and are removed from the v3 career domain.
ALTER TABLE careers DROP COLUMN growth_rate;
ALTER TABLE careers DROP COLUMN average_salary;
ALTER TABLE careers DROP COLUMN demand_level;

-- Stop the old schema defaults from recreating profile data that the user never supplied.
ALTER TABLE users ALTER COLUMN title SET DEFAULT NULL;
ALTER TABLE users ALTER COLUMN education SET DEFAULT NULL;
ALTER TABLE users ALTER COLUMN location SET DEFAULT NULL;
ALTER TABLE users ALTER COLUMN target_focus SET DEFAULT NULL;
ALTER TABLE users ALTER COLUMN weekly_hours_available SET DEFAULT NULL;
ALTER TABLE users ALTER COLUMN preferred_learning_pace SET DEFAULT NULL;
ALTER TABLE users ALTER COLUMN preferred_roadmap_duration SET DEFAULT NULL;

-- Clear values that came only from the legacy defaults. Real user-entered values are preserved.
UPDATE users SET title = NULL WHERE title = 'Student Profile' OR TRIM(title) = '';
UPDATE users SET education = NULL WHERE education = '';
UPDATE users SET location = NULL WHERE location = '';
UPDATE users SET target_focus = NULL WHERE target_focus = '';
UPDATE users SET weekly_hours_available = NULL WHERE weekly_hours_available = 10;
UPDATE users SET preferred_learning_pace = NULL WHERE preferred_learning_pace = 'Steady';
UPDATE users SET preferred_roadmap_duration = NULL WHERE preferred_roadmap_duration = 6;

-- Remove known demo accounts. Production installations must create users through normal registration.
DELETE FROM users WHERE email IN ('alex.rivera@university.edu', 'admin@skillpilot.com');

-- Roadmap templates were not the authoritative roadmap source in the cleaned baseline.
DROP TABLE IF EXISTS roadmap_phase_goals;
DROP TABLE IF EXISTS roadmap_phase_templates;
DROP TABLE IF EXISTS roadmap_templates;
