# SkillPilot — Expert Validation Protocol (Draft)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Draft protocol for Phase 4–5 validation.

> **Important methodological caveat:** Convening **three experts** or achieving **AHP consistency ratio `CR < 0.10`** indicates *internal logical consistency of expert judgments*, **not** standalone psychometric or longitudinal assessment validity. Empirical student reliability testing and real-world outcome follow-up remain separate requirements.

---

## 1. Expert Panel Selection Criteria

- Minimum **3–5 independent reviewers** (recommended mix):
  - At least 2 university ICT lecturers familiar with undergraduate curriculum outcomes.
  - At least 1–2 practising ICT industry engineers / hiring leads (spanning software, data/AI, security, or infrastructure).
  - Optional: 1 university career guidance advisor / psychometric specialist.
- Document each reviewer's role, domain specialty, years of experience, and potential conflicts of interest (anonymized IDs in published reports).

---

## 2. Review Workstreams

### A. Occupational Profile & Crosswalk Review
- Review each candidate ICT occupation (`DIRECT`, `ONE_TO_MANY`, `COMPOSITE`).
- Confirm non-residual ICT relevance, accurate O*NET 31.1 & ESCO v1.2.1 mappings, and absence of duplicate cards.
- Flag any occupation lacking sufficient skill/knowledge/interest evidence for deferral.

### B. Skill Requirement & Rubric Review
- Review required ICT skills (`essential` vs. `optional`) and draft `0–5` proficiency targets using [SKILL_PROFICIENCY_RUBRIC.md](SKILL_PROFICIENCY_RUBRIC.md).
- Confirm target levels reflect realistic **graduate / entry-level** expectations rather than senior practitioner bars.

### C. Assessment Item Review (Content Validity)
- Rate each original Level 1 / Level 2 SkillPilot item for construct relevance, clarity, cultural suitability, and non-bias (compute Content Validity Index, CVI).
- Flag items that unintentionally favor one gender, institution, or prior hobby exposure.
- Confirm zero protected O*NET Interest Profiler items are copied or paraphrased.

### D. Matching Weight Elicitation (AHP)
- Collect **independent** pairwise comparisons (Saaty 1–9 scale) separately for:
  1. **Career Suitability** model components.
  2. **Current Career Readiness** model components.
- Aggregate individual matrices using the **geometric mean** (standard AHP group aggregation).
- Compute **Consistency Ratio (`CR`)** for each expert and the aggregated matrix; flag `CR ≥ 0.10` for clarification/re-elicitation.

### E. Handling Disagreements
- Preserve individual expert judgments in the audit record — never overwrite dissent silently.
- For major rank/weight disagreements (> 20% spread), conduct a structured reconciliation session documenting why experts differed (e.g., academic vs. industry perspective).
- Report mean, range, and inter-rater agreement (Fleiss' κ or Spearman's ρ).

### F. Sensitivity Analysis & Benchmark Comparison
- Perturb each provisional/AHP weight by `±10%` and `±20%` (re-normalized to `1.0`) across the 15–20 benchmark personas.
- Report top-3/top-5 rank stability and compare **V5** vs. **Dual Model** using `Precision@K`, `Recall@K`, and `NDCG@K` (`K = 3, 5`).
