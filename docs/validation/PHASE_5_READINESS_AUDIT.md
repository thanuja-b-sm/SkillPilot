# SkillPilot — Phase 5 Readiness Audit

**Repository Baseline:** `feat/career-guidance-redesign` @ `4023af4` (uncommitted Phase 4 + Phase 5 groundwork)  
**Database Baseline:** MySQL `8.0.42`, schema `V46`, active dataset `golden-2026.11` (`28` active careers, `48` canonical skills, `179` active requirements, `21` approved RIASEC profiles, `12` education profiles, `0` work-value profiles)  
**Active Scoring Config:** `p4cfg-v1-0` / `phase4-v1.0` (`suitability-v1`, `readiness-v1`, `academic-aliases-v1.0`, weights `0.550 / 0.200 / 0.250`, floor `20.00`, elevation threshold `10.00`, essential multiplier `1.50`)

---

## 1. Existing Phase 5 Groundwork Inspected
- `Phase5BenchmarkHarness.java`: implements `computeRankingMetrics` (`Precision@K`, `Recall@K`, `NDCG@K`), `compareRankings` (pairwise inversions + normalized Spearman footrule), and `rankSuitability` calling real `CareerSuitabilityEngine`.
- `Phase5BenchmarkTest.java`: `3/3` passed (`5.461s`) covering ranking-metric math & non-empty validation, deterministic replay, salience-floor `20.00` vs `0.00` sensitivity, verification/source invariance, and zero-requirement `NULL` honesty.
- Existing docs: `PHASE_5_VALIDATION_FRAMEWORK.md`, `PHASE_5_BENCHMARK_RESULTS.md`, `PHASE_5_EXPERT_VALIDATION_PROTOCOL.md`.

## 2. What Is Missing (Gaps for Full Phase 5)
1. **No versioned benchmark scenario corpus** (fixed student archetypes spanning RIASEC-only, academic-only, full, partial, tie/elevation-warning, and unassessed/verified evidence profiles).
2. **No automated one-variable-at-a-time (OAT) & combined sensitivity sweep** across RIASEC weight, academic weight, work-value weight, salience floor (`0, 10, 20, 30`), and essential multiplier (`1.00, 1.25, 1.50, 2.00`).
3. **No average-rank Spearman $\rho$ helper** alongside footrule and pairwise inversions (plus NULL-excluded intersection handling).
4. **No strict JSON/CSV ground-truth evaluation runner** (`Precision@K`, `Recall@K`, `NDCG@K` with fail-closed validation, `truncatedK`, Fleiss' $\kappa$ for nominal mappings, and weighted agreement for ordinal ratings).
5. **No reproducible report builder** (JSON/Markdown envelope stamped with `schemaVersion`, `datasetVersion`, `configVersion`, `evaluationType`, `inputSnapshotSha256`, and `resultSha256`).
6. **No external expert panel ratings or real-student empirical data** *(requires external human participants)*.

## 3. Phase 4 Data-Quality Dependencies

| Gap | Count | Affected Careers | Classification | Validation Impact |
| --- | :---: | --- | --- | --- |
| Zero active skill requirements | `3` | `database-administrator`, `database-architect`, `information-security-engineer` | **Must note / curate before Readiness benchmark** | Readiness returns `NULL` (`UNAVAILABLE_NO_REQUIREMENTS`); exclude from Readiness ranking metrics until curated. |
| Missing approved RIASEC profile | `7` | `ai-solutions-engineer`, `backend-developer`, `cloud-devops-engineer`, `data-analyst`, `data-engineer`, `frontend-developer`, `machine-learning-engineer` | **Must note / include with explicit limitations** | Suitability relies on Academic only (dynamic renormalization); composite/ambiguous roles require expert review before RIASEC assignment. |
| Missing education profiles | `16` | All 16 newly published Phase 4 careers | **Can remain future enrichment** | Suitability runs RIASEC-only via dynamic renormalization; document reduced academic coverage. |
| Zero career work-value profiles | `28` | All 28 active careers | **Can remain future enrichment** | Work-values component cleanly returns `UNAVAILABLE_NO_CAREER_PROFILE` and renormalizes. |

## 4. Production Invariant Status
- Phase 3 snapshot service, V5 matching engine, live `skillpilot` DB, active `phase4-v1.0` config, and scoring formulas were **not modified**.
