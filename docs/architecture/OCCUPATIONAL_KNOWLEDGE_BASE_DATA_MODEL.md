# SkillPilot — Occupational Knowledge Base Data Model (Phase 1.7 Refined Design)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Design specification only — **no schema, migration, or code changes**.  
**Confirmed Ingestion Scope:** Full **ESCO `v1.2.1`** corpus (`3,043` occs, `13,960` concepts, `126,051` rels) + **O*NET `31.1`** into the immutable source layer; **ICT-only** initial curation and publication.

---

## 1. Layered Architecture

1. **Raw Source-Record Layer (append-only, preserves every row including duplicates):**
   - `okb_dataset_releases` — `UNIQUE (provider, version, sha256_checksum)`
   - `okb_raw_source_records` — stores **every** raw imported row: `id`, `release_id`, `source_file`, `row_number`, `external_id`, `payload_sha256`, `raw_payload_json`, `resolution_status` (`CANONICALIZED`, `IDENTICAL_DUPLICATE`, `CONFLICT_QUARANTINED`), `canonical_entity_id`, `quarantine_reason`.
   - **Deterministic duplicate resolution:** Identical `(release_id, external_id, payload_sha256)` duplicates link to one canonical row while retaining every raw row. Conflicting `payload_sha256` values stay `CONFLICT_QUARANTINED` for human review.
2. **Canonical Source Concept Layer (strict unique IDs, unambiguous FKs):**
   - `okb_source_occupations` — **`UNIQUE (release_id, external_id)`** (references `canonical_raw_id` for full provenance)
   - `okb_source_concepts` — **`UNIQUE (release_id, external_id)`**, `concept_kind` (`SKILL`/`KNOWLEDGE`/`UNSPECIFIED` preserving the `5` blank ESCO `skillType` rows)
   - `okb_source_occ_concept_rels` — **`UNIQUE (release_id, source_occ_id, source_concept_id)`**, preserves `relation_type` (`ESSENTIAL`/`OPTIONAL`/`UNSPECIFIED`), `onet_importance` (`IM 1–5`), and `onet_level` (`LV 0–7`) independently
   - `okb_source_concept_rels` — **`UNIQUE (release_id, from_concept_id, to_concept_id, relation_type)`**
   - `okb_source_riasec_profiles` — **immutable verbatim source 6-dim vector:** `UNIQUE (release_id, source_occ_id)` storing `r_score..c_score`, `scale_name`, `date_updated`
3. **Revisioned Curated Crosswalk & Profile Layer (MySQL 8-compatible history):**
   - `okb_occupation_mappings`:
     - Stable `mapping_key` (`VARCHAR(128)`), `revision_number` (`INT NOT NULL`), `is_current` (`BOOLEAN NOT NULL`)
     - `UNIQUE (mapping_key, revision_number)` — allows unlimited historical corrections/supersedes!
     - MySQL 8 generated column `active_approved_key VARCHAR(128) GENERATED ALWAYS AS (IF(is_current = TRUE AND review_status = 'APPROVED', mapping_key, NULL)) STORED` + **`UNIQUE (active_approved_key)`** — enforces **at most one** active approved revision per mapping while permitting unlimited historical `NULL` rows!
     - Stores `career_id`, `source_occ_id`, `mapping_type` (`DIRECT`/`ONE_TO_MANY`/`MANY_TO_ONE`/`COMPOSITE`), `confidence`, `review_status` (`PENDING_REVIEW`/`APPROVED`/`SUPERSEDED`/`WITHDRAWN`/`REJECTED`), `rationale`, `reviewed_by`, `reviewed_at`, `superseded_by_id`.
   - `okb_skill_mappings`: identical revisioned pattern (`mapping_key`, `revision_number`, `active_approved_key`).
   - `career_riasec_profiles`: curated SkillPilot 6-dim profile with `derivation_method` (`DIRECT_SOURCE` / `SINGLE_PRIMARY_DESIGNATED` / `EXPERT_CURATED_COMPOSITE`), `source_riasec_refs_json`, `curator_rationale`, `review_status`, `approved_by`, `approved_at`. **Never silently averages composite source vectors.**
4. **Independent Career Publication Lifecycle:**
   - `okb_career_publications` — separate from dataset release, source validation, and mapping approval:
     - `id`, `career_id` (FK), `revision_number`, `publication_status` (`DRAFT`, `PENDING_REVIEW`, `APPROVED`, `PUBLISHED`, `WITHDRAWN`, `SUPERSEDED`), `is_current_published`, `rationale`, `actor_id`, `published_at`, `withdrawn_at`.
     - Generated column `active_published_career VARCHAR(64) GENERATED ALWAYS AS (IF(publication_status = 'PUBLISHED' AND is_current_published = TRUE, career_id, NULL)) STORED` + **`UNIQUE (active_published_career)`**.
   - **Student visibility:** Queries require `careers.is_active = TRUE` AND (for newly ingested OKB careers) an active `PUBLISHED` row in `okb_career_publications`.
5. **Immutable Audit Trail:**
   - `okb_curation_audit_events` — logs every import, duplicate collapse, conflict quarantine, revision, approval, publish, withdrawal, and supersede action.

---

## 2. Full ESCO `v1.2.1` Storage & Performance Implications

- Full corpus (`3,043` occs + `13,960` concepts + `126,051` occ-concept rels + `5,818` skill-skill rels + `24,467` broader rels ≈ **~173k structured rows** + raw JSON rows) is well within standard MySQL 8 capacity (< 150 MB total with indexes).
- Use chunked JDBC batch inserts (`1,000` rows/batch) inside idempotent release ingestion keyed by `(provider, version, sha256_checksum)`.
- Student runtime queries **never** scan `okb_raw_source_records` or full `okb_source_occ_concept_rels`; they read only indexed curated tables (`careers`, `career_skill_requirements`, `okb_career_publications`, `career_riasec_profiles`).
- Concurrent publication safety enforced via pessimistic locking (`SELECT ... FOR UPDATE` on `careers` / `okb_dataset_releases`) + unique generated-column guards.
