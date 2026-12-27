# SkillPilot — Matching Model Design Specification (Phase 1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Design specification only (no code or V5 changes).

---

## 1. Two Independent Models (`[DESIGN]`)

SkillPilot's redesigned matching architecture outputs **two separate, non-combined scores** for every ICT occupation. Neither score is a probability of hiring or career success.

### Model 1 — Career Suitability (`0–100`)
Measures how well an occupation fits a student's interests, preferences, and work values — **independent of current technical skill gaps**.

| Component | Signal | Proposed Method | Notes |
|---|---|---|---|
| **RIASEC Interest Alignment** | Student 6-dim vector vs. O*NET occupation RIASEC vector | Cosine similarity or normalized Euclidean distance (evaluate both in Phase 2 benchmark!) | Both vectors must share the same 6-dim RIASEC scale; incomplete vectors return `INSUFFICIENT_EVIDENCE` |
| **Work Values & Preferences** | Student value priorities vs. O*NET Work Values / Context | Weighted alignment ratio over completed value items | Optional; missing values reduce coverage rather than penalizing fit |
| **Explicit Career Intent** | `INTERESTED` / `MAYBE` / `NOT_FOR_ME` | Hard exclusion gate for `NOT_FOR_ME`; soft tie-breaker or bounded preference signal *(TBD)* | Must never overwrite interest similarity silently |

### Model 2 — Current Career Readiness (`0–100`)
Measures how prepared the student is **today** against the occupation's curated ICT competency requirements.

| Component | Signal | Proposed Method | Notes |
|---|---|---|---|
| **Technical Competency Coverage & Level Fit** | Assessed `0–5` skills vs. required `1–5` levels (essential vs. optional) | Weighted-sum MCDA (`min(current, required) / required × weight`) with **separate** coverage % | `NULL` unassessed skills reduce coverage, never fabricated as `0` |
| **Evidence Quality / Verification** | Self-assessed vs. project/certification/coursework evidence | Reported transparently alongside score (avoid opaque unvalidated multipliers) | Prevents inflated self-ratings from masquerading as verified readiness |
| **Academic & Experience Alignment** | Relevant degree/coursework, internships, projects | Structured requirement-match flags + optional weighted sub-score | Missing work experience is **not** negative evidence for early-year students |

---

### Orthogonal Readiness Evidence Model (`[DESIGN]` — Revised Phase 1.3)

**Do NOT treat evidence sources as an ordinal proficiency hierarchy.** For example, holding a certification does **not** automatically prove higher practical proficiency than a strong personal project. Store four **independent** attributes per competency record:

| Attribute | Allowed Values | Purpose |
|---|---|---|
| **Proficiency level** | `0–5` (anchored rubric) or `UNASSESSED` (`NULL`) | Estimated capability level (never infer `0` from `NULL`) |
| **Evidence source** | `SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION` | *Where* the claim came from (categorical, **not** ranked!) |
| **Verification status** | `UNVERIFIED`, `PARTIALLY_VERIFIED`, `VERIFIED` | Whether an independent party/system checked the evidence |
| **Quality & provenance** | Free-text/structured link, timestamp, issuer, optional reviewer notes | Auditability and student-facing explanation |

---

## 2. Weight Elicitation & Sequencing (`[RESEARCH]` — Revised Phase 1.3)

**No arbitrary weights may be described as validated.** Weight lifecycle follows three strict phases:
- **Phase 4:** Implements **configurable provisional weights** in `matching_configurations` (shared across scoring & confidence engines — zero hardcoded divergence).
- **Phase 5:** Conducts **AHP pairwise expert elicitation** (`CR < 0.10`), consistency analysis, ±10–20% sensitivity analysis, and benchmark validation (`Precision@K`, `Recall@K`, `NDCG@K`).
- **Phase 6:** Activates the **expert-approved configuration** in student-facing UI behind a feature flag.

---

## 3. Evidence Coverage & Confidence (Independent of Score)

- Every result reports **four distinct values**:
  1. `suitabilityScore` (`0–100` or `null` if insufficient evidence)
  2. `suitabilityConfidence` (`HIGH` / `MEDIUM` / `LOW` / `INSUFFICIENT_EVIDENCE`)
  3. `readinessScore` (`0–100` or `null` if no assessed skills)
  4. `readinessConfidence` (`HIGH` / `MEDIUM` / `LOW` / `INSUFFICIENT_EVIDENCE`)
- Confidence represents **how much evidence supports the calculation**, **never** a probability of career success.

---

## 4. Ranking, Constraints & Explanations

- **Deterministic tie-breaking:** Excluded (`NOT_FOR_ME`) last → primary score desc → confidence priority desc → secondary score desc → `careerId` asc.
- **No black-box explanations:** Every displayed strength, gap, and rationale traces directly to a stored input, source mapping, or requirement row. Optional Gemini explanations receive only validated structured context and **never** alter scores or rankings.
- **2D Student Presentation:** Plot/group results into four transparent quadrants:
  - *High Suitability + High Readiness* → Immediate target / apply
  - *High Suitability + Low/Mid Readiness* → High-priority learning roadmap
  - *Low Suitability + High Readiness* → Transferable backup option
  - *Low Suitability + Low Readiness* → Deprioritized

---

## 5. Open Decisions (`[UNRESOLVED]`)

1. Cosine similarity vs. normalized Euclidean distance vs. rank-order correlation for RIASEC vector matching (compare on Phase 2 benchmark profiles).
2. Whether `INTERESTED`/`MAYBE` preferences act purely as filters/badges or contribute a bounded weight inside Suitability.
3. Final AHP-elicited weights and `CR < 0.10` verification panel composition.
