# SkillPilot — Phase 6.4 Legacy Retirement & Phase 7 Transition Plan

**Status:** FINAL PLANNING BLUEPRINT — ZERO CODE OR DB CHANGES EXECUTED.
**Policy:** No production student data exists. No legacy student-data migration, no auto-conversion of `user_skills` → Phase 3 evidence, no V5 score → Phase 4 migration.

---

## 1. Component Classification Matrix (`A` Retire / `B` Retain for Phase 7 / `C` Remove Later / `D` Historical Reference)

| Component | Current Dependencies | Class | Phase 6 Action |
| --- | --- | --- | --- |
| `CareerDiscoveryPage.tsx` (5-step wizard) | `interestsApi`, `skillsApi` (`user_skills`), `QuestionnairePage` | **A** | Remove from `Header.tsx`; show superseded banner on direct URL |
| `QuestionnairePage.tsx` | `discoveryApi` (`/api/questionnaire/**`) | **A** | Remove from active nav; show superseded banner on direct URL |
| `CareerResultsPage.tsx` (V5 matches) | `useCareerMatches()`, `CareerDiscoveryController` | **A** | Remove from active nav; show superseded banner on direct URL |
| `ProfilePage.tsx` auto-recalc (`recalculateCareerMatches()`) | Calls legacy `POST /api/careers/matches/recalculate` on every save | **A (Remove call)** | Remove background V5 recalc trigger; link to `/guidance` when `majorFieldOfStudy` changes |
| `TargetCareerSelectionPage.tsx` | Previously used legacy `useCareerMatches()` | **Rebuild** | Rebind to `user_target_careers` (`V47`) + Phase 4 `/api/v2/guidance/careers` |
| `SkillGapAnalysisPage.tsx` | Previously used `SkillGapService` (`SkillGapAnalysisEngine` v4.5 + `user_skills`) | **Rebuild** | Rebind to read-only `GET /api/v2/guidance/target/gap` (exact Phase 4 snapshot) |
| `SkillGapService` + `SkillGapAnalysisEngine` v4.5 | Called by `RoadmapService` and `/api/user/target-career/skill-gap` | **B** | Retain **only** for unmodified `RoadmapService` until Phase 7 cutover |
| `RoadmapController` + `RoadmapService` + `RoadmapPage.tsx` | Reads `user_target_careers`, `user_skills`, `SkillGapService` | **B** | **Unchanged in Phase 6.** Redesigned & migrated in Phase 7 |
| `UserSkillController` / `user_skills` | Legacy Discovery Step 4, `SkillGapService`, `RoadmapService` | **B** | Not used by Phase 6 Guidance/Target/Gap. Retired permanently after Phase 7 |
| `CareerDiscoveryService`, `CareerMatchingEngineV5`, `RecommendationHistoryService`, `recommendation_runs`, `career_match_results` | Legacy V5 only | **D** | Not invoked by any new Phase 6 student flow. Eligible for removal after Phase 7 |
| `UserInterestController`, `user_interest_domains`, `user_career_interests` | Legacy Discovery wizard only | **C** | Superseded by `/guidance` category filter; zero Phase 6 dependency |

---

## 2. Phase 7 Roadmap Handoff Contract (Documented Only — Not Implemented)

**Existing Roadmap dependencies verified in `RoadmapService.java`:**
- `UserTargetCareerRepository` (legacy target read — already compatible with single authoritative `user_target_careers` row).
- `UserSkillRepository` (`user_skills` — must switch to `Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)`).
- `SkillGapService` (`SkillGapAnalysisEngine` v4.5 — must switch to `GET /api/v2/guidance/target/gap` / Phase 4 `CareerReadinessEngine` output).

**Required Phase 7 cutover sequence:**
1. Point `RoadmapService` to Phase 3 canonical evidence + Phase 4 target gap output.
2. Verify task generation handles `NULL` / unassessed skills without treating them as `0`.
3. Permanently remove/archive `SkillGapAnalysisEngine` v4.5, `UserSkillService`, `CareerDiscoveryService`, and `CareerMatchingEngineV5` from the active backend.
