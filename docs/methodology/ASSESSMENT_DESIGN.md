# SkillPilot — Assessment Design Specification (Phase 1.2 — Locked Direction)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Design specification only (no code or migration changes).

---

## 1. Progressive 3-Level Assessment Strategy (`[DESIGN]`)

Do **not** force a compulsory 30–60 minute onboarding test. Use three progressive levels *(durations are UX targets, not psychometric standards)*:

| Level | Target UX Time | Required? | Content | Result Guarantee |
|---|---|---|---|---|
| **Level 1 — Quick Discovery** | ~3–5 min | Yes (onboarding) | Minimal academic profile, short original interest/activity items, basic ICT competency self-assessment, brief work-preference items | Preliminary Suitability & Readiness with **explicit exploratory disclaimer and evidence-coverage limits** |
| **Level 2 — Adaptive Discovery** | ~5–10 min | Optional | Targeted follow-up items triggered by ambiguous interest dimensions or closely tied career profiles | Higher evidence coverage; must maintain **cross-student scoring fairness** (normalize over each construct's defined scale, never penalizing students who received fewer items) |
| **Level 3 — Continuous Profiling** | Ongoing | Optional | Projects, certifications, coursework, practical tasks, internships/experience, and updated preferences | Incrementally updates Readiness & Suitability without repeating onboarding |

---

## 2. Instrument Strategy & Intellectual Property Rules

**Locked Decision (Phase 1.3):** **SkillPilot will use an original, short, progressive assessment as the primary implementation.** Long assessments (such as the 60-item O*NET Interest Profiler) are explicitly **out of scope** for the initial product.

- **Theoretical foundation only:** Holland RIASEC informs our interest construct design, **not** a claim of validated psychometric measurement.
- **No reproduced protected items:** O*NET provides occupational profiles and research foundations only — never copy or paraphrase protected O*NET Interest Profiler items.
- **Optional future alternative only:** The O*NET Interest Profiler Short Form (60 items, **CC BY-ND 4.0** verbatim / **O*NET Tools Developer License** for modifications) is retained solely as a possible future licensed alternative, **not** the current implementation plan.
- **Honest exploratory labeling:** Initial custom assessment outcomes must be explicitly labeled **exploratory** until empirical reliability and validity evidence exists (internal consistency, expert content review, test–retest).
- **No unvalidated item count lock:** Exact Level 1/Level 2 item counts will be justified in Phase 3 against construct coverage (each custom dimension must have balanced, non-skewed representation — avoiding the V5 `q-11` defect where all 4 options awarded `LEADERSHIP_OWNERSHIP`).
- **No self-claimed cognitive ability tests:** Validated ability testing requires professional test security and norms (AERA/APA/NCME 2014). Use explicit academic/practical competency evidence instead.

| Assessment Area | Strategy | License / Validation Constraint |
|---|---|---|
| **Occupational Interests (RIASEC-informed)** | **Original short exploratory SkillPilot items (PRIMARY)** | Custom items labeled **exploratory**; O*NET IP SF-60 kept only as optional future licensed alternative |
| **Work Preferences & Values** | Original concise items informed by O*NET Work Values / Context | Require content review & reliability check before non-exploratory claims |
| **Technical ICT Competencies** | Anchored `0–5` behavioral rubric mapped to O*NET/ESCO ICT skills | Distinguish `NULL` (unassessed) from `0` (explicit novice); store **orthogonal** source, verification status & provenance (never an ordinal ranking) |
| **Academic & Experience Evidence** | Structured profile capture (degree, coursework, projects, certs, internships) | Tagged with source, verification status, quality & provenance |

---

## 2. RIASEC Interest Measurement (`[INSTRUMENT]` + `[RESEARCH]`)

- **Six Holland Interest Dimensions:** **R**ealistic, **I**nvestigative, **A**rtistic, **S**ocial, **E**nterprising, **C**onventional.
- **O*NET Interest Profiler Short Form (60 items):** 10 items per RIASEC dimension, 5-point Likert response scale (`Strongly Dislike = 0` to `Strongly Like = 4` → raw dimension score `0–40`).
- **Important compliance rule:** If adopted under **CC BY-ND 4.0**, all 60 items, instructions, response labels, and scoring rules must be presented **without modification**, with full USDOL/ETA attribution.
- **Missing-data rule:** Incomplete dimension blocks must **not** be filled with zeros or population averages; compute a dimension score only when its minimum completion threshold is met (e.g., all 10 items required for verbatim standard scoring), otherwise mark the dimension `INCOMPLETE`.

---

## 3. Technical Competency Rubric (`[DESIGN]`)

To replace arbitrary unanchored 1–5 sliders, every ICT skill uses an explicit 6-state anchored scale:

| Level | Label | Behavioral Anchor |
|---:|---|---|
| `NULL` | Unassessed | Student has not rated or demonstrated this skill yet |
| `0` | No experience | Explicitly stated no prior exposure |
| `1` | Awareness | Recognizes concepts; completed intro reading/lecture |
| `2` | Guided practice | Completed tutorials or structured lab exercises |
| `3` | Independent academic | Built coursework or small personal project independently |
| `4` | Applied / Production | Delivered substantial project, internship, or team system |
| `5` | Advanced / Mentoring | Optimized complex systems or guided others |

---

## 4. Question Formats, Versioning & Missing Data

- **Immutable assessment versions:** Every published assessment carries an `assessment_version` (e.g., `riasec-onet-ip-sf60-v1`, `skillpilot-ict-rubric-v1`). Editing an item or option mapping creates a **new version** — historical `assessment_attempts` always link to the exact version administered.
- **Inactive items:** Deactivated questions remain in history and **never** contribute to active scoring (preserving Phase 3 invariant).
- **No silent imputation:** Missing responses reduce **evidence coverage**, never producing fabricated proficiency or interest scores.

---

## 5. Open Decisions (`[UNRESOLVED]`)

1. Final Level 1 / Level 2 original item wording, construct mapping, and expert content-validity review (Phase 3).
2. Minimum completion rules for partial saves vs. final scored submissions.
3. Optional peer/instructor verification workflow for project or certification evidence (Phase 3+).
