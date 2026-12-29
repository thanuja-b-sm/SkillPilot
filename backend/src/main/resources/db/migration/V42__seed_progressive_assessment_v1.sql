-- Phase 3 Stage 3.A: Seed Owner-Approved Original SkillPilot Exploratory Instrument (sp-discovery-v1)
-- Approved item bank: docs/methodology/PHASE_3_ASSESSMENT_ITEM_BANK_V1_REVIEW.md
-- 24 Level 1 items (18 RIASEC + 6 Work Values) + 12 Level 2 adaptive follow-up items = 36 total.
-- ZERO copied or paraphrased O*NET Interest Profiler items.

INSERT INTO pg_assessment_versions (
    id, version_code, title, instrument_status, is_exploratory, disclaimer_text, published_at, created_at, updated_at
) VALUES (
    'sp-discovery-v1',
    'sp-discovery-v1',
    'SkillPilot Exploratory ICT Discovery v1',
    'PUBLISHED',
    TRUE,
    'This short assessment explores your current activity preferences and workplace values to help you discover ICT career paths worth learning more about. It is not a validated psychological test, not a measure of your technical ability or intelligence, and not a prediction of career success. Missing answers are left unassessed and are never treated as low interest.',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);

-- Level 1 RIASEC Interest Items (18 items — 3 per dimension)
INSERT INTO pg_assessment_items (id, version_id, item_code, level, construct_domain, dimension_code, prompt_text, response_format, scoring_direction, reverse_scored, display_order, is_active) VALUES
('item-l1-r-1', 'sp-discovery-v1', 'L1_R_1', 'LEVEL_1', 'RIASEC', 'R', 'Configuring physical network equipment such as routers or switches in a lab', 'LIKERT_5', 'POSITIVE', FALSE, 1, TRUE),
('item-l1-r-2', 'sp-discovery-v1', 'L1_R_2', 'LEVEL_1', 'RIASEC', 'R', 'Assembling or troubleshooting computer hardware components', 'LIKERT_5', 'POSITIVE', FALSE, 2, TRUE),
('item-l1-r-3', 'sp-discovery-v1', 'L1_R_3', 'LEVEL_1', 'RIASEC', 'R', 'Setting up a small server environment with cables, power, and rack hardware', 'LIKERT_5', 'POSITIVE', FALSE, 3, TRUE),
('item-l1-i-1', 'sp-discovery-v1', 'L1_I_1', 'LEVEL_1', 'RIASEC', 'I', 'Investigating why a software system slows down under heavy load', 'LIKERT_5', 'POSITIVE', FALSE, 4, TRUE),
('item-l1-i-2', 'sp-discovery-v1', 'L1_I_2', 'LEVEL_1', 'RIASEC', 'I', 'Exploring patterns inside an unfamiliar dataset to answer a question', 'LIKERT_5', 'POSITIVE', FALSE, 5, TRUE),
('item-l1-i-3', 'sp-discovery-v1', 'L1_I_3', 'LEVEL_1', 'RIASEC', 'I', 'Reading technical documentation to understand how a new algorithm works', 'LIKERT_5', 'POSITIVE', FALSE, 6, TRUE),
('item-l1-a-1', 'sp-discovery-v1', 'L1_A_1', 'LEVEL_1', 'RIASEC', 'A', 'Designing the visual layout of a mobile app screen', 'LIKERT_5', 'POSITIVE', FALSE, 7, TRUE),
('item-l1-a-2', 'sp-discovery-v1', 'L1_A_2', 'LEVEL_1', 'RIASEC', 'A', 'Creating interactive prototypes to test a new user experience concept', 'LIKERT_5', 'POSITIVE', FALSE, 8, TRUE),
('item-l1-a-3', 'sp-discovery-v1', 'L1_A_3', 'LEVEL_1', 'RIASEC', 'A', 'Choosing typography, colors, and icons to give a website a cohesive identity', 'LIKERT_5', 'POSITIVE', FALSE, 9, TRUE),
('item-l1-s-1', 'sp-discovery-v1', 'L1_S_1', 'LEVEL_1', 'RIASEC', 'S', 'Explaining a technical concept patiently to a classmate who is stuck', 'LIKERT_5', 'POSITIVE', FALSE, 10, TRUE),
('item-l1-s-2', 'sp-discovery-v1', 'L1_S_2', 'LEVEL_1', 'RIASEC', 'S', 'Facilitating a group discussion so every teammate can contribute ideas', 'LIKERT_5', 'POSITIVE', FALSE, 11, TRUE),
('item-l1-s-3', 'sp-discovery-v1', 'L1_S_3', 'LEVEL_1', 'RIASEC', 'S', 'Helping non-technical users resolve problems with software they use daily', 'LIKERT_5', 'POSITIVE', FALSE, 12, TRUE),
('item-l1-e-1', 'sp-discovery-v1', 'L1_E_1', 'LEVEL_1', 'RIASEC', 'E', 'Pitching a project idea to persuade others to back it', 'LIKERT_5', 'POSITIVE', FALSE, 13, TRUE),
('item-l1-e-2', 'sp-discovery-v1', 'L1_E_2', 'LEVEL_1', 'RIASEC', 'E', 'Taking the lead to define milestones and keep a student project moving', 'LIKERT_5', 'POSITIVE', FALSE, 14, TRUE),
('item-l1-e-3', 'sp-discovery-v1', 'L1_E_3', 'LEVEL_1', 'RIASEC', 'E', 'Negotiating feature priorities with stakeholders who have competing goals', 'LIKERT_5', 'POSITIVE', FALSE, 15, TRUE),
('item-l1-c-1', 'sp-discovery-v1', 'L1_C_1', 'LEVEL_1', 'RIASEC', 'C', 'Organizing technical records using a clear naming scheme and folder structure', 'LIKERT_5', 'POSITIVE', FALSE, 16, TRUE),
('item-l1-c-2', 'sp-discovery-v1', 'L1_C_2', 'LEVEL_1', 'RIASEC', 'C', 'Checking a spreadsheet or database table carefully for formatting errors', 'LIKERT_5', 'POSITIVE', FALSE, 17, TRUE),
('item-l1-c-3', 'sp-discovery-v1', 'L1_C_3', 'LEVEL_1', 'RIASEC', 'C', 'Following a standardized checklist to verify a release before submission', 'LIKERT_5', 'POSITIVE', FALSE, 18, TRUE);

-- Level 1 Work-Value Items (6 items — single-item exploratory preferences)
INSERT INTO pg_assessment_items (id, version_id, item_code, level, construct_domain, dimension_code, prompt_text, response_format, scoring_direction, reverse_scored, display_order, is_active) VALUES
('item-l1-wv-autonomy',   'sp-discovery-v1', 'L1_WV_AUTONOMY',   'LEVEL_1', 'WORK_VALUE', 'AUTONOMY',        'Having freedom to decide how to complete my daily technical tasks', 'LIKERT_5', 'POSITIVE', FALSE, 19, TRUE),
('item-l1-wv-collab',     'sp-discovery-v1', 'L1_WV_COLLAB',     'LEVEL_1', 'WORK_VALUE', 'COLLABORATION',   'Working closely with a team on shared deliverables every week', 'LIKERT_5', 'POSITIVE', FALSE, 20, TRUE),
('item-l1-wv-stability',  'sp-discovery-v1', 'L1_WV_STABILITY',  'LEVEL_1', 'WORK_VALUE', 'STABILITY',       'Having a predictable work schedule with clearly defined responsibilities', 'LIKERT_5', 'POSITIVE', FALSE, 21, TRUE),
('item-l1-wv-impact',     'sp-discovery-v1', 'L1_WV_IMPACT',     'LEVEL_1', 'WORK_VALUE', 'IMPACT',          'Seeing my work directly help real users solve everyday problems', 'LIKERT_5', 'POSITIVE', FALSE, 22, TRUE),
('item-l1-wv-creativity', 'sp-discovery-v1', 'L1_WV_CREATIVITY', 'LEVEL_1', 'WORK_VALUE', 'CREATIVITY',      'Regularly having room to experiment with unconventional solutions', 'LIKERT_5', 'POSITIVE', FALSE, 23, TRUE),
('item-l1-wv-techdepth',  'sp-discovery-v1', 'L1_WV_TECHDEPTH',  'LEVEL_1', 'WORK_VALUE', 'TECHNICAL_DEPTH', 'Spending most of my time mastering complex technical fundamentals', 'LIKERT_5', 'POSITIVE', FALSE, 24, TRUE);

-- Level 2 Adaptive Follow-Up Items (12 items — 2 per RIASEC dimension)
INSERT INTO pg_assessment_items (id, version_id, item_code, level, construct_domain, dimension_code, prompt_text, response_format, scoring_direction, reverse_scored, display_order, is_active) VALUES
('item-l2-r-1', 'sp-discovery-v1', 'L2_R_1', 'LEVEL_2', 'RIASEC', 'R', 'Building or wiring a sensor-based device such as a microcontroller project', 'LIKERT_5', 'POSITIVE', FALSE, 101, TRUE),
('item-l2-r-2', 'sp-discovery-v1', 'L2_R_2', 'LEVEL_2', 'RIASEC', 'R', 'Performing hands-on maintenance to keep physical lab machines running reliably', 'LIKERT_5', 'POSITIVE', FALSE, 102, TRUE),
('item-l2-i-1', 'sp-discovery-v1', 'L2_I_1', 'LEVEL_2', 'RIASEC', 'I', 'Designing a controlled benchmark to compare two competing technical approaches', 'LIKERT_5', 'POSITIVE', FALSE, 103, TRUE),
('item-l2-i-2', 'sp-discovery-v1', 'L2_I_2', 'LEVEL_2', 'RIASEC', 'I', 'Analyzing log files systematically to trace the cause of an intermittent bug', 'LIKERT_5', 'POSITIVE', FALSE, 104, TRUE),
('item-l2-a-1', 'sp-discovery-v1', 'L2_A_1', 'LEVEL_2', 'RIASEC', 'A', 'Sketching multiple distinct interface concepts before choosing a visual direction', 'LIKERT_5', 'POSITIVE', FALSE, 105, TRUE),
('item-l2-a-2', 'sp-discovery-v1', 'L2_A_2', 'LEVEL_2', 'RIASEC', 'A', 'Writing clear, engaging microcopy or storytelling elements inside a digital product', 'LIKERT_5', 'POSITIVE', FALSE, 106, TRUE),
('item-l2-s-1', 'sp-discovery-v1', 'L2_S_1', 'LEVEL_2', 'RIASEC', 'S', 'Gathering feedback from users through calm, one-on-one usability conversations', 'LIKERT_5', 'POSITIVE', FALSE, 107, TRUE),
('item-l2-s-2', 'sp-discovery-v1', 'L2_S_2', 'LEVEL_2', 'RIASEC', 'S', 'Onboarding a new team member so they feel confident contributing early', 'LIKERT_5', 'POSITIVE', FALSE, 108, TRUE),
('item-l2-e-1', 'sp-discovery-v1', 'L2_E_1', 'LEVEL_2', 'RIASEC', 'E', 'Researching user demand to decide which product idea is worth pursuing first', 'LIKERT_5', 'POSITIVE', FALSE, 109, TRUE),
('item-l2-e-2', 'sp-discovery-v1', 'L2_E_2', 'LEVEL_2', 'RIASEC', 'E', 'Coordinating timelines and expectations across two groups working on one launch', 'LIKERT_5', 'POSITIVE', FALSE, 110, TRUE),
('item-l2-c-1', 'sp-discovery-v1', 'L2_C_1', 'LEVEL_2', 'RIASEC', 'C', 'Maintaining a standardized documentation register so entries stay easy to audit', 'LIKERT_5', 'POSITIVE', FALSE, 111, TRUE),
('item-l2-c-2', 'sp-discovery-v1', 'L2_C_2', 'LEVEL_2', 'RIASEC', 'C', 'Reconciling data records from two tables to ensure every field matches exactly', 'LIKERT_5', 'POSITIVE', FALSE, 112, TRUE);

-- Populate uniform 5-point RIASEC options (SD=0, D=1, N=2, L=3, SL=4) for all 30 RIASEC items
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-sd'), i.id, 'SD', 'Strongly Dislike', 0, NULL, 0 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'RIASEC';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-d'),  i.id, 'D',  'Dislike',          1, NULL, 1 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'RIASEC';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-n'),  i.id, 'N',  'Neutral',          2, NULL, 2 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'RIASEC';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-l'),  i.id, 'L',  'Like',             3, NULL, 3 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'RIASEC';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-sl'), i.id, 'SL', 'Strongly Like',    4, NULL, 4 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'RIASEC';

-- Populate uniform 5-point Work-Value options (NI=0, SI=1, MI=2, VI=3, EI=4) for all 6 Work-Value items
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-ni'), i.id, 'NI', 'Not Important',        0, NULL, 0 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'WORK_VALUE';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-si'), i.id, 'SI', 'Slightly Important',   1, NULL, 1 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'WORK_VALUE';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-mi'), i.id, 'MI', 'Moderately Important', 2, NULL, 2 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'WORK_VALUE';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-vi'), i.id, 'VI', 'Very Important',       3, NULL, 3 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'WORK_VALUE';
INSERT INTO pg_assessment_options (id, item_id, option_code, label, numeric_value, dimension_weights_json, display_order)
SELECT CONCAT(i.id, '-ei'), i.id, 'EI', 'Extremely Important',  4, NULL, 4 FROM pg_assessment_items i WHERE i.version_id = 'sp-discovery-v1' AND i.construct_domain = 'WORK_VALUE';

-- Deterministic adaptive branching rules (provisional exploratory heuristics)
INSERT INTO pg_adaptive_rules (id, version_id, rule_code, priority, trigger_type, condition_json, description, is_active) VALUES
('rule-v1-low-coverage',   'sp-discovery-v1', 'RULE_LOW_COVERAGE',   10, 'LOW_COVERAGE_DIMENSION', '{"exactLevel1Answered":2}', 'A few additional questions can strengthen interest areas where you skipped one earlier question.', TRUE),
('rule-v1-top-tie',        'sp-discovery-v1', 'RULE_TOP_TIE',        20, 'TOP_DIMENSION_TIE',      '{"maxGapPoints":5.0}',      'Your top two interest areas scored very closely; a few extra questions can help clarify them.', TRUE),
('rule-v1-high-ambiguity', 'sp-discovery-v1', 'RULE_HIGH_AMBIGUITY', 30, 'HIGH_AMBIGUITY_SPREAD',  '{"maxTop3SpreadPoints":10.0}', 'Your top three interest areas are close together; optional follow-up questions can help distinguish them.', TRUE);
