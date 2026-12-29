# SkillPilot — Phase 3 Test Strategy & Quality Gates

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Status:** Design specification only (no tests implemented).

---

## 1. Test Matrix by Risk Area

| Area | Layer | Key Assertions |
|---|---|---|
| **Flyway `V41–V43` fresh & upgrade (`V40 → V43`)** | MySQL `8.0.42` (`skillpilot_test`) + H2 | Fresh `V1–V43` and genuine `V40 → V43` upgrade succeed; `FlywayMigrationSafetyConfiguration` reports `UPGRADE_ALLOWED`, `target=43`; Hibernate `ddl-auto: validate` passes; all `V1–V40` rows (`40` legacy mappings, careers, skills, OKB) untouched |
| **Adaptive branching determinism** | Backend unit | Same Level 1 scores always select exact same ordered `LEVEL_2` item codes; never repeats any `LEVEL_1` item; `TOP_DIMENSION_TIE`, `LOW_COVERAGE_DIMENSION`, and `HIGH_AMBIGUITY_SPREAD` rules trigger deterministically by `priority ASC` |
| **Scoring fairness & `NULL ≠ 0`** | Backend unit | Incomplete dimensions remain `NULL` (never `0`); normalized `0–100` over each dimension's defined scale so students taking Level 2 are never penalized or inflated relative to Level 1-only students |
| **Session resume & interrupted flow** | Backend integration + Playwright | Leaving mid-Level 1 or mid-Level 2 and returning restores exact `assigned_item_codes_json`, saved responses, and `answeredCount` |
| **Duplicate & concurrent submissions** | Backend MySQL `8.0.42` integration | Duplicate `idempotencyKey` returns existing session (`200`); simultaneous `PUT` responses upsert cleanly under `UQ(session_id, item_id)`; submitting to `COMPLETED` session returns `409 STATE_CONFLICT`; two concurrent `/complete` calls serialize cleanly (`1` succeeds, `1` gets `409` or idempotent completed state) |
| **Orthogonal evidence & `NULL` vs `0`** | Backend unit + DB `CHECK` constraint + API | `proficiencyLevel = null` (`UNASSESSED`) distinct from `0`; `6` categorical `evidence_source` values; `3` `verification_status` values; DB rejects `proficiency_level = -1` or `6`; certification never auto-sets `4–5` or `VERIFIED`; substantive student edit resets `verificationStatus` to `UNVERIFIED` and writes audit event |
| **Admin verification RBAC & actor derivation** | MockMvc + MySQL `8.0.42` | Anonymous `401`, student `403`, admin `200`; `verifiedBy` derived strictly from `@AuthenticationPrincipal SecurityUser`; client-supplied `userId`/`verificationStatus` ignored or rejected |
| **Student ownership isolation** | MockMvc | Student B cannot read, answer, complete, or archive Student A's sessions or evidence (`404`/`403`) |
| **Informed consent & exploratory disclaimer** | API + Playwright | Starting/completing Level 1 requires consent (`assessment_consent_at`); exploratory disclaimer visible on Level 1 intro and profile result; zero claims of probability of career success |
| **V5 & Roadmap regression** | Full Maven + Cross-Journey | Existing `CareerMatchingEngineV5BenchmarkTest`, `V5RepresentativeProfilesValidationTest`, `RoadmapServiceTest`, and `CrossJourneyValidationIntegrationTest` pass unchanged |
| **Frontend unit tests** | `tsx --test` | Session state machine, resume hydration, `NULL` vs `0` formatting, orthogonal badge rendering, URL validation, error states |
| **Playwright student & admin journeys** | Chromium (isolated `skillpilot_e2e` on `3002`/`8081`) | Consent → Level 1 → resume mid-run → complete → optional Level 2 → Level 3 evidence CRUD → admin verifies evidence → student sees `VERIFIED`; desktop (`1280×800`), tablet (`768×1024`), mobile (`390×844`) responsive + basic keyboard/ARIA accessibility checks |

---

## 2. Exact Proposed Test Commands (Repository Scripts)

- **Backend unit & H2 suite:**
  `cd backend; .\mvnw.cmd -B test`
- **Phase 3 opt-in MySQL `8.0.42` integration tests (disposable `skillpilot_test` only):**
  - `.\mvnw.cmd -B test -Dtest=Phase3V40ToV43UpgradeMySqlIntegrationTest -Dskillpilot.run.phase3.mysql.tests=true`
  - `.\mvnw.cmd -B test -Dtest=Phase3AssessmentMySqlIntegrationTest -Dskillpilot.run.phase3.mysql.tests=true`
- **Frontend lint, unit tests & production build:**
  `cd frontend; npm run lint; npm test; npm run build`
- **Python pipeline regression (safety check, unchanged):**
  `Push-Location tools\data-pipeline; python -m unittest discover -s okb -p "test_*.py" -v; Pop-Location`
- **Playwright E2E (isolated `skillpilot_e2e` on `127.0.0.1:3002` / `8081`):**
  `cd frontend; npx playwright test --reporter=list`

---

## 3. Mandatory Exit Gate Before Phase 3 Closure

1. Zero failures and zero errors in full Maven regression (`.\mvnw.cmd -B test`).
2. `V40 → V43` upgrade rehearsal and Phase 3 MySQL `8.0.42` concurrency/constraint tests pass on disposable `skillpilot_test` (dropped cleanly afterward).
3. Frontend `lint`, `test`, and `build` exit `0`.
4. All Playwright specs (existing + new Phase 3 student/admin journeys) pass on isolated `skillpilot_e2e` with ports `3002` and `8081` released afterward.
5. Zero modifications to active `skillpilot` / `skillpilot_dev` databases, `V1–V40` migrations, V5 matching, or Roadmap logic.
