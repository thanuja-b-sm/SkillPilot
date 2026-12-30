# SkillPilot — Phase 5 Data Collection Specification

Defines the exact schema for **future external ground-truth collection** (expert panel & opt-in student study). **No fabricated labels exist.**

## 1. Ground-Truth Case Schema (JSON)
```json
{
  "schemaVersion": "phase5-ground-truth-v1.0",
  "datasetVersion": "golden-2026.11",
  "evaluationType": "EXPERT_RELEVANCE",
  "caseId": "case-001",
  "studentProfileSnapshot": {
    "riasecNormalized0to100": { "R": 50.0, "I": 85.0, "A": 25.0, "S": 20.0, "E": 30.0, "C": 75.0 },
    "majorFieldOfStudy": "Computer Science",
    "workValues": {}
  },
  "ratings": [
    {
      "careerId": "cybersecurity-analyst",
      "relevanceLabel": 2,
      "reviewerId": "expert-anon-01",
      "rationale": "Strong Investigative/Conventional alignment with CS background.",
      "ratedAt": "2027-01-15T10:00:00Z"
    }
  ]
}
```

## 2. Field Rules
- `relevanceLabel`: integer **`0`** (not relevant), **`1`** (somewhat relevant / adjacent), **`2`** (strongly relevant).
- `reviewerId`: anonymized reviewer token (no PII committed to Git).
- `evaluationType`: distinguish `EXPERT_RELEVANCE` from `STUDENT_PREFERENCE` — **never mix** preference and suitability labels.
- `datasetVersion`: must match the active `career_dataset_versions.version` evaluated.
- Store collected raw responses inside git-excluded `local-data/validation/` unless anonymized and approved for repository tracking.

## 3. Strict Ground-Truth Validation Rules (Fail-Closed)
The evaluator **must reject** any file or case containing:
1. Duplicate `(caseId, careerId, reviewerId)` labels.
2. Invalid `relevanceLabel` (outside `{0, 1, 2}`).
3. Missing required IDs (`caseId`, `careerId`, `reviewerId`, `datasetVersion`, `ratedAt`).
4. Unknown or mismatched `datasetVersion`.
5. Incomplete cases or empty datasets.
6. Invalid/blank `reviewerId` or unsupported `evaluationType`.

- **Missing labels are NEVER treated as `0`:** only explicitly labeled careers enter the denominator for `Precision@K`, `Recall@K`, and `NDCG@K`.
- **When fewer than `K` eligible labeled careers exist:** compute at `K' = min(K, labeledCount)` and flag `truncatedK: true` in the report.
