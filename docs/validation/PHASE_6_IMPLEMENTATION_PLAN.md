# SkillPilot — Phase 6 Implementation Plan (Updated Phase 6.1)

**Scope:** Frontend UX integration only (navigation, journey continuity, category filtering, accessibility, stale-snapshot prompt, feature-flag gating). **Zero DB migrations, zero scoring changes, zero Phase 3/V5/Roadmap changes, zero new AI features.**

## 1. Execution Sequence
1. **Navigation & Feature-Flag Gating (`Header.tsx`):** expose `/assessment-v2`, `/evidence`, and `/guidance` in desktop, tablet, and mobile navigation behind an explicit env/config flag (default enabled in local/QA), preserving legacy `/discovery` and `/results`.
2. **Post-Completion Journey CTAs (`ProgressiveAssessmentPage.tsx`, `SkillEvidencePage.tsx`):** add direct navigation links to `/evidence` and `/guidance` upon assessment completion and from the evidence portfolio — zero changes to assessment scoring, consent, CRUD, or verification logic.
3. **Guidance Filtering, Stale-Prompt & Accessibility (`GuidancePage.tsx`, `helpers.ts`):**
   - Wire existing `category` filter query param (`GET /api/v2/guidance/careers?category=...`).
   - Add concise pull-based refresh notice explaining that changes in `/profile`, `/assessment-v2`, or `/evidence` require clicking **Run Evaluation**.
   - Add accessible summary table alternative + ARIA labels alongside the 2×2 SVG scatter plot.
   - Add clear coexistence note distinguishing V2 `/guidance` from legacy V5 `/results` (and `Target`/`Gap`/`Roadmap`).
4. **Tests:** extend `frontend/src/__tests__/guidanceV2.test.ts` and `frontend/e2e/phase4-guidance.spec.ts` to verify navigation links, category filter, NULL/partial badges, stale-refresh guidance, accessibility table, and mobile responsive layout.

## 2. Files Planned to Change (Phase 6 Implementation Only)
- `frontend/src/components/Header.tsx`
- `frontend/src/features/guidance-v2/GuidancePage.tsx`
- `frontend/src/features/guidance-v2/helpers.ts`
- `frontend/src/features/assessment-v2/ProgressiveAssessmentPage.tsx` *(CTA link only)*
- `frontend/src/features/assessment-v2/SkillEvidencePage.tsx` *(CTA link only)*
- `frontend/src/__tests__/guidanceV2.test.ts`
- `frontend/e2e/phase4-guidance.spec.ts`

## 3. Explicit Exclusions (Deferred / Out of Scope)
- No backend scoring, controller, or entity changes; no Flyway migrations; no live DB mutations.
- No cutover of `TargetCareerSelectionPage`, `SkillGapService`, or `RoadmapService` to Phase 3/4 data (deferred to post-Phase 6 / Phase 7).
- No AI/ML additions.
