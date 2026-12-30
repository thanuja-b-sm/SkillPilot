# SkillPilot — Phase 6 UX & Product Specification (Updated Phase 6.1)

**Reference Trace:** [`PHASE_6_STUDENT_INPUT_AND_OUTCOME_TRACE.md`](PHASE_6_STUDENT_INPUT_AND_OUTCOME_TRACE.md)

## 1. Unified Student Journey (Phase 6 V2 Flow)
`Profile & Major (/profile) → Progressive Assessment (/assessment-v2) → Skill Evidence (/evidence) → Career Guidance (/guidance) → Compare & Inspect Career Detail`

- Legacy `/discovery`, `/results`, `/target-selection`, `/skill-gap`, and `/roadmap` remain **accessible and untouched** as the V5 baseline (Target, Skill Gap, and Roadmap still consume `user_target_careers` and legacy `user_skills` until a later phase).

## 2. Screen Responsibilities & Information Hierarchy
1. **Top Navigation (`Header.tsx`):** add feature-gated links for **Assessment**, **Skill Evidence**, and **Career Guidance** across desktop, tablet, and mobile viewports alongside existing legacy links.
2. **Progressive Assessment (`/assessment-v2`):** preserve Phase 3 Level 1 / Level 2 / consent flow verbatim; add clear next-step CTAs to **Add Skill Evidence (`/evidence`)** and **View Career Guidance (`/guidance`)** after completion.
3. **Skill Evidence (`/evidence`):** preserve Phase 3 CRUD/verification badges verbatim; add next-step CTA to **Evaluate Career Readiness (`/guidance`)**.
4. **Career Guidance Dashboard (`/guidance`):**
   - **Explicit Evaluation Banner:** remind students that changes to `/profile`, `/assessment-v2`, or `/evidence` require clicking **Run Evaluation** to update persisted snapshots.
   - **Independent Suitability Display:** score (`NULL` = `Unavailable`), coverage %, confidence badge, RIASEC alignment, work-values (`Unavailable — no career profile`), academic alignment status (`MATCHED` / `UNRELATED_FIELD` / `AMBIGUOUS_FIELD` / `STUDENT_FIELD_MISSING` / `CAREER_EDUCATION_PROFILE_MISSING`).
   - **Independent Readiness Display:** Readiness on Assessed Skills, Overall Requirement Fulfillment, skill coverage %, essential/optional breakdown, dual verification summary (`anyVerifiedScoredAssessedCount` / `anyVerifiedArtifactAssessedCount`).
   - **Strict Non-Blending Rule:** never display a combined score, probability of success, or treat unassessed skills as weaknesses.
5. **Career Comparison & 2×2 Scatter Plot:** keep existing SVG plot (omitting `NULL` points), add keyboard/screen-reader table alternative, wire `category` filter (`GET /api/v2/guidance/careers?category=...`), and preserve independent NULL-last sorting (`suitability`, `readiness`, `fulfillment`, `title`).
6. **Career Detail Modal:** overview, suitability breakdown, readiness gaps & met skills, verification provenance, education alignment, RIASEC note, and evaluation history.

## 3. Coexistence & Downstream Notice
- Clearly label legacy **Discovery / Matches (V5)** vs. **Assessment / Evidence / Guidance (V2)** so students understand that `My Target`, `Skill Gap`, and `Roadmap` currently reflect legacy `user_skills`.

## 4. Empty, Loading, Error & Responsive States
- Empty state guides students directly to `/assessment-v2` or `/evidence`.
- Partial/missing data renders truthful badges (`No Skill Evidence`, `No Requirements Yet`, `No RIASEC Profile`).
- Mobile (`390px`) stacks cards cleanly above horizontal-scroll comparison table.
