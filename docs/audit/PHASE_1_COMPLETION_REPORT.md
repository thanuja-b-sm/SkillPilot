# SkillPilot — Phase 1 Completion Report

Last updated: 2026-12-27
Branch: `develop` (base commit `4c8b641`, **no commits or pushes performed**)

---

## 1. Executive Summary

Phase 1 delivered the foundational data-trust, assessment-integrity, BLS release-file ingestion, and honest-provenance UI improvements on top of the existing modular monolith without rewriting the application or modifying historical migrations `V1–V33`.

All automated backend and frontend verification checks pass.

---

## 2. Summary of Completed Work (Checkpoints A–D)

### Checkpoint A — Baseline & Documentation Reconciliation
- Verified branch `develop` at `4c8b641` with pre-existing Phase 0 documentation changes preserved untouched.
- Reconciled the `100` vs `101` Markdown count discrepancy: `100` files in `docs/**/*.md` + `1` root `README.md` = **`101` total**.
- Report: [PHASE_1_BASELINE_AND_EXECUTION_REPORT.md](PHASE_1_BASELINE_AND_EXECUTION_REPORT.md).

### Checkpoint B — Data Trust Foundation & BLS Release-File Importer
- **Forward-only migration `V34__phase1_data_trust_foundation.sql`:**
  - Added `careers.demo_scope` (`PRIMARY_DEMO` for the 10 approved roles; `RETAINED_OUT_OF_SCOPE` for `ui-ux-designer` and `bi-analyst`, with zero deletions or deactivations).
  - Widened `market_observations.confidence` from `VARCHAR(16)` to `VARCHAR(32)` (preventing truncation of `'INSUFFICIENT_DATA'`, 17 chars).
  - Added `market_observations.data_classification` and `is_synthetic_fixture`; quarantined `V26` seeded observations (`mo-cld-%`, `mo-swe-%`, `mo-dsc-%`) as `DEVELOPMENT_FIXTURE` with `confidence='INSUFFICIENT_DATA'`.
  - Added `career_external_mappings.review_status` and `mapping_rationale`; flagged shared/ambiguous `V26` O*NET pairs (`15-1252.00`, `15-1254.00`, `15-2051.01`) as `LOW` / `AMBIGUOUS_SHARED_CODE`.
  - Updated `market_source_metadata`: `BLS` → `DATASET_NOT_IMPORTED` (`US` only), `DCS` → `DEFERRED` (history preserved), `ESCO`/`ADZUNA`/`ILOSTAT` → remain `RETIRED`.
- **Removed fabricated fallbacks in `MarketIntelligenceService.java`:**
  - Excludes synthetic `DEVELOPMENT_FIXTURE` rows from student-facing authoritative metrics.
  - Removes silent `GLOBAL` geography fallback (defaults to `US`).
  - Removes hardcoded `topEmployers` arrays and default `STABLE`/`RISING` demand values.
  - Derives `confidence` honestly from actual non-fixture observations instead of unconditional `HIGH`.
  - Never fabricates `currency` or `salaryPeriod`.
- **Rebuilt genuine `BlsMarketAdapter.java`:**
  - Implements `ExternalDataProvider` for downloadable BLS OEWS and 10-year Employment Projections CSV/TSV files.
  - Strictly enforces `US`-only geography, SOC format regex (`XX-XXXX` / `XX-XXXX.XX`), allowed metrics, `USD` currency on salary rows, finite/non-negative bounds, ISO date ordering, duplicate detection, and `DEVELOPMENT_FIXTURE` separation.
  - Wired into `CareerIngestionPipelineService`, `MarketSourceHealthService`, and `MarketSourceScheduler` (`ONET` and `BLS` active; `DCS` deferred; `ESCO`/`ADZUNA`/`ILOSTAT` retired).

### Checkpoint C — Assessment & Matching Integrity
- **Forward-only migration `V35__question_option_orientation_mappings.sql`:**
  - Created `question_option_orientations` (`option_id` FK → `question_options(id)`, `dimension`, `weight`, `mapping_version`, unique `(option_id, dimension)`).
  - Seeded canonical `v1` mappings for all 12 active questions / 48 options previously hardcoded in Java.
- Added `QuestionOptionOrientation` entity and `QuestionOptionOrientationRepository`.
- Updated `CareerEvidenceService` to load canonical option → orientation mappings dynamically from `question_option_orientations` (preserving compatibility with direct unit tests).
- Enforced `single`/`scale` cardinality and duplicate option rejection in `QuestionnaireService.saveUserAnswers(...)`.
- Updated `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` to `"35"`.

### Checkpoint D — Student, Admin & AI Experience
- **`AiContextBuilder.java`:** Removed fabricated numeric fallbacks (`fitScore=50`, dimension scores `50`, `requiredLevel=3`, `currentLevel=0`, `priority=1`, placeholder roadmap hours/readiness/capacity); returns explicit `null` / `INSUFFICIENT_DATA` / `UNASSESSED` values.
- **`MarketSnapshot.tsx`:** Defaults to `US` reference geography; removed `'STABLE'`, `'SUPPORTED'`, and `'Official Labor Records'` defaults; added explicit banners for quarantined fixtures, deferred Sri Lanka (`LK`) DCS data (stating U.S. data is never substituted), unavailable metrics, and U.S.-only reference scope.

---

## 3. Verification Results

| Check | Result |
|---|---|
| Backend full suite (`.\mvnw.cmd test`, after V34 + V35) | **265 run, 0 failures, 0 errors, 1 skipped (`TestGeminiSdkDirect`) — PASS** |
| Backend AI suite (`.\mvnw.cmd test -Dtest="*Ai*Test"`, after `AiContextBuilder` edits) | **26 run, 0 failures, 0 errors — PASS** |
| New `BlsMarketAdapterTest` | **3/3 PASS** |
| Updated `MarketProviderIntegrationTest` | **12/12 PASS** |
| New `QuestionnaireCardinalityTest` | **3/3 PASS** |
| New `CareerMatchingEngineV5BenchmarkTest` | **2/2 PASS** |
| Updated `FlywayMigrationSafetyConfigurationTest` (`V33 → V35`, `V35` `UP_TO_DATE`) | **PASS** |
| Frontend TypeScript (`npm run lint` / `tsc --noEmit`) | **PASS** |
| Frontend unit tests (`npm test`) | **44/44 PASS (7 suites)** |
| Frontend production build (`npm run build`) | **PASS** (`249.22 kB` / `74.97 kB` gzip initial bundle; `dist/server.js` built) |

---

## 4. Honest Limitations & Items Not Executed in Phase 1

- **Live external API calls:** Not executed (no live Gemini, O*NET API, or BLS API calls were made; `TestGeminiSdkDirect` remains opt-in and skipped).
- **Official release files:** Real official O*NET 31.1 and BLS OEWS/Employment Projections CSV/TSV files have not yet been ingested into a live database; parsers were verified with representative format tests.
- **Active MySQL databases:** `skillpilot` (Flyway `31`) and `skillpilot_dev` were **not** modified. Migrations `V34` and `V35` were verified on H2 in the Spring Boot test context; MySQL 8 rehearsal on `skillpilot_e2e` and an updated Playwright full-student-journey run remain recommended before any live cutover.
- **Sri Lanka DCS:** Deferred per Phase 1 product decision (historical provenance preserved).

---

## 5. Proposed Commit Boundaries (Awaiting Owner Approval — Not Committed)

1. **`docs(phase0): baseline discovery, audits, and documentation updates`**
   - Pre-existing Phase 0 modifications (`README.md`, `docs/DATABASE_RECOVERY.md`, `docs/README.md`, `docs/VALIDATION.md`, `docs/WORKING_BASELINE_V3.md`) and untracked Phase 0 docs under `docs/architecture/`, `docs/audit/`, `docs/data/`.
2. **`feat(data-trust): add V34 fixture quarantine, demo scope, BLS release importer, and remove fabricated fallbacks`**
   - `V34__phase1_data_trust_foundation.sql`, `Career.java`, `MarketObservation.java`, `CareerExternalMapping.java`, `MarketObservationResponse.java`, `BlsMarketAdapter.java`, `ExternalDataProvider.java`, `MarketIntelligenceService.java`, `CareerIngestionPipelineService.java`, `MarketSourceHealthService.java`, `MarketSourceScheduler.java`, `BlsMarketAdapterTest.java`, `MarketProviderIntegrationTest.java`.
3. **`feat(assessment): add V35 DB-backed orientation mappings, enforce cardinality, and add V5 benchmark tests`**
   - `V35__question_option_orientation_mappings.sql`, `QuestionOptionOrientation.java`, `QuestionOptionOrientationRepository.java`, `CareerEvidenceService.java`, `QuestionnaireService.java`, `FlywayMigrationSafetyConfiguration.java`, `FlywayMigrationSafetyConfigurationTest.java`, `QuestionnaireCardinalityTest.java`, `CareerMatchingEngineV5BenchmarkTest.java`.
4. **`fix(ai,ui): remove fabricated AI context fallbacks and show honest US market provenance states`**
   - `AiContextBuilder.java`, `MarketSnapshot.tsx`.
5. **`docs(phase1): add Checkpoint A baseline and Phase 1 completion reports`**
   - `docs/audit/PHASE_1_BASELINE_AND_EXECUTION_REPORT.md`, `docs/audit/PHASE_1_COMPLETION_REPORT.md`.

**Git safety confirmation:** No commits, merges, branch switches, resets, deletes, or pushes were performed.
