# SkillPilot — Phase 5 Implementation Plan (Ready for One-Shot Execution)

**Scope Boundary:** Zero changes to Phase 3, V5, production scoring formulas (`suitability-v1`, `readiness-v1`), active config `phase4-v1.0`, or live `skillpilot` database. **Zero new Flyway migrations required** (benchmark tools run as pure Java services/tests + CLI report export).

---

## 1. Architecture Decision
- **Automated unit/benchmark suite:** extends existing `Phase5BenchmarkHarness.java` and `Phase5BenchmarkTest.java`.
- **Standalone report generator (no new DB tables):** outputs reproducible JSON + Markdown reports stamped with `config_version`, `dataset_version`, scenario corpus version, and SHA-256 checksum.
- **Admin UI:** deferred until empirical labels exist (avoids premature dashboard complexity).

## 2. Exact Files to Modify / Create

| Action | Path | Responsibility |
| --- | --- | --- |
| **Modify** | `backend/src/main/java/com/skillpilot/service/guidance/Phase5BenchmarkHarness.java` | Add Spearman $\rho$, OAT sensitivity runner, readiness-sweep runner, inter-rater agreement (percent agreement + Fleiss' $\kappa$), and canonical JSON/Markdown report builder. |
| **Create** | `backend/src/test/resources/phase5/benchmark_scenarios_v1.json` | Versioned synthetic student archetypes (`10–12` cases covering RIASEC-only, Academic-only, Combined, Missing, Elevation-warning, Verified/Unverified, Zero-req, Partial-req). |
| **Create** | `backend/src/main/java/com/skillpilot/service/guidance/Phase5GroundTruthEvaluator.java` | Strict JSON loader & validator for externally supplied ground-truth label files (rejects empty/incomplete/invalid labels; computes `Precision@K`, `Recall@K`, `NDCG@K`). |
| **Modify** | `backend/src/test/java/com/skillpilot/guidance/Phase5BenchmarkTest.java` | Full matrix execution (sensitivity sweeps, fairness/consistency checks, boundary tests at `9.99/10.00/10.01`, ground-truth validation tests, report checksum determinism). |
| **Create** | `docs/validation/templates/expert_review_template_v1.csv` | Blank CSV workbook matching `PHASE_5_DATA_COLLECTION_SPECIFICATION.md`. |
| **Update** | `docs/validation/PHASE_5_BENCHMARK_RESULTS.md` | Populate exact automated sweep outputs (explicitly marked *synthetic/automated* vs *empirical: NOT YET EVALUATED*). |

## 3. Database / API / Frontend Changes
- **Database migrations:** **None** (stays at `V46`).
- **REST API changes:** **None** (keeps production API surface minimal).
- **Frontend changes:** **None** (optional admin read-only export deferred until empirical data exists).

## 4. Execution Order & Verification
1. Extend `Phase5BenchmarkHarness` (Spearman $\rho$, OAT sweep, Fleiss' $\kappa$, report builder).
2. Add `Phase5GroundTruthEvaluator` + blank `expert_review_template_v1.csv`.
3. Add `benchmark_scenarios_v1.json`.
4. Expand `Phase5BenchmarkTest` and run `.\mvnw.cmd -B test`.
5. Update `PHASE_5_BENCHMARK_RESULTS.md` with exact sweep numbers and clearly separated empirical status.
6. Run `git diff --check` and confirm live `skillpilot` DB untouched.

## 5. Risks & Stop Conditions
- **Risk:** Treating synthetic scenarios as empirical validation → *Mitigation:* hard label `"evaluationType": "SYNTHETIC_AUTOMATED"` in every generated report.
- **Stop condition:** Any failure in existing Phase 3, V5, or Phase 4 regression tests, or any accidental modification to production scoring config.

## 6. Reproducibility Report Envelope (Mandatory)
Every generated benchmark report must record:
- `schemaVersion` (`V46`), `scenarioCorpusVersion`, `datasetVersion` (`golden-2026.11`), `suitabilityVersion` (`suitability-v1`), `readinessVersion` (`readiness-v1`), `configVersion` (`phase4-v1.0`).
- `evaluationType` (`SYNTHETIC_AUTOMATED`, `PRODUCTION_DATA_BENCHMARK`, `EXPERT_RELEVANCE`, or `STUDENT_PREFERENCE` — **never conflated**).
- `scenarioIds`, `inputSnapshotSha256`, `parameterVariations`, `executedAt` (ISO-8601 UTC), and `resultSha256`.

## 7. Explicit One-Shot Execution Checklist
- [ ] Extend `Phase5BenchmarkHarness` (proportional OAT rescaling, average-rank Spearman $\rho$, NULL-excluded intersection comparison, Fleiss' $\kappa$ for nominal, weighted $\kappa$ / ordinal agreement for ordinal, report builder with SHA-256 envelope).
- [ ] Implement `Phase5GroundTruthEvaluator` with all 6 fail-closed validation rules and `truncatedK` handling.
- [ ] Create `backend/src/test/resources/phase5/benchmark_scenarios_v1.json` (10–12 synthetic archetypes covering all coverage classes).
- [ ] Create blank `docs/validation/templates/expert_review_template_v1.csv`.
- [ ] Expand `Phase5BenchmarkTest` across all planned rows in `PHASE_5_TEST_AND_BENCHMARK_MATRIX.md`.
- [ ] Run full backend `.\mvnw.cmd -B test`, update `PHASE_5_BENCHMARK_RESULTS.md`, check `git diff --check`, and confirm live DB untouched.

## 8. Definition of Done (Separate Provisional Acceptance Gates)
- **Software correctness (Antigravity):** all automated tests & metric math green (`0` failures).
- **Reproducibility (Antigravity):** identical `resultSha256` on repeated execution.
- **Methodological sensitivity (Antigravity):** OAT sweeps complete; provisional flag $\rho < 0.80$ documented where triggered.
- **Expert agreement (External panel):** 3–5 ICT experts complete `expert_review_template_v1.csv` (provisional target: ≥80% agreement on direct mappings; weighted agreement reported transparently).
- **Empirical ranking performance (External data):** `Precision@5`, `Recall@5`, `NDCG@5` computed on reconciled labels (no pre-committed empirical target claimed until baseline study completes).
