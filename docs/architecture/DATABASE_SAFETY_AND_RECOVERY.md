# Database Safety and Recovery

**Current implementation state:** A startup preflight now blocks selected historical destructive migrations when their target records contain data. It also blocks unmanaged populated schemas and failed Flyway history. This is a safety interlock, not a migration that repairs an old schema and not proof of an upgrade path.

## Migration risk matrix (V1–V31)

| Version | Classification | Main effect | Data risk / reversibility | Current treatment |
|---|---|---|---|---|
| V1 | Schema creation | Creates initial users, career, skill, assessment, match, roadmap and configuration tables | Fresh schema only; not reversible without dropping all tables | Allowed only on an empty DB with no non-Flyway tables |
| V2 | Seed | Inserts initial careers, skills, requirements and questionnaire content | Seed duplication/conflicts if manually applied or state is inconsistent | Flyway history required after first migration |
| V3 | Schema alteration | Adds algorithm/scoring metadata | Additive; low risk | Standard migration/checksum validation |
| V4 | Schema + data update | Adds match timestamp and updates existing values | Existing row conversion; mostly reversible only from backup | Standard migration/checksum validation |
| V5 | Schema + seed/data update | Adds mappings/requirements and non-IT questions | Can duplicate or conflict with divergent master data | Standard migration/checksum validation |
| V6 | Seed | Expands careers, skills and requirements | Duplicate/unique key conflicts on modified catalogs | Standard migration/checksum validation |
| V7 | Seed/data update | Repairs master dataset and mappings | Changes curated catalog rows | Standard migration/checksum validation |
| V8 | Schema alteration | Adds profile and roadmap tracking fields | Existing records receive defaults; reversible only if prior values known | Standard migration/checksum validation |
| V9 | Schema creation | Adds password reset storage | Additive | Standard migration/checksum validation |
| V10 | Destructive cleanup + schema | Drops 48 named legacy tables, then creates saved careers | Any rows in dropped tables are permanently lost; no reverse migration | Preflight blocks if any named dropped table contains records |
| V11 | Schema + data update | Adds email verification structures/fields | Additive plus existing-user updates | Standard migration/checksum validation |
| V12 | Destructive cleanup + data update | Drops unsourced career columns/templates; resets defaults; deletes two named user accounts | Account deletion and profile field changes cannot be inferred back; catalog value loss | Preflight blocks whenever users exist and when removed templates contain records |
| V13 | Destructive schema alteration | Drops DOB, target focus, bio, certifications and portfolio URL | Personal/profile information is lost | Preflight blocks if any dropped column contains non-NULL data |
| V14 | Schema + data update | Adds structured user interests | Additive and reconciliation changes | Standard migration/checksum validation |
| V15 | Schema + seed/data update | Adds skill categories, assigns skills, removes old category field | Category free-text values are dropped; assignment may use fallback | Standard migration/checksum validation; verify catalog before applying |
| V16 | Development dataset reset + seed | Deletes assessment answers, career targets/matches, saved careers, roadmaps/progress, interests, skills, careers, questions, then replaces golden data | Broad and irreversible user/master data loss | Preflight blocks if any linked career/assessment/roadmap data exists; only safe for the intended empty-user development baseline |
| V17 | Destructive roadmap rebuild + seed | Drops legacy roadmap and skill dependency tables, recreates roadmap model and seeds prerequisite/learning data | Existing roadmaps/tasks/progress and prerequisites can be lost | Preflight blocks if any listed roadmap table contains records |
| V18 | Schema alteration | Adjusts roadmap capacity/scheduling fields | Existing values may be widened or corrected | Standard migration/checksum validation |
| V19 | Schema + data update | Adds career evidence/data foundation and normalizes records | Existing career data update; verify conversion on source version | Standard migration/checksum validation |
| V20 | Schema + seed | Adds career matching v5 metadata and configuration | New metadata and seed conflicts if config already diverged | Standard migration/checksum validation |
| V21 | Schema + seed/update | Adds recommendation history/versioning and links prior results | Historical record backfill may be lossy if source rows are inconsistent | Standard migration/checksum validation |
| V22 | Schema alteration | Adds adaptive roadmap v5 fields | Existing records receive defaults; check semantic defaults | Standard migration/checksum validation |
| V23 | Schema alteration | Expands algorithm version fields | Additive/widening | Standard migration/checksum validation |
| V24 | Schema + seed/data update | Adds governed learning resources, relationships and interactions | Seed duplicates or mapping failures possible | Standard migration/checksum validation |
| V25 | Schema + seed | Adds admin/config/support/audit/backup governance tables and user status | New admin/system rows and status defaults | Standard migration/checksum validation |
| V26 | Schema + seed | Adds external mapping, ingestion, market observation and source metadata | Historical source metadata is seeded; no existing market data expected | Standard migration/checksum validation |
| V27 | Schema alteration | Expands source status values | Low risk for supported DBs; enum/check constraints need review | Standard migration/checksum validation |
| V28 | Schema alteration | Expands AI telemetry | Additive/widening | Standard migration/checksum validation |
| V29 | Schema creation | Adds product analytics events | Additive | Standard migration/checksum validation |
| V30 | Schema alteration | Widens operational actor columns | Additive widening | Standard migration/checksum validation |
| V31 | Schema alteration | Widens match confidence/version columns | Additive widening | Standard migration/checksum validation |
| V32 | Schema + data update | Adds backup manifest/verification metadata; demotes legacy `VERIFIED` to `COMPLETED` | Non-destructive status truthfulness correction | Standard migration/checksum validation |
| V33 | Schema + metadata update | Widens `database_backups.format_version` to `VARCHAR(50)`; marks `ONET`/`DCS` `DATASET_NOT_IMPORTED` and `ESCO`/`BLS`/`ADZUNA`/`ILOSTAT` `RETIRED` | Preserves historical observations and provenance | Standard migration/checksum validation |

“Standard migration/checksum validation” does not mean the migration has been tested against every MySQL version or arbitrary hand-modified schema. Flyway checksums are now validated on migration; applied historical SQL is not edited.

## Startup safety interlock

`FlywayMigrationSafetyConfiguration` runs before `flyway.migrate()` and powers the read-only `GET /api/admin/operations/database-safety` endpoint:

- A database with application tables but no `flyway_schema_history` is rejected (`BLOCKED_UNMANAGED_SCHEMA`).
- A failed or `FUTURE_FAILED` Flyway history row is rejected (`BLOCKED_FAILED_HISTORY`). Startup does not automatically repair/retry it.
- Applied scripts missing from this build are rejected (`BLOCKED_INCOMPATIBLE_HISTORY`).
- Pending `V10`, `V12` (users, legacy `careers` market columns, templates), `V13` (dropped profile columns), `V15` (free-text `skills.category`), `V16` (user-linked and master catalog tables), and `V17` (roadmap and `skill_prerequisites`/`skill_learning_profiles` tables) are checked against their destructive targets and blocked before execution.
- An empty fresh schema returns `FRESH_INSTALL_ALLOWED` and runs the complete chain.
- Flyway validation is enabled so applied migration checksum drift fails startup.

## Live MySQL 8.0 Rehearsal Results (2026-12-27)

| Rehearsal | Schema | Result | Details |
|---|---|---|---|
| Fresh install (`V1 → V33`) | `skillpilot_mu1_fresh_drill` (disposable, dropped after drill) | **PASS** | `56` base tables, `54` foreign keys, `database-safety` returned `UP_TO_DATE`. |
| Populated `V15` blocked upgrade | `skillpilot_qa_mu1_upgrade_20261227` (retained) | **PASS (Blocked Safely)** | Blocked before `V16`; `version=15`, `user_skills=1` preserved. |
| Active DB isolation | `skillpilot` | **PASS** | Untouched at Flyway `31` before and after all rehearsals. |

This does not make intermediate populated schemas automatically upgradeable. V12, for example, is intentionally blocked for any database with users because it modifies profile fields and deletes named accounts. Such a database needs a reviewed migration plan and a complete backup before changes. The current safe behavior is fail closed.

## MySQL operational behavior

MySQL DDL commonly auto-commits. If a migration fails after some DDL statements, do not assume Flyway rolled it back. The startup guard refuses a failed history state. An operator must preserve the failed DB, inspect `flyway_schema_history`, compare actual DDL with the migration, restore to a new schema or perform a reviewed manual repair, and only then use Flyway repair. Never edit a migration to clear a checksum mismatch.

## Backup and restore status

The current service is being replaced with native `mysqldump` output and an isolated restore-verification flow. Until a populated MySQL export has been restored and compared in a separate schema, exports are not restore verified. See [Backup and Restore Guide](../setup/BACKUP_AND_RESTORE_GUIDE.md) for current implementation state and limitations.

## Required upgrade qualification

Before a schema version is declared supported, create a disposable MySQL database representing that exact version, insert representative user, assessment, match, target, roadmap, support and audit records, run the upgrade path, and compare counts and stable IDs. H2 is useful for fast logic tests but is not evidence of MySQL migration safety.
