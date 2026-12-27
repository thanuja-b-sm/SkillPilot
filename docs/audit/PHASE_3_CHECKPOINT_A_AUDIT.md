# SkillPilot — Phase 3 Checkpoint A: Architecture & Data Audit

Last updated: 2026-12-27
Branch: `develop` | HEAD: `751ba5a` | Schema: Flyway `V35` | Status: **CHECKPOINT A COMPLETE (READ-ONLY) — Awaiting Approval Before Checkpoint B**

---

## 1. Critical Investigation Solved: Active `skillpilot` vs. `skillpilot_e2e` Discrepancy

The Admin Data Ingestion screenshot is **not a UI bug** — it accurately reflects the **active `skillpilot` database**, which is separate from the isolated `skillpilot_e2e` database used during Phase 2 verification.

| Metric | Active `skillpilot` (Screenshot) | Isolated `skillpilot_e2e` (Phase 2 QA) |
|---|---:|---:|
| Flyway schema version | `35` | `35` |
| `ONET` status / release | `DATASET_NOT_IMPORTED` / `31.1` *(old runs: `31.0 (August 2026)`)* | `IMPORTED` / `31.1` |
| `data_ingestion_runs` (`ONET`) | **3 duplicate runs × `1,075` rows = `3,225`** (`31.0`) | `1` real run (`12` rows, `31.1`) + `2` E2E fixture runs |
| `staged_career_records` (`ONET`) | **`3,224` `PENDING_REVIEW` + `1` `APPROVED` = `3,225`** | `14` `PENDING_REVIEW` |
| `BLS` status / release | **`DATASET_NOT_IMPORTED`** | **`IMPORTED`** (`EP-2025-2035`) |
| `OFFICIAL_RELEASE` `market_observations` | **`0`** | **`96`** (`BLS`: `64` OEWS + `32` Projections) |
| `DEVELOPMENT_FIXTURE` `market_observations` | `26` (`ADZUNA=2`, `BLS=9`, `DCS=15`) | `26` (`ADZUNA=2`, `BLS=9`, `DCS=15`) |

**Root cause:**
1. Three duplicate October 2026 bulk runs of `O*NET 31.0 (August 2026)` created `3,225` staged records (`3,224` still pending, `1` approved) in active `skillpilot`.
2. Phase 2's genuine **O*NET 31.1** and **BLS May 2025 / 2025–2035** CSVs were intentionally imported **only** into isolated `skillpilot_e2e` so active `skillpilot` was never mutated without explicit approval.
3. No active database was modified during this audit.

---

## 2. Authoritative Sources of Truth & Dependency Map

```text
Occupations / Crosswalks : careers + career_external_mappings + career_aliases
  └── Consumed by: CareerDiscoveryService, CareerEvidenceService, MarketIntelligenceService, Admin CareerWorkspace
Labour-Market Data       : market_observations (OFFICIAL_RELEASE vs DEVELOPMENT_FIXTURE) + market_source_metadata
  └── Consumed by: MarketIntelligenceService, MarketSnapshot.tsx, AiContextBuilder, Admin DataIngestionCenterWorkspace
Assessment Pipeline      : questions → question_options → question_option_orientations (V35) + question_skill_mappings
  └── Consumed by: QuestionnaireService, CareerEvidenceService, CareerMatchingEngineV5
Matching Engine          : CareerMatchingEngineV5 (config-v5.0; decoupled from market stats)
  └── Consumed by: CareerDiscoveryService, CareerResultsPage, AiContextBuilder
Roadmaps                 : roadmaps → roadmap_phases → roadmap_milestones → roadmap_tasks + learning_resources
  └── Consumed by: RoadmapGenerationEngine, RoadmapService, RoadmapPage
```

---

## 3. Audit Findings by Classification

| Area | Finding | Classification | Recommended Action (Checkpoints B–E) |
|---|---|---|---|
| `skillpilot` staged rows | `3,224` stale duplicate `O*NET 31.0` rows from 3 identical October runs | **D** (Historical) / **F** (Duplicate pending noise) | Archive/supersede duplicates in an approved maintenance step (never silently delete history) before importing `O*NET 31.1` |
| `career_external_mappings` (`V26`) | Erroneous `15-2099.01` (`Bioinformatics Technicians`) on `machine-learning-engineer`, `15-1254.00` on `cloud-devops-engineer`, shared codes on `backend-developer`/`data-analyst`/`ai-solutions-engineer` | **A** (Must be DB-backed) | Checkpoint B: forward-only review/correction preserving provenance and one-to-many semantics |
| `CareerEvidenceService` | Static `OPTION_ORIENTATION_MAP` still exists as fallback when `question_option_orientations` is null/empty | **A** (DB-backed primary) / **C** (fallback constant) | Checkpoint C: verify DB-backed `v1` mapping is sole runtime source; add admin integrity validation ensuring zero orphaned/unmapped options |
| `question_skill_mappings` (`143` rows) | Editable in Admin AssessmentWorkspace, **not** consumed by `CareerMatchingEngineV5` | **A** (Must be clarified) | Checkpoint C: document clearly in Admin UI & API that orientation mappings drive V5 orientation fit while skill mappings are informational until explicitly designed |
| `CareerMatchingEngineV5` | Deterministic heuristic (`0.35 / 0.20 / 0.15 / 0.15 / 0.15`); confidence = evidence coverage | **C** (Legitimate constant engine) | Checkpoint D: build representative student profile suite (strong, balanced, incomplete, conflicting) and validate rankings/explanations without changing V5 weights |
| Provider lifecycle | `ACTIVE` (`ONET`, `BLS`), `DEFERRED` (`DCS`), `RETIRED` (`ESCO`, `ADZUNA`, `ILOSTAT`) already enforced in `MarketSourceHealthService` & `market_source_metadata` | **B** (Centralized config) | Checkpoint E: verify Admin Dashboard & Data Ingestion UI never expose retired/deferred providers as active import controls |
| `AdminOverviewWorkspace` & `RoadmapPage` | Need line-by-line verification that no fake counts, static milestones, or invented percentages slip into displays | **A** (Must be DB-backed) | Checkpoint E: verify every metric traces to live backend endpoints; label unavailable/fixture data honestly |
| `V26` `market_observations` (`26` rows) | Already quarantined (`DEVELOPMENT_FIXTURE`, `INSUFFICIENT_DATA`) | **D** (Historical) / **E** (Isolated fixture) | Preserve unchanged; never display as official data |
| `tools/data-pipeline/*/__pycache__/*.pyc` | 4 untracked bytecode files from Phase 2 Python tests | **F** (Generated noise) | Ignore via `.gitignore` in a future commit |

---

## 4. Workstream 7 — External Data & Application Reality Cleanup Findings

| Target | Exact Location / State | Active Usage? | Proposed Action (Checkpoint F) |
|---|---|---|---|
| **Retired-provider museum cards** (`ADZUNA`, `DCS`, `ESCO`, `ILOSTAT`) | `DataIngestionCenterWorkspace.tsx:572` (`Retired Providers (Historical Provenance Only)`) | Operational UI display only | **Remove** museum cards from Data Ingestion Center operational UI (keep `market_source_metadata` & `market_observations` rows intact for audit provenance!). Update `admin-journey.spec.ts` in lockstep. |
| **Optional O*NET API test button** | `DataIngestionCenterWorkspace.tsx:548` (`Test Optional API`), `MarketSourceHealthService.testSourceConnection(...)` | Optional probe, no automated pull | **Remove** `'Test Optional API'` button from operational UI; focus O*NET & BLS cards purely on genuine file-import workflows (`preview → stage → review → publish`). |
| **`SriLankaDcsMarketAdapter.java`** | `backend/src/main/java/com/skillpilot/service/market/SriLankaDcsMarketAdapter.java` | Deferred (`DEFERRED` in `V34`, zero active import route) | **Remove dead adapter bean & unused `dcs:` config** after verifying zero remaining callers, OR keep out of operational UI completely (preserve `DCS` rows only inside DB historical provenance!). |
| **`ADZUNA`, `ESCO`, `ILOSTAT`** | Already deleted adapter classes in Phase 1 (`6922356`); historical DB rows preserved | None operationally | Verify no active selectors/dropdowns/buttons remain anywhere in Admin UI or API routes. |
| **Stale `3,224` `O*NET 31.0` pending staged rows** | Active `skillpilot` DB (`3 × 1,075` duplicate Oct 2026 runs) | Inflates pending review count | Rehearse a **non-destructive `SUPERSEDED` archival status** on `skillpilot_e2e`/disposable clone (never delete or bulk-approve!). Apply to active `skillpilot` only in a separately approved operator cutover step. |
| **Preserved legitimate logic** | `CareerMatchingEngineV5` weights, assessment scoring rules, `V35` DB orientation mappings, business validation rules, `V26` historical provenance | Core product | **Preserve completely untouched.** |

---

## 5. Proposed Phase 3 Checkpoint B–G Execution Plan

1. **Checkpoint B — Career & Skill Mapping Reconstruction**
   - Review all `12` primary/retained careers (`10 PRIMARY_DEMO` + `2 RETAINED_OUT_OF_SCOPE`) + `1` existing `SECONDARY` (`qa-platform-architect` in active `skillpilot`).
   - Correct/validate `career_external_mappings` on `skillpilot_e2e` / tests (fix `15-2099.01` Bioinformatics error on `machine-learning-engineer`, separate `cloud-devops-engineer`, keep one-to-many & unresolved mappings explicit).
2. **Checkpoint C — Assessment Mapping Reconstruction**
   - Audit all `12` active questions, `48` options, `59` `question_option_orientations`, and `143` `question_skill_mappings`.
   - Enforce single DB-backed source of truth, add integrity validation tests (no orphaned/duplicate/unmapped options, inactive questions ignored), and clarify in Admin Assessment UI that `question_skill_mappings` are informational and do not drive V5 skill proficiency.
3. **Checkpoint D — V5 Matching Validation**
   - Build representative student profile benchmark suite (software, data, cloud/security, incomplete, conflicting profiles) verifying ranking order, bounds, coverage, confidence vs. probability semantics, and explanations.
   - Document any V5 weaknesses **without** prematurely replacing V5.
4. **Checkpoint E — Admin Dashboard & Career Roadmap Data Integrity**
   - Audit and tighten `AdminOverviewWorkspace`, `RoadmapPage`, and remaining admin workspaces so all metrics/states come from live backend data and unavailable/fixture values are clearly labeled.
5. **Checkpoint F — External Data & Application Reality Cleanup (Workstream 7)**
   - Remove retired-provider museum cards (`DataIngestionCenterWorkspace.tsx:572`), remove `'Test Optional API'` button (`line 548`), verify zero obsolete selectors/controls remain in Admin UI, remove dead `SriLankaDcsMarketAdapter` operational wiring (while preserving historical DB provenance), and prepare non-destructive `SUPERSEDED` archival procedure for the `3,224` duplicate `O*NET 31.0` rows.
   - Update `admin-journey.spec.ts` to match the simplified `O*NET & BLS` operational UI.
6. **Checkpoint G — Final Integration & Verification**
   - Run full backend, frontend, Python, and Playwright suites; verify DB integrity; produce `docs/audit/PHASE_3_FINAL_VERIFICATION_REPORT.md` and proposed logical commit groups (no commit or push without explicit approval).

---

## 6. Decisions Requested Before Checkpoint B

1. Confirm keeping **active `skillpilot` untouched** throughout Phase 3 (all work/tests on `skillpilot_e2e`; active `skillpilot` cleanup of `3,224` duplicate `31.0` rows + official O*NET 31.1/BLS 2025 import in a separate approved cutover step).
2. Confirm removing `SriLankaDcsMarketAdapter.java` from active Spring beans in Checkpoint F (while preserving historical `DCS` `market_observations` rows in DB).
3. Confirm proceeding with **Checkpoint B — Career & Skill Mapping Reconstruction**.
