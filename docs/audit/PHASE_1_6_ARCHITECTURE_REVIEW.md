# SkillPilot — Phase 1.6 Architecture Review & Phase 2 Migration Sequence

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Design review complete — **zero application code, schema, migration, seed-data, V5, or UI changes**.

---

## 1. Existing Table Retention vs. New Additive Tables

- **Retained UNCHANGED (zero destructive migrations):**
  - `careers`, `skills`, `career_skill_requirements`, `career_aliases`, `career_typical_roles`, `career_prerequisites`
  - `career_external_mappings` *(historical V26 `ESCO` rows stay quarantined as `HISTORICAL_RETIRED_PROVIDER`; V36 O*NET/BLS rows preserved)*
  - `market_observations`, `market_source_metadata` *(BLS US-only remains independent)*
  - `questions`, `question_options`, `question_option_orientations`, `user_question_answers`
  - `recommendation_runs`, `recommendation_results`, `career_match_results` *(V5 baseline)*
  - `roadmaps`, `roadmap_phases`, `roadmap_milestones`, `roadmap_tasks`, `learning_resources`, `user_target_careers`
- **New additive tables (`V37+`):**
  - Source layer: `okb_dataset_releases`, `okb_source_occupations`, `okb_source_concepts`, `okb_source_occ_concept_rels`, `okb_source_concept_rels`
  - Curated layer: `okb_occupation_mappings`, `okb_skill_mappings`, `occupation_riasec_profiles`, `okb_curation_audit_events`

---

## 2. Recommended Phase 2 Migration Sequence (Updated in Phase 1.7)

1. **`V37__okb_raw_and_canonical_source_layer.sql`** — `okb_dataset_releases`, `okb_raw_source_records`, canonical `okb_source_occupations` / `okb_source_concepts` (`UNIQUE (release_id, external_id)`), `okb_source_occ_concept_rels`, `okb_source_concept_rels`, and verbatim `okb_source_riasec_profiles`.
2. **`V38__okb_revisioned_mappings_and_publication.sql`** — revisioned `okb_occupation_mappings` / `okb_skill_mappings` (MySQL 8 generated `active_approved_key`), `okb_career_publications` (`DRAFT → PENDING_REVIEW → APPROVED → PUBLISHED → WITHDRAWN / SUPERSEDED`), `career_riasec_profiles` (explicit derivation method), and `okb_curation_audit_events`.
3. **Python extractors:**
   - Extend `tools/data-pipeline/onet/extract_onet.py` for full `38` `15-xxxx` + `11` adjacent candidates and verbatim `career_interest_types.csv`.
   - Add `tools/data-pipeline/esco/extract_esco.py` (`csv.field_size_limit(2**31 - 1)`, full corpus extraction, duplicate URI & blank `skillType` detection, `skipTest` when `local-data/` absent).
4. **Backend services & Admin APIs:** batch import (`1,000`/chunk), deterministic duplicate resolution, mapping revisioning, soft withdrawal, independent career publication lifecycle, and pessimistic locking for concurrent publish safety.
5. **Disposable MySQL 8 rehearsal + CI:** verify `V1–V38` from empty DB, `V36 → V38` upgrade, duplicate conflict quarantine, idempotent re-import, and V5 non-regression.

---

## 3. Risks & Mitigations

| Risk | Mitigation |
|---|---|
| V5 / Roadmap regression during catalogue expansion | Keep existing `career_id`s intact; run all V5 & Roadmap regression tests; keep new occupations `PENDING_REVIEW` until approved |
| ESCO `conceptUri` length (`~75–120` chars) & duplicate URIs | Use `VARCHAR(255)` for `external_id` and non-unique index on `(release_id, external_id)` |
| Large CSV import size (`126,051` relations) | Stream/batch JDBC inserts in chunks of `1,000`; import only ICT-relevant subset by default or allow full background staging |
| Accidental auto-exposure of unreviewed roles | Student APIs query only `careers.is_active = TRUE` and `okb_occupation_mappings.review_status = 'APPROVED'` |

---

## 4. Unresolved Decisions Before Starting Phase 2 Implementation

1. Whether `okb_source_occupations` / `okb_source_concepts` should ingest the **full** ESCO `v1.2.1` corpus (`3,043` occs / `13,960` skills / `126,051` rels) or the **ICT-filtered** subset (`110` occs / `6,613` rels) in the first Phase 2 run.
2. Whether existing `career_external_mappings` rows should be mirrored into `okb_occupation_mappings` via a one-time backfill migration or left strictly as V26/V36 history.
3. Approval to commit all Phase 1 / 1.1 / 1.2 / 1.3 / 1.4 / 1.5 / 1.6 docs on `feat/career-guidance-redesign` before opening Phase 2 coding.

---

## 5. Git & Safety Confirmation

- **Branch / HEAD:** `feat/career-guidance-redesign` at `685254b`.
- **Zero** application code, schema, migration, seed-data, V5, or UI files modified.
- **Zero** commits, pushes, merges, or deployments performed.
