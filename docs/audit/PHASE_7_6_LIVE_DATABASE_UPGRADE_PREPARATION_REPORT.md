# SkillPilot — Phase 7, Stage 7.6: Live Database Upgrade Preparation & Safety Audit

**Date:** 2026-12-30  
**Scope:** Strictly read-only live database audit + backup preparation (`V48 → V50`)  
**Migration executed?** **NO** — live `skillpilot` remains strictly at Flyway **`V48`**.  
**Approval gate:** Awaiting separate, explicit project-owner approval before applying `V49` and `V50`.

---

## 1. Repository Baseline & Working-Tree Status

| Check | Verified Value |
|---|---|
| Repository | `C:\Users\USER\Desktop\dump\skillpilot` |
| Branch | `feat/career-guidance-redesign` |
| HEAD | `55d6b9a` (`55d6b9a06d14f4ab1eafafe32a34398dd2f474d3`) |
| Uncommitted entries | `56` (all preserved; no reset, clean, stash, checkout, commit, or push) |
| `git diff --check` | Exit `0` (clean) |
| `.git/info/exclude` | Contains `/local-data/` (verified `local-data/backups/` is ignored by Git) |
| Running app servers | None (`java` PIDs `1884` and `4248` are IDE language servers only; ports `8081` and `3002` free) |

---

## 2. Live Database Audit (`skillpilot`)

All queries were read-only (`SELECT` / `INFORMATION_SCHEMA`). No rows or schema objects were modified.

| Property | Verified Value |
|---|---|
| `SELECT DATABASE()` | `skillpilot` |
| `VERSION()` | `8.0.42` (MySQL) |
| Current Flyway version | **`48`** (`retire legacy student matching tables`, `installed_on: 2026-12-30 17:45:40`, `success: 1`, `checksum: 106984981`) |
| Failed Flyway migrations | `0` |
| Pending migrations | **`V49`**, **`V50`** |
| Base table count | `77` |

### Key Pre-Upgrade Row Counts (`skillpilot` at `V48`)

| Table / Metric | Row Count |
|---|---:|
| `users` (total) | `2` |
| `users` (`role = 'ADMIN'`) | `2` |
| `careers` (total / active) | `29` / `28` |
| `skills` | `48` |
| `skill_learning_profiles` | `38` |
| `skill_prerequisites` | `23` |
| `career_skill_requirements` | `179` |
| `phase4_guidance_evaluations` | `56` |
| `roadmaps` | `2` |
| `roadmap_phases` | `6` |
| `roadmap_milestones` | `6` |
| `roadmap_tasks` | `66` |
| `learning_resources` (total / `ACTIVE` / `ARCHIVED`) | `40` (`39` / `1`) |
| `user_resource_interactions` | `0` |
| `pg_assessment_sessions` | `1` |
| `student_skill_evidence` | `0` |
| `user_target_careers` | `1` |

Existing `roadmaps` rows (both `Adaptive Roadmap v5.0`, to be preserved with `NULL` Phase 4 lineage):
- `5b7e453c-3c13-458c-8b26-2bf8b12c01ef` — `ai-solutions-engineer` (`ARCHIVED`)
- `d793f596-af27-42e3-b380-2000af0503d0` — `telecommunications-engineer` (`ACTIVE`)

Referential pre-checks:
- Orphaned `roadmaps.target_career_id` rows: **`0`**
- `MAX(CHAR_LENGTH(roadmaps.target_career_id))`: **`27`** (fits comfortably in `VARCHAR(64)`)
- `MAX(CHAR_LENGTH(careers.id))`: **`35`** (fits comfortably in `VARCHAR(64)`)
- `MAX(CHAR_LENGTH(skills.id))`: **`26`** (fits comfortably in `VARCHAR(64)`)

---

## 3. Backup Verification

### Existing Backup (`pre-V48`)
- **Path:** `local-data/backups/skillpilot_pre_v48_20261230_172916.sql`
- **Status:** Preserved untouched.
- **Size:** `4,553,463` bytes (matches expected `4,553,463` bytes).
- **SHA-256:** `57CB1365F55EF02552E5435F118312CC1FB3EA9FA6514A1FEDC43ACE62D996EE` (exact match).
- **Note:** This dump captures the pre-V48 state (before the 7 legacy student matching tables were retired), so it is useful for historical recovery but **not** an exact snapshot of the current V48 state.

### Fresh Pre-Upgrade Backup (`pre-V49/V50`, created in Stage 7.6)
- **Path:** `local-data/backups/skillpilot_pre_v49_v50_20261230_200900.sql`
- **Command:** `mysqldump -u <user> -h localhost -P 3306 --single-transaction --routines --triggers --events --set-gtid-purged=OFF --default-character-set=utf8mb4 --result-file="local-data/backups/skillpilot_pre_v49_v50_20261230_200900.sql" skillpilot`
- **Exit code:** `0`
- **Size:** `3,145,221` bytes (smaller than pre-V48 because V48 retired the 7 legacy tables)
- **SHA-256:** `BEB74E9A0814A287A278B0506C7149D39E1838AE11CF3D6133A74105B595B511`
- **Non-destructive inspection:**
  - Header confirms `-- MySQL dump 10.13  Distrib 8.0.42`, `-- Host: localhost    Database: skillpilot`, `-- Server version 8.0.42`.
  - Contains `77` `CREATE TABLE ` statements (matches live `skillpilot` base table count `77`).
  - Footer confirms `-- Dump completed on 2026-12-30 20:09:03`.
  - No restore was executed.

Other preserved historical backups in `local-data/backups/`:
- `skillpilot_pre_v46_20261230_143303.sql` (`8,674,706` bytes)
- `skillpilot_pre_v47_20261230_160837.sql` (`5,518,512` bytes)

---

## 4. Migration Compatibility Audit (`V48 → V49 → V50`)

### Inspected Migration Files
- `backend/src/main/resources/db/migration/V48__retire_legacy_student_matching_tables.sql` (`1,168` bytes)
- `backend/src/main/resources/db/migration/V49__roadmap_phase4_lineage_and_versioning.sql` (`3,560` bytes)
- `backend/src/main/resources/db/migration/V50__learning_resource_verification_and_trust.sql` (`1,466` bytes)

### Schema Compatibility Matrix

| Migration Change | Live V48 State | Compatible? |
|---|---|---|
| `roadmaps.source_evaluation_id VARCHAR(64) NULL` + FK to `phase4_guidance_evaluations(id)` | Column absent; `phase4_guidance_evaluations.id` is `varchar(64)` `utf8mb4_0900_ai_ci` | **Yes** |
| `roadmaps.source_snapshot_sha256 CHAR(64) NULL` | Column absent; matches `phase4_guidance_evaluations.input_snapshot_sha256` `char(64)` | **Yes** |
| `roadmaps.source_config_version VARCHAR(64) NULL` | Column absent | **Yes** |
| `roadmaps.capacity_buffer_ratio DECIMAL(4,2) NOT NULL DEFAULT 0.85` | Column absent; 2 existing rows receive default `0.85` | **Yes** |
| `roadmaps.version_number INT NOT NULL DEFAULT 1` | Column absent; 2 existing rows receive default `1` | **Yes** |
| `roadmaps.supersedes_roadmap_id VARCHAR(36) NULL` + self-FK to `roadmaps(id)` | Column absent; `roadmaps.id` is `varchar(36)` `utf8mb4_0900_ai_ci` | **Yes** |
| `idx_roadmaps_source_eval` | Index absent on `roadmaps` | **Yes** |
| Widen `roadmaps.target_career_id` `VARCHAR(50) → VARCHAR(64)` (`DROP`/`ADD fk_roadmaps_career`) | `fk_roadmaps_career` exists on `target_career_id → careers(id)`; `careers.id` is `varchar(64)` `utf8mb4_0900_ai_ci`; max len `27`; `0` orphans | **Yes** |
| `skill_learning_profiles.provenance VARCHAR(32) NOT NULL DEFAULT 'CURATED_V17'` | Column absent; 38 existing rows receive default `'CURATED_V17'`; 10 V46 skills remain unpopulated | **Yes** |
| `skill_learning_profiles.confidence VARCHAR(20) NOT NULL DEFAULT 'MEDIUM'` | Column absent; 38 existing rows receive default `'MEDIUM'` | **Yes** |
| `roadmap_tasks.source_requirement_skill_id VARCHAR(64) NULL` + FK to `skills(id)` | Column absent; `skills.id` is `varchar(64)` `utf8mb4_0900_ai_ci` | **Yes** |
| `roadmap_tasks.learning_outcome VARCHAR(500) NULL` | Column absent | **Yes** |
| `roadmap_tasks.effort_provenance VARCHAR(32) NULL` | Column absent | **Yes** |
| `idx_tasks_source_req_skill` | Index absent on `roadmap_tasks` | **Yes** |
| `learning_resources` 8 new columns (`verification_status` default `'UNVERIFIED'`, `verification_method` default `'NONE'`, `last_verification_attempt_at`, `last_http_status`, `final_canonical_url`, `verification_failure_reason`, `verifier_version`, `source_authority` default `'CURATED_REFERENCE'`) | All 8 columns absent; 40 existing rows remain `'UNVERIFIED'` | **Yes** |
| `idx_lr_verification_status` | Index absent on `learning_resources` | **Yes** |

All 7 referenced/target tables share identical collation **`utf8mb4_0900_ai_ci`**. No data rows are deleted, updated, or fabricated by either migration.

### Comparison with Disposable `skillpilot_e2e` Database (`V50`)
- Base table count: `skillpilot` = **`77`**, `skillpilot_e2e` = **`77`** (zero missing/extra tables in either direction).
- Flyway `V48` checksum matches identically: **`106984981`** in both `skillpilot` and `skillpilot_e2e`.
- Already-verified Flyway entries in `skillpilot_e2e`:
  - `V49`: `roadmap phase4 lineage and versioning` (`success = 1`, `checksum = 1214159748`)
  - `V50`: `learning resource verification and trust` (`success = 1`, `checksum = 74313312`)

---

## 5. Flyway Safety Guard Verification

Inspected `backend/src/main/java/com/skillpilot/config/FlywayMigrationSafetyConfiguration.java`:
- `PROTECTED_LIVE_SCHEMA = "skillpilot"`
- Check is exact and case-insensitive: `PROTECTED_LIVE_SCHEMA.equalsIgnoreCase(schemaName)` (line 197).
- `schemaName` comes from `connection.getCatalog()` (with `connection.getSchema()` fallback), which resolves to `skillpilot` on MySQL.
- Flag resolution (lines 74–76):
  - Property: `skillpilot.flyway.allow-live-upgrade`
  - Env var: `FLYWAY_ALLOW_LIVE_UPGRADE`
  - Default: `"false"`
- `git grep` confirms **no** code, script, or config anywhere enables `FLYWAY_ALLOW_LIVE_UPGRADE` or `skillpilot.flyway.allow-live-upgrade`.
- `backend/.env` does **not** define `FLYWAY_ALLOW_LIVE_UPGRADE` (`ENV_HAS_FLYWAY_ALLOW=False`).
- Current shell session does **not** define `FLYWAY_ALLOW_LIVE_UPGRADE` (`""`).
- `backend/start-dev.ps1` and `start.ps1` do **not** set the flag; normal startup will fail closed with `BLOCKED_LIVE_UPGRADE_UNAUTHORIZED` while `V49` and `V50` are pending.
- `skillpilot_e2e` remains independent (`scripts/e2e/start-e2e.ps1` explicitly activates profile `e2e` and clears `DB_URL` and `FLYWAY_ALLOW_LIVE_UPGRADE`).

---

## 6. Data Preservation Checklist

- [x] Do **not** delete student or administrator accounts (`2` admins preserved).
- [x] Do **not** clear or reseed the database.
- [x] Do **not** fabricate metadata for the `10` V46 skills (`skill_learning_profiles` stays at `38`).
- [x] Do **not** alter `pg_assessment_sessions` (`1`) or `phase4_guidance_evaluations` (`56`).
- [x] Do **not** reset `roadmaps` (`2`), `roadmap_phases` (`6`), `roadmap_milestones` (`6`), or `roadmap_tasks` (`66`).
- [x] All `40` `learning_resources` (`39 ACTIVE`, `1 ARCHIVED`) remain `verification_status = 'UNVERIFIED'` after migration.
- [x] All backups under `local-data/backups/` preserved.
- [x] `skillpilot_e2e` untouched during future live migration.

---

## 7. Exact Future Execution Plan (DO NOT EXECUTE YET)

1. Confirm no backend/frontend app processes or DB writers are running against `skillpilot`.
2. Verify DB identity (`SELECT DATABASE()` → `skillpilot`, Flyway version → `48`).
3. Verify fresh backup checksum:
   `Get-FileHash local-data/backups/skillpilot_pre_v49_v50_20261230_200900.sql -Algorithm SHA256`
   → expected `BEB74E9A0814A287A278B0506C7149D39E1838AE11CF3D6133A74105B595B511`.
4. **Only for the approved migration command**, temporarily enable `FLYWAY_ALLOW_LIVE_UPGRADE=true` in the current PowerShell process, start the backend from `backend/` using `.\start-dev.ps1` (which runs Flyway `V49` then `V50` in order against `skillpilot`), and verify startup reaches healthy state.
   ```powershell
   # Run ONLY after explicit owner approval:
   cd C:\Users\USER\Desktop\dump\skillpilot\backend
   $env:FLYWAY_ALLOW_LIVE_UPGRADE = "true"
   .\start-dev.ps1
   ```
5. Immediately after Flyway logs `Successfully applied 2 migrations to schema ... now at version v50`, remove the temporary flag from the shell session (and restart normally without the flag for verification):
   ```powershell
   Remove-Item Env:FLYWAY_ALLOW_LIVE_UPGRADE -ErrorAction SilentlyContinue
   ```
6. Verify Flyway history (`V49` checksum `1214159748`, `V50` checksum `74313312`, both `success = 1`).
7. Verify new columns/indexes/FKs on `roadmaps`, `roadmap_tasks`, `skill_learning_profiles`, and `learning_resources`.
8. Compare post-upgrade row counts against Section 2 (all counts must match; `learning_resources` must show `40` rows with `verification_status = 'UNVERIFIED'`).
9. Confirm normal startup (`.\start-dev.ps1` with `FLYWAY_ALLOW_LIVE_UPGRADE` unset) starts cleanly with `UP_TO_DATE`.
10. Verify backend health (`http://localhost:8080/api/health`) and frontend connectivity (`http://localhost:3000`).
11. Smoke-test login, dashboard, assessment, guidance, skills, and roadmap (without triggering HTTP verification of resources unless separately authorized).

---

## 8. Recovery & Rollback Procedure

MySQL DDL (`ALTER TABLE`, `CREATE INDEX`) performs implicit commits and is **not** transactionally reversible by Flyway Community Edition. If `V49` or `V50` fails or requires rollback:
1. Stop the backend immediately.
2. Restore the verified pre-upgrade backup into a fresh/recreated `skillpilot` database (do **not** overwrite the backup file):
   ```powershell
   mysql -u <user> -h localhost -P 3306 -e "DROP DATABASE IF EXISTS skillpilot; CREATE DATABASE skillpilot CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
   cmd /c "mysql -u <user> -h localhost -P 3306 skillpilot < local-data\backups\skillpilot_pre_v49_v50_20261230_200900.sql"
   ```
3. Verify `SELECT MAX(CAST(version AS UNSIGNED)) FROM skillpilot.flyway_schema_history WHERE success = 1;` returns `48` and table count returns `77`.
4. Leave `FLYWAY_ALLOW_LIVE_UPGRADE` unset and investigate the failure before any retry.

---

## 9. Risks & Unresolved Issues

| Severity | Issue | Mitigation / Status |
|---|---|---|
| Low | `skill_learning_profiles.skill_id` is `varchar(50)` while `skills.id` is `varchar(64)` | Max live `skills.id` length is `26`; non-blocking for V49/V50. |
| Low | `10` V46 canonical skills have no `skill_learning_profiles`, prerequisites, or resources | Intentionally left unpopulated (`PROVISIONAL_FALLBACK` in UI/engine). |
| Low | Fresh backup has **not** been test-restored into a scratch schema | Backup exit code `0`, `77` `CREATE TABLE` statements, valid header/footer, SHA-256 recorded. |
| Info | `local-data/backups/skillpilot_pre_v48_20261230_172916.sql` is pre-V48, not pre-V49 | Addressed by creating `skillpilot_pre_v49_v50_20261230_200900.sql`. |

---

## 10. Final Recommendation

**`READY FOR CONTROLLED V48 → V50 LIVE UPGRADE`** pending explicit owner authorization.  
Both migrations are strictly additive, MySQL `8.0.42`-compatible, collation-aligned (`utf8mb4_0900_ai_ci`), and already verified on `skillpilot_e2e` with matching `V48` checksum. A fresh verified pre-V49/V50 backup is in place.

**Confirmed:** No live migration occurred; `skillpilot` remains at Flyway **`V48`**.
