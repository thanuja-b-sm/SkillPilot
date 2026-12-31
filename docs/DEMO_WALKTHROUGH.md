# SkillPilot — Repeatable University Demo Walkthrough

**Environment:** Use an isolated demo/E2E database (`skillpilot_e2e` on ports `3002` / `8081` via `scripts/e2e/start-e2e.ps1`) or a dedicated non-admin student account. Do **not** modify live administrator accounts.

## 10-Step Demonstration Flow

1. **Student Login (`/login`)** — Sign in as a student (or register & verify a new student in `skillpilot_e2e`).
2. **Profile Completion (`/profile`)** — Add academic field (e.g., *Computer Science*) and basic preferences.
3. **Progressive Assessment (`/assessment-v2`)** — Complete Level 1 (18 RIASEC + 6 work-value items) with informed consent, then optional Level 2 follow-ups.
4. **Skills & Evidence (`/evidence`)** — Record initial self-assessed skill evidence; highlight that `UNASSESSED` stays distinct from `0` and verified evidence is never fabricated.
5. **Career Guidance (`/guidance`)** — Click *Update My Results* to run Phase 4 deterministic evaluation; inspect separate *Suitability* and *Current Skills Readiness* columns (no blended score).
6. **Target Career Selection (`/target-selection`)** — Pick a target career (`Set as Goal`) to lock in Phase 4 evaluation lineage.
7. **Personalized Roadmap Generation (`/roadmap`)** — Open *Regenerate Plan* and compare:
   - `3 Months` + `15 hrs/wk` (`INTENSIVE_SPRINT`) vs.
   - `6 Months` + `8 hrs/wk` (`STEADY_TRACK`) vs.
   - `12 Months` + `4 hrs/wk` (`EXTENDED_LIGHT_TRACK`)
   Add personal instructions (e.g., *"I have university lectures, prefer hands-on projects and testing"*) and point out **feasibility status**, **starting vs. desired level**, **planning rationale**, and **deferred requirements**.
8. **Roadmap Progress & Print View** — Complete a task, highlight the *Progress vs. Evidence* banner (checking off a task never inflates Phase 4 readiness), open *History*, and click *Print Summary*.
9. **Learning Resources** — Open a task's resources modal; point out honest `UNVERIFIED` badges and publisher authority (`STANDARDS_BODY` / `OFFICIAL_DOCUMENTATION`).
10. **Admin Resource Verification (`/admin?workspace=learning-catalog`)** — Sign in as admin to review verification status counts (`Verified`, `Manual Review`, `Unavailable`, `Unverified`) and manually verify selected links.
