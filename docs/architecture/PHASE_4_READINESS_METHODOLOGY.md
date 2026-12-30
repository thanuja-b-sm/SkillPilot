# SkillPilot — Phase 4: Career Readiness Methodology (`readiness-v1`)

**Status:** PROPOSED methodology (Stage 4.0 revised design — not implemented)  
**Engine Purpose:** Measure a student's **demonstrated preparedness** against a career's specific skill requirements using Phase 3 `activeSkillEvidence`, strictly independent of career interest or suitability.

---

## 1. Fundamental Principles & Safeguards

1. **Missing evidence ≠ zero proficiency:** Required skills with no active evidence (or only `proficiencyLevel = NULL` records) remain **UNASSESSED** — never imputed as `0`.
2. **Explicit `0` IS negative evidence:** A record with `proficiencyLevel = 0` counts as assessed at `0.00` fulfillment.
3. **Verification ≠ proficiency AND never affects record selection:** Changing `verificationStatus` on **any** evidence record leaves `effectiveProficiency`, `readinessScore`, `conservativeFulfillmentScore`, and `band` **byte-identical**.
4. **Evidence source is categorical, NOT ordinal:** `SkillEvidenceSource` (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`) is never ranked or used to pick one record over another.
5. **Certifications do NOT auto-award proficiency:** A `CERTIFICATION` with `proficiencyLevel = NULL` remains `UNASSESSED`.
6. **No AI/ML:** Pure deterministic weighted fulfillment model.

---

## 2. Deterministic Per-Skill Evidence Selection Rule (Revised)

Because `student_skill_evidence` allows multiple active records per `(user_id, skill_id)`, select **one effective proficiency** per required skill strictly using **time and proficiency only** (never `verificationStatus` or `evidenceSource`):

For all non-archived records `R_s` matching `skillId = s`:
1. Filter to records with `proficiencyLevel ≠ NULL` → `R_s^scored`.
2. If `R_s^scored = ∅`:
   - `effectiveProficiency = NULL` (`UNASSESSED`)
   - `hasUnassessedEvidence = (|R_s| > 0)`
   - `hasMultipleHistoricalProficiencyLevels = false`
3. If `R_s^scored ≠ ∅`:
   - Detect historical proficiency variation across all scored records for this skill (differing values may reflect **genuine student progression over time**, not necessarily contradictory claims):
     `hasMultipleHistoricalProficiencyLevels = (min_{r ∈ R_s^scored} r.proficiencyLevel ≠ max_{r ∈ R_s^scored} r.proficiencyLevel)`
     *(expose `proficiencyRange: [min, max]` transparently when true)*
   - Select exactly one canonical record by strict deterministic ordering:
     1. **`evidenceDate` DESC, with `NULL` (undated) dates sorted LAST** (most recent dated claim wins, even if lower than an older claim — reflects current state rather than stale peaks).
     2. **`proficiencyLevel` DESC** (tie-break when two records share the exact same `evidenceDate`, or when all scored records are undated).
     3. **`id` ASC** (final reproducible lexicographical tie-breaker).
   - **Never inspected during selection:** `verificationStatus`, `evidenceSource`.
   - **Verification metadata reported independently:** `selectedVerificationStatus`, `anyVerifiedRecord` (`true` if any active record in `R_s` is `VERIFIED`), and full `sources` list.

---

## 3. Weighting & Weighted Fulfillment Formulas

### 3.1 Skill Requirement Weight (`w_s`)
From `CareerSkillRequirement`:
- `requiredLevel = clamp(req.requiredLevel, 1, 5)`
- `essentialMultiplier` (configurable, default **`1.50`** for essential vs `1.00` for non-essential)

`w_s = requiredLevel × (isEssential ? essentialMultiplier : 1.0)`

### 3.2 Per-Skill Partial Fulfillment (`f_s`)
For each assessed skill (`effectiveProficiency = p_s ∈ {0..5}`):
`f_s = min(p_s, requiredLevel) / requiredLevel`  (`∈ [0.0, 1.0]`, capped so over-proficiency never masks gaps).

### 3.3 Explicit Outputs (Zero-Requirement & Zero-Assessed Safe)

Let `S` be all required skills, `S_A` assessed (`p_s ≠ NULL`), and `S_U = S \ S_A` unassessed.

- **If `|S| = 0` (Career has zero required skills):**
  - `readinessScore = NULL`
  - `conservativeFulfillmentScore = NULL`
  - `skillCoveragePct = NULL`
  - `verificationRatePct = NULL`
  - `band = UNAVAILABLE_NO_REQUIREMENTS`

- **If `|S| > 0` and `|S_A| = 0` (No skills assessed yet):**
  - `readinessScore = NULL`
  - `conservativeFulfillmentScore = 0.00`
  - `skillCoveragePct = 0.0`
  - `verificationRatePct = NULL` *(displayed as `NOT_APPLICABLE`, never `0.0%`)*
  - `band = NO_SKILL_EVIDENCE`

- **If `|S| > 0` and `|S_A| > 0`:**
  1. **Demonstrated Readiness (`readinessScore`, assessed skills only):**
     `readinessScore = ( Σ_{s ∈ S_A} w_s · f_s ) / ( Σ_{s ∈ S_A} w_s ) × 100.0`
     *Answers: "Among the required skills you have assessed, how well do you meet the target levels?"*
  2. **Conservative Full-Requirement Fulfillment (`conservativeFulfillmentScore`, all required skills):**
     `conservativeFulfillmentScore = ( Σ_{s ∈ S_A} w_s · f_s ) / ( Σ_{s ∈ S} w_s ) × 100.0`
     *Answers: "How much of the career's total weighted requirement set is currently fulfilled, giving 0 credit for unassessed skills?"*
     *(Reporting both prevents a student who assessed only 1 easy skill at `5/5` from appearing 100% ready for a 10-skill role.)*
  3. **Skill Evidence Coverage (`skillCoveragePct`):**
     `skillCoveragePct = ( |S_A| / |S| ) × 100.0`
  4. **Verification Breakdown (Assurance metadata — zero effect on scores):**
     - **Primary summary (based on the selected canonical record per assessed skill `s ∈ S_A`):**
       - `verifiedAssessedCount`, `partiallyVerifiedAssessedCount`, `unverifiedAssessedCount` (using `selectedVerificationStatus`)
       - `verificationRatePct = (verifiedAssessedCount / |S_A|) × 100.0`
     - **Secondary transparency summary (any active record for the skill, including unselected older or unassessed records):**
       - `anyVerifiedAssessedCount`: count of **unique** assessed skills (`s ∈ S_A`) having **at least one** active `VERIFIED` record (whether or not that record carries a proficiency level).
       - `anyVerifiedScoredAssessedCount`: count of unique assessed skills having a `VERIFIED` record **with non-`NULL` proficiency** (UI label: *"Verified proficiency evidence present"*).
       - `anyVerifiedArtifactAssessedCount`: count of unique assessed skills having a `VERIFIED` record **with `NULL` proficiency** (UI label: *"Verified artifact attached (proficiency unverified)"*).
       - **Overlap rule:** `anyVerifiedScoredAssessedCount` and `anyVerifiedArtifactAssessedCount` are **independently calculated and may overlap** — a skill with both a `VERIFIED` scored record and a separate `VERIFIED` `NULL`-proficiency record increments **both** sub-counts, while incrementing `anyVerifiedAssessedCount` **only once**. Therefore `anyVerifiedScoredAssessedCount + anyVerifiedArtifactAssessedCount` may exceed `anyVerifiedAssessedCount`.
       - **Non-equivalence safeguard:** Neither `anyVerifiedAssessedCount` nor either sub-count proves that the **selected effective proficiency** is verified; only `selectedVerificationStatus` (and `verifiedAssessedCount` / `verificationRatePct`) describes the selected record.
       - `anyVerifiedRatePct = (anyVerifiedAssessedCount / |S_A|) × 100.0`
       - *(A verified `NULL`-proficiency record alone never implies verified proficiency and never changes `effectiveProficiency` or any readiness score.)*
     - All verification rates are strictly **`NULL`** (`NOT_APPLICABLE`) when `|S| = 0` or `|S_A| = 0`.
  5. **Completed / Met Skills (reported separately):**
     - `metSkillsCount = |{ s ∈ S_A : p_s ≥ requiredLevel }|`
     - `essentialMetCount / essentialTotalCount`

---

## 4. Worked Numerical Example

Career requires 4 skills (`essentialMultiplier = 1.50`):
| Skill | `requiredLevel` | `isEssential` | `w_s` | Selected Evidence | `p_s` | `f_s` | `w_s · f_s` |
| --- | :---: | :---: | :---: | --- | :---: | :---: | :---: |
| Python | 4 | true | 6.0 | Project (`VERIFIED`) | 4 | 1.00 | 6.0 |
| SQL | 3 | true | 4.5 | Coursework (`UNVERIFIED`) | 2 | 0.6667 | 3.0 |
| Docker | 3 | true | 4.5 | None | `NULL` | — | — |
| Git | 2 | false | 2.0 | Self-Report (`UNVERIFIED`) | 0 | 0.00 | 0.0 |

- `Σ_{s ∈ S} w_s = 17.0` | `Σ_{s ∈ S_A} w_s = 12.5` | `Σ_{s ∈ S_A} w_s · f_s = 9.0`
- **`readinessScore` (assessed):** `72.00`
- **`conservativeFulfillmentScore` (all reqs):** `52.94`
- **`skillCoveragePct`:** `75.0%` (`3/4`)
- **`metSkillsCount`:** `1/4`; **`essentialMetCount`:** `1/3`
- **`verificationRatePct`:** `33.3%` (`1/3`)
- **`band`:** `DEVELOPING`

---

## 5. Skill Gap Prioritization & Readiness Bands

For every skill where `p_s = NULL` or `p_s < requiredLevel`:
- `status`: `UNASSESSED` (`levelDeficit = NULL`) or `BELOW_REQUIRED` (`levelDeficit = requiredLevel − p_s`).
- Deterministic sort: `isEssential = true` first → largest `w_s × (1 − f_s)` for `BELOW_REQUIRED` → highest `requiredLevel` for `UNASSESSED` → alphabetical `skillName`.

### Readiness Bands — Deterministic Evaluation Precedence (First Match Wins)
Evaluate strictly top-to-bottom from rule 1 to rule 6:

| Precedence | Band | Exact Condition |
| :---: | --- | --- |
| 1 | `UNAVAILABLE_NO_REQUIREMENTS` | `\|S\| = 0` |
| 2 | `NO_SKILL_EVIDENCE` | `\|S_A\| = 0` (given `\|S\| > 0`) |
| 3 | `READY` | `conservativeFulfillmentScore ≥ 85.0` ∧ `essentialMetCount == essentialTotalCount` ∧ `skillCoveragePct ≥ 80.0` |
| 4 | `APPROACHING_READY` | `conservativeFulfillmentScore ≥ 65.0` ∧ `skillCoveragePct ≥ 70.0` |
| 5 | `DEVELOPING` | `conservativeFulfillmentScore ≥ 35.0` |
| 6 | `EARLY_STAGE` | All remaining cases (`\|S_A\| > 0` and `conservativeFulfillmentScore < 35.0`) |

**Unassessed optional skills policy:**
- An unassessed **essential** skill **always** blocks `READY` (`essentialMetCount < essentialTotalCount`).
- An unassessed **optional** skill does **not** automatically block `READY` **if** all three guardrails still hold (`conservativeFulfillmentScore ≥ 85.0`, `skillCoveragePct ≥ 80.0`, and all essential skills met). If unassessed optional skills push coverage below `80%` or fulfillment below `85%`, `READY` is blocked.
