# SkillPilot — Validation Framework Specification (Phase 1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Design specification only (no validation results claimed yet).

---

## 1. Software Correctness ≠ Psychometric / Vocational Validity

**`[STANDARD]` (AERA/APA/NCME 2014; ISO 10667:2020):** Passing unit tests, integration tests, and Playwright E2E verifies **software correctness and determinism** — it does **not** prove that an assessment accurately measures student interests or that recommendations lead to good career outcomes.

SkillPilot separates validation into **five distinct tiers**:

| Tier | Question Answered | Methods | Release Gate? |
|---|---|---|---|
| **1. Software Correctness** | Does the code implement the spec deterministically without bugs or data leaks? | JUnit 5, MySQL 8 integration tests, Playwright E2E, CI gate | **Yes (mandatory)** |
| **2. Content Validity** | Do items, ICT skills, and crosswalks accurately represent target ICT occupations? | Structured review by ≥ 3 ICT lecturers / practitioners; CVI (Content Validity Index) | **Yes (before public launch)** |
| **3. Construct & Reliability** | Do multi-item scales measure coherent constructs consistently? | Cronbach's α / McDonald's ω (target `≥ 0.70` for custom scales), test–retest correlation; *adopt O*NET IP SF-60 verbatim to leverage published reliability evidence* | **Yes for custom scales** |
| **4. Ranking & Sensitivity** | Do outputs match expert judgments and stay stable under small weight perturbations? | Benchmark profiles (expert-ranked), `Precision@K`, `Recall@K`, `NDCG@K` (`K = 3, 5`), ±10–20% weight sensitivity | **Yes (before replacing V5)** |
| **5. Fairness & Longitudinal Outcomes** | Are recommendations free of systematic bias and helpful over time? | Subgroup score-distribution checks (if ethically consented & anonymized), student follow-up surveys, roadmap completion & satisfaction | **Ongoing post-pilot** |

---

## 2. Expert-Reviewed Benchmark Evaluation Protocol (`[DESIGN]`)

1. Construct **15–20 diverse ICT student personas** (spanning 1st-year exploratory students, final-year specialists, career-switchers, incomplete profiles, conflicting profiles, and broad generalists).
2. Have **independent ICT lecturers / career advisors** blind-rank the top-5 suitable and top-5 ready occupations per persona (measure inter-rater agreement via Fleiss' κ or Spearman's ρ).
3. Compare **V5 (baseline)** vs. **Redesigned Dual Model (Suitability + Readiness)** on:
   - `Precision@3`, `Precision@5`
   - `Recall@5`
   - `NDCG@3`, `NDCG@5`
   - Determinism check (identical inputs → identical rankings)
   - Missing-data honesty check (no fabricated zero/average imputation)

---

## 3. Fairness & Sensitivity Analysis (`[DESIGN]`)

- **Perturbation test:** Vary each AHP-elicited weight by `±10%` and `±20%` (re-normalizing to `1.0`); flag occupations whose top-3 membership flips unexpectedly.
- **Demographic fairness:** Avoid collecting sensitive attributes unless ethically approved by university review; never use demographic attributes as scoring inputs.
- **Early-year student fairness:** Verify that zero prior job experience reduces **readiness coverage** without penalizing **suitability**.

---

## 4. Explicit Release Acceptance Criteria (V5 → Redesigned Model)

- [ ] Software CI gate green (unit, MySQL 8 integration, frontend, Python, Playwright).
- [ ] All active assessment items versioned and license-compliant (CC BY-ND 4.0 verbatim or Developer License for modifications).
- [ ] Zero unresolved critical crosswalk defects in target ICT occupations.
- [ ] AHP weights documented with consistency ratio `CR < 0.10`.
- [ ] Dual model meets or beats V5 on expert-benchmarked `NDCG@3` and `NDCG@5` (thresholds agreed with academic supervisor before evaluation).
- [ ] Shadow-mode comparison report produced showing old V5 vs. new Suitability/Readiness side by side.
- [ ] Rollback flag verified to revert immediately to V5 without losing historical snapshots.
