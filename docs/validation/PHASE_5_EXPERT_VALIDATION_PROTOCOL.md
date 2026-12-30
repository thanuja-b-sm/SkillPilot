# SkillPilot — Phase 5 Expert Validation Protocol

**Status:** **PENDING EXTERNAL EXPERT PANEL** *(zero expert identities, ratings, or approvals exist yet)*

## 1. Purpose, Panel & Conflict of Interest
- Recruit **3–5 qualified ICT professionals or university educators** (≥5 years hiring/engineering or university CS/SE/IT/Data/Cybersecurity advising).
- Reviewers must disclose any conflict of interest and must not have authored SkillPilot's scoring weights.
- Each reviewer completes ratings **independently** before panel reconciliation.

## 2. Review Scope & Scales
1. **Career suitability rankings (`0–2`):** `0` not relevant, `1` adjacent/plausible, `2` strongly aligned.
2. **Occupation mapping accuracy:** `DIRECT_1_TO_1`, `APPROXIMATE`, `COMPOSITE`, or `UNSUPPORTED` (prioritize the `7` core composite/approximate roles).
3. **Skill requirement calibration (`L1–L5`):** confirm expected graduating university-student proficiency and `is_essential` status (prioritize the `3` zero-requirement published careers: `database-administrator`, `database-architect`, `information-security-engineer`).

## 3. Inter-Rater Agreement & Disagreement Resolution
- **Nominal occupation mappings:** report percent agreement and **Fleiss' $\kappa$** across 3–5 raters.
- **Ordinal suitability relevance (`0–2`) & proficiency (`L1–L5`):** report **weighted agreement** (quadratic-weighted $\kappa$ / ordinal Krippendorff's $\alpha$), **not** ordinary unweighted Fleiss' $\kappa$.
- **Essential/optional classifications:** report percent agreement + categorical $\kappa$.
- Record missing ratings explicitly; never impute. Escalate any item with rating spread `≥2` (`0` vs `2` relevance or `L2` vs `L4` proficiency) to a facilitated reconciliation session and preserve unresolved disagreements transparently.

## 4. Acceptance Criteria
- ≥80% agreement on `DIRECT_1_TO_1` occupation mappings.
- Empirical `Precision@5`, `Recall@5`, and `NDCG@5` computed on reconciled labels before claiming validated recommendation quality.

## 5. Blank Review Template

| Case / Career ID | Expert ID | Review Type (`SUITABILITY`/`MAPPING`/`SKILL`) | Rating | Rationale / Concern | Conflict Disclosed? | Date |
| --- | --- | --- | --- | --- | :---: | --- |
| *(blank)* | *(blank)* | *(blank)* | *(blank)* | *(blank)* | *(blank)* | *(blank)* |
