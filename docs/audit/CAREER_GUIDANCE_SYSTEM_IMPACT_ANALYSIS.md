# SkillPilot — Career Guidance Redesign: System-Wide Impact Analysis (Phase 1.1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (baseline `main` at `685254b`)  
**Mode:** Documentation & repository analysis only (zero code, migration, DB, or UI changes).

---

## 1. Impact Matrix Across All 16 Application Areas

| # | Module / Area | Key Existing Files / Tables / Endpoints | Impact Classification | Redesign Implications & Notes | Phase |
|---|---|---|---|---|---|
| 1 | **Registration & Auth** | `AuthController`, `SecurityConfig`, `users` | **No change required** | Minimal registration (`email`, `password`, `name`, `STUDENT`) already matches spec. | — |
| 2 | **Student Profiles & Academic Info** | `UserProfileController`, `User`, `users` | **Direct** | Add optional academic context (`academicYear`, coursework tags), project evidence (`user_project_evidence`), and certifications (`user_certification_evidence`). | Phase 2 |
| 3 | **Skills & Competency Records** | `UserSkillController`, `SkillRepository`, `user_skills`, `skills` | **Direct** | Preserve `NULL` vs. `0`; attach anchored `0–5` behavioral rubric descriptions and richer `evidence_source` tags (coursework/project/cert). | Phase 2 |
| 4 | **Assessment Questions & Scoring** | `QuestionnaireController`, `CareerEvidenceService`, `questions`, `question_options`, `question_option_orientations`, `user_question_answers` | **Direct** | Introduce additive versioned tables (`assessment_instruments`, `assessment_attempts`, `assessment_responses`) for O*NET IP SF-60 / values without breaking existing V16/V35 history. | Phase 2 |
| 5 | **Existing V5 Matching Engine** | `CareerMatchingEngineV5`, `SkillFitCalculator`, `InterestAlignmentCalculator`, `OrientationFitCalculator`, `EducationAlignmentCalculator`, `ExperienceRelevanceCalculator`, `ConfidenceCalculator`, `CareerRecommendationExplainer`, `CareerScoringEngine` | **Compatibility-only** | Retain V5 untouched as historical/comparative baseline; add new independent `SuitabilityEngine` and `ReadinessEngine` alongside it. | Phase 2–3 |
| 6 | **Career Catalogue & Details** | `CareerController`, `CareerService`, `careers`, `career_skill_requirements`, `career_typical_roles`, `career_prerequisites` | **Direct** | Expand beyond 12 seeded ICT careers via data-driven O*NET 31.1 ingestion; retain `demo_scope` or transition to explicit publication/eligibility status without hardcoding a cap. | Phase 2 |
| 7 | **Recommendation APIs & DTOs** | `CareerDiscoveryController`, `CareerMatchResultResponse`, `CareerMatchResult` | **Compatibility-only / Additive** | Keep `/api/careers/matches` returning V5 contract; add `/api/v2/recommendations/*` returning separate `suitabilityScore`/`suitabilityConfidence` and `readinessScore`/`readinessConfidence` + quadrant. | Phase 2–3 |
| 8 | **Recommendation History** | `RecommendationHistoryService`, `recommendation_runs`, `recommendation_results`, `career_match_results` | **Compatibility-only / Additive** | Preserve historical V5 snapshots permanently; add `dual_recommendation_runs` / `dual_recommendation_results` for new dual-model snapshots. | Phase 2–3 |
| 9 | **Market Data & External Mappings** | `MarketIntelligenceService`, `CareerMarketIntelligenceController`, `market_observations`, `career_external_mappings`, `career_aliases` | **Indirect** | Already decoupled from matching math; must support 1:N O*NET/BLS crosswalks across an expanded ~30–35 ICT occupation catalogue (never aggregating overlapping SOCs). | Phase 2 |
| 10 | **Admin Imports, Review & Publish** | `AdminIngestionController`, `CareerIngestionPipelineService`, `CareerMarketPublishingService`, `AdminExternalMappingController`, `DataIngestionCenterWorkspace.tsx` | **Direct** | Extend publishing to support `occupation_riasec_profiles`, explicit catalogue eligibility criteria, and soft-withdrawal/supersede API (gap noted in Phase 4). | Phase 2 |
| 11 | **Student Dashboard & UI** | `CareerResultsPage.tsx`, `CareerDiscoveryPage.tsx`, `ProfilePage.tsx`, `useCareerMatches.ts`, `useTargetCareer.ts` | **Direct** | Add feature-flagged Dual Model view (Suitability × Readiness 4-quadrant display) while preserving V5 fallback. | Phase 3–5 |
| 12 | **AI Integrations & Explanations** | `AiController`, `AiContextBuilder`, `AiExplanationModal.tsx` | **Indirect** | Pass structured `suitability`/`readiness` + `algorithm_version` context; AI must never alter scores or invent metrics. | Phase 3 |
| 13 | **Learning Roadmap & Skill Gap** | `RoadmapService`, `SkillGapService`, `SkillGapAnalysisEngine`, `LearningResourceService`, `roadmaps`, `roadmap_tasks`, `learning_resources`, `user_target_careers` | **Deferred (Contract Defined)** | Tightly coupled to `UserTargetCareer` and `SkillGapService.getSkillGapForTargetCareer(userId)`. See [ROADMAP_INTEGRATION_CONTRACT.md](../architecture/ROADMAP_INTEGRATION_CONTRACT.md). | Later Phase |
| 14 | **Reports, Exports & Analytics** | `AdminAnalyticsController`, `ProductAnalyticsService`, `product_events` | **Indirect** | Tag analytics events with `algorithm_version` / model mode so V5 vs. Dual Model funnels remain separable. | Phase 3 |
| 15 | **DB Relationships & Flyway** | `V1–V36` migrations, `FlywayMigrationSafetyConfiguration` | **Additive (`V37+`)** | Zero edits to `V1–V36`; add forward-only additive migrations for versioned assessments, RIASEC profiles, project/cert evidence, and dual recommendation runs. | Phase 2 |
| 16 | **Tests (Unit, MySQL, Playwright)** | `backend/src/test/**`, `frontend/src/__tests__/**`, `frontend/e2e/**`, `.github/workflows/ci.yml` | **Direct** | Keep all 290+ backend, 48 frontend, 7 Python, and 9 Playwright tests green; add benchmark ranking tests (`Precision@K`, `Recall@K`, `NDCG@K`) and shadow-mode comparison tests. | Phase 2–4 |

---

## 2. Critical Coupling Points Discovered

- **`CareerScoringEngine.java:23-43`** delegates all scoring constants and calculations to `CareerMatchingEngineV5` — must remain intact for compatibility.
- **`RoadmapService.java:105-711`** calls `userTargetCareerRepository.findByUserId(userId)` and `skillGapService.getSkillGapForTargetCareer(userId)` in **8 distinct methods**, and persists `gapSnapshotJson` for staleness detection (`isGapSnapshotStale`). Expanding the career catalogue or moving to dual models must **preserve `career_id` stability** and `SkillGapAnalysisResponse` compatibility until the roadmap redesign phase.
- **`CareerService.java:30`** injects `CareerMatchResultRepository` — career deletion/deactivation checks must remain aware of both legacy `career_match_results` and future `dual_recommendation_results`.
- **Single-source configuration gap (from Phase 4 audit):** `ConfidenceCalculator` still uses hardcoded weights rather than reading `matching_configurations`; the redesigned Dual Model must unify weight reads in one shared service.
