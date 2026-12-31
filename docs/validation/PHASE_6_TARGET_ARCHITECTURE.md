# SkillPilot — Phase 6.4 Target Architecture (Clean Rebuild)

**Status:** FINAL PLANNING BLUEPRINT (Implementation NOT yet authorized).
**Baseline Commit:** `18ae6d8` on `feat/career-guidance-redesign` (Phase 4 `100f128`, Phase 5 `e57e624`, Phase 6.1 `18ae6d8`).
**Pre-Production Posture:** Clean rebuild — **no** legacy student-data migration, **no** V5 target confirmation state machine, **no** competing recommendation or readiness engines.

---

## 1. Single Authoritative Foundation

| Domain Area | Authoritative Owner | Data Store / Service | Forbidden Competing Source |
| --- | --- | --- | --- |
| **Profile** | Student Profile | `users` (`UserProfileService`) | Profile completeness ≠ suitability or readiness |
| **Assessment** | Phase 3 Assessment | `student_interest_profiles` + `pg_assessment_*` (`ProgressiveAssessmentService`) | Legacy `questionnaire` / `user_question_answers` |
| **Evidence** | Phase 3 Skill Evidence | `student_skill_evidence` (`Phase3StudentProfileQueryService`) | Legacy `user_skills` (never auto-converted) |
| **Guidance** | Phase 4 Guidance | `phase4_guidance_evaluations` (`Phase4GuidanceEvaluationService`, `CareerSuitabilityEngine`, `CareerReadinessEngine`) | `CareerMatchingEngineV5`, `RecommendationRun` |
| **Target** | Authoritative Target | `user_target_careers` + `user_target_career_history` (`V47`, `TargetCareerService`) | No second target table; no V5 match override |
| **Gap Analysis** | Gap Analysis (Read-Only Snapshot View) | `GET /api/v2/guidance/target/gap` (reuses exact Phase 4 evaluation output) | `SkillGapAnalysisEngine` v4.5 (zero second readiness formula) |
| **Roadmap** | **Phase 7 Handoff** | Existing `roadmaps` (unchanged in Phase 6) | Redesigned in Phase 7 |

---

## 2. Clean Student Journey

`Profile (/profile) → Assessment (/assessment-v2) → Evidence (/evidence) → Guidance (/guidance) → Career Detail → My Target (/target-selection) → Gap Analysis (/skill-gap) → Roadmap (/roadmap — Phase 7)`

**Distinct Concepts (Never Combined):**
1. Profile completeness
2. Assessment coverage
3. Skill evidence coverage
4. Career suitability (`suitability-v1`, 0–100 or `NULL`)
5. Career readiness on assessed skills (`readiness-v1`, 0–100 or `NULL`)
6. Overall requirement fulfillment (`readiness-v1`, 0–100 or `NULL`)

---

## 3. Clean Frontend Architecture Boundaries
- **Navigation (`frontend/src/components/Header.tsx`):** `Profile`, `Assessment`, `Evidence`, `Guidance`, `My Target`, `Gap Analysis`, `Roadmap` across desktop (`1280px`), tablet (`768px`), and mobile (`390px`).
- **Shared UI primitives (`frontend/src/components/shared/GuidanceBadges.tsx` — new):** `ScoreBadge` (NULL-safe), `ConfidencePill`, `ReadinessBandBadge`, `VerificationChips`, `StaleEvaluationBanner`.
- **Feature modules:** `features/assessment-v2`, `features/guidance-v2`, `features/target`, `features/gap`, `features/roadmap` (unchanged).
- **Superseded legacy URLs (`/discovery`, `/questionnaire`, `/results`):** Removed from active navigation; direct visits render a clear read-only superseded banner linking to `/assessment-v2` or `/guidance`.
- **Visual identity:** Blue/white palette, dark navy emphasis, clean rounded cards, responsive tables, accessible chart alternatives.
