# SkillPilot — Phase 2, Stage E Implementation Plan (Publication & Curated RIASEC)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (HEAD: `9b03b99`)  
**Status:** Design plan ONLY — **implementation NOT yet authorized.**  
**Companion Report:** [PHASE_2_STAGE_E_RESEARCH_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_E_RESEARCH_REPORT.md)

---

## 1. Scope & Strict Boundaries

**In scope (when authorized):**
- Curated career RIASEC profile service (`career_riasec_profiles`: `DIRECT_SOURCE`, `SINGLE_PRIMARY_DESIGNATED`, `EXPERT_CURATED_COMPOSITE`) with mandatory provenance and zero silent averaging.
- Career publication lifecycle service (`okb_career_publications`: `DRAFT → PENDING_REVIEW → APPROVED → PUBLISHED → WITHDRAWN / SUPERSEDED`).
- Hard publication validation gates (approved mappings only, approved RIASEC profile, duplicate/conflict checks, deterministic frozen snapshot + SHA-256).
- Read-only published-knowledge contract for future matching engines (no draft/pending/withdrawn/superseded leaks).
- H2 + real MySQL 8 integration, concurrency, rollback, and regression tests.

**Out of scope:**
- Admin REST APIs / frontend UI (Stage F).
- V5 matching engine changes or student assessment redesign.
- Roadmap redesign or `MarketIntelligenceService` BLS changes.
- Automatic publication of any existing or imported career.

---

## 2. Publication Lifecycle Transitions (`V39`)

| From | To | Requirements & Guards |
|---|---|---|
| *(new)* | `DRAFT` | Valid `career_id`, `actor_id`, `rationale`; `revision_number = max + 1`, `is_current_published = FALSE`. |
| `DRAFT` | `PENDING_REVIEW` | Passes hard validation checks (≥ 1 `APPROVED` mapping, valid `APPROVED` RIASEC profile, no duplicate source occupations). |
| `PENDING_REVIEW` | `APPROVED` | Non-blank reviewer `actor_id` + `rationale`; re-validates inputs under `PESSIMISTIC_WRITE` lock on `Career`. |
| `APPROVED` | `PUBLISHED` | Atomically freezes snapshot JSON + SHA-256; supersedes any prior `PUBLISHED` row (`SUPERSEDED`, `is_current_published = FALSE`); sets new row `PUBLISHED` + `is_current_published = TRUE` + `published_at`. Enforced by `UNIQUE(active_published_career)`. |
| `PUBLISHED` | `WITHDRAWN` | Non-blank `actor_id` + `rationale`; sets `is_current_published = FALSE`, `withdrawn_at = now` (`active_published_career` becomes `NULL`). |
| `PUBLISHED` | `SUPERSEDED` | Triggered only when a newer `APPROVED` revision transitions to `PUBLISHED` inside the same transaction. |

- Approved/published revisions are **immutable** — edits always create a new `DRAFT` revision (`revision_number + 1`).
- Every transition writes an immutable `okb_curation_audit_events` record.

---

## 3. Proposed Stage E Services (`com.skillpilot.service.okb`)

1. **`OkbRiasecCurationService`**
   - Creates `PENDING_REVIEW` `career_riasec_profiles` revisions using verbatim `okb_source_riasec_profiles` references (zero silent averaging for composite roles).
   - For `EXPERT_CURATED_COMPOSITE`, validates explicit contributing source IDs, weights summing to `1.00`, and non-blank `curator_rationale` (optional weighted sum computed deterministically from documented weights and recorded alongside raw source vectors in `source_riasec_refs_json`).
   - Enforces `approve` / `reject` / `withdraw` / `revise` with `lockCareer` + `entityManager.refresh(..., LockModeType.PESSIMISTIC_WRITE)` and `UNIQUE(active_approved_career)`.
2. **`OkbCareerPublicationService`**
   - Manages `DRAFT → PENDING_REVIEW → APPROVED → PUBLISHED → WITHDRAWN / SUPERSEDED`.
   - Builds deterministic frozen publication snapshot JSON (`career_id`, `approved_mapping_ids`, `source_release_ids`, `riasec_profile_id`, `derivation_method`, `snapshot_sha256`).
   - **Snapshot storage decision required from owner:** Option A (zero migration — store in `okb_curation_audit_events.metadata_json`) vs. Option B (minimal additive `V40` adding `riasec_profile_id`, `snapshot_json`, `snapshot_sha256`, `superseded_by_id` to `okb_career_publications`).
3. **`OkbPublishedKnowledgeQueryService` (Read-Only Future Matching Contract)**
   - Returns **only** `is_current_published = TRUE AND publication_status = 'PUBLISHED'` career snapshots alongside their approved mappings and approved RIASEC profile.
   - Guarantees zero leakage of `DRAFT`, `PENDING_REVIEW`, `WITHDRAWN`, `SUPERSEDED`, or unapproved mappings.

---

## 4. Implementation Sequence

1. **E.0 — Owner decision:** Confirm Option A (zero migration on `V39`) vs. Option B (additive `V40` snapshot columns).
2. **E.1 — `OkbRiasecCurationService`:** Derivation validation (`DIRECT_SOURCE`, `SINGLE_PRIMARY_DESIGNATED`, `EXPERT_CURATED_COMPOSITE`), lifecycle, locking, audit trail.
3. **E.2 — `OkbCareerPublicationService`:** Eligibility gates, snapshot freezing, atomic supersede/publish/withdraw, locking, audit trail.
4. **E.3 — `OkbPublishedKnowledgeQueryService`:** Read-only published-only contract for future matching engine (no V5 modifications).
5. **E.4 — Verification Gate:**
   - **H2 tests:** All lifecycle transitions & rejections, composite weight validation (rejects silent averaging / weights ≠ `1.00`), hard gate blocking unapproved mappings, snapshot determinism, read-only query isolation, rollback on failed publish.
   - **Real MySQL 8 tests (disposable `skillpilot_test`):** 2-thread concurrent `PUBLISHED` race (`successes=1, failures=1`), `active_published_career` & `active_approved_career` uniqueness, atomic supersede leaving prior revision `SUPERSEDED`/`NULL`.
   - **Full backend Maven regression suite:** `0` failures, `0` errors.

---

## 5. Acceptance Criteria & Rollback

- **Acceptance:** Only `PUBLISHED` careers with approved mappings & approved RIASEC profiles are returned by `OkbPublishedKnowledgeQueryService`; zero silent composite averaging; concurrent publish & RIASEC approval races serialized cleanly on MySQL 8; snapshots deterministically reproducible; full regression green; V5 untouched.
- **Rollback:** Bad publications are corrected via `WITHDRAWN` or a superseding revision — never hard-deleted. Zero impact on existing student APIs, `careers`, `skills`, `career_external_mappings`, or V5.
