# SkillPilot — Phase 2, Stage D Implementation Plan (Mapping & Crosswalk Engine)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (HEAD: `2d9f4e6`)  
**Status:** Design plan ONLY — **implementation NOT yet authorized.**  
**Companion Report:** [PHASE_2_STAGE_D_RESEARCH_REPORT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_2_STAGE_D_RESEARCH_REPORT.md)

---

## 1. Scope & Strict Boundaries

**In scope (when authorized):**
- Deterministic, explainable candidate generation (no ML, embeddings, or external APIs) over imported `okb_source_occupations` / `okb_source_concepts`.
- Revisioned mapping lifecycle service (`okb_occupation_mappings`, `okb_skill_mappings`) with full `okb_curation_audit_events` logging.
- Idempotent one-time legacy backfill of the `17` eligible `ONET 31.1` rows from `career_external_mappings` as `PENDING_REVIEW`.
- H2 + real MySQL 8 integration/concurrency/rollback tests.

**Out of scope:**
- Changes to `V37–V39` migrations (existing schema supports everything cleanly).
- Career publication lifecycle & curated RIASEC profiles (Stage E).
- Admin REST APIs / UI (Stage F).
- V5 matching engine, student assessment, roadmap, or `MarketIntelligenceService` BLS crosswalks.
- Auto-approval of any mapping.

---

## 2. Mapping Lifecycle (Strict `V39` Parity)

Allowed `OkbEnums.ReviewStatus` transitions:
- **Creation:** Candidate generator or legacy backfill creates `revision_number = 1`, `is_current = TRUE`, `review_status = 'PENDING_REVIEW'`. Never creates `APPROVED` directly.
- **`PENDING_REVIEW → APPROVED`:** Requires non-empty `reviewed_by`, `reviewed_at`, `rationale`, `mapping_type`, and `confidence`. Protected by `SELECT ... FOR UPDATE` on parent `career`/`skill` + `UNIQUE(active_approved_key)`.
- **`PENDING_REVIEW → REJECTED`:** Requires reviewer & rationale; row retained permanently (`is_current = TRUE`).
- **`APPROVED → SUPERSEDED`:** Triggered only when creating a new `revision_number = N + 1` for the same `mapping_key`: old row updated to `is_current = FALSE`, `review_status = 'SUPERSEDED'`, `superseded_by_id = newRow.id`; new row created as `PENDING_REVIEW` (or `APPROVED` via explicit reviewer action) inside one `@Transactional` unit.
- **`APPROVED → WITHDRAWN`:** Explicit revocation with rationale; row retained as audit history (`active_approved_key` becomes `NULL`).
- **Every state change** appends one immutable `okb_curation_audit_events` record.

---

## 3. Proposed Stage D Services (`com.skillpilot.service.okb`)

| Component | Responsibility | False-Match Prevention |
|---|---|---|
| `OkbCandidateGenerationService` | Retrieves ICT-scoped `okb_source_occupations` (token-boundary normalized title + `alt_labels` match, optional description/skill overlap as supporting evidence) and emits ranked candidate DTOs **without auto-saving approvals**. | Word-boundary tokenization (prevents `"ui"` → `telecommunications`), stopword filtering, explicit `ISCO 25*/35*/133*` (plus configurable adjacent codes) filter, residual catch-all exclusion (`15-1299.00`, `15-2099.00`). |
| `OkbMappingCurationService` | Creates `PENDING_REVIEW` candidates, approves/rejects/withdraws revisions, creates superseding `revision_number + 1` entries transactionally, and writes `okb_curation_audit_events`. | Pessimistic lock (`FOR UPDATE`) + MySQL 8 `uq_okb_omap_active_approved` generated-column uniqueness guard; mandatory reviewer & rationale on terminal transitions. |
| `OkbLegacyMappingBackfillService` | One-time idempotent backfill of the `17` eligible `ONET 31.1` rows from `career_external_mappings` (`mapping_key = 'legacy:' + id`, `review_status = 'PENDING_REVIEW'`, `legacy_mapping_id` set). Supports `dryRun = true`. | Explicitly excludes `5` retired `ESCO` stub URIs, `2` `SUPERSEDED_INCORRECT_CODE` `ONET` rows, and `16` `BLS NEM-2025` rows; zero writes to `career_external_mappings`. |

---

## 4. Implementation Sequence

1. **D.1 — Legacy Backfill Service:** `OkbLegacyMappingBackfillService` + dry-run report verifying exactly `17` eligible / `23` excluded + idempotency test (`0` rows on 2nd run).
2. **D.2 — Mapping Revision & Audit Service:** `OkbMappingCurationService` implementing the full `V39` lifecycle, transactional superseding, `FOR UPDATE` locking, and audit event emission.
3. **D.3 — Deterministic Candidate Generator:** `OkbCandidateGenerationService` with word-boundary normalization, taxonomy filtering, and explainable lexical evidence payload (returns suggestions for human review — never auto-approves).
4. **D.4 — Test & Verification Gate:**
   - **Unit/H2 tests:** Token-boundary false-positive guard (`ui-ux-designer` vs. `telecommunications manager`), revision supersede chain, mandatory rationale enforcement, audit event creation, backfill dry-run & idempotency (`17` eligible / `23` excluded).
   - **Real MySQL 8 integration tests (disposable `skillpilot_test`):** Concurrent approval race for the same `mapping_key` (only 1 succeeds), generated-column `active_approved_key` uniqueness, rollback on mid-supersede failure, full `career_external_mappings` immutability (`40` rows unchanged).
   - **Full backend regression suite:** Must pass with `0` failures and `0` errors.

---

## 5. Acceptance Criteria & Rollback

- **Acceptance:** `17` legacy `ONET 31.1` rows backfilled cleanly as `PENDING_REVIEW` (`0` auto-approved, `0` on 2nd run); `40` `career_external_mappings` rows untouched; superseding preserves full revision history; concurrent duplicate approval rejected on MySQL 8; every state change audited; full Maven regression green.
- **Rollback:** All Stage D writes live exclusively inside `okb_occupation_mappings`, `okb_skill_mappings`, and `okb_curation_audit_events`. No existing `careers`, `skills`, `career_external_mappings`, V5, or student tables are modified. Erroneous approvals are corrected via `WITHDRAWN` / `SUPERSEDED` revisions — never hard-deleted.
