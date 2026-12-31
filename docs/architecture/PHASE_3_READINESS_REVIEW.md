# SkillPilot — Phase 3 Readiness Review

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `6bf209f` (`test(okb): verify V36-to-V40 upgrade and close Phase 2`) — pushed to `origin/feat/career-guidance-redesign`
**Schema Baseline:** Flyway `V1–V40`
**Scope:** Planning and documentation **only** — no source code, tests, migrations, or config modified; no database accessed; no Phase 3 implementation started.
**Companion Documents:**
- [PHASE_3_IMPLEMENTATION_PLAN.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_IMPLEMENTATION_PLAN.md)
- [PHASE_3_DATA_MODEL.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_DATA_MODEL.md)
- [PHASE_3_API_CONTRACT.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_API_CONTRACT.md)
- [PHASE_3_TEST_STRATEGY.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_3_TEST_STRATEGY.md)

---

## 1. Baseline Confirmation

- **Phase 2 (`bde474d` → `6bf209f`)** is complete, verified across all stacks (Maven `335/335`, MySQL `8.0.42` `8/8` suites / `14/14` tests, Python `17/17`, Frontend `lint=0`, `48/48`, `build=0`, Playwright `9/9`), and pushed to `origin/feat/career-guidance-redesign`.
- **OKB foundation ready:** `V37–V40` provide versioned source concepts/occupations, curated career RIASEC profiles (`career_riasec_profiles`), immutable publication snapshots (`okb_career_publications`), and RBAC-protected `/api/admin/okb/**` APIs.
- **V5 & Roadmap intact:** `CareerScoringEngine`, `RoadmapService`, `/api/questionnaire/**`, `/api/user/skills/**`, and all `40` legacy `career_external_mappings` rows remain untouched.
- **Reconciliation note:** Earlier drafts (e.g., `CAREER_GUIDANCE_DEVELOPMENT_PLAN.md`) mentioned `occupation_riasec_profiles`; the committed Phase 2 schema is `okb_source_riasec_profiles` + `career_riasec_profiles` + `okb_career_publications`. Phase 3 builds on the **actual committed `V37–V40` schema**.

---

## 2. Technical Gap Analysis

| Area | Current Implementation | Required Phase 3 Behavior | Gap | Proposed Solution |
|---|---|---|---|---|
| **Student profile & onboarding** | `User.java` has `degreeLevel`, `majorFieldOfStudy`, `institutionName`, `graduationYear`, `educationStatus`, `preferredWorkMode`, `weeklyHoursAvailable` | Minimal academic profile captured in Level 1 onboarding; optional `academicYear` | Missing `academicYear` & onboarding-consent timestamp | Reuse `User`; add nullable `academic_year` & `assessment_consent_at` (`V41`) |
| **Assessment sessions & resume** | No session table; flat `user_question_answers` unique on `(user_id, question_id)` | Resumable Level 1 & Level 2 sessions with progress, timestamps, and immutable version binding | Cannot resume interrupted runs, preserve history, or separate attempts | New `pg_assessment_sessions` (`V41`) |
| **Question bank & versioning** | `questions` / `question_options` flat, unversioned, 12 items, `q-11` skew defect | Immutable versioned instruments (`pg_assessment_versions`, `pg_assessment_items`, `pg_assessment_options`); balanced RIASEC-informed & work-value items; **zero O*NET IP items** | No versioning, no Level 1/2 split, no RIASEC construct weights | New versioned question bank tables (`V41`) + initial seed (`V42`), legacy `questions` untouched |
| **Level 1 quick discovery** | Single 12-question form mapping to `WorkOrientationDimension` only | Required, ~3–5 min target, exploratory disclaimer, captures initial RIASEC-informed interests + brief work values | No exploratory disclaimer, no RIASEC-informed profile output, no coverage tracking | Level 1 item block inside `pg_assessment_items` + `StudentInterestProfile` (`V41`) |
| **Level 2 adaptive discovery** | Not implemented | Optional, ~5–10 min target, deterministic branching triggered by ambiguous/tied interest dimensions without repeating Level 1 items | Zero adaptive rule engine or branching tables | `pg_adaptive_rules` (`V41`) + deterministic `AdaptiveBranchingEngine` |
| **Answer storage & history** | `user_question_answers` overwrites previous answer in place | Append/per-session responses linked to exact `version_id` and `item_id`; historical sessions immutable | Overwrites lose history when questions change | `pg_assessment_responses` (`V41`) unique on `(session_id, item_id)` |
| **Evidence collection & provenance** | `UserSkill` has `level` (`null`/`0..5`), legacy `EvidenceSource` (`USER_PROVIDED`, `SELF_ASSESSMENT`, etc.), `EvidenceConfidence` | Orthogonal 4-field model: `proficiency_level` (`0–5` or `NULL`), `evidence_source` (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`), `verification_status` (`UNVERIFIED`, `PARTIALLY_VERIFIED`, `VERIFIED`), provenance metadata | Legacy enum conflates source/trust; no artifact rows for projects/certs/coursework/employment | New `student_skill_evidence` (`V43`) keeping `user_skills` intact for V5 & Roadmap |
| **Skill proficiency updates** | `UserSkillService` updates single `user_skills` row directly | Level 3 records never conflate `NULL` with `0`, never treat certification as automatic `4–5` | No multi-evidence history or non-ordinal projection | Evidence service stores immutable/audited items; explicit student-confirmed or rule-bounded summary sync to `user_skills` (optional behind flag) |
| **Evidence verification workflow** | Only `verified_at` timestamp on `UserSkill` | `UNVERIFIED` / `PARTIALLY_VERIFIED` / `VERIFIED` with reviewer, rationale, timestamp, and audit trail | No verification workflow or admin review endpoint | `PATCH /api/admin/evidence/{id}/verify` (`ROLE_ADMIN`) + audit fields (`V43`) |
| **Student profile & assessment APIs** | `/api/user/profile`, `/api/user/skills`, `/api/questionnaire` | Versioned `/api/v2/assessment/**` and `/api/v2/evidence/**` with strict ownership checks & idempotency keys | New session/branching/evidence endpoints do not exist | New controllers under `com.skillpilot.controller.v2`; legacy routes untouched |
| **Frontend assessment UX** | `QuestionnairePage.tsx`, `CareerDiscoveryPage.tsx`, `ProfilePage.tsx` | Progressive Level 1 → optional Level 2 → Level 3 evidence manager; resume, progress, exploratory disclaimer, orthogonal badges, WCAG-accessible & responsive | No Level 1/2/3 UX, adaptive flow, or evidence-artifact manager | New feature module `frontend/src/features/assessment-v2/` + route integration |
| **Admin content management** | `/api/admin/master-data` manages legacy `questions` | Read-only inspection of published `pg_assessment_versions` + evidence verification queue | Full authoring UI deferred | Minimal read-only version endpoint + admin evidence verification endpoint |
| **Auth, RBAC & privacy** | JWT + `SecurityUser` + `@PreAuthorize` + per-user ownership | Strict owner-only access on student sessions/evidence; `ROLE_ADMIN` for verification; informed consent recorded; no sensitive demographic collection | Need consent gate + ownership tests on new `/api/v2/*` routes | Enforce `user.getId()` from `@AuthenticationPrincipal SecurityUser` on every endpoint |
| **V5 & Roadmap compatibility** | V5 reads `user_skills` + `user_question_answers`; Roadmap reads `user_target_careers` + `SkillGapService` | Zero breakage to V5 or Roadmap | Shared-table mutation could silently alter V5 scores | Strict additive tables (`V41–V43`); zero writes to V5 tables from Level 1/2 |
| **Phase 4 integration** | Phase 4 will read structured interests, work values, and orthogonal evidence | Clean read-only service contract exposing `StudentInterestProfile` + `student_skill_evidence` + coverage | No Phase 4 reader contract yet | Define `Phase3StudentEvidenceSnapshot` Java record & DTO (no Phase 4 scoring!) |

---

## 3. Existing Components Reused vs. Newly Built

- **Reused unchanged:** `User`, `Skill`, `Career`, `SecurityUser`, `GlobalExceptionHandler`, `AdminAuditService`, `FlywayMigrationSafetyConfiguration`, `V1–V40` OKB tables, V5 `CareerScoringEngine`, `RoadmapService`, `/api/user/profile`, `/api/user/skills`, `/api/questionnaire`.
- **Newly built (additive):** `V41–V43` migrations, `pg_assessment_*` entities/repos/services, `AdaptiveBranchingEngine`, `StudentEvidenceService`, `/api/v2/assessment/**` & `/api/v2/evidence/**` controllers, `/api/admin/evidence/**`, `frontend/src/features/assessment-v2/`.

---

## 4. Risks & Owner Decisions Required

### Already Established by Methodology (No Re-Approval Needed)
- Original SkillPilot exploratory items only (**no** O*NET Interest Profiler items copied or paraphrased).
- Holland RIASEC is a theoretical foundation only; results labeled **exploratory**.
- Orthogonal 4-field evidence model (`proficiency_level`, `evidence_source`, `verification_status`, provenance).
- `NULL` / `UNASSESSED` never coerced to `0`; interest is not ability; certification is not automatic proficiency.
- Level 1 required (~3–5 min target); Level 2 optional (~5–10 min target); Level 3 ongoing.

### Product Decisions Requiring Owner Approval Before Implementation
1. **Level 1 & Level 2 item bank authoring & review:** Approve final original wording and construct mappings (proposed: `18` Level 1 interest items = `3` per RIASEC dimension + `6` brief work-value items; `12` Level 2 adaptive follow-up items = `2` per RIASEC dimension triggered on tied/ambiguous top dimensions).
2. **`user_skills` synchronization policy:** Should adding a Level 3 `student_skill_evidence` row **never** auto-overwrite `user_skills.level` during Phase 3 (recommended — keeps V5 100% isolated until Phase 4!), or allow an explicit user-triggered "Copy to skill rating" button?
3. **Consent enforcement:** Require explicit consent checkbox (`assessment_consent_at`) before starting Level 1, or display inline disclosure at onboarding?
4. **Evidence file uploads:** Confirm URL/metadata-only provenance in Phase 3 (recommended — avoids virus-scanning/object-storage infrastructure scope), deferring binary file uploads.
5. **Admin authoring UI:** Confirm deferring full assessment-version authoring UI (author via versioned Flyway seed SQL in Phase 3) and keeping only read-only version inspection + evidence verification endpoints.

### Deferred to Phase 5 (External Validation)
- Empirical internal consistency (Cronbach's alpha), test–retest reliability, and expert content-validity sign-off with `≥ 3` ICT lecturers/advisors.

---

## 5. Readiness Verdict

**Status: `READY WITH CONDITIONS`**

Phase 2 provides a verified, clean, pushed foundation (`6bf209f`, `V1–V40`). Phase 3 implementation is fully architected across the five companion documents and can proceed immediately once the owner confirms the five product decisions in Section 4 (especially the Level 1/2 item-count/wording approval and `user_skills` isolation policy).
