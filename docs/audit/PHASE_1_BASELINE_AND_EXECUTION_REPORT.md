# SkillPilot — Phase 1 Baseline and Execution Report (Checkpoint A)

Last updated: 2026-12-27
Status: **CHECKPOINT A COMPLETE — Awaiting Sign-Off Before Schema / Code Changes**

---

## 1. Repository & Git State

| Item | Observed Value |
|---|---|
| Repository root | `C:\Users\USER\Desktop\dump\skillpilot` |
| Active branch | `develop` |
| `HEAD` commit | `4c8b641` (`docs(mu2): add navigation, provenance, test environment, and Playwright E2E reports`) |
| Prior phase commits present | `64b6c9a` (`feature/major-update-1-platform-stability`), `4c8b641` (`feature/major-update-2-admin-data-e2e`), `56d6290` (`recovery/october-2026-integration`) |
| Working tree status | **Uncommitted Phase 0 documentation changes only** (preserved untouched) |
| Modified tracked files | `README.md`, `docs/DATABASE_RECOVERY.md`, `docs/README.md`, `docs/VALIDATION.md`, `docs/WORKING_BASELINE_V3.md` |
| Untracked Phase 0 files | `docs/architecture/ASSESSMENT_AND_MATCHING_ARCHITECTURE.md`, `docs/architecture/SYSTEM_ARCHITECTURE.md`, `docs/audit/AI_AND_INTEGRATION_READINESS.md`, `docs/audit/ALGORITHM_AND_BUSINESS_LOGIC_AUDIT.md`, `docs/audit/DATABASE_AND_QUESTION_BANK_AUDIT.md`, `docs/audit/PHASE_0_DISCOVERY_REPORT.md`, `docs/audit/PHASE_0_DOCUMENTATION_MIGRATION.md`, `docs/audit/PHASE_0_GAP_ANALYSIS.md`, `docs/audit/PHASE_1_IMPLEMENTATION_PLAN.md`, `docs/audit/SECURITY_BACKUP_AND_DEPLOYMENT_AUDIT.md`, `docs/audit/STUDENT_AND_ADMIN_UX_AUDIT.md`, `docs/data/` |

**Git safety confirmation:** No branch switch, reset, clean, deletion, commit, merge, or push was performed.

---

## 2. Documentation Inventory Discrepancy Reconciliation (100 vs 101)

| Scope | Count | Details |
|---|---:|---|
| `docs/**/*.md` | **100** | 6 in `docs/`, 2 `admin`, 6 `architecture`, 66 `archive/legacy_v2`, 14 `audit`, 1 `data`, 2 `setup`, 4 `testing` |
| Repository root `*.md` | **1** | `README.md` |
| **Total (`root + docs/`)** | **101** | **Reconciled:** the Phase 0 count of 101 included the repository root `README.md` alongside the 100 Markdown files under `docs/`. |

---

## 3. Existing Test Baseline (Prior MU2 / Phase 0 Verification on `4c8b641`)

- **Backend (`.\mvnw.cmd test`):** 255 run, 0 failures, 0 errors, 1 skipped (`TestGeminiSdkDirect`, opt-in live Gemini SDK test).
- **Frontend (`npm test`):** 44 passed, 0 failed (7 suites).
- **TypeScript (`npm run lint` / `tsc --noEmit`):** PASS.
- **Production build (`npm run build`):** PASS (initial JS bundle `249.23 kB` minified / `74.97 kB` gzip; lazy-loaded chunks).
- **Playwright E2E (`skillpilot_e2e`):** 7/7 historically passed in MU2 (`admin-journey`, `authorization`, `responsive`, `student-journey`). Not rerun in Checkpoint A (read-only baseline). Note: the student spec does **not** yet traverse assessment → matches → target → gap → roadmap → resource/task reload.

---

## 4. Schema, Dataset & Provider Baseline

- **Flyway schema version:** `V1–V33` (historical migrations must remain immutable).
- **Isolated E2E schema (`skillpilot_e2e`) aggregate counts** (from Phase 0 read-only audit; active `skillpilot` DB at Flyway `31` was **not** touched):
  - `12` active careers (`software-engineer`, `backend-developer`, `frontend-developer`, `data-analyst`, `data-scientist`, `data-engineer`, `machine-learning-engineer`, `cloud-devops-engineer`, `cybersecurity-analyst`, `ui-ux-designer`, `bi-analyst`, `ai-solutions-engineer`).
  - `38` active skills, `92` career-skill requirements.
  - `12` active single-choice questions, `48` options, `143` `question_skill_mappings` rows.
  - `17` `career_external_mappings` rows, `26` `market_observations` rows, `1` ingestion run.
- **Active vs. Retired Provider States (as of `V33`):**
  - `ONET`: `DATASET_NOT_IMPORTED` (TSV/CSV release parser + optional `/about/` live check implemented; real official 31.1 import not yet executed).
  - `DCS`: `DATASET_NOT_IMPORTED` (file parser exists; **deferred** for Phase 1 demonstration per product decision).
  - `BLS`: **`RETIRED`** in `V33`; `BlsMarketAdapter.java` was deleted in commit `6922356` (recoverable from git history at `b6d3b6b` as reference only — **must be rebuilt with a genuine tested importer and release-file pipeline before reactivation**).
  - `ESCO`, `ADZUNA`, `ILOSTAT`: **`RETIRED`** (remain retired).

---

## 5. Relevant Code Paths & Confirmed Phase 1 Findings

1. **Market Data Trust (`V26__career_market_intelligence.sql`, `MarketIntelligenceService.java`):**
   - `V26` seeds synthetic `DCS`, `BLS`, and `ADZUNA` `market_observations` (e.g. `mo-cld-1..9`, `mo-swe-1..9`, `mo-dsc-1..8`) and `ADZUNA` `market_skill_demands` (`msd-1..12`) with hardcoded values and `confidence='HIGH'`.
   - `MarketIntelligenceService.getCareerMarketProfile(...)` (lines 100–181):
     - Hardcodes `topEmployers` arrays (`Dialog Axiata`, `Sysco LABS`, `Virtusa`, `WSO2`, `MillenniumIT` for `LK`; `Oracle`, `Insight Global`, `Amazon`, `Microsoft`, `Google` for non-`LK`).
     - Defaults `demandLevel` to `"STABLE"` (`LK`) or `"RISING"` (non-`LK`) when no observation exists.
     - Unconditionally returns `confidence("HIGH")` whenever `observations` is non-empty.
     - Falls back silently from requested geography to `"GLOBAL"`.
   - **Action:** Do not edit `V26`. Add a forward-only migration to quarantine `V26` seed observations as `DEVELOPMENT_FIXTURE` and remove hardcoded employers, fallback demand defaults, and unconditional `HIGH` confidence.

2. **Duplicate / Unreviewed O*NET Crosswalks (`V26__career_market_intelligence.sql`, lines 229–246):**
   - `software-engineer` and `backend-developer` both map to `15-1252.00` (`HIGH`).
   - `cloud-devops-engineer` and `frontend-developer` both map to `15-1254.00` (`HIGH`).
   - `data-analyst` and `bi-analyst` both map to `15-2051.01` (`HIGH`).
   - **Action:** Add explicit demonstration-scope metadata for the 10 approved careers (retaining `ui-ux-designer` and `bi-analyst` untouched), add mapping rationale / review status, and stop representing shared/unreviewed codes as unambiguous `HIGH` confidence.

3. **Assessment & Orientation Mapping Split (`CareerEvidenceService.java`, `QuestionnaireService.java`):**
   - `CareerEvidenceService` (lines 48–118) maintains a static `OPTION_ORIENTATION_MAP` keyed by hardcoded `"opt-N-M"` IDs.
   - Admin-editable `question_skill_mappings` (`143` rows) are **not** consumed by `CareerMatchingEngineV5`.
   - `QuestionnaireService.saveUserAnswers(...)` (lines 60–116) validates that options exist and belong to the question, and rejects inactive questions, **but does not enforce `single` cardinality** (accepts multiple option IDs for a `single`-choice question).
   - **Action:** Make option-to-orientation mapping database-backed/versioned and enforce question-type cardinality in `QuestionnaireService`.

4. **Matching Engine (`CareerMatchingEngineV5.java`):**
   - Deterministic v5.0 with default weights: Skill `0.35`, Interest `0.20`, Orientation `0.15`, Experience `0.15`, Education `0.15`, configurable via `MatchingConfigGovernanceService`.
   - Thresholds: Strong `≥ 80`, Good `≥ 65`, Possible `≥ 50`. Confidence is evidence coverage, not probability.
   - **Action:** Keep V5 weights unchanged; add 10-career synthetic benchmark tests covering determinism, bounds, renormalization, null vs. zero, and confidence semantics.

5. **AI Context Fallbacks (`AiContextBuilder.java`):**
   - Lines 82–98 fabricate a `fitScore(50)`, `fitLabel("MODERATE_FIT")`, and all dimension scores `50` when no match is found.
   - Lines 154–166 fabricate `requiredLevel(3)`, `currentLevel(0)`, `priority(1)` when no skill gaps are found.
   - Lines 208–221 fabricate a placeholder roadmap context when no roadmap exists.
   - Gemini remains disabled by default (`GEMINI_ENABLED=false`).
   - **Action:** Return explicit unavailable / insufficient-evidence states instead of fabricated numeric defaults.

6. **Existing Safety Infrastructure to Reuse:**
   - `FlywayMigrationSafetyConfiguration.java` (read-only preflight, `GET /api/admin/operations/database-safety`).
   - `DatabaseBackupService.java` (native `mysqldump` ZIP backup + isolated `RESTORE_VERIFIED` check).
   - `SafeTestEnvironmentGuard.java` (blocks `skillpilot`, `skillpilot_dev`, unlisted schemas).
   - `OnetIngestionAdapter.java`, `CareerIngestionPipelineService.java`, `MarketSourceHealthService.java`.
   - `AdminShell.tsx` (4-group collapsible navigation with deep-links).

---

## 6. Confirmed Outstanding Risks

| Risk | Severity | Impact |
|---|---|---|
| Synthetic `V26` rows presented with `HIGH` confidence & real source names | HIGH | Misleads students/evaluators into treating seed numbers as official data |
| Hardcoded `topEmployers` & default `RISING`/`STABLE` demand | HIGH | Fabricated market facts when observations are absent |
| Shared O*NET codes across distinct careers without rationale | HIGH | False certainty in career crosswalks |
| Static `opt-N-M` orientation map disconnected from DB `question_skill_mappings` | HIGH | Admin question edits do not affect matching; `single` cardinality unenforced |
| `AiContextBuilder` hardcoded `50` / `3` / `0` fallback contexts | MEDIUM | AI explanations can describe invented numbers |
| Student E2E test skips assessment → matches → target → gap → roadmap | MEDIUM | Core student demo journey lacks automated browser verification |
| BLS adapter deleted in `6922356` | MEDIUM | Requires genuine release-file importer + validation before reactivating BLS |

---

## 7. Proposed Phase 1 Implementation Sequence (After Checkpoint A Approval)

1. **Checkpoint B — Data Trust Foundation:**
   - Forward-only migration (`V34__...`) adding explicit demonstration-scope flag on `careers` (10 approved careers active for demo; `ui-ux-designer` & `bi-analyst` retained outside demo scope), provenance/classification column to quarantine `V26` synthetic observations as `DEVELOPMENT_FIXTURE`, and review status/rationale on `career_external_mappings`.
   - Remove hardcoded `topEmployers`, fallback `demandLevel`, and unconditional `HIGH` confidence in `MarketIntelligenceService`.
   - Rebuild genuine **BLS** release-file importer (OEWS + Employment Projections, US-only geography, SHA-256, preview → stage → review → publish, provenance, crosswalk) and reactivate BLS only after tests pass; keep **DCS deferred** and **ESCO/Adzuna/ILOSTAT retired**.
   - Strengthen **O*NET** release import validation and crosswalk review.
2. **Checkpoint C — Assessment & Matching Integrity:**
   - Forward-only migration / DB-backed option-to-orientation mapping replacing static `OPTION_ORIENTATION_MAP` in `CareerEvidenceService`.
   - Enforce `single` cardinality and option-active checks in `QuestionnaireService`.
   - Add 10-career deterministic benchmark tests for `CareerMatchingEngineV5`.
3. **Checkpoint D — Student, Admin, Roadmap & AI Experience:**
   - Update `MarketSnapshot.tsx` and student UI for honest US reference market / unavailable states.
   - Replace fabricated numeric fallbacks in `AiContextBuilder`.
   - Validate `SkillGapService`, `RoadmapGenerationEngine`, and learning resource links.
   - Update admin workspaces for 10-career scope, O*NET crosswalk review, BLS import/source health, and question mapping review.
4. **Checkpoint E — End-to-End Verification & Final Report:**
   - Expand Playwright specs for full student & admin journeys on `skillpilot_e2e`.
   - Run full backend/frontend test suites, `tsc --noEmit`, `vite build`, migration checks, isolated backup/restore drill, and Playwright suite.
   - Produce `docs/audit/PHASE_1_COMPLETION_REPORT.md` and present proposed commit boundaries (no automatic commit or push).
