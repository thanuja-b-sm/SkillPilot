# SkillPilot — Phase 5 Methodology Specification

## 1. Four Distinct Validation Layers (Never Conflate)

| Layer | Question Answered | Method | What It Cannot Establish |
| --- | --- | --- | --- |
| **1. Technical Correctness** | Do engines compute deterministically with zero bugs? | Unit/integration tests, NULL/boundary tests, snapshot SHA-256 checks | Whether scores reflect real-world career fit |
| **2. Methodological Validation** | Do scores behave consistently under weight/floor changes and missing data? | OAT + combined sensitivity sweeps, rank-stability metrics, consistency checks | Whether human experts agree with rankings |
| **3. Expert / Content Validation** | Are mappings, RIASEC profiles, skill levels, and top-K lists defensible to ICT experts? | 3–5 expert panel review, Fleiss'/Cohen's $\kappa$, consensus reconciliation | Real-world student outcomes / job success |
| **4. Empirical Evaluation** | Do recommendations align with independent relevance labels? | `Precision@K`, `Recall@K`, `NDCG@K` on collected labeled cases | Causal probability of career success |

## 2. Suitability Validation Plan (`suitability-v1`)
- **RIASEC:** verify `1–7 → 0–100` linear transform fidelity, salience-floor sensitivity (`0, 10, 20, 30`), `<10.0` provisional `elevationWarning` boundary (`9.99, 10.00, 10.01`), missing dimensions (`<3` eligible → `NULL`), and tie handling.
- **Work values:** verify clean dynamic weight renormalization when `career_work_value_profiles` is empty; define minimum `≥2` matched values rule when future expert-elicited profiles arrive.
- **Academic compatibility (`academic-aliases-v1.0`):** verify valid aliases (`CS` → `Computer Science`), ambiguous terms (`Computing`, `Engineering` → `NULL`), non-equivalent disciplines (`Computer Science` ≠ `Software Engineering`), missing student major (`NULL`), and `UNRELATED_FIELD` (`NULL`).

## 3. Readiness Validation Plan (`readiness-v1`)
- Verify canonical evidence selection invariance: `evidenceDate DESC NULLS LAST`, `proficiencyLevel DESC`, `id ASC` — **never** inspecting `verificationStatus` or `evidenceSource`.
- Verify `readinessScore` (assessed only) vs `conservativeFulfillmentScore` (all reqs), essential multiplier (`1.50`), `UNAVAILABLE_NO_REQUIREMENTS`, and dual overlapping verification summaries (`anyVerifiedScoredAssessedCount` / `anyVerifiedArtifactAssessedCount`).
- Verify requirement-count scaling: careers with `5` vs `8` requirements must not systematically inflate or deflate fulfillment.

## 4. Configuration Sensitivity Design (Exact Weight Rescaling)
- **Baseline (`phase4-v1.0`):** `w_R = 0.55`, `w_W = 0.20`, `w_A = 0.25` (`sum = 1.00`), `floor = 20.00`, `essentialMult = 1.50`.
- **Proportional OAT rescaling formula:** when setting one weight `w_i` to `w'_i ∈ [0, 1)`, rescale the remaining two weights `j, k` proportionally:
  $$w'_j = (1 - w'_i) \cdot \frac{w_j}{w_j + w_k}, \qquad w'_k = (1 - w'_i) \cdot \frac{w_k}{w_j + w_k}$$
  so `w'_i + w'_j + w'_k = 1.000` (round last term to absorb ±0.001 rounding residual).
- **One-variable-at-a-time (OAT) sweeps:**
  - `riasecWeight`: `{0.40, 0.55, 0.70, 0.85}`
  - `academicWeight`: `{0.10, 0.25, 0.40}`
  - `workValuesWeight`: `{0.00, 0.20, 0.35}` (**synthetic fixtures only** — all 28 live careers have `0` published work-value profiles; production-data sensitivity must use actual missing-work-value renormalization)
  - `riasecWeightFloor`: `{0.00, 10.00, 20.00, 30.00}`
  - `essentialSkillMultiplier`: `{1.00, 1.25, 1.50, 2.00}`
- **Combined scenarios:** test high-RIASEC/low-floor (`0.70, floor=10`) vs balanced/high-floor (`0.55, floor=30`).

## 4b. Ranking Statistics & Tie/NULL Rules
- **Tie-breaking (deterministic):** `score DESC`, then `careerId ASC`. Never rank `NULL` as `0`.
- **NULL & missing candidates:** compare only the **intersection** of careers having non-`NULL` scores in both baseline and variant rankings; report excluded `NULL` count separately.
- **Metrics on shared intersection ($n$ careers):**
  - **Spearman rank correlation ($\rho$):** average-rank handling for tied scores ($1 - \frac{6 \sum d_i^2}{n(n^2-1)}$ when no ties; Pearson correlation on average ranks when ties exist).
  - **Pairwise inversions:** count of pairs `(a, b)` where order reverses between baseline and variant.
  - **Normalized Spearman footrule:** $\frac{\sum |r_1(i) - r_2(i)|}{\lfloor n^2/2 \rfloor}$.
- **Provisional instability flag:** $\rho < 0.80$ (provisional engineering trigger, *not* empirically calibrated) or `>3` top-5 membership changes warrants methodology review.

## 4c. Inter-Rater Agreement by Rating Type
- **Nominal occupation mappings (`DIRECT_1_TO_1`, `APPROXIMATE`, `COMPOSITE`, `UNSUPPORTED`):** **Fleiss' $\kappa$** across 3–5 raters (report missing-rating count; do not impute).
- **Ordinal suitability relevance (`0, 1, 2`) & ordinal proficiency (`1–5`):** **weighted agreement** (quadratic-weighted Cohen's $\kappa$ for pairs or Krippendorff's $\alpha$ ordinal for 3–5 raters) — **never** ordinary unweighted Fleiss' $\kappa$ on ordinal scales.
- **Binary essential/optional classifications:** percent agreement + categorical $\kappa$.

## 4d. Catalogue Coverage Rules (Actual `golden-2026.11`)
- **Readiness ranking metrics:** exclude the `3` zero-requirement careers (`database-administrator`, `database-architect`, `information-security-engineer`); keep them in completeness/missing-data tests.
- **Suitability partial coverage:** keep the `7` core careers without approved RIASEC profiles in partial-coverage tests (do not fabricate RIASEC values).
- **Education & work values:** evaluate careers with (`12`) vs without (`16`) education profiles separately; keep live missing-work-value behavior strictly separate from synthetic work-value sensitivity fixtures.

## 5. Fairness & Consistency Scope
- **Testable today (algorithmic consistency):** missing academic info, cross-discipline non-equivalence, partial RIASEC coverage, unverified vs verified evidence invariance, requirement-count differences.
- **Not testable today:** demographic parity / subgroup fairness (no demographic data exists; never infer sensitive attributes).
