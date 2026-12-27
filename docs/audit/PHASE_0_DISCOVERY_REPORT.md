# SkillPilot Phase 0 Discovery Report

Last reviewed: 2026-12-27. Conclusions below are from current source, migration files, test definitions/execution and read-only aggregate E2E database inspection. Recommendations are labeled separately.

## 1. Repository and branch state

At start, working tree was clean on local `feature/major-update-2-admin-data-e2e`, HEAD `4c8b641b2a6ac3ce73bf9fdb2dc0fe7b8e346b5d`. No local `origin/feature/major-update-2-admin-data-e2e` ref, local `develop`, or remote `origin/develop` ref existed. History shows the branch contains Major Update 1 (`64b6c9a` and descendants) and Major Update 2 commits (`5ce2408`, `6a39ee5`, `e23536e`, current docs commit). A new local `develop` branch was created at the exact base SHA. No commits were made in Phase 0; no push occurred; `main`, MU1 and MU2 branches were not checked out or changed. Initial status was clean. Final status contains documentation-only Phase 0 changes.

## 2. What SkillPilot actually is

SkillPilot is a modular-monolith student career exploration app with deterministic, manually weighted matching; skill readiness/gap diagnostics; capacity-aware roadmap generation; resource and support flows; optional Gemini explanation/guidance; and a sizeable admin control plane. It is not a machine-learned career prediction product. It does not yet have verified production-grade market data: V26 contains hand-seeded sample observations, and source lifecycle changes in V33 mark source state but do not remove those observations. Career crosswalks and question mappings need review before numeric recommendations or market facts are represented as authoritative.

## 3. Technology and architecture

Backend is Java 17 / Spring Boot 3.2 with MVC controllers, Spring Security/JWT, JPA/Hibernate, repositories and Flyway migrations V1–V33. Frontend is React 19/TypeScript/Vite with an Express API proxy and Playwright tests. MySQL is the local/runtime datasource; backend automated tests run H2. No Docker/Compose deployment files were found. Spring `ddl-auto` validates the schema; Flyway owns migration.

```mermaid
flowchart LR
  Browser --> React[React SPA + TypeScript]
  React --> Proxy[Express API proxy]
  Proxy --> API[Spring Boot controllers]
  API --> Security[JWT and role checks]
  Security --> Services[Domain services and deterministic engines]
  Services --> Repos[Spring Data repositories]
  Repos --> MySQL[(MySQL / Flyway V1–V33)]
  Services --> Gemini[Optional Gemini provider]
  Services --> Mail[SMTP]
  Services --> Imports[Reviewed O*NET / DCS file imports]
```

Main backend domains: authentication/profile; interests/skills; questionnaire; career evidence/discovery; skill gaps; roadmap and progress; learning resources; market observations/imports; AI; support; product analytics; and admin governance/operations. See [System Architecture](../architecture/SYSTEM_ARCHITECTURE.md).

## 4. Student workflow

1. User registers/logs in; verification/reset flows use email when configured.
2. Profile, user interests and self-rated skills are persisted via user APIs.
3. Active questions/options are fetched and answer selections are upserted per user/question.
4. `CareerDiscoveryService` gathers evidence and scores each active career with V5, then stores recommendation run/history.
5. Target career powers skill-gap analysis; user can generate/replan roadmap and update task progress.
6. Learning resources and support are separate feature surfaces. AI can explain match, gap, roadmap, market or resource guidance, with deterministic fallback.

The current Playwright student test does not traverse steps 3–6. It covers login, profile, support reload and admin block. Full student demo acceptance is therefore not established.

## 5. Administrator workflow

Fourteen admin workspaces are grouped in Catalog, Data, Operations and Intelligence. Workspace deep links are in query state; pages are lazy-loaded. Data admins can preview and stage O*NET/DCS CSV/TSV imports, review/publish staged career records and inspect source status. Automated provider pulls are explicitly unavailable; retired providers return 410. Operations includes DB safety and backup UI, but automated schedule/retention/off-host/active cutover are missing. The previous Major Update 2 Playwright report documents 7/7 passes, but this Phase 0 run did not repeat browser tests because the occupied local backend was default profile and not verified safe for E2E mutations.

## 6. Algorithms and product claims

- **Matching:** V5 is active. Evidence dimensions and weights are skill 35%, interest 20%, orientation 15%, experience 15%, education 15% by default, configurable; weights renormalize over evidenced dimensions. It is deterministic, not calibrated probability.
- **Assessment:** 12 seeded single-choice questions/48 options. Answers are stored; static option ID map produces orientation dimension hit rates. The editable question-to-skill map has 143 seed rows but is not consumed by matching. API does not enforce `single` cardinality.
- **Skill gaps:** levels 0–5; null unassessed; essential requirements double-weighted for readiness. Overall readiness includes unassessed in denominator; demonstrated readiness excludes them.
- **Roadmap:** 3/6/12 months, weekly hours 2–60, 85% time budget/capacity, prerequisite/priority ordering and generic learn/practice/build/review tasks. Tasks are deterministic templates; specific learning resources are separate.
- **Market display:** stored metric values are read, but V26 sample rows are synthetic; service hardcodes employer lists and fallback demand and reports high confidence for nonempty observations. Those are not trustworthy official facts.
- **AI:** one Gemini provider, disabled by default, structured context/prompt/validation/cache/log/fallback. No OpenRouter, RAG, vector store or live provider call verified.

Formulas and weaknesses: [Algorithm and Business Logic Audit](ALGORITHM_AND_BUSINESS_LOGIC_AUDIT.md) and [Assessment and Matching Architecture](../architecture/ASSESSMENT_AND_MATCHING_ARCHITECTURE.md).

## 7. Database and safe observation

Migration-defined current schema is V33. Read-only aggregate inspection of the allowlisted `skillpilot_e2e` schema showed 12 active careers, 38 active skills, 12 active questions, 48 options, 143 question-skill mapping rows, 92 career-skill requirements, 17 external mappings, 26 market observations and one ingestion run. It had DCS `DATASET_NOT_IMPORTED` with 15 DCS observation rows, demonstrating historical/seed rows are not proof of an official import. No personal rows were queried. The active `skillpilot` database was not queried or modified.

Migration safety preflight blocks selected populated destructive migrations and unmanaged/failed history but is not a data-preserving upgrade engine. Unsafe populated schemas can be intentionally blocked with no supported forward path yet. See database audit and safe upgrade guide.

## 8. Integrations and deployment

O*NET file parsing and optional live connection test exist; actual official file import was not tested. DCS parser accepts reviewed release files; it has no live API and source authenticity depends on the operator. BLS, ESCO, Adzuna and ILOSTAT are retired active providers, historical rows remain. SMTP/Gemini are configuration-dependent; no live calls in this run. Windows scripts assume local MySQL, ports 8080/3000, and `.env`; no container orchestration or production deployment manifest was found.

## 9. Tests actually run

- Backend Maven: 255 tests, 0 failures/errors, 1 skipped; build success. Skipped test is gated live Gemini SDK test.
- Frontend: 44 passed, 0 failed.
- TypeScript `npm run lint`: passed.
- Production build: passed; initial JS bundle 249.23 kB minified / 74.97 kB gzip, lazy-loaded workspace/route chunks.
- Playwright: not rerun. Existing `docs/testing/E2E_TEST_COVERAGE.md` and Major Update 2 report claim 7/7 historically; current local port 8080 process had default profile command line, so tests were not run against it.
- Read-only MySQL aggregate query ran only against `skillpilot_e2e`; no DDL/DML.

## 10. Documentation and next phase

101 Markdown files were enumerated, including an existing 66-file `docs/archive/legacy_v2` tree. Historical reports were preserved; no mass archive move was done. Root README and docs index were revised to remove obsolete V1–V31/legacy provider claims. The exact active question and all 48 option-to-skill mappings are in [Question Bank and Mapping Inventory](../data/QUESTION_BANK_AND_MAPPING.md). The complete path/title/status inventory is [here](PHASE_0_DOCUMENTATION_MIGRATION.md).

The next implementation phase should first review and approve the ten-career shortlist, classify V26 seeds as fixtures, eliminate unsupported market display defaults, verify source crosswalks, and align the questionnaire model before changing match weights. The [Phase 1 plan](PHASE_1_IMPLEMENTATION_PLAN.md) gives dependencies, likely files, migration/API/testing impacts and acceptance gates. Do not start implementation before reviewing and approving that plan.
