# SkillPilot — Phase 4 Implementation Plan

**Status:** PROPOSED plan (Stage 4.0 design only — implementation NOT authorized yet)  
**Baseline:** Phase 3 at `4023af4` (`V1–V43`)  
**Target Schema:** `V1–V45` (additive only; `V1–V43` untouched)

---

## 1. Staged Implementation Sequence

### Stage 4.A — Database Foundation & Versioned Configuration
- Additive Flyway migrations `V44__phase4_scoring_config_and_career_work_values.sql` and `V45__phase4_guidance_evaluations.sql`.
- Seed default active configuration `phase4-v1.0` (`riasec=0.55`, `work_values=0.20`, `academic=0.25`, `essential_multiplier=1.50`).
- Update `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` from `"43"` → `"45"` and update `FlywayMigrationSafetyConfigurationTest`.
- Add JPA entities & repositories under `com.skillpilot.entity.guidance` and `com.skillpilot.repository.guidance`.
- **Exit gate:** Clean H2 migration + MySQL `V43 → V45` upgrade test + `Hibernate ddl-auto=validate`.

### Stage 4.B — Independent Deterministic Scoring Engines
- Pure, stateless, side-effect-free engines under `com.skillpilot.service.guidance`:
  - `CareerSuitabilityEngine` (`suitability-v1`): RIASEC salience-weighted MAE (provisional `riasec_weight_floor=20`, provisional `elevation_warning_spread_threshold=10.0`, `1–7`→`0–100` normalization with `sourceScale` metadata), Work Values similarity, versioned curated alias Academic Alignment (`academic-aliases-v1.0`, `AMBIGUOUS_FIELD` & `UNRELATED_FIELD` = `NULL`, no degree bonus), dynamic renormalization, coverage, confidence, structured explanations.
  - `CareerReadinessEngine` (`readiness-v1`): verification- and source-independent per-skill evidence selection (`evidenceDate DESC NULLS LAST`, `proficiencyLevel DESC`, `id ASC`, `hasMultipleHistoricalProficiencyLevels` flag), weighted fulfillment (`readinessScore` + `conservativeFulfillmentScore`), dual verification summaries (`selectedVerificationStatus` + independently overlapping `anyVerifiedScoredAssessedCount` / `anyVerifiedArtifactAssessedCount`), `UNAVAILABLE_NO_REQUIREMENTS` and `verificationRatePct = NULL` handling, strict top-to-bottom band precedence (`READY` requires `conservative ≥ 85`, all essentials met, `coverage ≥ 80%`), met skills, prioritized gaps.
  - `Phase4GuidanceEvaluationService`: orchestrates read-only `Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)`, acquires `PESSIMISTIC_WRITE` lock on `users`, flushes prior `is_current=false` rows before inserting new `is_current=true` row (enforced by `uq_p4_eval_active`), persists immutable `input_snapshot_json` + `input_snapshot_sha256` alongside `academic_alias_version`, career-reference versions, and `career_requirements_snapshot_sha256`.
- **Exit gate:** Exhaustive pure unit tests covering every worked example and edge case in `PHASE_4_VALIDATION_STRATEGY.md`.

### Stage 4.C — REST APIs, DTOs & RBAC
- Explicit DTOs under `com.skillpilot.dto.guidance` (zero raw entities; zero blended score field).
- `GuidanceV2Controller` (`/api/v2/guidance/**`) — student ownership enforced from `@AuthenticationPrincipal`.
- `AdminGuidanceController` (`/api/admin/guidance/**`) — `@PreAuthorize("hasRole('ADMIN')")` for config versioning and optional work-value curation.
- **Exit gate:** MockMvc H2 integration tests verifying `401/403/200`, ownership isolation, `@Transactional` DTO mapping safety, independent sorting, historical preservation, and zero writes to Phase 3 or legacy tables.

### Stage 4.D — Frontend Independent Comparison UI (`/guidance`)
- New feature module `frontend/src/features/guidance-v2/`:
  - Typed API client & helpers (strictly distinguishing `Unassessed` from `0`).
  - Dual-axis Career Comparison table & scatter plot (**Suitability** vs. **Readiness** — never merged into one bar or single score!).
  - Career Detail Drawer showing independent Suitability breakdown, independent Readiness breakdown, verification summary, met skills, and prioritized gaps.
  - Sort toggle (`Suitability` | `Readiness` | `Full Fulfillment` | `Title`).
  - Clear exploratory disclaimer badge.
  - Minimal Admin Config Inspector tab inside Admin Control Center.
- Wire `/guidance` route cleanly without modifying legacy `CareerResultsPage.tsx`.
- **Exit gate:** `npm run lint`, `npm test` (including new `guidanceV2.test.ts`), and `npm run build` green.

### Stage 4.E — Cross-Stack Verification, MySQL Upgrade & Closure
- Full backend Maven regression (`.\mvnw.cmd -B test`).
- Opt-in MySQL `8.0.42` `V43 → V45` upgrade test on disposable `skillpilot_test` (dropped afterward).
- Python pipeline regression (`17/17`).
- Full Playwright E2E suite including new `frontend/e2e/phase4-guidance.spec.ts` on isolated `skillpilot_e2e` (`V45`), ports `3002`/`8081`.
- Write `docs/audit/PHASE_4_CLOSURE_REPORT.md` and stop for owner review.

---

## 2. Unresolved Product Decisions Requiring Owner Approval Before Stage 4.A

1. **Career RIASEC profile coverage:** Which careers will receive curated/approved `career_riasec_profiles` first (all 12 existing careers, or the expanded ICT catalogue)? Are O*NET `1–7` scores approved for direct normalized seeding as `PENDING_REVIEW`?
2. **Career work-value profiles:** Should Stage 4.A create `career_work_value_profiles` immediately (empty/optional initially), or defer work-value career profiles until a later curation milestone?
3. **Readiness `essentialMultiplier`:** Confirm proposed default **`1.50`** vs. V5's `1.25`.
4. **Default sort order on `/guidance`:** Confirm `sortBy=suitability` vs. `sortBy=readiness` vs. alphabetical (`title`).
5. **Dual-axis chart vs. table:** Confirm whether a 2×2 quadrant scatter plot (High Suitability / High Readiness, High Suitability / Developing Readiness, etc.) is desired in Stage 4.D alongside the comparison table.
6. **Student-facing `conservativeFulfillmentScore` label:** Confirm clear UX wording so students understand the difference between *"Demonstrated on Assessed Skills"* (`readinessScore`) and *"Overall Requirement Fulfillment"* (`conservativeFulfillmentScore`).

---

## 3. Risks & Mitigations

| Risk | Mitigation |
| --- | --- |
| Students confuse Suitability with Readiness | Separate columns/cards/charts, distinct color palettes, no blended score, explicit tooltips & definitions |
| Sparse career RIASEC profiles cause `NULL` suitability | Clearly display `"Career profile pending curation"` rather than imputing `0` or `50` |
| Unassessed skills inflate perceived readiness | Display both `readinessScore` (assessed) and `conservativeFulfillmentScore` (all reqs) plus `skillCoveragePct` |
| Scale mismatch (`1–7` O*NET vs. `0–100` student) | Explicit `sourceScale` enum/metadata in normalization logic; unit test verifying both scales |
| Accidental writes to V5 or Phase 3 | Strict read-only injection of `Phase3StudentProfileQueryService` and separate `phase4_*` tables |
| `LazyInitializationException` in new controllers | Enforce `@Transactional` / `@Transactional(readOnly = true)` on every controller/service DTO boundary (lesson learned from Phase 3) |
