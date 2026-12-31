# SkillPilot — Phase 8 Readiness Audit

**Date:** 2026-12-30  
**Scope:** Planning and readiness audit only — **no Phase 8 implementation started**.  
**Baseline:** Live `skillpilot` at Flyway **`V50`** (`MySQL 8.0.42`), branch `feat/career-guidance-redesign` @ `55d6b9a` (with Phase 7 changes ready for commit authorization).

---

## 1. Current Architecture Summary

SkillPilot is a monorepo university project:
- **Backend (`backend/`):** Spring Boot `3.2.4` (Java), Spring Security + JWT, JPA/Hibernate `6.4.4` (`ddl-auto: validate`), Flyway (`V1–V50`), MySQL `8.0.42`, optional Gemini AI guidance with strict response validation.
- **Frontend (`frontend/`):** React + TypeScript + Vite (`tsx server.ts`), Tailwind CSS, Vitest unit tests, Playwright E2E tests.
- **Authoritative Pipeline:**
  - **Phase 2 (OKB):** `29` careers (`28` active), `48` canonical skills, `179` career-skill requirements, O*NET 31.1 / ESCO v1.2.1 provenance.
  - **Phase 3 (Assessment & Evidence):** Progressive Level 1/Level 2 RIASEC + work-value assessment, independent student skill evidence management.
  - **Phase 4 (Suitability & Readiness):** Deterministic scoring engine (`suitability-v1`, `readiness-v1`), immutable evaluation snapshots (`56` rows), explainable gap analysis.
  - **Phase 5 (Validation & Benchmarking):** Benchmark harness, sensitivity analysis, Krippendorff's alpha.
  - **Phase 6 (Unified Student Journey):** Legacy V5 matching tables retired (`V48`), blue/sky-blue design system, career-aware Skills lifecycle.
  - **Phase 7 (Learning Roadmap Engine):** `Adaptive Roadmap Engine v6.0` (`V49`–`V50`), DAG prerequisite ordering, Phase 4 lineage & versioning, honest resource verification & SSRF guard, live-DB Flyway upgrade guard.

---

## 2. Completed Student Journey

`Profile → Assessment (L1/L2) → Evidence / Skills → Guidance (Phase 4) → Career Detail → My Target → Gap Analysis → Roadmap (v6.0) → Learning Resources & AI Guidance`

---

## 3. Remaining Functional Gaps & Technical Debt

| Area | Gap / Debt | Priority |
|---|---|---|
| **Legacy `SkillGapService` (`v4.5`)** | Still injected in `TargetCareerController.java` and `AiContextBuilder.java` (`buildSkillGapExplanationContext` / `buildCareerAssistantContext`). | **High** |
| **10 `V46` skills coverage** | `10` canonical skills (`automated-testing`, `digital-forensics`, `embedded-hardware-systems`, `it-governance`, `it-service-management`, `networking-fundamentals`, `operating-systems-admin`, `requirements-engineering`, `technical-documentation`, `telecom-systems`) have no `skill_learning_profiles`, prerequisites, or resources. | **High** |
| **Resource verification** | All `40` `learning_resources` are `UNVERIFIED` until an admin runs verification in-app (or curated check). | **Medium** |
| **Stale E2E specs** | `phase6-unified-journey.spec.ts` (Vite HMR console log noise) and `phase4-guidance.spec.ts` student test (old label `"Readiness on Assessed Skills"` vs `"Current Skills Readiness"`). | **Medium** |
| **Schema minor mismatch** | `skill_learning_profiles.skill_id` is `varchar(50)` while `skills.id` is `varchar(64)`. | **Low** |
| **Career work-value profiles** | Active careers lack published work-value reference profiles (handled transparently by Phase 4 missing-value logic). | **Low** |
| **Uncommitted Phase 7 diff** | `57+` uncommitted working-tree entries on `feat/career-guidance-redesign` @ `55d6b9a`. | **High** (before Phase 8) |

---

## 4. UX & Demo-Readiness Improvements

1. **End-to-end demo script & seeded showcase student** (isolated demo profile or documented local seed — never mutating live admin accounts unintentionally).
2. **Clear empty states** for first-time students landing directly on Dashboard, Roadmap, or Guidance before completing Assessment.
3. **One-click Admin Resource Verification UX** showing progress/summary counts (`Verified`, `Manual Review`, `Unavailable`, `Unverified`) so the demo highlights honest trust provenance.
4. **Printable / Exportable Roadmap Summary** (browser print stylesheet or Markdown/PDF view) for university presentation value without heavy backend infrastructure.

---

## 5. Data Quality Limitations

- `10` of `48` canonical skills rely on `PROVISIONAL_FALLBACK` effort defaults in Roadmap v6.0.
- `40` learning resources have not yet been HTTP-checked on live `skillpilot`.
- Career work-value reference data is incomplete across the `28` active careers.
- Do **not** fabricate learning hours, prerequisites, or psychometric claims to hide these limitations — keep explicit provenance badges (`CURATED_V17`, `PROVISIONAL_DEFAULT`, `UNVERIFIED`).

---

## 6. Security Considerations (Proportionate to a University Demo)

- **Already strong:** BCrypt passwords, JWT auth, RBAC (`ADMIN` vs `USER`), `OwnershipSecurityTest`, `FlywayMigrationSafetyConfiguration` live-DB guard, SSRF-hardened `LearningResourceHttpVerifier` (`http-verifier-v2`), `AiResponseValidator` exact-host allowlist, no secrets in Git (`local-data/` and `backend/.env` excluded).
- **Proportionate Phase 8 hygiene:**
  - Confirm `GEMINI_ENABLED=false` works gracefully everywhere during demos without errors.
  - Ensure no default demo passwords or tokens appear in tracked docs/code.
  - Keep `skillpilot_e2e` strictly separate from `skillpilot`.
  - Rotate `JWT_SECRET` only if the repo is ever hosted beyond local demo.

---

## 7. Existing Test Coverage

- **Backend Maven (`.\mvnw.cmd -B test`):** Last full run in Stage 7.3 passed `314` tests (`0` failures, `0` errors, `11` skipped; zero backend changes in Stages 7.4–7.7).
- **Frontend:** `npx tsc --noEmit` clean, `npm test -- --run` `56/56` passed, `npm run build` clean (Stage 7.5).
- **Playwright E2E (`skillpilot_e2e` at `V50`):** `phase7-roadmap.spec.ts` (`1/1`), `phase6g-skills-lifecycle.spec.ts` (`1/1`), `phase4-guidance.spec.ts` admin (`1/1`) passing; 2 stale non-Stage-7 specs need assertion updates.

---

## 8. Recommended Phase 8 Objectives (University-Project Focused)

Keep Phase 8 focused, practical, and free of enterprise overengineering:

1. **Retire remaining `SkillGapService` (`v4.5`) consumers** so Target Career and Ask SkillPilot are 100% Phase 4-authoritative.
2. **Curate real, verified metadata for the 10 `V46` skills** (profiles, prerequisites, and at least 1–2 authoritative resources each).
3. **Run authorized admin HTTP verification** on the `40` (or expanded) learning resources and review any `MANUAL_REVIEW_REQUIRED` / `UNAVAILABLE` links.
4. **Update the 2 stale Playwright specs** and run a clean full regression suite.
5. **Polish demo readiness** (guided empty states, clean printable roadmap view, repeatable university presentation walkthrough script).

---

## 9. Prioritized Implementation Stages

| Stage | Scope | Effort |
|---|---|---|
| **8.0** | Commit & tag completed Phase 7 (once owner authorizes). | Small |
| **8.1** | Migrate `TargetCareerController` & `AiContextBuilder` off `SkillGapService` and remove dead code. | Small–Medium |
| **8.2** | Curate the `10` V46 skills (profiles, prerequisites, real URLs) via additive Flyway migration `V51` + admin verification pass. | Medium |
| **8.3** | Fix 2 stale Playwright specs + widen `skill_learning_profiles.skill_id` to `VARCHAR(64)` (optional in `V51`). | Small |
| **8.4** | Demo polish: empty states, printable roadmap stylesheet, concise Demo Walkthrough guide. | Small |
| **8.5** | Final full regression (Maven + Vitest + Lint + Build + Playwright) and project submission checklist. | Small |

---

## 10. Dependencies & Risks

- **Dependency:** Commit Phase 7 before starting Phase 8 feature work so rollback stays clean.
- **Risk:** Adding unverified URLs or fabricated effort hours undermines SkillPilot's trust provenance — only add curated, verifiable sources.
- **Risk:** Running live HTTP verification in bulk may hit rate limits (`403`/`429`), which the verifier handles honestly as `MANUAL_REVIEW_REQUIRED`.
- **Non-goals (avoid overengineering):** Do **not** add microservices, Redis, Kafka, Kubernetes, S3 uploads, or CI/CD SaaS pipelines for a university demonstration.
