# SkillPilot — Phase 1.3 Consistency Report & Phase 2 Implementation Plan

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Documentation corrections & Phase 2 plan complete — **zero application code, schema, migration, seed-data, V5, or UI changes**.

---

## 1. Three Methodology Corrections Applied

1. **Assessment instrument decision (locked):**
   - **Original, short, progressive SkillPilot assessment** is the **primary implementation** (Level 1: ~3–5 min required; Level 2: ~5–10 min optional adaptive; Level 3: continuous profiling).
   - **Long 60-item assessments are explicitly out of scope** for the initial product.
   - RIASEC is a theoretical foundation only; O*NET supplies occupational knowledge, never questions to reproduce.
   - O*NET Interest Profiler SF-60 is documented solely as a **possible future licensed alternative**.
   - Initial custom assessment results remain explicitly labeled **exploratory** until validated.
2. **Orthogonal readiness evidence model (no ordinal hierarchy):**
   - Separated four independent attributes: **Proficiency level** (`0–5` or `UNASSESSED`/`NULL`), **Evidence source** (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`), **Verification status** (`UNVERIFIED`, `PARTIALLY_VERIFIED`, `VERIFIED`), and **Quality & provenance**.
   - Explicitly states that certification does **not** automatically prove practical proficiency.
3. **Matching weight lifecycle clarified:**
   - **Phase 4:** configurable **provisional** weights (shared across scoring and confidence).
   - **Phase 5:** AHP expert elicitation (`CR < 0.10`), sensitivity analysis, and benchmark validation.
   - **Phase 6:** integrates the **approved** configuration into student-facing UI.
   - Zero arbitrary weights described as validated.

---

## 2. Selected ESCO Release & Phase 2 Data Acquisition Plan

- **Selected release:** **ESCO `v1.2.1` (December 2025)** — latest minor update to `v1.2.0` (May 2024), published by the European Commission under **CC BY 4.0**.
- **Official download portal:** `https://ec.europa.eu/esco/portal/download` (CSV format, English language pack initially).
- **Local storage (excluded from Git via `.git/info/exclude`):** `local-data/01_raw/esco/v1.2.1/` (read-only originals, SHA-256 manifest written to `local-data/manifests/`).
- **Planned Phase 2 files to inspect once downloaded:**
  - `occupations_en.csv` (occupation URIs, ISCO-08 group, preferred/alt labels, descriptions)
  - `skills_en.csv` (skill/knowledge URIs, type `skill/competence` vs. `knowledge`, descriptions)
  - `occupationSkillRelations_en.csv` (`essential` vs. `optional` relationships)
- **Phase 2 implementation steps (NOT started yet):**
  1. Download & checksum-verify ESCO `v1.2.1` CSVs under `local-data/01_raw/esco/v1.2.1/`.
  2. Build deterministic `tools/data-pipeline/esco/extract_esco.py` + unit tests (`skipTest` when `local-data/` absent).
  3. Compare ESCO ICT occupations against the verified **38 O*NET 31.1 `15-xxxx`** (`36` with full evidence) and **11 adjacent** codes; document direct, 1:N, composite, and duplicate mappings.
  4. Author additive `V37+` migration (`occupation_riasec_profiles`, catalogue eligibility status, optional `esco_uri` crosswalk support) — **preserving `V1–V36` and historical V26 `ESCO` rows**.
  5. Extend Admin staging/review/publish flow (including soft-withdrawal/supersede API) so zero imported occupations auto-publish without human review.

---

## 3. Consistency Check Across Phase 1 Documents

| File | Status |
|---|---|
| `docs/methodology/ASSESSMENT_DESIGN.md` | **Updated** — original short assessment primary; SF-60 future alternative only; orthogonal evidence model |
| `docs/methodology/MATCHING_MODEL_DESIGN.md` | **Updated** — orthogonal 4-field evidence model; Phase 4 provisional → Phase 5 validated → Phase 6 approved |
| `docs/methodology/OCCUPATIONAL_KNOWLEDGE_BASE.md` | **Updated** — ESCO `v1.2.1` (Dec 2025) selected |
| `docs/architecture/CAREER_GUIDANCE_DEVELOPMENT_PLAN.md` | **Updated** — Phases 2–6 aligned to ESCO `v1.2.1`, original assessment, orthogonal evidence, and weight sequence |
| `docs/audit/PHASE_1_3_CONSISTENCY_AND_PHASE_2_PLAN.md` | **Created** — this report |

*(Historical note: `docs/audit/CAREER_GUIDANCE_REDESIGN_RESEARCH_REPORT.md` and `CAREER_GUIDANCE_REDESIGN_PHASE_LOCK_REPORT.md` remain preserved as point-in-time Phase 1 / 1.2 records.)*

---

## 4. Remaining Blockers Before Phase 2 Coding

1. Download official **ESCO `v1.2.1`** CSV package into `local-data/01_raw/esco/v1.2.1/`.
2. Draft and lecturer-review the **O*NET `0–7` Level → SkillPilot `0–5` rubric** conversion table.
3. Confirm ≥ 3 ICT lecturers/career advisors for Phase 5 AHP elicitation & benchmark persona blind ranking.
4. Approve committing Phase 1–1.3 docs on `feat/career-guidance-redesign` before starting Phase 2 schema/code work.

---

## 5. Git & Safety Confirmation

- **Branch / HEAD:** `feat/career-guidance-redesign` at `685254b`.
- **Zero application code, schema, migration, seed-data, V5, or UI files modified.**
- **Zero commits, pushes, merges, or deployments performed.**
