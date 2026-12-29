# SkillPilot — Phase 3 Closure Report
## Progressive Assessment, Student Profiling & Evidence Management

**Branch:** `feat/career-guidance-redesign`  
**Baseline HEAD:** `6bf209f` (`test(okb): verify V36-to-V40 upgrade and close Phase 2`)  
**Target Schema:** Flyway `V1–V43` (additive migrations `V41`, `V42`, `V43` only; `V1–V40` untouched)  
**Working Tree Status:** Uncommitted (awaiting owner review; no commit, push, merge, PR, or deployment performed)  
**Verdict:** **READY FOR OWNER REVIEW**

---

## 1. Executive Summary

Phase 3 delivers the owner-approved progressive exploratory assessment (`sp-discovery-v1`), orthogonal skill evidence portfolio, minimal admin verification queue, and read-only Phase 4 integration contract (`Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)`), while keeping legacy `user_skills`, `user_question_answers`, V5 Career Matching, and Roadmap completely isolated and unchanged.

### Key Deliverables Implemented

- **Stage 3.A — Database Foundation (`V41–V43`):**
  - `V41__progressive_assessment_schema.sql`: adds `users.academic_year` and `users.assessment_consent_at`; creates `pg_assessment_versions`, `pg_assessment_items`, `pg_assessment_options`, `pg_adaptive_rules`, `pg_assessment_sessions`, `pg_assessment_responses`, and `student_interest_profiles`.
  - `V42__seed_progressive_assessment_v1.sql`: seeds `sp-discovery-v1` (24 Level 1 items: 18 RIASEC + 6 Work Values; 12 Level 2 follow-up items; 0–4 Likert options; 3 adaptive rules: `RULE_LOW_COVERAGE` priority 10, `RULE_TOP_TIE` priority 20, `RULE_HIGH_AMBIGUITY` priority 30).
  - `V43__student_skill_evidence_schema.sql`: creates `student_skill_evidence` (with `CHECK (proficiency_level IS NULL OR (proficiency_level >= 0 AND proficiency_level <= 5))`, constraint name `chk_sse_prof_range`) and `student_skill_evidence_audit`.
  - Updated `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` to `"43"` and aligned `FlywayMigrationSafetyConfigurationTest`.
  - Added JPA entities and repositories under `com.skillpilot.entity.assessment` and `com.skillpilot.repository.assessment`.

- **Stage 3.B — Domain Services (`com.skillpilot.service.assessment`):**
  - `AdaptiveBranchingEngine`: deterministic rule evaluator (`LOW_COVERAGE_DIMENSION` exact `2/3` only; `TOP_DIMENSION_TIE <= 5.0`; `HIGH_AMBIGUITY_SPREAD <= 10.0`; ascending priority = evaluation order, not weight; deduplicates; caps at 12; never repeats answered Level 1 items).
  - `ProgressiveAssessmentService`: informed-consent gate, session start/resume with `idempotencyKey`, single-response upsert, `PESSIMISTIC_WRITE`, atomic completion, `NULL` preserved for `< 2/3` Level 1 dimensions (distinct from `0.00`), equal item weighting on `0–100` normalized scale, Level 1 profile preserved as `is_current=true` if Level 2 is skipped/abandoned.
  - `StudentEvidenceService`: URL/metadata-only evidence CRUD, soft-archive, `http`/`https`-only URL validation, `UNVERIFIED` default, substantive edits reset verification status to `UNVERIFIED`, admin verification with required rationale and audit trail, zero writes to legacy `user_skills`.
  - `Phase3StudentProfileQueryService`: read-only `getEvidenceSnapshot(userId)` handoff contract for Phase 4 (zero scoring/ranking).

- **Stage 3.C — REST APIs, DTOs & Exception Handler:**
  - `Phase3Dtos`: explicit validated records; zero raw entities; zero client-supplied `userId`, `actorId`, `verificationStatus`, `verifiedBy`, or `verifiedAt`.
  - `Phase3ExceptionHandler`: scoped to `com.skillpilot.controller.v2`.
  - `ProgressiveAssessmentController` (`/api/v2/assessment/**`), `StudentEvidenceController` (`/api/v2/evidence/**`), and `AdminPhase3Controller` (`/api/admin/assessment/versions`, `/api/admin/evidence/**`, `@PreAuthorize("hasRole('ADMIN')")`).

- **Stage 3.D — Frontend Module (`frontend/src/features/assessment-v2/`):**
  - Typed API client, DTOs, and formatting helpers (`formatInterestScore` and `formatProficiency` explicitly distinguishing `null` = `Unassessed` from numeric `0`; `validateArtifactUrl`; separate source/verification badges).
  - `ProgressiveAssessmentPage` (`/assessment-v2`): consent gate + exploratory disclaimer, Level 1 stepper with auto-save/resume, ARIA `radiogroup` accessibility, optional Level 2 invitation & stepper, Exploratory Interest Profile view with coverage counts, session history.
  - `SkillEvidencePage` (`/evidence`): create/edit/archive evidence with separate Proficiency, Evidence Source, and Verification Status badges.
  - `AdminEvidenceQueueWorkspace` (`/admin?workspace=evidence`): read-only assessment versions list + filterable verification queue with rationale-required verification and audit history.
  - Wired routes in `types.ts`, `AppContext.tsx`, `App.tsx`, `AdminShell.tsx`, and `AdminDashboardPage.tsx`.

- **Stage 3.E — Verification & Closure:**
  - Added `Phase3AdaptiveBranchingTest`, `Phase3AssessmentApiH2Test`, `Phase3V40ToV43UpgradeMySqlIntegrationTest`, `frontend/src/__tests__/assessmentV2.test.ts`, and `frontend/e2e/phase3-assessment.spec.ts`.

---

## 2. Consolidated Verification Matrix

| Layer | Suite / Command | Result | Evidence / Notes |
| --- | --- | --- | --- |
| Backend Maven (full suite) | `.\mvnw.cmd -B test` | **343 tests: 0 failures, 0 errors, 16 skipped (BUILD SUCCESS, 2m13s)** | Final post-fix full run verified zero regressions across all suites (`Phase3AdaptiveBranchingTest` 5/5, `Phase3AssessmentApiH2Test` 2/2, `FlywayMigrationSafetyConfigurationTest` 10/10, `ForgotPasswordTest` 2/2, `RegistrationVerificationTest` 8/8, `CareerMatchingEngineV5BenchmarkTest` 2/2, `V5RepresentativeProfilesValidationTest` 1/1, `RoadmapServiceTest` 9/9). The 16 skipped tests are opt-in MySQL integration tests (including `Phase3V40ToV43UpgradeMySqlIntegrationTest`, run separately below). |
| Backend Phase 3 targeted | `.\mvnw.cmd -B test "-Dtest=Phase3AssessmentApiH2Test,Phase3AdaptiveBranchingTest"` | **7/7 passed** (0 fail, 0 errors) | `Phase3AdaptiveBranchingTest`: 5/5; `Phase3AssessmentApiH2Test`: 2/2 |
| Backend JAR package | `.\mvnw.cmd -B package -DskipTests` | **BUILD SUCCESS** | Packaged `skillpilot-backend-0.0.1-SNAPSHOT.jar` |
| MySQL 8.0.42 V40→V43 upgrade | `Phase3V40ToV43UpgradeMySqlIntegrationTest` (`-Dskillpilot.run.phase3.mysql.tests=true`) | **1/1 passed** | `UPGRADE_ALLOWED`, `V40 → V43` in `0.66s`, legacy `user_skills` & `careers` preserved verbatim, 36 `sp-discovery-v1` items / 3 rules verified, `chk_sse_prof_range` rejected `-1` & `6` (error 3819), `Hibernate ddl-auto=validate` **PASS**, disposable `skillpilot_test` dropped |
| Python data pipelines | `unittest` (`okb`, `onet`, `bls`) | **17/17 passed** | `okb`: 10/10, `onet`: 4/4, `bls`: 3/3 |
| Frontend lint / unit / build | `npm run lint; npm test; npm run build` | **0 errors, 52/52 passed, build succeeded** | Includes 4 new tests in `assessmentV2.test.ts` |
| Playwright E2E (isolated `skillpilot_e2e` at `V43`, ports `3002`/`8081`) | Existing 5 specs (full run) | **9/9 passed** | `admin-journey`, `authorization`, `phase4-cross-journey` (2), `responsive` (3), `student-journey` (2) |
| Playwright E2E (Phase 3) | `e2e/phase3-assessment.spec.ts` | **1/1 passed** (24.8s) | Consent → L1 (24 items) → skip L2 → exploratory profile → desktop/tablet/mobile overflow checks → evidence CRUD (`Unassessed` / `Project` / `Unverified`) → admin verifies in `/admin?workspace=evidence` → student reload sees `Verified` |
| E2E teardown | Port check `3002`, `8081` | **Clean** | `PORTS_STILL_LISTENING=[]` |

---

## 3. Defects Found & Fixed During Verification

1. `ProgressiveAssessmentController.java`: missing `Phase3Dtos.` qualifier on `EXPLORATORY_NOTICE`. Fixed.
2. `AdminPhase3Controller.java` (`verifyEvidence`) & `StudentEvidenceController.java` (`list`, `getOne`, `create`, `update`, `archive`): missing `@Transactional` caused `LazyInitializationException` when mapping lazy `User`/`Skill` proxies into DTOs. Fixed.
3. `frontend/src/features/assessment-v2/types.ts`: aligned `InstrumentStatus` (`'ACTIVE'` → `'PUBLISHED'`) to match `AssessmentEnums.InstrumentStatus`.
4. `frontend/src/features/assessment-v2/helpers.ts`: aligned `WORK_VALUE_LABELS` keys with the actual `V42` seed codes (`AUTONOMY`, `COLLABORATION`, `STABILITY`, `IMPACT`, `CREATIVITY`, `TECHNICAL_DEPTH`).
5. `frontend/src/features/assessment-v2/ProgressiveAssessmentPage.tsx`: explicit type narrowing (`v as number | null`) for `tsc --noEmit`.
6. `Phase3AssessmentApiH2Test.java`: added `@AfterEach` FK-ordered cleanup so downstream `ForgotPasswordTest` and `RegistrationVerificationTest` start clean; switched to existing seeded skill and actual `0–4` `V42` Likert scale.
7. `Phase3V40ToV43UpgradeMySqlIntegrationTest.java`: asserted `DataAccessException` with message `chk_sse_prof_range` (MySQL error 3819 wraps as `UncategorizedSQLException`); used `.profiles("e2e")` and CLI datasource args for `Hibernate ddl-auto=validate`.
8. `frontend/e2e/phase3-assessment.spec.ts`: used pre-verified E2E student account, deterministic wait on `completeJson.profile.level2Recommendation.recommended`, and waited for `Python` skill option before submitting evidence.

---

## 4. Database Safety Confirmation

- Active `skillpilot` and `skillpilot_dev` databases were **never** accessed or modified.
- Disposable `skillpilot_test` schema was dropped immediately in `finally` after MySQL `V40 → V43` verification.
- Isolated `skillpilot_e2e` schema upgraded cleanly from `V40 → V43` during Playwright E2E (`1.195s`).
- `local-data/` remains excluded from Git.

---

## 5. Known Limitations & Deferred Scope

- Phase 3 does **not** perform Career Suitability or Career Readiness scoring (deferred to Phase 4, which will consume `Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)`).
- Legacy `user_skills` and `user_question_answers` remain intentionally untouched; V5 and Roadmap are unaffected.
- Binary file uploads are intentionally out of scope (URL/metadata-only).
- Full assessment authoring UI is intentionally out of scope (read-only version inspection + evidence verification queue only).
- The 16 skipped tests in `.\mvnw.cmd -B test` are opt-in MySQL integration tests guarded by explicit system properties (not disabled or weakened). `Phase3V40ToV43UpgradeMySqlIntegrationTest` was executed explicitly against disposable `skillpilot_test` on MySQL 8.0.42 and passed `1/1`.

---

## 6. Authorization Boundary

All Phase 3 changes remain **uncommitted** on `feat/career-guidance-redesign` for owner review. No commits, pushes, merges, PRs, or deployments were executed.
