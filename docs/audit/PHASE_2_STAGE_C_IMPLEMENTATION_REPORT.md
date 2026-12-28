# SkillPilot — Phase 2, Stage C Implementation Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Starting Commit:** `242bd01` (`feat(okb): add deterministic ESCO and O*NET extractors`; Stage A at `47d143a`)  
**Status:** **Stage C COMPLETE — Stage D NOT started.** (Uncommitted working tree; no push, merge, legacy backfill, or publication performed.)

---

## 1. Files Created

- `backend/src/main/java/com/skillpilot/service/okb/OkbImportReport.java` — immutable summary DTO reporting `provider`, `releaseVersion`, `releaseId`, `releaseChecksum`, `dryRun`, `alreadyImported`, `status`, per-table `inserted` / `alreadyExisting` / `rejected` / `unresolved` / `dbCounts`, `checksumsVerified`, `countsReconciled`, and `referentialIntegrityOk`.
- `backend/src/main/java/com/skillpilot/service/okb/OkbSourceImportService.java` — deterministic, idempotent, chunked (`1,000`-row JDBC batch) importer inside `TransactionTemplate`:
  1. Manifest SHA-256 preflight verification (rejects missing files, checksum mismatches, and `FAIL` validation status).
  2. Dry-run mode (`dryRun = true`) performing full validation and counting without writing to DB.
  3. Release registration keyed by `(provider, version, releaseChecksum)` with `ALREADY_IMPORTED` rerun idempotency.
  4. Raw source ledger ingestion (`okb_raw_source_records`), preserving canonical rows, ESCO `IDENTICAL_DUPLICATE` audit rows, and non-concept `SkillGroup` taxonomy relationship rows (`PENDING`).
  5. Canonical occupation & concept ingestion (`okb_source_occupations`, `okb_source_concepts`).
  6. Relationship ingestion (`okb_source_occ_concept_rels`, `okb_source_concept_rels`), preserving `IM`/`LV` verbatim (`NULL` vs. `0.00`).
  7. Verbatim source RIASEC profile ingestion (`okb_source_riasec_profiles`).
  8. Post-import referential integrity check and DB count reconciliation.
- `backend/src/test/java/com/skillpilot/okb/OkbSourceImportServiceH2Test.java` — synthetic H2 unit/integration tests.
- `backend/src/test/java/com/skillpilot/integration/OkbSourceImportMySqlIntegrationTest.java` — opt-in real MySQL 8 full-corpus import + idempotency test (`-Dskillpilot.run.okb.import.mysql.tests=true`).

Zero existing files, `V1–V39` migrations, `careers`/`skills`, V5, Roadmap, or `local-data/` files were modified.

---

## 2. Database Target Safety

- **Target used:** Fresh disposable MySQL **`8.0.42`** schema **`skillpilot_test`** (created before test, dropped cleanly afterward: `DISPOSABLE_SCHEMA_DROPPED=skillpilot_test`).
- **Active databases untouched:** `skillpilot`, `skillpilot_dev`, and `skillpilot_e2e` were **never** modified.
- **Credentials:** Loaded from `backend/.env` into process environment only; never logged or committed.

---

## 3. Real MySQL `8.0.42` Import & Idempotency Results

### ESCO `v1.2.1` (`rel-86e4329ff24b61396f60fbf0`)
- **Release checksum:** `7B8AAD24134782354A24EE758AB67416544BC9DB84BAB6EC54CAAA18E2765835` (`checksumsVerified = true`)
- **Dry-run:** `DRY_RUN_OK` (`0` DB writes)
- **Live Run 1:** **`COMPLETED`** in **`73,486 ms`** (`referentialIntegrityOk = true`, `countsReconciled = true`, `rejected = 0`)
- **Live Run 2:** **`ALREADY_IMPORTED`** (`0` duplicates; exact matching DB counts)

| Table | Imported Count | Notes |
|---|---:|---|
| `okb_raw_source_records` | **`31,362`** | `3,039` occ + `13,939` concept + `25` `IDENTICAL_DUPLICATE` audit + `14,359` `SkillGroup` taxonomy refs (`PENDING`) |
| `okb_source_occupations` | **`3,039`** | Reconciles with Stage B manifest |
| `okb_source_concepts` | **`13,939`** | Verified `SQL` (`598de5b0-...`) retained newer `2025-11-26...` timestamp |
| `okb_source_occ_concept_rels` | **`126,051`** | Exact match; `0` broken endpoints |
| `okb_source_concept_rels` | **`12,278`** | `5,818` skill-skill + `6,460` concept→concept broader rels |
| `okb_source_riasec_profiles` | **`0`** | ESCO does not publish RIASEC |
| Unresolved (preserved in raw ledger) | **`14,359`** | `broaderRelationsSkillPillar_en.csv` rows referencing `SkillGroup` nodes outside `okb_source_concepts` |

### O*NET `31.1` (`rel-abc619c511651d753dc9ad91`)
- **Release checksum:** `C592A538D6DE3E2972BA2D2AF9B5478E63EC18D932C48CCD93EF88DFE8F3D216` (`checksumsVerified = true`)
- **Dry-run:** `DRY_RUN_OK` (`0` DB writes)
- **Live Run 1:** **`COMPLETED`** in **`104,923 ms`** (`referentialIntegrityOk = true`, `countsReconciled = true`, `rejected = 0`, `unresolved = 0`)
- **Live Run 2:** **`ALREADY_IMPORTED`** (`0` duplicates; exact matching DB counts)

| Table | Imported Count | Notes |
|---|---:|---|
| `okb_raw_source_records` | **`2,209`** | `1,016` occ + `270` concept + `923` RIASEC profiles |
| `okb_source_occupations` | **`1,016`** | Exact match |
| `okb_source_concepts` | **`270`** | Exact match |
| `okb_source_occ_concept_rels` | **`136,485`** | Original `IM`/`LV` preserved verbatim |
| `okb_source_concept_rels` | **`0`** | N/A |
| `okb_source_riasec_profiles` | **`923`** | Verbatim `OI` vectors preserved |

---

## 4. Test & Regression Results

| Suite | Command | Result |
|---|---|---|
| **H2 Stage C importer tests** | `mvnw test -Dtest=OkbSourceImportServiceH2Test` | **`4/4` passed** (`checksum mismatch`, `FAIL` rejection, dry-run, `NULL` vs `0.00`, unresolved taxonomy preservation, idempotency, atomic mid-import rollback & recovery, distinct-checksum release isolation) |
| **Real MySQL `8.0.42` Stage C test** | `mvnw test -Dtest=OkbSourceImportMySqlIntegrationTest -Dskillpilot.run.okb.import.mysql.tests=true` | **`1/1` passed** (`3m27s`, ESCO `61.3s` + O*NET `84.5s`, Run 2 `ALREADY_IMPORTED`; `skillpilot_test` dropped cleanly) |
| **Full backend Maven suite (H2)** | `cd backend; .\mvnw.cmd -B test` | **`305` run, `0` failures, `0` errors, `10` skipped (`BUILD SUCCESS`, `01:45 min`)** |

Count delta vs. Stage A (`300` run, `9` skipped): `+4` `OkbSourceImportServiceH2Test`, `+1` opt-in `OkbSourceImportMySqlIntegrationTest`.

### Failure-Recovery Audit Finding & Fix
- **Defect fixed:** `checkReferentialIntegrity(releaseId)` previously ran *after* `TransactionTemplate` committed `import_status = 'COMPLETED'`. Moved inside `executeLiveImport` before updating `import_status = 'COMPLETED'`; throws `IllegalStateException` to roll back atomically if integrity fails.
- **Concurrency safety:** Deterministic `release_id = stableId("rel", provider + ":" + version + ":" + releaseChecksum)` combined with `PRIMARY KEY (id)` and `UNIQUE (provider, version, sha256_checksum)` prevents two simultaneous imports of the same release from both committing (second fails on duplicate key and rolls back cleanly).
- **Verified rollback & recovery:** Simulated malformed JSON mid-transaction after entity ingestion leaves `0` release rows and `0` orphan occupations; fixing the file and retrying recovers cleanly to `COMPLETED`.

---

## 5. Known Limitations & Boundaries

- **ESCO `SkillGroup` taxonomy edges (`14,359`):** `okb_source_concept_rels` requires FKs to `okb_source_concepts`. These `14,359` taxonomy-group edges are preserved transparently in `okb_raw_source_records` (`entity_kind='TAXONOMY_REL'`, `resolution_status='PENDING'`) so zero provenance is lost while keeping `V38` intact.
- **No commit, push, merge, Stage D curation, Stage E publication, legacy backfill, admin APIs, or UI changes performed.**
