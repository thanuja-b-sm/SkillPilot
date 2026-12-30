# SkillPilot — Phase 6 Readiness Audit (Updated Phase 6.1)

**Branch:** `feat/career-guidance-redesign` @ `4023af4` (uncommitted Phase 4 + Phase 5 work preserved)  
**Baseline:** Schema `V46`, active dataset `golden-2026.11` (`28` active ICT careers, `48` canonical skills, `179` requirements, `21` approved RIASEC profiles, `12` education profiles, `0` work-value profiles), active config `phase4-v1.0`.  
**Mode:** Read-only audit & documentation only — zero application code, test, or DB changes.  
**Full Input-to-Outcome Trace:** See [`PHASE_6_STUDENT_INPUT_AND_OUTCOME_TRACE.md`](PHASE_6_STUDENT_INPUT_AND_OUTCOME_TRACE.md).

---

## 1. Verified Student-Facing Architecture
- **Routes (`frontend/src/App.tsx`):** lazy-loaded `HomePage`, `RegistrationPage`, `LoginPage`, `ProfilePage`, `CareerDiscoveryPage`, `QuestionnairePage`, `CareerResultsPage` (legacy V5), `TargetCareerSelectionPage`, `SkillGapAnalysisPage`, `RoadmapPage`, `SupportPage`, `ProgressiveAssessmentPage` (`/assessment-v2`), `SkillEvidencePage` (`/evidence`), `GuidancePage` (`/guidance`), `AdminDashboardPage` (`/admin`).
- **Protected routes (`App.tsx:41`):** `['profile', 'skill-gap', 'roadmap', 'target-selection', 'support', 'assessment-v2', 'evidence', 'guidance']`.
- **Two decoupled pipelines confirmed:**
  - **Legacy V5:** `ProfilePage` + `CareerDiscoveryPage` + `QuestionnairePage` → `CareerMatchingEngineV5` → `CareerResultsPage` → `TargetCareerSelectionPage` → `SkillGapService` → `RoadmapService` (reads `user_skills` & `user_target_careers`).
  - **Phase 3/4 V2:** `ProfilePage.majorFieldOfStudy` + `/assessment-v2` + `/evidence` → `Phase3StudentProfileQueryService` (read-only) → `Phase4GuidanceEvaluationService` → `/guidance` (explicit pull-based `POST /api/v2/guidance/evaluate`).

## 2. Verified Gaps & Risks
1. **Navigation disconnect (`Header.tsx`, `IMPORTANT`):** Desktop, tablet, and mobile menus link **only** to legacy `discovery` and `results`. Students cannot discover `/assessment-v2`, `/evidence`, or `/guidance` from top navigation.
2. **Legacy vs. V2 coexistence ambiguity (`IMPORTANT`):** No clear notice distinguishing legacy V5 `/results` (and `Target`/`Gap`/`Roadmap`, which still read `user_skills`) from independent V2 `/guidance` (`suitability-v1`, `readiness-v1`).
3. **Stale-evaluation UX (`IMPORTANT`):** Saving `ProfilePage`, completing `/assessment-v2`, or updating `/evidence` does **not** auto-run `POST /api/v2/guidance/evaluate`; students must be prompted to re-evaluate on `/guidance`.
4. **Guidance filtering & accessibility (`IMPORTANT`):** `GuidanceV2Controller.java:42` supports `category` filtering, not yet exposed in `GuidancePage.tsx`; the 2×2 SVG scatter plot needs an accessible table alternative.
5. **Data coverage honesty (`NON_BLOCKING`):** `3` published careers (`database-administrator`, `database-architect`, `information-security-engineer`) have `0` active skill requirements; `7` core careers lack approved RIASEC profiles; `16` new careers lack education profiles; `0/28` have work-value profiles.

## 3. Readiness Verdict
**READY FOR PHASE 6 IMPLEMENTATION (SUBJECT TO OWNER APPROVAL).** All backend APIs and core frontend modules exist and pass `363` backend + `55` frontend + `20` Python + `12/12` Playwright tests. **Zero new Flyway migrations or scoring changes required.**
