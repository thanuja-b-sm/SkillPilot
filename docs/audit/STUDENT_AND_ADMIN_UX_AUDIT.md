# Student and Admin UX Audit

Last reviewed: 2026-12-27. Source and test definitions were reviewed. Browser screenshots/console checks were not repeated because ports 8080/3000 were already occupied by a backend with no verified E2E profile.

## Student journey and page inventory

Routes/components cover registration/login and verification, dashboard, profile, skills/interests, questionnaire/assessment, career discovery/results/details, target career, skill gap, roadmap/progress, resources, support and AI explanation/guidance. The intended journey is coherent: registration → profile/evidence → assessment/discovery → matches → target → gap → roadmap → learning/progress. However, not every journey is represented in current browser tests.

The Playwright student spec currently verifies home/access gate, invalid and valid login, profile view, support page/reload persistence, admin block and selected console errors. It does not exercise assessment submission, career match generation, explanation correctness, target persistence, skill gap, roadmap generation/task updates, resource access or AI. Therefore the title “Student Journey” overstates coverage if read as full end-to-end acceptance.

The SPA uses central API client/state patterns and route-level lazy loading. Loading/error/empty behaviors vary by component and should be checked for each important API. Contract tests cover state semantics but do not establish visual quality, accessibility, or all viewport behavior. No detailed accessibility audit was run in this phase.

## Admin navigation and workspaces

Major Update 2 source groups 14 workspaces into **Catalog**, **Data**, **Operations** and **Intelligence**, and preserves workspace state in `?workspace=<key>`. Admin route and workspace content are lazy-loaded; navigation badges are based on API state. `AdminShell.tsx`, `AdminDashboardPage.tsx`, `AdminOverviewWorkspace.tsx` and E2E tests are the main sources.

The admin Playwright test covers group visibility, ingestion deep-link reload, fixture preview/stage, database safety, backup workspace, support and audit. It does not invoke backup creation/restore, verify each workspace's CRUD, or test every pagination/filter/configuration action. One fixed pass of 7 Playwright tests is documented in the Major Update 2 report; this Phase 0 run did not repeat them.

## API integration and UX risks

- Questionnaire schema says single choice but API accepts multiple selected IDs.
- Admin question/option edits can leave `CareerEvidenceService` static orientation mappings stale.
- Career explanation AI context can fabricate fallback 50-valued evidence when no match exists; AI may explain that fallback as real data.
- Career market view exposes hardcoded employer lists and default demand; frontend provenance should suppress these as unobserved.
- Market data visibility must distinguish seeded fixture/historical records, verified release imports, projections and unavailable values.
- Session/route authorization has E2E checks for selected cases, but direct URL and backend ownership matrix needs broader tests.
- E2E admin uses synthetic fixture staging, which is useful for the workflow but does not prove official data fidelity.

## UX recommendations

1. Make the student journey progressively collect only evidence that improves a next decision. Clearly separate career-fit score from skill readiness and explain confidence as evidence coverage.
2. Expose only imported market values with date, geography, methodology and source release; show explicit unavailable state otherwise.
3. Validate question choice count consistently in UI and API. After admin edits, show whether the question changes orientation/skill evidence and require a mapping preview.
4. Surface roadmap deferred skills and why they were deferred; link tasks to curated resources only when the mapping exists.
5. Add accessible labels, keyboard/focus checks, reduced-motion handling and responsive states to automated browser checks.
6. Extend Playwright with assessment → match → target → gap → roadmap → task progress and support; assert persisted values after reload.
