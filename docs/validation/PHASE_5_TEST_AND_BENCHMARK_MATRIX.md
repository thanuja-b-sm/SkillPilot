# SkillPilot — Phase 5 Test & Benchmark Matrix

| ID | Category | Scenario / Variation | Target Engine / Helper | Expected Verification | Status |
| --- | --- | --- | --- | --- | :---: |
| `T-S01` | Suitability | Full RIASEC + Academic match | `CareerSuitabilityEngine` | Deterministic score & `HIGH` confidence | Planned |
| `T-S02` | Suitability | RIASEC-only (missing major, empty WV) | `CareerSuitabilityEngine` | Dynamic renormalization (`riasec=1.00`) | Planned |
| `T-S03` | Suitability | Academic-only (`<3` eligible RIASEC dims) | `CareerSuitabilityEngine` | `riasecAlignment=NULL`, academic renormalized | Planned |
| `T-S04` | Suitability | Elevation warning boundary | `CareerSuitabilityEngine` | Spread `9.99`→`true`, `10.00`/`10.01`→`false` | Planned |
| `T-S05` | Suitability | Academic alias & ambiguity | `AcademicAliasDictionary` | `CS` matches; `Computing`→ambiguous; `UNRELATED`→`NULL` | Planned |
| `T-R01` | Readiness | Fully assessed vs partial vs unassessed | `CareerReadinessEngine` | Distinct `readinessScore` vs `conservativeFulfillmentScore` | Planned |
| `T-R02` | Readiness | Verification/source invariance | `CareerReadinessEngine` | Identical scores regardless of `VERIFIED`/`UNVERIFIED` | Existing (`Phase5BenchmarkTest`) |
| `T-R03` | Readiness | Multiple historical proficiency records | `CareerReadinessEngine` | `evidenceDate DESC NULLS LAST`, `level DESC`, `id ASC` | Planned |
| `T-R04` | Readiness | Zero-requirement career (`DBA`/`Arch`/`InfoSec`) | `CareerReadinessEngine` | `NULL` scores (`UNAVAILABLE_NO_REQUIREMENTS`) | Existing (`Phase5BenchmarkTest`) |
| `T-C01` | Sensitivity | OAT `riasecWeight` `{0.40, 0.55, 0.70, 0.85}` (proportional rescale) | `Phase5BenchmarkHarness` | Inversions, footrule, avg-rank Spearman $\rho$ | Planned |
| `T-C02` | Sensitivity | OAT `riasecWeightFloor` `{0, 10, 20, 30}` | `Phase5BenchmarkHarness` | Rank-shift report (`floor 0` vs `20` already tested) | Partial |
| `T-C03` | Sensitivity | OAT `essentialSkillMultiplier` `{1.0, 1.25, 1.5, 2.0}` | `Phase5BenchmarkHarness` | Essential-gap rank impact | Planned |
| `T-C04` | Sensitivity | OAT `workValuesWeight` `{0.00, 0.20, 0.35}` (**synthetic only**) | `Phase5BenchmarkHarness` | Kept strictly separate from live missing-WV behavior | Planned |
| `T-M01` | Metrics | `Precision@K`, `Recall@K`, `NDCG@K` + `truncatedK` | `Phase5GroundTruthEvaluator` | Exact math + all 6 fail-closed rejections | Partial |
| `T-M02` | Metrics | Fleiss' $\kappa$ (nominal) & weighted agreement (ordinal) | `Phase5BenchmarkHarness` | Correct statistic per scale; missing ratings tracked | Planned |
| `T-F01` | Fairness | Missing vs unrelated academic field | `CareerSuitabilityEngine` | No silent penalty or fabricated base score | Planned |
| `T-F02` | Fairness | Requirement count `5` vs `8` | `CareerReadinessEngine` | Proportional scaling without size bias | Planned |
| `T-E01` | Empirical | Real expert panel relevance labels | `Phase5GroundTruthEvaluator` | Empirical `Precision@5`, `Recall@5`, `NDCG@5` | **Requires External Panel** |
