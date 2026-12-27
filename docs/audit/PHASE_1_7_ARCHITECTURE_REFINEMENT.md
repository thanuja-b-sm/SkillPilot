# SkillPilot — Phase 1.7 Architecture Refinement & Acceptance Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Design refinement complete — **READY FOR PHASE 2 IMPLEMENTATION** (zero code/DB/migration changes performed).

---

## 1. Five Refinements Resolved

1. **Raw vs. Canonical Source Separation:** Added `okb_raw_source_records` (every imported row, `payload_sha256`, `resolution_status`) separate from canonical `okb_source_occupations` / `okb_source_concepts` (**strict `UNIQUE (release_id, external_id)`**). Identical duplicates resolve to one canonical concept while retaining all raw rows; conflicting duplicates stay `CONFLICT_QUARANTINED`.
2. **Revisioned Mapping History (MySQL 8-compatible):** Replaced blocking `UNIQUE (career_id, source_occ_id)` with `UNIQUE (mapping_key, revision_number)` plus a stored generated column `active_approved_key` (`UNIQUE`), enforcing at most one active approved revision while keeping unlimited historical revisions queryable.
3. **Independent Career Publication Lifecycle:** Added `okb_career_publications` (`DRAFT → PENDING_REVIEW → APPROVED → PUBLISHED → WITHDRAWN / SUPERSEDED`) decoupled from dataset release, source validation, and mapping approval.
4. **Dual-Layer RIASEC Provenance:** Split verbatim `okb_source_riasec_profiles` from curated `career_riasec_profiles` (`DIRECT_SOURCE` / `SINGLE_PRIMARY_DESIGNATED` / `EXPERT_CURATED_COMPOSITE`) — never silently averaging source vectors for composite roles.
5. **Confirmed Ingestion Scope:** Full **ESCO `v1.2.1`** corpus (`~173k` structured rows, < 150 MB in MySQL 8, chunked `1,000`-row batch inserts) + **O*NET `31.1`** into the source layer; **ICT-only** initial curation and publication.

---

## 2. Final Architecture Acceptance Checklist

| Check | Status |
|---|---|
| Referential integrity (canonical FKs unambiguous) | **PASS** |
| Duplicate handling (zero silent drops; conflicts quarantined) | **PASS** |
| Historical reproducibility (immutable releases + mapping revisions) | **PASS** |
| Import idempotency (`UNIQUE (provider, version, sha256_checksum)`) | **PASS** |
| Concurrent publication safety (`FOR UPDATE` + unique generated cols) | **PASS** |
| Student API visibility (only `is_active` + `PUBLISHED` OKB rows) | **PASS** |
| MySQL 8 compatibility (stored generated columns replace partial indexes) | **PASS** |
| V1–V36, V5 & Roadmap Contract compatibility | **PASS** |

**Note on H2 unit tests:** MySQL stored generated column syntax must be tested on real **MySQL 8** in CI (`backend-mysql-e2e`) and kept compatible with H2 `MODE=MySQL` (verify `V37`/`V38` on both H2 and MySQL 8 during Phase 2!).

---

## 3. Unresolved Decisions Remaining Before Phase 2 Coding

1. Whether existing `career_external_mappings` rows should be mirrored into `okb_occupation_mappings` via one-time backfill or kept strictly as V26/V36 history.
2. Approval to commit Phase 1–1.7 design docs on `feat/career-guidance-redesign` before starting Phase 2 (`V37`/`V38` + extractors).

---

## 4. Git & Safety Confirmation

- **Branch / HEAD:** `feat/career-guidance-redesign` at `685254b`.
- **Zero** application code, schema, migration, importer, seed-data, V5, or UI files modified.
- **Zero** commits, pushes, merges, or deployments performed.
