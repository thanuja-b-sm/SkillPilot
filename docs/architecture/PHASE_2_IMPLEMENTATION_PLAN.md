# SkillPilot — Phase 2 Implementation Plan (OKB Foundation)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Frozen design blueprint — **implementation NOT yet started** (awaiting owner authorization).  
**Companion Report:** [PHASE_1_8_ARCHITECTURE_FREEZE.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_1_8_ARCHITECTURE_FREEZE.md)

---

## 1. Finalized Flyway Migration Sequence (`V37–V39`)

Three cohesive, forward-only migrations replace the earlier `V37/V38` sketch so that **source snapshots**, **canonical ontology entities**, and **revisioned curation/publication** have clean dependency and rollback boundaries.

| Migration | Scope & Tables | Key FKs / Indexes / Unique Constraints | Generated Columns (MySQL 8) | Rollback / Recovery | Depends On |
|---|---|---|---|---|---|
| **`V37__okb_source_releases_and_raw_records.sql`** | `okb_dataset_releases`, `okb_raw_source_records` | • `okb_dataset_releases`: `UQ(provider, version, sha256_checksum)`, `IDX(provider, status)`<br>• `okb_raw_source_records`: `FK(release_id) → okb_dataset_releases(id)`, `IDX(release_id, external_id, payload_sha256)`, `IDX(release_id, resolution_status)`, `IDX(canonical_entity_id)` | None (pure append-only ledger; highest H2/MySQL parity) | Forward-only; unused releases remain safely dormant without touching `careers`, `skills`, or V5. In disposable test envs, drop in reverse order (`raw → releases`). | `V1–V36` |
| **`V38__okb_canonical_source_entities.sql`** | `okb_source_occupations`, `okb_source_concepts`, `okb_source_occ_concept_rels`, `okb_source_concept_rels`, `okb_source_riasec_profiles` | • `okb_source_occupations`: `UQ(release_id, external_id)`, `FK(release_id)`, `FK(canonical_raw_id) → okb_raw_source_records(id)`, `IDX(classification_code)`<br>• `okb_source_concepts`: `UQ(release_id, external_id)`, `FK(release_id)`, `FK(canonical_raw_id)`, `IDX(concept_kind, reuse_level)`<br>• `okb_source_occ_concept_rels`: `UQ(release_id, source_occ_id, source_concept_id)`, `FK(release_id, source_occ_id, source_concept_id)`<br>• `okb_source_concept_rels`: `UQ(release_id, from_concept_id, to_concept_id, relation_type)`, `FK(release_id, from_concept_id, to_concept_id)`<br>• `okb_source_riasec_profiles`: `UQ(release_id, source_occ_id)`, `FK(release_id, source_occ_id)` | None (strict composite `UNIQUE` keys work identically on MySQL 8 and H2 `MODE=MySQL`) | Forward-only; completely isolated from student runtime tables. Unused canonical snapshots can be marked superseded on `okb_dataset_releases`. | `V37` |
| **`V39__okb_curation_crosswalks_and_publication.sql`** | `okb_occupation_mappings`, `okb_skill_mappings`, `career_riasec_profiles`, `okb_career_publications`, `okb_curation_audit_events` | • `okb_occupation_mappings`: `UQ(mapping_key, revision_number)`, `UQ(active_approved_key)`, `FK(career_id) → careers(id)`, `FK(source_occ_id) → okb_source_occupations(id)`, `FK(superseded_by_id)`, `IDX(career_id, is_current, review_status)`<br>• `okb_skill_mappings`: `UQ(mapping_key, revision_number)`, `UQ(active_approved_key)`, `FK(skill_id) → skills(id)`, `FK(source_concept_id) → okb_source_concepts(id)`, `FK(superseded_by_id)`<br>• `career_riasec_profiles`: `UQ(career_id, revision_number)`, `UQ(active_approved_career)`, `FK(career_id) → careers(id)`<br>• `okb_career_publications`: `UQ(career_id, revision_number)`, `UQ(active_published_career)`, `FK(career_id) → careers(id)`<br>• `okb_curation_audit_events`: append-only, `IDX(entity_type, entity_id, created_at)`, `IDX(action_type, created_at)` | • `okb_occupation_mappings.active_approved_key VARCHAR(128)` (`IF(is_current = TRUE AND review_status = 'APPROVED', mapping_key, NULL)` `STORED`)<br>• `okb_skill_mappings.active_approved_key VARCHAR(128)` (same)<br>• `career_riasec_profiles.active_approved_career VARCHAR(64)` (`IF(is_current = TRUE AND review_status = 'APPROVED', career_id, NULL)` `STORED`)<br>• `okb_career_publications.active_published_career VARCHAR(64)` (`IF(publication_status = 'PUBLISHED' AND is_current_published = TRUE, career_id, NULL)` `STORED`) | Forward-only; zero modifications to existing `careers`, `skills`, `career_external_mappings`, `career_skill_requirements`, or V5 tables. Withdraw individual careers via `WITHDRAWN` publication rows instead of deletes. | `V37`, `V38`, `careers(id)`, `skills(id)` |

> **Compatibility note (MySQL 8 vs. H2):** `V39` uses MySQL 8 `GENERATED ALWAYS AS (IF(...)) STORED` columns. Real **MySQL 8** is the authoritative verification target (`backend-mysql-e2e`). Verify H2 `MODE=MySQL` parses `V39` syntax during Stage A; if H2 lacks `IF(...)` in a generated-column expression, use ANSI `CASE WHEN ... THEN ... ELSE NULL END` (supported by **both** MySQL 8 and H2 `MODE=MySQL` with identical semantics) rather than skipping `V39` in H2 tests.

---

## 2. Controlled Legacy Backfill Design (`career_external_mappings` → `okb_occupation_mappings`)

Executed **only** in Stage G (never during `V37–V39` DDL migrations).

- **Preserve originals:** Zero `UPDATE` or `DELETE` on `career_external_mappings` (`V26`/`V36` remain immutable audit history).
- **Eligible rows (`17` `ONET` `31.1` rows):**
  - `10` active/reviewable V26 rows updated to `31.1` in V36 (`cem-swe-onet`, `cem-bed-onet`, `cem-fed-onet`, `cem-sec-onet`, `cem-dsc-onet`, `cem-deng-onet`, `cem-dan-onet`, `cem-ais-onet`, `cem-uxd-onet`, `cem-bia-onet`)
  - `7` one-to-many V36 rows (`cem-mle-onet-1221`, `cem-mle-onet-2051`, `cem-cld-onet-129908`, `cem-cld-onet-1244`, `cem-deng-onet-124301`, `cem-dan-onet-2041`, `cem-ais-onet-1252`)
- **Initial OKB state:** ALL `17` rows inserted with `review_status = 'PENDING_REVIEW'`, `revision_number = 1`, `is_current = TRUE`, deterministic `mapping_key = 'legacy:' + legacy_id`, preserving original `external_id`, `source_version`, `mapping_confidence`, and `mapping_rationale`. **No automatic approval.**
- **Excluded rows (`23` rows — documented & preserved in `career_external_mappings`):**
  - **`5` `ESCO` rows (`HISTORICAL_RETIRED_PROVIDER`):** Quarantined. V26 stores short non-UUID URIs (e.g., `http://data.europa.eu/esco/occupation/2512.1`) that do not match canonical ESCO `v1.2.1` UUID URIs.
  - **`2` `ONET` rows (`SUPERSEDED_INCORRECT_CODE`):** `cem-mle-onet` (`15-2099.01`, Bioinformatics Technicians) and `cem-cld-onet` (`15-1254.00`, Web Developers). Never resurrected as active candidates.
  - **`16` `BLS` rows (`NEM-2025`):** Labour-market 6-digit SOC crosswalks, not occupational ontology concepts. Retained in `career_external_mappings` for `MarketIntelligenceService`.
- **Idempotency & audit:** Skip if `mapping_key` already exists at `revision_number = 1`; log one `okb_curation_audit_events` row (`action_type = 'LEGACY_BACKFILL'`) per newly inserted mapping with `legacy_mapping_id` and source metadata.

---

## 3. Phase 2 Implementation Stages & Acceptance Gates (`A–H`)

| Stage | Deliverable | Mandatory Acceptance Gate (Must Pass Before Advancing) |
|---|---|---|
| **Stage A** | Flyway `V37`, `V38`, `V39` + JPA entities & repositories | Migrations apply cleanly on **both** fresh MySQL 8 (`V1–V39`) and H2 `MODE=MySQL` test context; `ddl-auto: validate` passes; existing V1–V36 checksums untouched. |
| **Stage B** | Deterministic Python extractors for **ESCO `v1.2.1`** (`csv.field_size_limit(2**31 - 1)`) + **O*NET `31.1`** extension (`extract_onet_okb.py`) | Manifests with SHA-256 checksums generated under `local-data/05_import_ready/`; unit tests cover duplicates, blank `skillType`, and missing fields; `01_raw/` checksums unchanged. |
| **Stage C** | Chunked (`1,000`-row) idempotent importer, canonical resolver & conflict quarantine service | Full ESCO `v1.2.1` (`3,043` occs, `13,960` concepts, `126,051` rels) + O*NET `31.1` imported into disposable MySQL 8; re-running same release is a zero-duplicate no-op; ESCO `4` duplicate `conceptUri` rows preserved in `okb_raw_source_records` and conflicts quarantined. |
| **Stage D** | Revisioned mapping & approval services (`okb_occupation_mappings`, `okb_skill_mappings`) | Creating revision `2` supersedes revision `1` without deleting history; MySQL 8 rejects two concurrent `APPROVED` active rows for the same `mapping_key`; every mutation emits an `okb_curation_audit_events` record. |
| **Stage E** | Career publication lifecycle (`okb_career_publications`) & dual-layer RIASEC provenance (`okb_source_riasec_profiles`, `career_riasec_profiles`) | Student queries return only `is_active = TRUE` careers (and `PUBLISHED` for newly curated OKB careers); composite careers require `EXPERT_CURATED_COMPOSITE` or `SINGLE_PRIMARY_DESIGNATED` — zero silent averaging of RIASEC vectors; concurrent publish serialized via `FOR UPDATE`. |
| **Stage F** | Admin review, mapping, conflict-resolution & publishing REST APIs (RBAC `ADMIN`-only) | All endpoints enforce `ROLE_ADMIN`, validate payloads, return truthful counts/statuses, and have MockMvc/integration tests (including `401/403` for students/anon). |
| **Stage G** | One-time idempotent legacy backfill runner for the `17` eligible `ONET` `31.1` rows | Dry-run report matches `17` eligible / `23` excluded; execution inserts `17` `PENDING_REVIEW` rows + `17` audit events; second run inserts `0` rows; `career_external_mappings` row count & values unchanged (`40` rows). |
| **Stage H** | Full MySQL 8 upgrade (`V36 → V39`), rollback/withdrawal, concurrency & regression suite | Full DB compatibility matrix passes on MySQL 8; existing V5 matching, Roadmap, and Playwright suites remain green; zero modifications to active `skillpilot` / `skillpilot_dev` DBs. |

---

## 4. Explicit Out-of-Scope Boundaries for Phase 2

- **No** V5 matching algorithm weight changes (`config-v5.0` remains historical baseline).
- **No** student assessment UI redesign (Phase 3).
- **No** career suitability/readiness scoring engine (Phase 4).
- **No** roadmap engine redesign (deferred).
- **No** automatic publication of non-ICT ESCO occupations (ingested into source layer only; initial curation is ICT-only).
