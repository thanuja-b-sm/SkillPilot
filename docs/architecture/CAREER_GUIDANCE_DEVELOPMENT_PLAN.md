# SkillPilot — Career Guidance Redesign Development Plan (Phase 0 → Phase 8)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** **Locked execution plan** — no application implementation is authorized until Phase 2 starts.

> This plan is a controlled execution sequence with explicit quality gates, not a reason to ignore new empirical evidence. Any discovery that invalidates an assumption triggers an explicit checkpoint note before proceeding.

---

## Phase Sequence & Quality Gates

| Phase | Objective | Entry Conditions | Key Deliverables | Exit Criteria / Test Gate |
|---|---|---|---|---|
| **Phase 0** | Branch & baseline | Merged `main` at `685254b` | `feat/career-guidance-redesign` branch; clean baseline audit | Branch verified on `origin/main`; zero unintended edits |
| **Phase 1** | Research & methodology | Phase 0 complete | 7 Phase 1 specification & bibliography docs | Sources, versions, and licenses verified; open decisions documented |
| **Phase 1.1** | System impact & catalogue audit | Phase 1 complete | `CAREER_GUIDANCE_SYSTEM_IMPACT_ANALYSIS.md`, `ICT_OCCUPATION_CATALOGUE_ASSESSMENT.md`, `ROADMAP_INTEGRATION_CONTRACT.md` | All 16 modules mapped; empirical O*NET 31.1 counts inspected |
| **Phase 1.2** | Methodology direction & phase lock *(Current)* | Phase 1.1 complete | This plan + updated methodology specs + `CAREER_GUIDANCE_REDESIGN_PHASE_LOCK_REPORT.md` | Progressive 3-level assessment, IP rules, 7-state evidence hierarchy, and Phase 2–8 gates locked |
| **Phase 2** | Occupational knowledge foundation | Phase 1.3 approved; O*NET `31.1` verified; ESCO `v1.2.1` downloaded into `local-data/01_raw/esco/` | Additive `V37+` schema (`occupation_riasec_profiles`, eligibility metadata), O*NET & ESCO `v1.2.1` importers, duplicate detection, Admin review/soft-withdraw API | Disposable MySQL 8 migration + rollback test + CI green; zero auto-published unreviewed occupations |
| **Phase 3** | Student profile & progressive assessment redesign | Phase 2 schema ready | Original SkillPilot assessment: Level 1 (3–5 min target, required), Level 2 (adaptive 5–10 min target, optional), Level 3 (continuous evidence with orthogonal proficiency/source/verification/provenance) | Unit + MySQL + Playwright tests; `NULL` ≠ `0`; exploratory disclaimer verified; zero reproduced O*NET IP items |
| **Phase 4** | Suitability & Readiness engines | Phases 2–3 complete + **benchmark personas drafted first** | Independent `SuitabilityEngine` & `ReadinessEngine`, **configurable provisional weights** (shared across scoring & confidence), `/api/v2/recommendations/*`, `dual_recommendation_runs`/`results`, V5 preserved | Determinism tests; suitability never penalized by missing skills/experience; shadow-mode API returns both V5 & Dual Model |
| **Phase 5** | Validation & benchmarking | Phase 4 shadow mode live + ≥ 3 ICT lecturers/advisors | AHP pairwise weight elicitation (`CR < 0.10`), expert-blind-ranked personas, `Precision@K`/`Recall@K`/`NDCG@K`, ±10–20% sensitivity & fairness checks | Documented validation report; approved weight configuration ready; zero critical ranking defects |
| **Phase 6** | Career module UI integration | Phase 5 approved | Dual 4-quadrant results UI using **Phase 5 approved configuration** behind feature flag, progressive assessment UX, orthogonal evidence badges, AI explanation context update | Frontend lint/test/build + Playwright E2E green (desktop/tablet/mobile) + accessibility check |
| **Phase 7** | Roadmap redesign *(deferred until Phase 6)* | Phase 6 stable | Roadmap v2 consuming [ROADMAP_INTEGRATION_CONTRACT.md](ROADMAP_INTEGRATION_CONTRACT.md) (`careerId`, dual outputs, competency gaps, versions) | End-to-end Career → Target → Gap → Roadmap → Progress Playwright E2E green |
| **Phase 8** | Migration & release | Phase 7 complete + owner sign-off | Active DB backup/rehearsal, feature-flag promotion to default, V5 archived as readable historical baseline, release notes & PR | All 6 GitHub Actions CI jobs green; rollback flag verified; production hardening checklist signed off |

---

## Sequencing Rule: Benchmark Before Freezing Weights

Drafting the **15–20 synthetic benchmark ICT student personas** and **AHP pairwise elicitation protocol** begins **at the start of Phase 4** (before final weights are frozen), ensuring the redesigned matching engine is evaluated against independent criteria rather than tuned post-hoc to match its own output.
