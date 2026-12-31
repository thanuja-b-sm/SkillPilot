# SkillPilot — Current Career Recommendation Methodology Audit

**Date:** 2026-12-28  
**Branch / HEAD:** `main` at `685254b` (`Merge pull request #1 from thanuja-b-sm/develop`, synchronized `0/0` with `origin/main`)  
**Mode:** **Strictly read-only audit** — zero source-code, schema, seed-data, algorithm, or UI changes.  
**Audience:** Engineering team, project owner, and academic reviewer / university lecturer.

---

## Executive Summary (For Academic / Lecturer Review)

SkillPilot currently recommends technology careers using a **transparent, deterministic, rule-based multi-criteria scoring engine** (`CareerMatchingEngineV5`, `"Deterministic Algorithm v5.0"`). It does **not** use machine learning, black-box embeddings, or probabilistic classifiers. Given identical student inputs and active configuration, it always produces the exact same scores, rankings, and explanations.

A student's profile is evaluated across **five weighted dimensions** summing to `100%`:
1. **Skill Fit (`35%`)** — compares self-assessed skill levels (`0–5`) against curated career skill requirements, giving essential skills a `1.25×` multiplier. Unassessed skills do **not** penalize the fit score directly; they reduce evidence coverage instead.
2. **Interest Alignment (`20%`)** — combines explicit career direction preferences (`INTERESTED`, `MAYBE`, `NOT_FOR_ME`) with selected domain interests. Marking a career `NOT_FOR_ME` excludes it from recommendations.
3. **Work Orientation Fit (`15%`)** — compares the student's 12-question assessment responses against each career's expected work-orientation profile using database-backed option mappings (`V35` `question_option_orientations`).
4. **Experience Relevance (`15%`)** — scores current job title / industry / transferable roles and years of experience using deterministic string matching and tenure brackets.
5. **Education Alignment (`15%`)** — scores field-of-study overlap and degree level using string matching and fixed degree bonuses.

**Crucial distinction — Fit Score vs. Confidence:**
- The **Fit Score (`0–100`)** is a weighted average *only over dimensions where the student supplied evidence* (dynamic evidence normalization).
- **Confidence (`HIGH`, `MEDIUM`, `LOW`, `INSUFFICIENT_EVIDENCE`)** is an **independent measure of evidence coverage** — *not* a statistical probability that the student will succeed in the career.

**Honest limitations for academic evaluation:**
- SkillPilot's current questionnaire and scoring weights are **expert-authored heuristic engineering rules**, **not** a psychometrically validated instrument (no Cronbach's α, factor analysis, longitudinal cohort study, or external career-counselor validation has been conducted yet).
- **No Holland RIASEC, Person–Environment Fit theory model, or ESCO taxonomy** is implemented in runtime code.
- **O*NET 31.1 and BLS 2025** provide occupational taxonomy and U.S. labour-market reference context — they are **not** psychometric assessment tests and are **not** used as matching penalties.

---

## 1. End-to-End Recommendation Pipeline Diagram

```mermaid
flowchart TD
    subgraph Student["1. Student Evidence Inputs"]
        Q[12-Question Assessment<br/>48 single-select options]
        S[Self-Assessed Skills<br/>0-5 or NULL unassessed]
        I[Interests & Career Preferences<br/>INTERESTED / MAYBE / NOT_FOR_ME]
        E[Education & Degree Level]
        X[Experience, Title & Industry]
    end

    subgraph Ev["2. Evidence Consolidation (CareerEvidenceService)"]
        Q --> QOO[(V35 question_option_orientations<br/>59 rows; skips inactive Qs)]
        QOO --> OS[Orientation Scores 0-100<br/>binary hit count / relevant Qs]
        S --> SM[Skill Map<br/>preserves NULL vs explicit 0]
    end

    subgraph Match["3. CareerMatchingEngineV5 (config-v5.0)"]
        SM --> SF[SkillFitCalculator<br/>w = 0.35]
        I --> IA[InterestAlignmentCalculator<br/>w = 0.20]
        OS --> OF[OrientationFitCalculator<br/>w = 0.15]
        X --> ER[ExperienceRelevanceCalculator<br/>w = 0.15]
        E --> EA[EducationAlignmentCalculator<br/>w = 0.15]
        SF & IA & OF & ER & EA --> NORM[Dynamic Normalization<br/>Σ(score × w) / Σ(active w)]
        SF & IA & OF & ER & EA --> CONF[ConfidenceCalculator<br/>Evidence Coverage 0-100]
    end

    subgraph Out["4. Persistence & Explanation"]
        NORM & CONF --> EXP[CareerRecommendationExplainer<br/>Fit Label / Level / Strengths / Gaps]
        EXP --> RANK[Deterministic Ranker<br/>excluded → score → conf → interest → id]
        RANK --> DB[(recommendation_runs +<br/>recommendation_results)]
    end
```

---

## 2. Assessment Design & Question/Option Inventory

Source: `backend/src/main/resources/db/migration/V16__golden_development_dataset_reset.sql` (lines 340–352) and `V35__question_option_orientation_mappings.sql` (lines 24–95).

- **Total seeded active questions:** `12` (all `type = 'single'`, `is_active = TRUE`).
- **Total options:** `48` (`4` options per question: `opt-N-1` through `opt-N-4`).
- **Total DB-backed orientation mappings (`V35`):** `59` rows in `question_option_orientations` (`mapping_version = 'v1'`, all `weight = 1.00`).
- **Inactive question handling:** `CareerEvidenceService.java:411-413` explicitly skips answers where `question.isActive == false` while preserving historical answer rows.
- **`question_skill_mappings`:** Editable in Admin for governance/inspection, **NOT consumed by `CareerMatchingEngineV5`** or `CareerEvidenceService`.

| QID | Section | Question Text | Option → Orientation Dimension Mappings (`V35`, all `weight = 1.00`) |
|---|---|---|---|
| `q-1` | Problem Solving & Analysis | When faced with an ambiguous, complex problem, what is your natural starting approach? | `opt-1-1` → `ANALYTICAL`; `opt-1-2` → `PEOPLE`; `opt-1-3` → `EXPLORATORY`, `ANALYTICAL`; `opt-1-4` → `STRUCTURED_EXECUTION` |
| `q-2` | Work Style & Craft | Which type of tangible technical output gives you the greatest sense of accomplishment? | `opt-2-1` → `SYSTEMS`; `opt-2-2` → `CREATIVE`; `opt-2-3` → `SYSTEMS`, `ANALYTICAL`; `opt-2-4` → `SYSTEMS` |
| `q-3` | Data & Insights | How do you prefer to interact with data in your day-to-day workflow? | `opt-3-1` → `ANALYTICAL`; `opt-3-2` → `ANALYTICAL`; `opt-3-3` → `SYSTEMS`; `opt-3-4` → `CREATIVE` |
| `q-4` | Design & Innovation | When evaluating a digital product or feature, what draws your focus first? | `opt-4-1` → `PEOPLE`, `CREATIVE`; `opt-4-2` → `CREATIVE`; `opt-4-3` → `EXPLORATORY`; `opt-4-4` → `SYSTEMS` |
| `q-5` | Architecture & Systems | When considering how large technical systems operate, what interests you most? | `opt-5-1` → `SYSTEMS`; `opt-5-2` → `SYSTEMS`; `opt-5-3` → `SYSTEMS`; `opt-5-4` → `CREATIVE` |
| `q-6` | Precision & Rigor | In your project work, what area of precision do you prioritize most? | `opt-6-1` → `STRUCTURED_EXECUTION`; `opt-6-2` → `ANALYTICAL`; `opt-6-3` → `STRUCTURED_EXECUTION`; `opt-6-4` → `CREATIVE` |
| `q-7` | Communication & Impact | How do you prefer to articulate and present your technical work? | `opt-7-1` → `ANALYTICAL`, `PEOPLE`; `opt-7-2` → `PEOPLE`; `opt-7-3` → `STRUCTURED_EXECUTION`; `opt-7-4` → `STRUCTURED_EXECUTION` |
| `q-8` | Team Dynamics | In what collaborative setting do you feel you contribute the highest value? | `opt-8-1` → `PEOPLE`; `opt-8-2` → `SYSTEMS`; `opt-8-3` → `SYSTEMS`; `opt-8-4` → `ANALYTICAL` |
| `q-9` | Exploration & Research | When exploring new technologies or methods, what is your preferred approach? | `opt-9-1` → `EXPLORATORY`; `opt-9-2` → `EXPLORATORY`; `opt-9-3` → `CREATIVE`, `EXPLORATORY`; `opt-9-4` → `SYSTEMS` |
| `q-10` | Execution & Method | What kind of operational structure brings out your highest quality output? | `opt-10-1` → `STRUCTURED_EXECUTION`; `opt-10-2` → `STRUCTURED_EXECUTION`; `opt-10-3` → `STRUCTURED_EXECUTION`, `CREATIVE`; `opt-10-4` → `STRUCTURED_EXECUTION`, `ANALYTICAL` |
| `q-11` | Ownership & Direction | Which aspect of project ownership appeals to you most as your career grows? | `opt-11-1` → `LEADERSHIP_OWNERSHIP`; `opt-11-2` → `LEADERSHIP_OWNERSHIP`, `CREATIVE`; `opt-11-3` → `LEADERSHIP_OWNERSHIP`, `ANALYTICAL`; `opt-11-4` → `LEADERSHIP_OWNERSHIP`, `SYSTEMS` |
| `q-12` | Intellectual Curiosity | Which category of problems keeps you most engaged over the long term? | `opt-12-1` → `ANALYTICAL`; `opt-12-2` → `ANALYTICAL`; `opt-12-3` → `CREATIVE`, `PEOPLE`; `opt-12-4` → `SYSTEMS` |

### Key Assessment Findings
- **Six custom internal orientation dimensions** (NOT standardized psychological constructs): `ANALYTICAL`, `SYSTEMS`, `CREATIVE`, `PEOPLE`, `EXPLORATORY`, `STRUCTURED_EXECUTION`, `LEADERSHIP_OWNERSHIP` *(actually **7** dimensions in `WorkOrientationDimension`)*.
- **Subtle implementation gap (`CareerEvidenceService.java:386-399`):** `question_option_orientations.weight` exists in SQL, but `buildWorkOrientationSignals` ignores the column and performs unweighted hit counting (`+1`). All V35 rows currently have `weight = 1.00`, so current results are unaffected, but future weight changes in the DB would be silently ignored.
- **Static fallback retained (`CareerEvidenceService.java:56-130`):** `OPTION_ORIENTATION_MAP` still exists in Java and is used only if `question_option_orientations` is empty or the repository is null (e.g., isolated unit tests).
- **Uneven dimension coverage:** `SYSTEMS` and `ANALYTICAL` appear across many options/questions, whereas `LEADERSHIP_OWNERSHIP` appears exclusively in `q-11` (all 4 options).

---

## 3. Student Evidence Collection & Transformation

| Evidence Type | Source Tables | Reaches V5 Engine? | Transformation / Caveat |
|---|---|---|---|
| **Technical Skills** | `user_skills` (`current_level`) | **Yes** (`SkillFitCalculator`) | `NULL` = unassessed (no penalty, reduces coverage); `0` = explicit zero (negative evidence); `1–5` = assessed. |
| **Career Preferences** | `user_career_interests` | **Yes** (`InterestAlignmentCalculator`) | `INTERESTED = 100`, `MAYBE = 60`, neutral = `50`, `NOT_FOR_ME` / `DISMISSED` = excluded (`fitScore = 0`). |
| **Domain Interests** | `user_interest_domains` | **Yes** (`InterestAlignmentCalculator`) | Case-insensitive substring match against `career.category` and `career.title` (`100` match / `30` non-match). |
| **Work Orientation** | `user_question_answers` + `question_option_orientations` | **Yes** (`OrientationFitCalculator`) | `min(100, (hits / totalRelevantQuestionsForDim) × 100)`, rounded to 1 decimal. |
| **Education** | `users.{degreeLevel, majorFieldOfStudy, education}` | **Yes** (`EducationAlignmentCalculator`) | Substring match against `career_education_profiles.field_of_study` + degree bonus (`+10` PhD, `+8` Master, `+5` Bachelor, `+2` Associate/Diploma/Bootcamp). |
| **Experience** | `users.{currentJobTitle, currentIndustry, experienceYears, relevantExperienceYears}` | **Yes** (`ExperienceRelevanceCalculator`) | Substring match against career title / typical roles / transferable roles + tenure brackets. |
| **Question-Skill Mappings** | `question_skill_mappings` | **No (ignored)** | Editable in Admin UI; not consumed by V5 scoring. |
| **Market Observations (BLS)** | `market_observations` | **No (ignored by design)** | Displayed alongside career details only; never penalizes student fit. |

---

## 4. Career / Occupation Profiles & Crosswalk

- **Active seeded catalog:** `12` careers (`10` `PRIMARY_DEMO` + `2` `RETAINED_OUT_OF_SCOPE`: `ui-ux-designer`, `bi-analyst`).
- **Competency tables:** `career_skill_requirements` (`92` seeded rows), `career_orientation_profiles`, `career_education_profiles`, `career_transferable_roles`, `career_typical_roles`.
- **Crosswalk (`V36__phase3_career_crosswalk_reconstruction.sql`):**
  - Historical `ESCO` rows retained as `HISTORICAL_RETIRED_PROVIDER`.
  - Erroneous V26 O*NET codes preserved as `SUPERSEDED_INCORRECT_CODE` (`machine-learning-engineer: 15-2099.01`, `cloud-devops-engineer: 15-1254.00`).
  - Replaced with legitimate one-to-many O*NET `31.1` and BLS 6-digit SOC (`NEM-2025`) mappings with explicit `review_status` (`VERIFIED`, `VERIFIED_AGAINST_31_1`, `PENDING_REVIEW`, `PROVISIONAL_SHARED_SOC`, `PROVISIONAL_ONE_TO_MANY`).
- **Publishing integrity (Phase 4 Checkpoint B):** `CareerMarketPublishingService.publishApprovedRecords(...)` preserves actual confidence (`HIGH`/`MEDIUM`/`LOW`), `sourceVersion`, `reviewStatus`, validates `staged_skills_json`, refuses unresolved skills, preserves manually curated requirements, protects existing career descriptions/categories from blank overwrites, and defaults new ingested careers to `demo_scope = 'SECONDARY'`.

---

## 5. Exact V5 Matching Formulas & Weights

### 5.1 Top-Level Dynamic Normalization (`CareerMatchingEngineV5.java:35-39, 162-207`)
Runtime weights default to the constants below and can be overridden by the active row in `matching_configurations` via `MatchingConfigGovernanceService.getActiveConfiguration()`.

| Dimension | Default Constant | Weight |
|---|---|---:|
| Skill Fit | `WEIGHT_SKILL` | `0.35` |
| Interest Alignment | `WEIGHT_INTEREST` | `0.20` |
| Work Orientation Fit | `WEIGHT_ORIENTATION` | `0.15` |
| Experience Relevance | `WEIGHT_EXPERIENCE` | `0.15` |
| Education Alignment | `WEIGHT_EDUCATION` | `0.15` |

$$\text{fitScore} = \begin{cases} 0 & \text{if } \text{activeWeightSum} = 0 \text{ or } \text{isExcluded} \\ \text{clamp}\!\left(\text{round}\!\left(\frac{\sum_{d \in \text{active}} s_d \cdot w_d}{\sum_{d \in \text{active}} w_d}\right),\, 0,\, 100\right) & \text{otherwise} \end{cases}$$

### 5.2 Sub-Calculator Formulas

1. **Skill Fit (`SkillFitCalculator.java:21-110`):**
   - `multiplier = 1.25` if `isEssential`, else `1.0`.
   - For each *assessed* required skill: `earned += min(currentLevel, requiredLevel) × multiplier`; `max += requiredLevel × multiplier`.
   - `score = (earned / max) × 100` (clamped `0–100`).
   - `skillCoverage = (assessedCount / totalRequirements) × 100`.

2. **Interest Alignment (`InterestAlignmentCalculator.java:63-112`):**
   - `prefScore`: `INTERESTED=100`, `MAYBE=60`, neutral=`50`.
   - `domainScore`: `100` if substring match with `career.category` or `career.title`, else `30`.
   - Both present: `0.60 × prefScore + 0.40 × domainScore`; single present: uses that score directly.

3. **Orientation Fit (`OrientationFitCalculator.java:46-75`):**
   - Missing career orientation profiles: baseline `50.0` (`hasEvidence = true`).
   - Per expected profile dimension:
     - `alignmentRatio = 1.0` if `userScore >= expected`, else `max(0, 1 - (expected - userScore) / 100)`.
   - Weighted average: `Σ(alignmentRatio × 100 × importanceWeight) / Σ(importanceWeight)`.

4. **Education Alignment (`EducationAlignmentCalculator.java:56-97`):**
   - Default accredited baseline: `55.0` (`GENERAL_HIGHER_ED`).
   - Substring match with `career_education_profiles.field_of_study`: `bestMatch.relevanceScore × 100` (fallback `0.8 × 100`).
   - Degree modifier: Doctor/PhD `+10`, Master `+8`, Bachelor `+5`, Associate/Bootcamp/Diploma `+2`. Clamped `0–100`.

5. **Experience Relevance (`ExperienceRelevanceCalculator.java:55-124`):**
   - `roleScore`: `DIRECT=100` (substring match on career title or typical roles), `TRANSFERABLE=relevanceScore×100`, `INDUSTRY=75`, `GENERAL=40`.
   - `relScore`: `≥5y:100`, `≥3y:85`, `≥1y:70`, `0:0`. `totScore`: `≥5y:80`, `≥3y:65`, `≥1y:50`, `<1y:30`. `yearsScore = max(relScore, totScore)`.
   - `compositeScore = 0.65 × roleScore + 0.35 × yearsScore`.

### 5.3 Confidence, Labels & Deterministic Ranking

- **Confidence (`ConfidenceCalculator.java:52-104`):**
  - `weightedCoverage = 0.35×(skillCoverage/100) + 0.20×I(interest) + 0.15×I(orient) + 0.15×I(exp) + 0.15×I(edu)` × `100`.
  - `INSUFFICIENT_EVIDENCE`: `activeDimensions == 0` or `coverage < 15%`.
  - `HIGH`: `activeDimensions >= 4` and (`skillCoverage >= 50%` or `orientationHasEvidence`) and `coverage >= 65%`.
  - `MEDIUM`: `coverage >= 40%` and `activeDimensions >= 2`.
  - `LOW`: otherwise.
  - **Important note:** `ConfidenceCalculator` uses hardcoded default weights (`0.35/0.20/0.15/0.15/0.15`) even if `matching_configurations` overrides the scoring weights in `CareerMatchingEngineV5`.
- **Fit Labels & Recommendation Levels (`CareerRecommendationExplainer.java:81-104`):**
  - `STRONG FIT` / `STRONG_MATCH`: `fitScore ≥ 80` (`HIGH`/`MEDIUM` confidence)
  - `GOOD FIT` / `GOOD_MATCH`: `fitScore ≥ 65` (`HIGH`/`MEDIUM` confidence)
  - `POSSIBLE FIT` / `POSSIBLE_MATCH`: `fitScore ≥ 50` (or `≥ 65` with `LOW` confidence)
  - `LOW FIT` / `LOW_MATCH`: `fitScore < 50`
- **Ranking tie-breakers (`CareerMatchingEngineV5.java:267-293`):**
  1. Non-excluded before excluded (`NOT_FOR_ME`)
  2. `fitScore` descending
  3. Confidence priority descending (`HIGH > MEDIUM > LOW > INSUFFICIENT_EVIDENCE`)
  4. Interest Alignment score descending
  5. `careerId` ascending (deterministic tie-breaker)

---

## 6. Validation Evidence vs. Vocational Validity

| Validation Type | Status | Evidence |
|---|---|---|
| **Software correctness & determinism** | **Verified** | Backend suite (`290` tests in Phase 4 / CI green `fb1b500`), `AssessmentMappingIntegrityTest`, `QuestionnaireCardinalityTest`, `V5RepresentativeProfilesValidationTest` (9 synthetic profiles), `CrossJourneyValidationIntegrationTest` (6/6 MySQL 8), Playwright E2E (9/9). |
| **Psychometric validity (reliability / factor structure)** | **Not performed** | No Cronbach's α, test–retest reliability study, or construct validation exists. |
| **External expert / career-counselor validation** | **Not performed** | Weights and career orientation/education thresholds are heuristic engineering defaults. |
| **Real-world longitudinal outcome validation** | **Not performed** | No placement, satisfaction, or career-retention outcome data exists. |

---

## 7. Standards & Frameworks Actually Implemented

| Standard / Framework | Implemented in Runtime? | Evidence / Honest Status |
|---|---|---|
| **O*NET Content Model (`31.1`)** | **Partial (taxonomy & crosswalk only)** | Used for occupation codes, titles, descriptions, skills, and staged imports — **not** as a psychometric test. |
| **BLS SOC / OEWS / Projections (`2025`)** | **Partial (US market reference only)** | Used strictly for U.S. wage percentiles (P25/P50/P75) and employment projections — never used in matching math. |
| **Holland RIASEC** | **No** | Zero runtime code references. |
| **Person–Environment (P–E) Fit** | **Conceptual only** | Weighted dimension comparison resembles informal P–E fit, but is not calibrated to any formal P–E instrument. |
| **ESCO** | **Retired / Historical only** | Historical V26 rows preserved as `HISTORICAL_RETIRED_PROVIDER`. |

---

## 8. Gaps, Risks & Recommendations

1. **Ignored `question_option_orientations.weight` column** (`CareerEvidenceService.java:386-399`) — future DB weight tuning will have no effect unless consumed explicitly.
2. **`ConfidenceCalculator` does not read dynamic `matching_configurations` weights** — can diverge from `CareerMatchingEngineV5` if an Admin alters weights.
3. **Substring matching fragility** — `InterestAlignmentCalculator`, `EducationAlignmentCalculator`, and `ExperienceRelevanceCalculator` rely on simple `.contains()` checks (e.g., short tokens or synonym mismatches can produce false positives/negatives).
4. **Skewed `LEADERSHIP_OWNERSHIP` question coverage** — measured only by `q-11`, where every option awards `LEADERSHIP_OWNERSHIP`, so any answer to `q-11` scores `100%` on that dimension!
5. **`question_skill_mappings` disconnected from V5** — clearly keep labeled as governance/metadata unless a separately validated scoring design is approved.
6. **Heuristic weights lack empirical calibration** — should be presented in academic reports as a transparent **prototype multi-criteria decision model**, not a validated psychometric assessment.

---

## 9. Primary File References

- `backend/src/main/java/com/skillpilot/service/matching/CareerMatchingEngineV5.java`
- `backend/src/main/java/com/skillpilot/service/matching/SkillFitCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/InterestAlignmentCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/OrientationFitCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/EducationAlignmentCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/ExperienceRelevanceCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/ConfidenceCalculator.java`
- `backend/src/main/java/com/skillpilot/service/matching/CareerRecommendationExplainer.java`
- `backend/src/main/java/com/skillpilot/service/CareerEvidenceService.java`
- `backend/src/main/java/com/skillpilot/service/market/CareerMarketPublishingService.java`
- `backend/src/main/resources/db/migration/V16__golden_development_dataset_reset.sql`
- `backend/src/main/resources/db/migration/V35__question_option_orientation_mappings.sql`
- `backend/src/main/resources/db/migration/V36__phase3_career_crosswalk_reconstruction.sql`
- `backend/src/test/java/com/skillpilot/service/matching/V5RepresentativeProfilesValidationTest.java`
