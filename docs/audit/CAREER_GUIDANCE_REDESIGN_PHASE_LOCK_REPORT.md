# SkillPilot — Career Guidance Redesign: Phase 1.2 Lock Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Documentation & phase-lock complete — **zero application code, schema, migration, seed-data, V5, or UI changes**.

---

## 1. Locked Product & Methodology Direction

- **Audience & Scope:** University students, ICT careers, **no fixed career-count ceiling** (`28–35` is an initial planning estimate, not a permanent limit).
- **Outputs:** Two independent, non-combined scores — **Career Suitability** and **Current Career Readiness** — each with independent confidence/evidence coverage (never described as probabilities of success).
- **Progressive Assessment (UX targets, not psychometric standards):**
  - **Level 1 — Quick Discovery (~3–5 min):** Minimal academic profile, short original interest/activity items, basic ICT competency self-assessment, brief work-preference items → preliminary results with explicit exploratory disclaimer.
  - **Level 2 — Adaptive Discovery (~5–10 min, optional):** Follow-up items targeted at ambiguous dimensions/career ties to sharpen evidence **without** making scores unfair across students receiving different item sets.
  - **Level 3 — Continuous Profiling:** Ongoing updates via projects, certifications, coursework, practical tasks, experience, and changing preferences without retaking onboarding.
- **Hybrid Original Instrument & IP Rule:** Informed by RIASEC, O*NET research, work values/context, and ESCO terminology — **never copying or paraphrasing protected O*NET Interest Profiler items** as freely reusable. Custom short assessments are explicitly labeled **exploratory** until independently validated.
- **7-State Readiness Evidence Hierarchy:** `UNASSESSED (NULL)` → `SELF_REPORTED` → `COURSEWORK` → `PRACTICAL_ASSESSMENT` → `PROJECT` → `INTERNSHIP_OR_EMPLOYMENT` → `VERIFIED_CERTIFICATION`.
- **Architecture & Roadmap Boundary:** Retain Java 17 / Spring Boot 3.2.4 / MySQL 8 / React 19 / TypeScript modular monolith. Keep V5 intact as historical/comparative baseline. Roadmap redesign is **deferred to Phase 7** behind [ROADMAP_INTEGRATION_CONTRACT.md](../architecture/ROADMAP_INTEGRATION_CONTRACT.md).

---

## 2. Clean Re-Verification of O*NET 31.1 Counts (Exit Code 0)

Re-ran read-only Python inspection against `local-data/01_raw/onet/` with **exit code 0**:
- `TOTAL_ONET_OCCS = 1,016`
- `CORE_15 (SOC 15-xxxx) = 38` — `Interests=36, Essential Skills=36, Knowledge=36, Software Skills=36`
- Only 2 missing `15-xxxx` codes: **`15-1299.00`** (*Computer Occupations, All Other*) and **`15-2099.00`** (*Mathematical Science Occupations, All Other*) — residual catch-alls excluded from auto-publication.
- `ADJ (selected ICT-adjacent codes) = 11` — `Interests=11, Essential Skills=11, Knowledge=11, Software Skills=11`.
- **ESCO v1.2/v1.2.1:** Not yet present in `local-data/`; zero counts invented.

---

## 3. Deliverables Created & Updated in Phase 1.2

| File | Action |
|---|---|
| `docs/architecture/CAREER_GUIDANCE_DEVELOPMENT_PLAN.md` | **Created** — locked Phase 0 → Phase 8 sequence, entry conditions, exit criteria, and test gates. |
| `docs/methodology/ASSESSMENT_DESIGN.md` | **Updated** — progressive Levels 1–3, hybrid original IP rules, exploratory disclaimer, adaptive fairness rule. |
| `docs/methodology/MATCHING_MODEL_DESIGN.md` | **Updated** — 7-state readiness evidence hierarchy. |
| `docs/methodology/OCCUPATIONAL_KNOWLEDGE_BASE.md` | **Updated** — exit-0 verified O*NET 31.1 counts; clarified `28–35` is a planning estimate, not a cap. |
| `docs/methodology/CAREER_GUIDANCE_METHODOLOGY.md` | **Updated** — cross-references to development plan and lock report. |
| `docs/audit/CAREER_GUIDANCE_REDESIGN_PHASE_LOCK_REPORT.md` | **Created** — this lock report. |

---

## 4. Remaining Unresolved Decisions / Blockers Before Phase 2

1. **Assessment IP choice:** Confirm pure original SkillPilot exploratory items (clearly labeled non-validated) vs. verbatim O*NET IP SF-60 (**CC BY-ND 4.0**) vs. applying for **O*NET Tools Developer License**.
2. **ESCO local release acquisition:** Download official ESCO `v1.2` or `v1.2.1` CSV/JSON-LD dataset into `local-data/01_raw/esco/` before writing the Phase 2 ESCO importer.
3. **O*NET `0–7` Level → SkillPilot `0–5` rubric mapping:** Requires lecturer-reviewed documented conversion table.
4. **Expert panel for Phase 4–5:** Confirm ≥ 3 ICT lecturers / career advisors for AHP pairwise comparisons (`CR < 0.10`) and benchmark persona blind ranking.
5. **Approval to commit Phase 1 / 1.1 / 1.2 documentation** on `feat/career-guidance-redesign` before starting Phase 2 implementation.

---

## 5. Git & Safety Confirmation

- **Branch / HEAD:** `feat/career-guidance-redesign` at `685254b`.
- **Zero application code, schema, migration, seed-data, V5, or UI files modified.**
- **Zero commits, pushes, merges, or deployments performed.**
- `local-data/` and all prior untracked docs preserved intact.
