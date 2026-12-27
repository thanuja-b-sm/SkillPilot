# Database and Question Bank Audit

Last reviewed: 2026-12-27. This is a migration/source audit plus read-only aggregate inspection of the explicitly allowlisted `skillpilot_e2e` schema. No active `skillpilot` database was modified or queried for user-level data.

## Current schema evidence

The migration chain is V1–V33. A read-only query of `skillpilot_e2e` found latest successful Flyway version 33, 12 careers (all active), 38 active skills, 12 active questions, 48 options, 143 question-skill mapping rows, 92 career-skill requirements, 17 career external mappings, 26 market observations and 1 ingestion run. The source metadata had ONET and DCS `DATASET_NOT_IMPORTED`; ESCO, BLS, Adzuna and ILOSTAT were `RETIRED`. The 26 rows include seeded legacy records; these counts do not prove an official dataset import.

The live user database was not inspected because the running backend was default-profile and its connection target could not be verified as isolated. No migration was run against it.

## Relationships

| Domain | Core tables / links | Notes |
|---|---|---|
| Users and profile | `users`; `user_skills`, `user_interest_domains`, `user_career_interests`, `user_target_careers`, `user_question_answers` | User-linked evidence tables generally reference user and master records. Current level null is semantically distinct in V19+ model. |
| Careers and skills | `careers` → `career_skill_requirements` → `skills`; `career_prerequisites`; typical roles, orientation, education and transferable-role tables | Career requirements encode required level and essential flag. V16 seed has 12 careers and 38 skills. |
| Questionnaire | `questions` → `question_options` → `question_skill_mappings`; `user_question_answers` links users, questions and JSON selected option IDs | Skill mapping rows are persisted/admin-editable, but matching does not consume them. Orientation is a separate hardcoded option-ID map. |
| Matching history | `career_match_results`, algorithm/config/dataset version tables, recommendation runs/results/evidence | Snapshots preserve historical results; ensure comparisons always expose version and evidence differences. |
| Roadmap | `roadmaps` → `roadmap_phases` → `roadmap_milestones` → `roadmap_tasks`; skill prerequisites/profiles; task-resource mapping | V17 rebuilt roadmap tables. V22+ adds adaptive/status/fingerprint fields. |
| Resources | `learning_resources`, `learning_resource_skills`, `roadmap_task_resources`, user interactions | Resource links are maintained separately from generic generated roadmap task descriptions. |
| Market and integration | source metadata, ingestion runs/staged career records, mappings/aliases, `market_observations`, `market_skill_demands` | Historical rows survive retirement and must remain labeled as historical provenance. |
| Governance | audit logs, support tickets/messages, system config/errors, backups, maintenance, product events, AI logs | AI log contains prompt/response text up to a truncated length; retention and privacy rules need explicit ownership. |

## Seed career and skill inventory

V16 seeds these 12 active career records: Software Engineer, Backend Developer, Frontend Developer, Data Analyst, Data Scientist, Data Engineer, Machine Learning Engineer, Cloud / DevOps Engineer, Cybersecurity Analyst, UI/UX Designer, Business Intelligence Analyst, AI Solutions Engineer. This is 12 records, not the eventual ten-career demo shortlist. The initial ten-career shortlist should be agreed before Phase 1 changes and mapped without deleting records.

V16 has exactly 38 active skills across programming/development, data/analytics, cloud/platforms, cybersecurity, design/creative, and professional skills. Examples include Python, Java, TypeScript, SQL, statistics, ML, Docker, AWS, network security, UX research, communication, critical thinking, problem solving and collaboration. Exact seed definitions live in the migration.

## Question inventory

All active seed questions are `single` with four options each. The ids and topics are:

| ID | Topic / prompt intent | Runtime signal |
|---|---|---|
| q-1 | Ambiguous problem starting approach | Analytical / people / exploratory / structured |
| q-2 | Technical output preference | Systems / creative / analytical |
| q-3 | Data workflow preference | Analytical / systems / creative |
| q-4 | Product feature focus | People / creative / exploratory / systems |
| q-5 | Large-system interests | Systems / creative |
| q-6 | Precision and rigor | Structured / analytical / creative |
| q-7 | Presenting technical work | Analytical / people / structured |
| q-8 | Collaboration setting | People / systems / analytical |
| q-9 | New technology exploration | Exploratory / creative / systems |
| q-10 | Operational structure | Structured / creative / analytical |
| q-11 | Project ownership | Leadership / creative / analytical / systems |
| q-12 | Long-term problem domain | Analytical / creative / people / systems |

The actual question text and 48 option texts are in `V16__golden_development_dataset_reset.sql`. Every option has skill mapping rows, but those mappings are currently disconnected from matching. Runtime orientation mapping instead hardcodes the same `opt-N-M` naming convention in `CareerEvidenceService`. Admin question edits can therefore create options that persist and render but have no orientation meaning. `single` cardinality is not enforced server-side.

## Data integrity and provenance findings

1. V10/V12/V13/V16/V17 include destructive cleanup/rebuild behavior. Flyway preflight blocks selected populated hazards, but there is no general data-preserving legacy upgrade implementation.
2. V26 inserts market observations as SQL seed values with source/method labels and recent periods. These are synthetic seed data even where the methodology text resembles official sources. V33 marks source lifecycle honestly but does not remove or reclassify old observations.
3. V26 gives some unrelated SkillPilot careers identical O*NET codes (e.g. backend and software; frontend and cloud/DevOps; analyst and scientist). Treat mapping confidence as unverified until crosswalk reviewed.
4. DCS rows in the inspected E2E database coexist with `DATASET_NOT_IMPORTED`; they are seeded historical sample observations, not a completed DCS import.
5. Unique/foreign-key definitions are primarily introduced in migrations/entities; referential consistency is not proof of semantic correctness. Add data-quality tests for code uniqueness, mapping ambiguity, source/release completeness and career-skill coverage.

## Migration safety

`FlywayMigrationSafetyConfiguration` supports fresh empty schemas and up-to-date/pending non-destructive migrations, blocks unmanaged non-empty databases, failed/missing migration history, and populated V10/V12/V13/V15/V16/V17 hazards. It uses explicit per-version checks through V17 and labels target V33. It does not detect every semantic data loss or every future destructive migration; new destructive migration versions require explicit guard rules. `validate-on-migrate=true` checks migration history but does not transform data.

Phase 1 should add forward-only compatibility migrations on representative snapshots, never alter existing historical migrations, and separately verify FK/index coverage and deletion semantics. For actual production schema counts, use a read-only approved snapshot; do not point the audit at the active database.
