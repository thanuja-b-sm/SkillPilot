# SkillPilot — Phase 2, Stage E Research Report (Publication Lifecycle & Curated RIASEC)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (HEAD: `9b03b99` — Stage D committed)  
**Scope:** Research & planning ONLY — **zero** Java, frontend, DB, migration, publication, commit, or push changes.

---

## 1. Existing Architecture Findings (Verified Against `V39` & Entities)

- **`career_riasec_profiles` (`V39`):** Stores `career_id`, `revision_number`, `is_current`, `r_score..c_score` (`DECIMAL(5,2)`), `derivation_method` (`DIRECT_SOURCE`, `SINGLE_PRIMARY_DESIGNATED`, `EXPERT_CURATED_COMPOSITE`), `source_riasec_refs_json` (`LONGTEXT`), `curator_rationale`, `review_status`, `approved_by`, `approved_at`, and generated unique `active_approved_career`.
- **`okb_career_publications` (`V39`):** Stores `career_id`, `revision_number`, `publication_status` (`DRAFT`, `PENDING_REVIEW`, `APPROVED`, `PUBLISHED`, `WITHDRAWN`, `SUPERSEDED`), `is_current_published`, `rationale`, `actor_id`, `published_at`, `withdrawn_at`, and generated unique `active_published_career`.
- **Distinct 5-layer separation preserved:** (1) immutable source data (`V37–V38`) → (2) reviewed mappings (Stage D) → (3) curated career RIASEC profiles → (4) approved publication revisions → (5) single currently `PUBLISHED` career profile. Mapping approval never auto-publishes a career.

---

## 2. Live O*NET `31.1` Source RIASEC Findings

From `local-data/05_import_ready/onet/31.1/source_riasec_profiles.jsonl`:
- **`923` verbatim source profiles**, scale **`1.0–7.0`** (`Occupational Interests`, `date_updated = 02/2026`, `domain_source = Machine Learning/Expert`).
- Missing values stay `NULL` (never coerced to `0.00`). Source vectors are **never** altered or converted to SkillPilot student scales.
- **Construct caveat:** O*NET occupational interest scores reflect *occupational environment profiles* (derived via ML/expert ratings), **not** identical to a university student's self-reported exploratory interest scores.

### Concrete SkillPilot Career Examples (Real O*NET `31.1` Vectors)

| SkillPilot Career | O*NET `31.1` Code(s) | Verbatim Vector (`R / I / A / S / E / C`) | Recommended Method & Rationale |
|---|---|---|---|
| **Software Engineer** | `15-1252.00` | `3.61 / 6.05 / 2.37 / 1.81 / 1.87 / 5.62` | **`DIRECT_SOURCE`** — standalone occupation |
| **Data Scientist** | `15-2051.00` | `2.17 / 6.98 / 2.61 / 1.66 / 1.71 / 5.39` | **`DIRECT_SOURCE`** — standalone occupation |
| **Data Analyst** | `15-2051.01` vs. `15-2041.00` | `1.24 / 5.41 / 1.93 / 1.85 / 4.42 / 5.79` vs. `2.14 / 6.58 / 1.77 / 1.71 / 1.82 / 6.03` | **`SINGLE_PRIMARY_DESIGNATED`** or **`EXPERT_CURATED_COMPOSITE`** — **huge `E` gap (`4.42` vs `1.82`)** proves silent averaging distorts both BI Analysts and Statisticians! |
| **Machine Learning Engineer** | `15-1221.00`, `15-2051.00` | `3.74 / 7.00 / 2.95 / 2.00 / 2.49 / 4.80` vs. `2.17 / 6.98 / 2.61 / 1.66 / 1.71 / 5.39` | **`EXPERT_CURATED_COMPOSITE`** — spans research & applied modeling |
| **AI Solutions Engineer** | `15-1221.00`, `15-1252.00` | `3.74 / 7.00 / 2.95 / 2.00 / 2.49 / 4.80` vs. `3.61 / 6.05 / 2.37 / 1.81 / 1.87 / 5.62` | **`EXPERT_CURATED_COMPOSITE`** — differs from MLE by software-engineering integration |
| **Cloud/DevOps Engineer** | `15-1299.08`, `15-1244.00` | `4.10 / 5.46 / 1.88 / 2.10 / 3.03 / 5.76` vs. `4.19 / 4.04 / 1.00 / 2.22 / 3.46 / 6.18` | **`EXPERT_CURATED_COMPOSITE`** — no standalone O*NET/SOC; notable `I` gap (`5.46` vs `4.04`) |

---

## 3. Answers to the 10 Required Research Questions

1. **Can a career have multiple source RIASEC profiles?** **Yes** — via multiple approved `okb_occupation_mappings` pointing to different `okb_source_riasec_profiles`.
2. **When should `SINGLE_PRIMARY_DESIGNATED` be used?** When multiple mappings exist (e.g., primary + minor specialization) and experts judge one source occupation accurately represents the career's core interest environment.
3. **When is `EXPERT_CURATED_COMPOSITE` justified?** When no single source occupation represents the role (e.g., `cloud-devops-engineer`, `machine-learning-engineer`, `ai-solutions-engineer`).
4. **How should composite weights be derived?** **Never** silently equal-weighted. Use documented expert-elicited weights (e.g., AHP pairwise comparisons summing to `1.00`) with inclusion/exclusion rationale and sensitivity analysis (`±10%/±20%`). *Reminder:* AHP `CR < 0.10` demonstrates internal consistency, **not** psychometric validity.
5. **How should source scale differences be handled?** Keep O*NET `1.0–7.0` verbatim in `okb_source_riasec_profiles` and document exact normalization (if any) separately inside the future matching layer — never mutate source records.
6. **What happens when a contributing mapping is superseded?** Old published revision remains historically intact and reproducible; flag a warning so curators create a new `DRAFT` publication revision incorporating the updated mapping.
7. **Can a published profile be reproduced exactly?** Only if the exact set of approved mapping IDs, source release IDs, curated RIASEC profile ID, and SHA-256 snapshot hash are frozen at publication time (see Section 5 schema gap).
8. **How are expert decisions audited?** Every creation, submission, approval, publication, withdrawal, and supersede emits an immutable `okb_curation_audit_events` record.
9. **What happens when an approved mapping is withdrawn after publication?** Do **not** auto-mutate the published snapshot; emit an audit/review alert so curators either publish a revised career snapshot or explicitly `WITHDRAW` the publication.
10. **Does `V39` fully support the intended lifecycle?** **Mostly yes, with one snapshot-traceability gap** (Section 5).

---

## 4. Mapping Eligibility & Publication Validation Gates

- **Eligible inputs:** Only current **`APPROVED`** mappings (`PENDING_REVIEW`, `REJECTED`, `WITHDRAWN`, `SUPERSEDED` are strictly excluded) + current **`APPROVED`** `career_riasec_profiles` revision.
- **Hard failures (block approval/publish):** Zero eligible mappings; missing/unapproved RIASEC profile; duplicate contributing source occupation; missing reviewer/rationale; missing `derivation_method` or `source_riasec_refs_json` for composite profiles; conflicting active `PUBLISHED` row.
- **Warnings (logged, require reviewer acknowledgment):** Contributing mapping uses `LOW` confidence or `EXTENDED_ADJACENT` scope; source `domain_source` is ML-derived rather than survey-collected; composite weight sensitivity flips top dimension.

---

## 5. V39 Schema Assessment (Gap Identified — NO Migration Applied)

`okb_career_publications` lacks explicit columns for:
- `riasec_profile_id VARCHAR(64) NULL` (FK → `career_riasec_profiles(id)`)
- `snapshot_json LONGTEXT NULL` (frozen list of approved mapping IDs, release IDs, RIASEC refs, weights)
- `snapshot_sha256 CHAR(64) NULL` (deterministic integrity hash of frozen snapshot)
- `superseded_by_id VARCHAR(64) NULL` (FK → `okb_career_publications(id)`)

**Options (for owner decision before Stage E coding):**
- **Option A (Zero migration):** Store the frozen snapshot JSON + SHA-256 inside `okb_curation_audit_events.metadata_json` on the `PUBLISHED` event. Fully functional on `V39`, weaker SQL queryability.
- **Option B (Recommended minimal additive `V40`):** Add the 4 nullable columns above to `okb_career_publications` — fully backward-compatible, enables direct FK traceability and SQL snapshot verification.

---

## 6. Research References

- **Published:** O*NET Resource Center Content Model & `career_interest_types.csv` (`31.1`, CC BY 4.0); European Commission ESCO `v1.2.1` documentation (CC BY 4.0); AERA/APA/NCME *Standards for Educational and Psychological Testing*; ISO 10667 assessment delivery principles; Saaty AHP methodology (consistency ≠ validity).
- **Project-specific recommendations:** Dual-layer verbatim vs. curated RIASEC storage, explicit composite derivation with zero silent averaging, frozen publication snapshots, and strict separation of suitability vs. readiness.
