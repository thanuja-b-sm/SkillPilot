# SkillPilot — Phase 5 Validation & Benchmarking Framework

**Baseline Frozen:** Phase 4 (`golden-2026.11`, schema `V46`, active config `phase4-v1.0`)  
**Scoring Engines Under Evaluation:** `CareerSuitabilityEngine` (`suitability-v1`), `CareerReadinessEngine` (`readiness-v1`), `AcademicAliasDictionary` (`academic-aliases-v1.0`)  
**Production Configuration (Frozen):** `riasec_weight=0.550`, `work_values_weight=0.200`, `academic_weight=0.250`, `riasec_weight_floor=20.00`, `elevation_warning_spread_threshold=10.00`, `essential_skill_multiplier=1.50`.

## Scope & Principles
- Evaluates the **real production Java scoring engines** via `Phase5BenchmarkHarness`.
- Strictly separates **automated invariant verification**, **configuration sensitivity**, and **empirical human-labeled metrics**.
- Never fabricates ground-truth relevance labels, expert ratings, or demographic fairness claims.

## Implemented Harness (`Phase5BenchmarkHarness.java`)
- `rankSuitability(...)`: deterministic NULL-last ranking across controlled student/career scenarios.
- `compareRankings(...)`: pairwise rank inversions and normalized Spearman footrule distance against baseline config.
- `computeRankingMetrics(rankedIds, relevanceLabels, k)`: computes `Precision@K`, `Recall@K`, and `NDCG@K` against **externally supplied** ground-truth relevance labels (fails fast if labels are empty).

## Relevance-Label Format (For Future Empirical Study)
```json
{
  "studentProfileId": "expert-case-001",
  "labels": {
    "software-engineer": 2,
    "backend-developer": 2,
    "data-engineer": 1,
    "technical-writer": 0
  }
}
```
Scale: `0` = not relevant, `1` = somewhat relevant, `2` = strongly relevant.
