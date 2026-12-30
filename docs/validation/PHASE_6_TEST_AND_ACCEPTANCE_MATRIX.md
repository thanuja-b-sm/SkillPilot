# SkillPilot — Phase 6 Test & Acceptance Matrix (Updated Phase 6.1)

| ID | Area | Verification Scenario | Acceptance Criterion |
| --- | --- | --- | --- |
| `P6-T01` | Navigation | Desktop, tablet, mobile header links | Student navigates seamlessly between `Assessment`, `Evidence`, and `Guidance`; legacy `Discovery`/`Results` remain reachable. |
| `P6-T02` | Auth Guard | Unauthenticated access to `/guidance`, `/assessment-v2`, `/evidence` | Blocks cleanly without exposing protected data (`App.tsx:41` + guest states). |
| `P6-T03` | Category Filter | Select category on `/guidance` | Calls `GET /api/v2/guidance/careers?category=...` and filters table + scatter plot identically. |
| `P6-T04` | Independence | Inspect table & detail modal | Separate Suitability & Readiness scores; zero blended score; independent NULL-last sorting. |
| `P6-T05` | NULL / Partial Data | Student views `database-administrator` (`0` reqs) or core career with `0` RIASEC | Truthfully displays `Unavailable` / `No Requirements Yet` / partial coverage; never renders `0%`. |
| `P6-T06` | Pull-Based Refresh | Student updates `majorFieldOfStudy` or evidence, then visits `/guidance` | Clear prompt guides student to click **Run Evaluation** so stale snapshots are never mistaken for fresh calculations. |
| `P6-T07` | Coexistence Clarity | Student compares `/results` vs `/guidance` | Notice explains V5 baseline vs V2 independent evaluation and that `Target`/`Gap`/`Roadmap` still use legacy `user_skills`. |
| `P6-T08` | Accessibility | Screen-reader / keyboard check on 2×2 scatter plot | Accessible table alternative & ARIA labels present; focusable controls reachable by keyboard. |
| `P6-T09` | Responsive | `390px` mobile, `768px` tablet, `1280px` desktop | Zero horizontal overflow or clipped buttons. |
| `P6-T10` | Regression | Full backend + frontend + Playwright | Backend `363` tests green, frontend lint/unit/build green, Playwright `12/12`+ green. |
