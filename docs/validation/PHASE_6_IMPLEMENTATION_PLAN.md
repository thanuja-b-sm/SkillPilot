# SkillPilot — Phase 6.4 Implementation Plan & Exact File Inventory

**Status:** READY FOR SINGLE COMPREHENSIVE IMPLEMENTATION AUTHORIZATION.
**Baseline:** `18ae6d8` on `feat/career-guidance-redesign`, Schema `V1–V46`, config `phase4-v1.0`.
**Exclusions:** No scoring changes, no Phase 3 changes, no Roadmap redesign (Phase 7), no unapproved DB resets.

---

## Stage 6.A — `V47` Target Provenance, History & Read-Only Gap Snapshot API
| File | Status | Purpose / Planned Change |
| --- | --- | --- |
| `backend/src/main/resources/db/migration/V47__authoritative_target_provenance_and_history.sql` | New | Add `selection_source`, `source_evaluation_id`, `updated_at` to `user_target_careers`; create `user_target_career_history` (`VARCHAR(36)`/`VARCHAR(64)`/`TIMESTAMP`) |
| `backend/src/main/java/com/skillpilot/config/FlywayMigrationSafetyConfiguration.java` | Existing | Bump `LATEST_SCHEMA_VERSION` `"46"` → `"47"` |
| `backend/src/main/java/com/skillpilot/entity/UserTargetCareer.java` | Existing | Map `selectionSource`, `sourceEvaluationId`, `updatedAt` |
| `backend/src/main/java/com/skillpilot/entity/UserTargetCareerHistory.java` | New | JPA entity for target-change history |
| `backend/src/main/java/com/skillpilot/repository/UserTargetCareerHistoryRepository.java` | New | `findByUserIdOrderBySelectedAtDesc` |
| `backend/src/main/java/com/skillpilot/dto/request/TargetCareerRequest.java` | Existing | Add optional `selectionSource`, `sourceEvaluationId` |
| `backend/src/main/java/com/skillpilot/dto/response/TargetCareerResponse.java` | Existing | Add `selectionSource`, `sourceEvaluationId`, `updatedAt` |
| `backend/src/main/java/com/skillpilot/service/TargetCareerService.java` | Existing | Lock `users` row, validate evaluation ownership + career match, archive previous row to history, upsert single active target |
| `backend/src/main/java/com/skillpilot/controller/TargetCareerController.java` | Existing | Add `GET /api/user/target-career/history` |
| `backend/src/main/java/com/skillpilot/dto/guidance/Phase4Dtos.java` | Existing | Add `TargetGapAnalysisDto` & `TargetCareerHistoryDto` |
| `backend/src/main/java/com/skillpilot/service/guidance/Phase4GuidanceEvaluationService.java` | Existing | Add read-only `computeCurrentInputHash(...)` helper + `getTargetGapSnapshot(userId)` reusing exact `detailJson` |
| `backend/src/main/java/com/skillpilot/controller/guidance/GuidanceV2Controller.java` | Existing | Add `GET /api/v2/guidance/target/gap` |

## Stage 6.B — Unified Navigation, Shared Badges & Profile Decoupling
| File | Status | Purpose / Planned Change |
| --- | --- | --- |
| `frontend/src/components/Header.tsx` | Existing | Replace legacy nav links with `Profile → Assessment → Evidence → Guidance → My Target → Gap Analysis → Roadmap` (desktop, tablet, mobile) |
| `frontend/src/components/shared/GuidanceBadges.tsx` | New | Reusable NULL-safe `ScoreBadge`, `ConfidencePill`, `ReadinessBandBadge`, `VerificationChips`, `StaleEvaluationBanner` |
| `frontend/src/pages/ProfilePage.tsx` | Existing | Remove background V5 `recalculateCareerMatches()` calls; add link to refresh `/guidance` |
| `frontend/src/features/assessment-v2/ProgressiveAssessmentPage.tsx` | Existing | Add post-completion CTAs to `/evidence` and `/guidance` |
| `frontend/src/features/assessment-v2/SkillEvidencePage.tsx` | Existing | Add CTA to `/guidance` |

## Stage 6.C — Guidance UX, Target Selection & Gap Analysis Rebuild
| File | Status | Purpose / Planned Change |
| --- | --- | --- |
| `frontend/src/features/guidance-v2/api.ts`, `types.ts`, `helpers.ts`, `GuidancePage.tsx` | Existing | Wire `category` filter, accessible table alternative for 2×2 SVG scatter plot, **Set as Target** CTA (passes `sourceEvaluationId`), stale banner, link to `/skill-gap` |
| `frontend/src/api/target.api.ts`, `frontend/src/features/target/useTargetCareer.ts` | Existing | Support `selectionSource`, `sourceEvaluationId`, and `getHistory()` |
| `frontend/src/pages/TargetCareerSelectionPage.tsx` | Existing | Rebuild against `/api/v2/guidance/careers` + `/api/user/target-career/history` (remove `useCareerMatches()` legacy V5 dependency) |
| `frontend/src/api/gap.api.ts`, `frontend/src/features/gap/useSkillGap.ts` | Existing | Switch to `GET /api/v2/guidance/target/gap` + explicit `POST /api/v2/guidance/evaluate` refresh |
| `frontend/src/pages/SkillGapAnalysisPage.tsx` | Existing | Rebuild around exact Phase 4 snapshot: **Essential Gaps**, **Supporting Gaps**, **Unassessed Skills**, **Met Benchmarks**, **Missing Requirements**, stale banner |

## Stage 6.D — Legacy Superseded Notices & Verification
| File | Status | Purpose / Planned Change |
| --- | --- | --- |
| `frontend/src/pages/CareerDiscoveryPage.tsx`, `QuestionnairePage.tsx`, `CareerResultsPage.tsx` | Existing | Display clear read-only "Superseded" banner on direct URL visits linking to `/assessment-v2` / `/guidance` |
| `backend/src/test/java/com/skillpilot/guidance/Phase6TargetGapH2Test.java` | New | Backend H2 tests for `V47`, target locking/history/ownership, read-only gap snapshot, stale hash detection, zero-req NULL readiness |
| `frontend/src/__tests__/guidanceV2.test.ts` | Existing | Extend for category filter, badges, stale state, unassessed buckets |
| `frontend/e2e/phase4-guidance.spec.ts` | Existing | Extend Playwright E2E for full `Profile → Assessment → Evidence → Guidance → Target → Gap` journey |

## Verification Gates
- **Gate A:** Backend `mvnw.cmd -B test` + MySQL 8 disposable `V46 → V47` test.
- **Gate B:** Frontend `npm run lint`, `npm test`, `npm run build`.
- **Gate C:** Full Playwright E2E on isolated `skillpilot_e2e` at `V47`.
