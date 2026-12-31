# SkillPilot — Phase 6 Readiness Audit (Phase 6.2 Architecture Reset)

**Branch:** `feat/career-guidance-redesign` @ `18ae6d8` (Phase 4 `100f128`, Phase 5 `e57e624`, Phase 6.1 `18ae6d8`)  
**Baseline:** Schema `V46`, active dataset `golden-2026.11` (`28` active ICT careers, `48` canonical skills, `179` requirements, `21` approved RIASEC profiles, `12` education profiles, `0` work-value profiles), config `phase4-v1.0`.  
**Companion Docs:**
- [`PHASE_6_TARGET_ARCHITECTURE.md`](PHASE_6_TARGET_ARCHITECTURE.md)
- [`PHASE_6_LEGACY_RETIREMENT_AND_MIGRATION_PLAN.md`](PHASE_6_LEGACY_RETIREMENT_AND_MIGRATION_PLAN.md)
- [`PHASE_6_TARGET_AND_GAP_INTEGRATION_SPEC.md`](PHASE_6_TARGET_AND_GAP_INTEGRATION_SPEC.md)
- [`PHASE_6_STUDENT_INPUT_AND_OUTCOME_TRACE.md`](PHASE_6_STUDENT_INPUT_AND_OUTCOME_TRACE.md)

---

## 1. Confirmed Architectural Reset Findings (Source-Verified)
1. **Two competing recommendation/skill pipelines:** Legacy V5 (`CareerDiscoveryService`, `CareerMatchingEngineV5`, `user_skills`, `questionnaire`) runs in parallel with Phase 3/4 (`Phase3StudentProfileQueryService`, `Phase4GuidanceEvaluationService`).
2. **Duplicate readiness formula (`SkillGapAnalysisEngine.java`):** `SkillGapService` computes **Skill Gap v4.5** from legacy `user_skills` and returns `readinessScore: 0` when a career has `0` requirements — directly contradicting Phase 4's `NULL` / `UNAVAILABLE_NO_REQUIREMENTS` invariant.
3. **Target persistence (`UserTargetCareer.java`):** Already enforces **1 active row per student** via `@OneToOne(unique = true)` on `user_id`, **but** lacks `selection_source`, `source_evaluation_id`, `updated_at`, and a target-change history table.
4. **Navigation gap (`Header.tsx`):** Desktop, tablet, and mobile menus still link only to legacy `discovery` and `results`, hiding `/assessment-v2`, `/evidence`, and `/guidance`.
5. **Unwired category filter (`GuidanceV2Controller.java:42`):** Backend already supports `category` filtering, not yet exposed in `GuidancePage.tsx`.
6. **Pull-based evaluation:** Profile/assessment/evidence updates do **not** trigger `POST /api/v2/guidance/evaluate`; students must be clearly prompted to refresh stale evaluations.
7. **Catalogue data gaps (`NON_BLOCKING`):** `3` published careers have `0` active skill requirements (`database-administrator`, `database-architect`, `information-security-engineer`), `7` core careers lack approved RIASEC profiles, `16` new careers lack education profiles, and `0/28` have work-value profiles.

## 2. Readiness Verdict
**READY FOR FINAL PHASE 6 IMPLEMENTATION PROMPT (pending owner approval of `V47` migration & legacy nav retirement).** All foundational Phase 3 and Phase 4 engines exist and are tested green (`363` backend, `55` frontend, `20` Python, `12/12` Playwright).
