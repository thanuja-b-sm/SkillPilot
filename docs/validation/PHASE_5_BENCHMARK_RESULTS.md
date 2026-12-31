# SkillPilot — Phase 5 Benchmark Results

**Status:** **PHASE 5.1 ENGINEERING COMPLETE — EMPIRICAL & EXPERT VALIDATION PENDING**  
**Schema / Dataset / Config:** `V46` / `golden-2026.11` / `phase4-v1.0` (`suitability-v1`, `readiness-v1`, `academic-aliases-v1.0`)

## 1. Software Correctness (`SYNTHETIC_AUTOMATED`)
- **Full backend Maven suite (`backend> .\mvnw.cmd -B test`):** see latest verified count in final report (`0` failures, `0` errors).
- **`Phase5BenchmarkTest`:** **`8/8` tests** covering:
  - Proportional OAT weight rescaling (`sum = 1.000` across `RIASEC`, `WORK_VALUES`, `ACADEMIC`).
  - NULL-excluded intersection ranking comparison with average-rank Spearman $\rho$, tied-score handling, known complete reversal (`inversions=3`, `footrule=1.0`, $\rho=-1.0$), and small intersection (`n < 2`).
  - `truncatedK` handling when fewer than `K` labeled items exist.
  - **Multi-rater ordinal agreement:** Krippendorff's ordinal $\alpha$ (`computeOrdinalKrippendorffAlpha`) supporting 3–5 raters on relevance (`0–2`) and proficiency (`1–5`) with missing (`null`) ratings excluded without imputation, range validation, insufficient-data rejection, and `Double.NaN` for zero-variance undefined denominators.
  - **Two-rater only:** quadratic-weighted Cohen's $\kappa$ (`computeQuadraticWeightedKappa`) is strictly **two-rater only** and must not be used as a multi-rater statistic.
  - Nominal **Fleiss' $\kappa$** and binary **percent agreement**.
  - Fail-closed `Phase5GroundTruthEvaluator` rejections (empty dataset, mismatched `datasetVersion`, mixed `EXPERT_RELEVANCE`/`STUDENT_PREFERENCE`, duplicates, missing `reviewerId`/`ratedAt`, out-of-range labels).
  - Direct loading and validation of `benchmark_scenarios_v1.json`.

## 2. Reproducibility & Report Hashing Contract
- `Phase5BenchmarkHarness.buildReportEnvelope(...)` serializes the result payload using Jackson canonical sorted-key JSON (`SORT_PROPERTIES_ALPHABETICALLY` + `ORDER_MAP_ENTRIES_BY_KEYS`).
- `resultSha256` hashes **canonical result content only**, **excluding** volatile `executedAt` (which is stored separately in the envelope). Identical results at different timestamps produce identical `resultSha256`; meaningful result changes produce different hashes.
- All newly added Phase 5 files are present in the working tree (uncommitted).

## 3. Methodological Sensitivity (`SYNTHETIC_AUTOMATED`)
- **RIASEC weight sweep (`0.400, 0.700, 0.850`):** proportionally rescaled; verified deterministic.
- **Academic weight sweep (`0.100, 0.400`):** proportionally rescaled; verified deterministic.
- **Salience floor sweep (`0.00, 10.00, 30.00` vs `20.00`):** excluded `NULL` careers reported explicitly (`excludedNullCount = 1`).
- **Combined scenario (`riasec=0.700, floor=10.00`):** verified deterministic.
- **Work-value weight sweep (`0.000, 0.200, 0.350`):** **synthetic populated fixtures only** — strictly separated from live `golden-2026.11`, where all `28` active careers have `0` published work-value profiles.
- **Essential multiplier sweep (`1.00, 1.25, 2.00`):** confirmed fulfillment sensitivity when an essential skill lags.

## 4. Expert Agreement & Empirical Recommendation Performance
| Metric / Gate | Result | Status |
| --- | :---: | --- |
| Fleiss' $\kappa$ (nominal occupation mappings) | — | **NOT YET EVALUATED** (awaiting 3–5 expert panel) |
| Ordinal Krippendorff's $\alpha$ (3–5 rater relevance & proficiency) | — | **NOT YET EVALUATED** (awaiting expert panel) |
| `Precision@5` / `Recall@5` / `NDCG@5` (`EXPERT_RELEVANCE`) | — | **NOT YET EVALUATED** (no fabricated labels) |
| `Precision@5` / `Recall@5` / `NDCG@5` (`STUDENT_PREFERENCE`) | — | **NOT YET EVALUATED** (no student study) |
| Demographic / subgroup fairness | — | **NOT YET EVALUATED** (no demographic data) |

Blank review template ready at `docs/validation/templates/expert_review_template_v1.csv`.
