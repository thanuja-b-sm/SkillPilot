# SkillPilot — Career Guidance Redesign Architecture & Migration Strategy (Phase 1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Baseline:** `main` at `685254bcc5e61d6a7cefc1d7f629698d9ecea49c`  
**Status:** Design specification only (no code, schema, or migration changes).

---

## 1. Modular Monolith Architecture (Retain Existing Stack)

No technology-stack change is justified by research. Retain **Java 17 / Spring Boot 3.2.4 / MySQL 8 / Flyway / React 19 / TypeScript / Vite** and organize the redesigned career-guidance domain cleanly inside the modular monolith:

```mermaid
flowchart TB
    subgraph Client["React 19 + TypeScript Frontend"]
        AssUI[Assessment Flow<br/>RIASEC + Values + Rubric]
        ResUI[Dual Results View<br/>Suitability × Readiness]
        AdmUI[Admin Governance<br/>Versions + AHP Weights + Crosswalks]
    end

    subgraph API["Spring Boot REST Layer"]
        AssAPI[/api/v2/assessments/*]
        MatchAPI[/api/v2/recommendations/*]
        OccAPI[/api/careers/*]
        AdminAPI[/api/admin/*]
    end

    subgraph Domains["Modular Monolith Domain Boundaries"]
        D1[Assessment Domain<br/>versioned instruments & attempts]
        D2[Evidence Domain<br/>skills, projects, certs, edu, exp]
        D3[Occupational KB Domain<br/>O*NET 31.1 + ESCO v1.2 crosswalk]
        D4[Matching Domain<br/>Suitability + Readiness Engines]
        D5[Shadow/V5 Compatibility<br/>CareerMatchingEngineV5 retained]
    end

    Client --> API --> Domains --> DB[(MySQL 8<br/>Flyway V37+ forward-only)]
```

---

## 2. Proposed Additive Data Model (Future Migrations `V37+`)

All new tables are **strictly additive** — zero destructive edits to `V1–V36` or existing V5 tables:

| Proposed Table | Key Columns & Purpose |
|---|---|
| `assessment_instruments` | `id`, `code`, `version`, `title`, `license_type`, `attribution_text`, `is_active`, `published_at` |
| `assessment_attempts` | `id`, `user_id`, `instrument_id`, `status` (`IN_PROGRESS`/`COMPLETED`), `started_at`, `completed_at` |
| `assessment_responses` | `id`, `attempt_id`, `question_id`, `option_id` or `numeric_value`, `answered_at` |
| `occupation_riasec_profiles` | `career_id`, `source`, `source_version`, `r_score`, `i_score`, `a_score`, `s_score`, `e_score`, `c_score`, `review_status` |
| `user_project_evidence` | `id`, `user_id`, `title`, `summary`, `url`, `verification_status`, `created_at` |
| `user_certification_evidence` | `id`, `user_id`, `provider`, `credential_name`, `issued_date`, `verification_url` |
| `dual_recommendation_runs` | `id`, `user_id`, `algorithm_version`, `config_version`, `assessment_attempt_id`, `status`, `created_at` |
| `dual_recommendation_results` | `id`, `run_id`, `career_id`, `suitability_score`, `suitability_confidence`, `readiness_score`, `readiness_confidence`, `quadrant`, `explanations_json` |

---

## 3. API Boundaries (Side-by-Side Coexistence)

- **Existing V5 endpoints remain unchanged** (`/api/careers/matches`, `/api/careers/recommendation-history`).
- **New versioned endpoints introduced in Phase 2+** (`/api/v2/assessments/*`, `/api/v2/recommendations/*`) so old and new clients coexist cleanly during shadow evaluation.
- Strict `ROLE_ADMIN` checks on instrument/weight/crosswalk management and per-user ownership checks on all student evidence and attempt endpoints.

---

## 4. Migration & Shadow-Mode Transition Strategy

```mermaid
flowchart LR
    P1[Phase 1: Spec & Design<br/>Current] --> P2[Phase 2: Additive Schema V37+<br/>& Data Pipelines]
    P2 --> P3[Phase 3: Shadow Mode<br/>Run V5 + Dual Model side by side]
    P3 --> P4[Phase 4: Expert Benchmark<br/>& Validation Gates]
    P4 --> P5[Phase 5: Opt-In UI Rollout<br/>Feature flag -> Default]
    P5 --> P6[Phase 6: Archive V5<br/>Keep historical snapshots readable]
```

- **Rollback safety:** A runtime feature flag switches students immediately back to V5 without dropping tables or losing historical snapshots.
- **Zero data loss:** Existing `recommendation_runs` and `recommendation_results` remain permanently readable and labeled with `algorithm_version = 'Deterministic Algorithm v5.0'`.
