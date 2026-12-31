# SkillPilot — Phase 4: Career Suitability Methodology (`suitability-v1`)

**Status:** PROPOSED methodology (Stage 4.0 revised design — not implemented)  
**Engine Purpose:** Estimate how well a career aligns with a university student's **exploratory interests, work values, and field-of-study background**, strictly independent of current skill proficiency or career readiness.

> **Psychometric Disclaimer:** Original SkillPilot exploratory items (`sp-discovery-v1`) are grounded in Holland RIASEC theory, **not** a psychometrically validated instrument. Suitability outputs are transparent exploratory guidance only and must never be presented as career-success probabilities or validated psychological scores.

---

## 1. Fundamental Principle & Exclusions

> **Core rule:** Interest and academic alignment are **not** skill proficiency. Higher qualification level is **not** automatically higher career suitability.

### Valid Suitability Inputs
1. **RIASEC Interest Profile (`riasecScores`):** `0.00–100.00` exploratory scores (`R`, `I`, `A`, `S`, `E`, `C`), `NULL` when `< 2/3` Level 1 items answered.
2. **Work Values Profile (`workValues`):** `0.00–100.00` scores for `AUTONOMY`, `COLLABORATION`, `STABILITY`, `IMPACT`, `CREATIVITY`, `TECHNICAL_DEPTH`.
3. **Field of Study (`academicProfile.majorFieldOfStudy`):** Compared against `career_education_profiles`. Qualification level (`degreeLevel`) is reported separately as informational metadata (see Section 3.3).

### Explicitly Excluded from Suitability
- **Skill evidence (`activeSkillEvidence`)** — Readiness Engine only.
- **Verification status / evidence source** — Readiness metadata only.
- **Legacy `user_skills` / V5 `fitScore`** — isolated historical baseline.
- **Legacy `career_orientation_profiles`** — excluded to avoid double-counting correlated signals with RIASEC.
- **Additive degree-level bonus** — removed; holding a Master's or PhD does not automatically make a student more suited to an entry-level or unrelated ICT role.
- **Explicit career dismissal (`NOT_FOR_ME`)** — if supported later as a filter flag, expose separately as `userPreferenceStatus`.

---

## 2. Configurable Weights (`suitability-v1`)

Stored in a versioned configuration table (`PROPOSED: phase4_scoring_configurations`), summing strictly to `1.00`:

| Dimension | Default Weight | Student Input | Career Reference | Behavior if Missing |
| --- | :---: | --- | --- | --- |
| `riasec_alignment` | **`0.55`** | `latestInterestProfile.riasecScores` | Approved `career_riasec_profiles` (normalized `0–100`) | Excluded from denominator; coverage reduced |
| `work_values_alignment` | **`0.20`** | `latestInterestProfile.workValues` | Curated `career_work_value_profiles` (`PROPOSED`, `0–100`) | Excluded from denominator; coverage reduced |
| `academic_alignment` | **`0.25`** | `academicProfile.majorFieldOfStudy` | `career_education_profiles` | Excluded from denominator; coverage reduced |

*Double-counting note:* Both RIASEC and Work Values originate from Level 1 (`student_interest_profiles`), so Work Values is capped at `0.20` and targets **work environment preferences** rather than **activity types**.

---

## 3. Dimension Formulas, Alternatives & Worked Examples

### 3.1 Dimension A — RIASEC Alignment (`S_R`)

#### Comparability & Normalization Caveats
- Student scores come from **original exploratory SkillPilot items** (`0–4` Likert → `0–100`).
- Occupational source scores in `okb_source_riasec_profiles` use **O*NET `1.00–7.00` occupational interest ratings**.
- While both use the six Holland RIASEC constructs, they are **not** norm-equated or empirically validated as measurement-invariant.
- Linear normalization `c_d = ((c_raw − 1.0) / 6.0) × 100.0` (when `sourceScale = ONET_1_7`) maps the range linearly to `[0, 100]` but **cannot** correct differences in elevation, variance, or rater distribution (e.g., a student rating every item `4/4` produces uniform `100`s). `sourceScale` must always be stored alongside every result.

#### Comparison of Deterministic Similarity Alternatives

| Method | Formula | Strengths | Trade-offs / Limitations |
| --- | --- | --- | --- |
| **Selected (`suitability-v1`): Salience-Weighted MAE Similarity** | `sim_d = max(0, 100 − \|u_d − c_d\|)`, `w_d = max(20, c_d)`, `S_R = Σ(w_d·sim_d) / Σw_d` | Bounded `[0, 100]`, defined on flat/zero vectors, easy for students to understand, emphasizes defining career dimensions | Sensitive to student *elevation* (flat-high `80`s can look reasonably similar to moderate careers) |
| Alternative A: Cosine Similarity | `(u · c) / (‖u‖ · ‖c‖) × 100` | Captures profile *shape* independently of elevation | Undefined on zero vectors; hides magnitude mismatch (`(20,40)` matches `(50,100)` perfectly!) |
| Alternative B: Equal-Weight Euclidean (`100 − RMSE`) | `100 − sqrt((1/\|E\|) Σ (u_d − c_d)²)` | Penalizes single large mismatches harder than MAE | Treats defining (`c=95`) and minor (`c=10`) career dimensions equally |

| Floor Setting | `w_d` Formula | Minor-Dim Mismatch (`c_S=5`, `u_S=95`, `sim_S=10`) | Core-Dim Mismatch (`c_I=95`, `u_I=10`, `sim_I=15`) | Trade-off |
| --- | --- | :---: | :---: | --- |
| Floor `0` (pure `c_d`) | `c_d` | **`98.39`** (`Σw=280`) | **`72.63`** (`Σw=295`) | Near-zero career dimensions almost vanish |
| Floor `10` | `max(10, c_d)` | **`96.84`** (`Σw=285`) | **`72.63`** (`Σw=295`) | Very light penalty on minor-dimension mismatches |
| **Floor `20` (proposed)** | **`max(20, c_d)`** | **`93.90`** (`Σw=295`) | **`72.63`** (`Σw=295`) | **Balanced: minor dims stay visible (`≥20`) while defining dims remain dominant (`4.75×` at `c=95`)** |
| Floor `30` | `max(30, c_d)` | **`91.15`** (`Σw=305`) | **`73.52`** (`Σw=305`) | Begins diluting defining dimensions |
| Equal weight | `100` | **`85.00`** | **`85.83`** | Hides defining `I` mismatch behind 5 minor traits |

*Ranking sensitivity note (two-career worked comparison):*
- Student `u = [R=35, I=90, A=30, S=95, E=35, C=80]`
- **Career A** (low `S=5`): `[35, 95, 30, 5, 35, 80]` → `sim_A = [100, 95, 100, 10, 100, 100]`
- **Career B** (moderate `S=35`): `[35, 95, 30, 35, 35, 75]` → `sim_B = [100, 95, 100, 40, 100, 95]` (since `min(c_B) = 30`, `Σw_B = 305` and score is unchanged across floors `0..30`)

| Floor | Career A Score | Career B Score | Higher-Ranked |
| :---: | :---: | :---: | :---: |
| `0` | **`96.70`** (`27075/280`) | `90.33` (`27550/305`) | Career A (#1) |
| `10` | **`95.18`** (`27125/285`) | `90.33` (`27550/305`) | Career A (#1) |
| **`20` (provisional default)** | **`92.29`** (`27225/295`) | `90.33` (`27550/305`) | Career A (#1) |
| `30` | `89.59` (`27325/305`) | **`90.33`** (`27550/305`) | **Career B (#1 — Rank Flip!)** |

*Governance note:* The default floor of **`20`** is a **provisional configurable default** (`riasec_weight_floor` in `phase4_scoring_configurations`), **not** claimed as empirically optimal. It should be reviewed once empirical calibration data is available.

#### Provisional Elevation-Warning Threshold
- `elevationWarning` is **`true`** when `≥ 4` student RIASEC dimensions are non-null **and** `(max(u_d) − min(u_d)) < 10.0` (strict `<`).
- Status: **PROVISIONAL** (configurable as `elevation_warning_spread_threshold` in `phase4_scoring_configurations`; not empirically validated).
- Boundary behavior: `9.99 → true`, `10.00 → false`, `10.01 → false`.

#### Eligibility & Missing Data
Let `E = { d ∈ {R,I,A,S,E,C} : u_d ≠ NULL ∧ c_d ≠ NULL }`.
- If `|E| < 3` or no approved `career_riasec_profiles` row exists → **`S_R = NULL`** (`UNAVAILABLE`).
- Explicit `u_d = 0` IS included in `E` (`sim_d = 100 − c_d`). `NULL` is excluded.

#### Three Contrasting Numerical Examples (`c = [R=35, I=95, A=30, S=20, E=35, C=80]`, `w = [35,95,30,20,35,80]`, `Σw = 295`)

1. **Strong Alignment (`u = [25, 90, 40, 30, 45, 70]`):**
   - `sim = [90, 95, 90, 90, 90, 90]`
   - `Σ(w·sim) = 3150 + 9025 + 2700 + 1800 + 3150 + 7200 = 27025`
   - **`S_R = 27025 / 295 = 91.61`**
2. **Flat-High Elevation Student (`u = [80, 80, 80, 80, 80, 80]` — illustrates elevation limitation):**
   - `sim = [55, 85, 50, 40, 55, 85]`
   - `Σ(w·sim) = 1925 + 8075 + 1500 + 800 + 1925 + 6800 = 21025`
   - **`S_R = 21025 / 295 = 71.27`** *(flagged in UI/explanations when student profile spread `< 10` points so students recognize flat-response inflation)*
3. **Core-Dimension Mismatch (`u = [35, 10, 30, 20, 35, 80]` — matches 5 dims perfectly, mismatches defining `I`):**
   - `sim = [100, 15, 100, 100, 100, 100]`
   - `Σ(w·sim) = 3500 + 1425 + 3000 + 2000 + 3500 + 8000 = 21425`
   - **`S_R = 21425 / 295 = 72.63`** *(whereas equal-weight MAE would give `85.83`, masking the defining `I` mismatch!)*

**Missing Dimension vs. Explicit Zero (`u = [25, 90, 40, NULL, 0, 70]`, `|E| = 5`, `Σw = 275`):**
- `S` excluded; `E = 0` included (`sim_E = 65`).
- `Σ(w·sim) = 3150 + 9025 + 2700 + 2275 + 7200 = 24350` → **`S_R = 88.55`**, RIASEC coverage `5/6 (83.3%)`.

### 3.2 Dimension B — Work Values Alignment (`S_W`)

Let `V = {AUTONOMY, COLLABORATION, STABILITY, IMPACT, CREATIVITY, TECHNICAL_DEPTH}`.
- If `career_work_value_profiles` is absent for the career (baseline state at `4023af4`) OR `|E_V| < 2` → **`S_W = NULL`** (`UNAVAILABLE`).
- Otherwise: `S_W = (1 / |E_V|) · Σ_{v ∈ E_V} (100 − |u_v − c_v|)`.
- **Example:** `AUTONOMY |80−75|=5 (95)`, `TECHNICAL_DEPTH |90−95|=5 (95)`, `STABILITY |50−70|=20 (80)` → **`S_W = 90.00`**.

### 3.3 Dimension C — Academic Alignment (`S_A`)

Academic alignment is strictly separated into **two outputs**:
1. **Field-of-Study Alignment (`S_A = S_AF`):** numeric dimension contributing to Suitability (weight `0.25`).
2. **Qualification-Level Compatibility (`qualificationCompatibility`):** separate informational metadata (NOT a suitability bonus). At `4023af4`, neither `careers` nor `career_education_profiles` stores a required minimum degree level, so this field MUST report `NOT_EVALUATED_NO_CAREER_REQUIREMENT` (avoiding invented requirements).

#### Field-Name Normalization & Versioned Alias Governance (`academic-aliases-v1.0`)
To avoid fragile string matching, substring false positives (e.g., `"art"` matching `"artificial intelligence"`), or conflating related-but-distinct disciplines:
1. **Normalize:** `trim()` → lowercase → replace punctuation (`&`, `.`, `,`, `/`, `-`) with spaces → collapse whitespace → strip common degree prefixes/suffixes (`b.sc`, `bsc`, `bachelor of`, `m.sc`, `msc`, `degree in`, `major in`, `hons`, `honours`).
2. **Versioned Curated Alias Dictionary (`academic-aliases-v1.0` — exact lexical variants ONLY; no fuzzy/ML guessing):**
   - `"cs"`, `"comp sci"`, `"computer science"` → `"computer_science"`
   - `"se"`, `"software eng"`, `"software engineering"` → `"software_engineering"`
   - `"it"`, `"info tech"`, `"information technology"` → `"information_technology"`
   - `"ds"`, `"data science"` → `"data_science"`
   - `"ce"`, `"computer eng"`, `"computer engineering"` → `"computer_engineering"`
   - **Explicit non-equivalence:** Related disciplines are **not** equated automatically (e.g., `"computer_science"` ≠ `"software_engineering"` ≠ `"computer_engineering"` ≠ `"information_technology"`).
   - **Ambiguous / generic labels:** Broad terms such as `"computing"`, `"engineering"`, `"science"`, or `"technology"` are **excluded** from automatic equivalence and map to `status = AMBIGUOUS_FIELD` (`S_A = NULL`, surfaced transparently without inventing a score).
   - **Reproducibility:** The alias dictionary version (`academicAliasVersion = "academic-aliases-v1.0"`) is recorded on every persisted evaluation and returned in every DTO.
3. **Match Rule:** Require **exact equality** on canonical keys between student `majorFieldOfStudy` and `career_education_profiles.field_of_study`.

#### Rules for `S_A` (No Degree-Level Bonus & No Invented Mismatch Score)
- Student `majorFieldOfStudy` is blank/null → **`S_A = NULL`**, `status = STUDENT_FIELD_MISSING` (excluded from denominator).
- Student `majorFieldOfStudy` matches an ambiguous/generic label → **`S_A = NULL`**, `status = AMBIGUOUS_FIELD` (excluded from denominator; distinct from mismatch and missing).
- Career has **zero** rows in `career_education_profiles` → **`S_A = NULL`**, `status = CAREER_EDUCATION_PROFILE_MISSING` (excluded from denominator).
- Both present, canonical alias match found (pick highest `relevance_score`):
  **`S_A = relevance_score × 100.0`**, `status = MATCHED`, `relevanceTier = PRIMARY | TRANSFERABLE | ADJACENT`.
- Both present, **no** canonical alias match found in an existing career education profile:
  - **`S_A = NULL`** *(no unsupported numeric score invented — e.g., an arbitrary `25.00` penalty is NOT used)*
  - **`status = UNRELATED_FIELD`** (distinct from missing and ambiguous states)
  - Excluded from the weighted Suitability denominator, reduces `coveragePct` (`dimCompleteness_A = 0.0`), and explicitly emits a `mismatchSignals` entry (e.g., `"Field of study 'Classical Literature' is outside mapped fields for this career"`).

#### Five Required Numerical Examples

| Case | Student | Career Education Profile | `S_A` | `status` | `qualificationCompatibility` |
| --- | --- | --- | :---: | --- | --- |
| 1. Relevant Bachelor's | Bachelor's, `CS` (→ `computer_science`) | `Computer Science` (`PRIMARY`, `0.90`) | **`90.00`** | `MATCHED` | `NOT_EVALUATED_NO_CAREER_REQUIREMENT` |
| 2. Relevant Master's | Master's, `Computer Science` | `Computer Science` (`PRIMARY`, `0.90`) | **`90.00`** *(no bonus)* | `MATCHED` | `NOT_EVALUATED_NO_CAREER_REQUIREMENT` |
| 3. Unrelated PhD | PhD, `Classical Literature` | Exists (`CS`, `SE`, `IT`) | **`NULL`** *(no invented penalty; mismatch flagged)* | `UNRELATED_FIELD` | `NOT_EVALUATED_NO_CAREER_REQUIREMENT` |
| 4. No academic info | Blank `majorFieldOfStudy` | Exists (`CS`, `SE`, `IT`) | **`NULL`** | `STUDENT_FIELD_MISSING` | `NOT_EVALUATED_NO_CAREER_REQUIREMENT` |
| 5. Missing career profile | Bachelor's, `Computer Science` | **Empty (0 rows)** | **`NULL`** | `CAREER_EDUCATION_PROFILE_MISSING` | `NOT_EVALUATED_NO_CAREER_REQUIREMENT` |

---

## 4. Overall Suitability Score, Coverage & Confidence

Let `A` be the set of non-`NULL` dimensions among `{riasec, work_values, academic}` with configured weights `W_k`.

- If `A = ∅`: `suitabilityScore = NULL`, `coveragePct = 0.0`, `confidence = INSUFFICIENT_EVIDENCE`.
- Otherwise:
  `suitabilityScore = ( Σ_{k ∈ A} W_k · S_k ) / ( Σ_{k ∈ A} W_k )`
  `coveragePct = ( Σ_{k ∈ A} W_k · dimCompleteness_k ) × 100.0` (where `dimCompleteness_R = |E|/6`, `dimCompleteness_W = |E_V|/6`, `dimCompleteness_A = 1.0`).

**Worked Example (Strong Alignment `S_R=91.61`, `S_W=90.00`, `S_A=90.00`):**
- Full weights: `0.55(91.61) + 0.20(90.00) + 0.25(90.00) = 50.39 + 18.00 + 22.50 = 90.89` (`coverage=100%`, `HIGH`).
- Without career work-value profile (`4023af4` baseline): `(0.55(91.61) + 0.25(90.00)) / 0.80 = 72.8855 / 0.80 = 91.11` (`coverage=80%`, `HIGH`).

### Confidence Bands (Independent of Score)
| Band | Criteria |
| --- | --- |
| `HIGH` | `riasec` available with `|E| ≥ 5`, `academic` available, and `coveragePct ≥ 70%` |
| `MEDIUM` | `coveragePct ≥ 45%` and at least 1 core dimension (`riasec` or `academic`) available |
| `LOW` | `coveragePct > 0%` and `< 45%` |
| `INSUFFICIENT_EVIDENCE` | `A = ∅` (`suitabilityScore = NULL`) |

### Structured Explanations
- `alignedSignals`: `sim_d ≥ 75` or `relevanceTier ∈ {PRIMARY, TRANSFERABLE}`.
- `mismatchSignals`: `sim_d < 50` or `status = UNRELATED_FIELD`.
- `missingDimensions`: explicit list distinguishing student-missing vs. career-profile-missing.
- `elevationWarning`: boolean flag when `≥ 4` student RIASEC dims are non-null and spread (`max − min`) `< 10.0` (PROVISIONAL configurable threshold).
