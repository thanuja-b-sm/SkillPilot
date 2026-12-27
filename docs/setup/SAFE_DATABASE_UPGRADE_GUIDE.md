# Safe Database Upgrade Guide

## Before starting

1. Confirm the exact Git commit and Flyway schema version of the source database.
2. Confirm there is a restorable backup and test that backup on a different disposable MySQL schema.
3. Record counts and stable IDs for users, profiles, skills/interests, assessment answers, careers, match history, targets, roadmaps/tasks/progress, resource interactions, tickets and audit records.
4. Use the same MySQL major version and collation as the source where possible.
5. Never point the application at a database until its schema version and history are understood.

## Startup preflight behavior

Spring runs a preflight before Flyway. It stops startup before migration when the database has application tables without Flyway history, a failed or missing migration record, or data that a pending `V10`, `V12`, `V13`, `V15`, `V16` or `V17` would remove or overwrite. The exception identifies the migration and target data class; it does not print connection credentials or row contents. Administrators can inspect the same read-only status anytime via `GET /api/admin/operations/database-safety` or Admin → Operations & Safety.

Flyway validation is enabled. Do not change historical SQL or use `repair` just to bypass a checksum error.

## Supported current paths

- **Fresh empty database:** supported; Flyway builds V1–V33 from scratch (verified on disposable MySQL 8.0: `56` tables, `54` foreign keys).
- **Already migrated database with valid V1–V31 or V1–V33 history:** normal additive future migrations (`V32`, `V33`, etc.) can run after preflight/validation.
- **Intermediate or manually altered database:** not automatically supported until an exact MySQL upgrade rehearsal and preservation comparison exists. Destructive migrations are blocked when the relevant records exist.
- **Failed/partially applied MySQL migration:** startup is blocked. Do not restart repeatedly or run repair blindly.

## Recovery from a blocked migration

1. Stop the application and prevent other writes to that database.
2. Preserve the original database unchanged.
3. Create a native backup and restore it into a separate schema; verify record identity and relationships.
4. Capture the Flyway current/pending/failed versions and inspect schema objects without modifying them.
5. Compare the source schema with the migration's preconditions and the risk matrix in [Database Safety and Recovery](../architecture/DATABASE_SAFETY_AND_RECOVERY.md).
6. Prepare and rehearse a forward-only data-preserving migration on a copy.
7. Apply to the intended DB only after the copy passes record-level checks and a rollback/recovery path is available.

Do not use the application startup path to perform a development dataset reset on populated data. There is currently no automatic repair for an unsupported intermediate schema; the safe behavior is to stop and preserve the source.

## Failure handling

MySQL DDL is often not transactional. A connection loss or constraint error can leave some statements applied. Preserve that database, inspect the failed history entry and actual schema, and restore into a new schema for forensic comparison. Use Flyway repair only after the schema is deliberately reconciled and a reviewed recovery procedure authorizes it.
