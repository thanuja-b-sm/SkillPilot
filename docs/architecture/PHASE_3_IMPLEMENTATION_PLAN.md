# SkillPilot — Phase 3 Implementation Plan (Progressive Assessment & Evidence Profiling)

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `6bf209f` (`test(okb): verify V36-to-V40 upgrade and close Phase 2`)
**Status:** **Detailed execution blueprint — implementation NOT yet authorized.**
**Companion Docs:**
- [PHASE_3_READINESS_REVIEW.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_READINESS_REVIEW.md)
- [PHASE_3_DATA_MODEL.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_DATA_MODEL.md)
- [PHASE_3_API_CONTRACT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_API_CONTRACT.md)
- [PHASE_3_TEST_STRATEGY.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_TEST_STRATEGY.md)

---

## 1. Stage Breakdown & Dependencies

Tightly related work is grouped into **five cohesive stages (3.A–3.E)**:

| Stage | Objective | Complexity | Depends On |
|---|---|---|---|
| **3.A** | Database foundation (`V41–V43`), JPA entities, enums & repositories | Medium | Owner sign-off on Phase 3 product decisions & v1 item bank wording |
| **3.B** | Core backend services (`AdaptiveBranchingEngine`, session/scoring service, `StudentEvidenceService`, Phase 4 read-only snapshot) | High | 3.A |
| **3.C** | Versioned REST APIs (`/api/v2/assessment/**`, `/api/v2/evidence/**`, `/api/admin/evidence/**`, `/api/admin/assessment/**`) + MockMvc RBAC/ownership tests | Medium | 3.B |
| **3.D** | Frontend progressive assessment & Level 3 evidence UI (`frontend/src/features/assessment-v2/`) + unit tests | High | 3.C |
| **3.E** | Full MySQL `8.0.42` (`V40 → V43`) upgrade, concurrency, Playwright E2E, cross-stack regression & closure report | Medium | 3.A–3.D |

---

## 2. Detailed Stage Specifications

### Stage 3.A — Schema (`V41–V43`), Entities, Enums & Repositories
- **Scope:** Additive Flyway migrations `V41__progressive_assessment_schema.sql`, `V42__seed_progressive_assessment_v1.sql` (original non-IP exploratory items + balanced `pg_adaptive_rules`), and `V43__student_skill_evidence_schema.sql` (`CHECK` constraint `proficiency_level IS NULL OR proficiency_level BETWEEN 0 AND 5`); update `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION = "43"`.
- **Expected files:**
  - `backend/src/main/resources/db/migration/V41–V43*.sql`
  - `backend/src/main/java/com/skillpilot/entity/assessment/*` & `repository/assessment/*`
  - `FlywayMigrationSafetyConfiguration.java` & `FlywayMigrationSafetyConfigurationTest.java`
- **Tests:** H2 `MODE=MySQL` schema validation + `FlywayMigrationSafetyConfigurationTest` + `V40 → V43` MySQL `8.0.42` constraint check.
- **Acceptance:** `V1–V40` untouched; `ddl-auto: validate` passes on H2 & MySQL `8.0.42`; zero reproduced O*NET IP items; balanced item count per RIASEC dimension.
- **Stop condition:** Do not start 3.B until v1 item wording/counts are owner-approved.

### Stage 3.B — Domain Services & Adaptive Branching Engine
- **Scope:**
  - `AdaptiveBranchingEngine` — pure deterministic evaluator reading `pg_adaptive_rules` (`priority ASC`), outputting ordered non-repeating `LEVEL_2` item codes + `triggeredRuleCodes`.
  - `ProgressiveAssessmentService` — consent recording, start/resume (`idempotencyKey`), single-response upsert (rejects items outside assigned queue or `COMPLETED` sessions), atomic `completeSession(...)` with `PESSIMISTIC_WRITE` on session row, computing `student_interest_profiles` (**`NULL` for incomplete dimensions**).
  - `StudentEvidenceService` — CRUD + soft-archive, strict `0..5` / `NULL` handling, URL validation (`http`/`https`), reset `verificationStatus` to `UNVERIFIED` on substantive edits, admin verification (`ROLE_ADMIN`) with mandatory rationale & `student_skill_evidence_audit` emission.
  - `Phase3StudentProfileQueryService` — read-only `getEvidenceSnapshot(userId)` for future Phase 4 (zero scoring!).
- **Tests:** Unit tests for branching determinism, `NULL ≠ 0`, idempotency, verification reset on edit, audit trail, and concurrency serialization.
- **Risk:** Never coerce `NULL` to `0`; never auto-overwrite `user_skills` (keeps V5 100% isolated).

### Stage 3.C — Versioned REST Controllers, DTOs & Security Tests
- **Scope:**
  - `ProgressiveAssessmentController` (`/api/v2/assessment/**`)
  - `StudentEvidenceController` (`/api/v2/evidence/**`)
  - `AdminEvidenceController` (`/api/admin/evidence/**`, `/api/admin/assessment/versions`)
  - Explicit validated DTOs under `com.skillpilot.dto.v2` (never expose raw JPA entities or accept client `userId`/`actorId`/`verificationStatus`).
  - Scoped exception handling matching Stage F (`ResourceNotFoundException → 404`, `IllegalArgumentException → 400`, `IllegalStateException` / DB conflict `→ 409`).
- **Tests:** MockMvc matrix (`401` anon, `403` non-owner / student on admin routes, `200/201` owner/admin, `400` validation, `404` missing, `409` conflict/frozen session).

### Stage 3.D — Progressive Assessment & Evidence Frontend (`assessment-v2`)
- **Scope:**
  - API client + TypeScript types (`frontend/src/features/assessment-v2/`).
  - Onboarding consent & exploratory disclaimer gate.
  - Level 1 Quick Discovery stepper with live progress, auto-save, and resume banner.
  - Optional Level 2 Adaptive Discovery invitation (shows transparent trigger reason without jargon) & stepper.
  - Exploratory Interest Profile view (explicit `Unassessed` label for `NULL`, coverage breakdown, disclaimer — **zero** success-probability language).
  - Level 3 Skill Evidence manager (create/edit/archive, `NULL`/`0..5` anchored rubric selector, orthogonal source & verification badges, artifact URL validation).
  - Minimal Admin Evidence Verification queue view (or route inside Admin catalog/data group).
  - Responsive (`1280×800`, `768×1024`, `390×844`) & WCAG keyboard/ARIA accessible.
- **Tests:** `npm run lint`, `npm test` (new unit tests for state/resume/`NULL` vs `0`/badges), `npm run build`.
- **Boundary:** Do not alter existing V5 `CareerResultsPage` scoring display or `RoadmapPage`.

### Stage 3.E — Integration, `V40 → V43` Upgrade, Playwright E2E & Phase 3 Closure
- **Scope:**
  - `Phase3V40ToV43UpgradeMySqlIntegrationTest` + `Phase3AssessmentMySqlIntegrationTest` on disposable `skillpilot_test` (dropped cleanly afterward).
  - New Playwright spec `frontend/e2e/phase3-assessment.spec.ts` covering consent → Level 1 → reload/resume → complete → Level 2 → Level 3 evidence CRUD → Admin verify → Student sees `VERIFIED`.
  - Full regression: Maven (`.\mvnw.cmd -B test`), Python (`17/17`), Frontend (`lint`/`test`/`build`), all Playwright specs (`3002`/`8081` → `skillpilot_e2e`).
  - Produce `docs/audit/PHASE_3_CLOSURE_REPORT.md`.

---

## 3. Complexity & Major Risks

| Risk | Severity | Mitigation |
|---|---|---|
| **Inadvertently altering V5 scores or Roadmap** | High | Strict additive tables (`V41–V43`); zero writes to `user_skills` or `user_question_answers` from Phase 3 flows. |
| **Unapproved / skewed custom assessment items** | High | Owner + rubric sign-off before Stage 3.A seed (`V42`); balanced 3 items per RIASEC dimension in Level 1, 2 per dimension in Level 2. |
| **O*NET IP contamination** | High | All items authored original to SkillPilot; explicitly labeled exploratory. |
| **Concurrent session completion / double submit** | Medium | `idempotencyKey` + `UQ(session_id, item_id)` + `PESSIMISTIC_WRITE` on `pg_assessment_sessions` row. |
| **Cross-user data leakage on `/api/v2/*`** | High | Derive `userId` exclusively from `@AuthenticationPrincipal SecurityUser`; MockMvc ownership tests required in 3.C. |

---

## 4. Explicit Phase 3 Completion Criteria

1. `V41–V43` apply cleanly on both fresh `V1–V43` and genuine `V40 → V43` MySQL `8.0.42` upgrade with Hibernate `ddl-auto: validate`.
2. Level 1 required (~3–5 min target) + Level 2 optional adaptive (~5–10 min target) + Level 3 orthogonal evidence work end-to-end with resume, `NULL ≠ 0`, and mandatory exploratory disclaimer.
3. Admin verification workflow enforces `ROLE_ADMIN` and records server-derived actor + audit history.
4. `Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)` ready for Phase 4 (with zero Phase 4 scoring implemented).
5. Full Maven, MySQL `8.0.42`, Python, Frontend, and Playwright regressions green; active `skillpilot` / `skillpilot_dev` untouched.
6. Zero unintended changes to V5 matching, Roadmap, or Phase 2 OKB tables.
