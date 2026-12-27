# SkillPilot Full System Audit

**Audit date:** 2026-12-27  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `recovery/october-2026-integration` tracking `origin/recovery/october-2026-integration`  
**Audited commit:** `56d6290ec6b33410a76b8c36bc6658be78bec1b3`  
**Working tree at start:** clean. No application source or migration files were changed during the audit.

## 1. Executive summary

SkillPilot is a working, fairly broad local development application with a coherent deterministic core: a React/TypeScript client calls a Spring Boot API; user data, career evidence, recommendations, skill gaps, roadmaps, learning resources, and admin records are persisted through JPA/Flyway. The backend's domain and service tests are substantial. The observed build and test results are good: 254 backend tests passed with one skipped, 44 frontend tests passed, TypeScript checking passed, and the production frontend build completed.

The observed app is not production ready. The live smoke test verified an administrator login and many read-only admin endpoints, but the student journey, browser interactions, destructive/admin writes, and database upgrade against MySQL were not exercised. Those gaps matter because the only locally supplied working identity was an administrator, the local database is already in use, and a safe separate MySQL test schema was not established. Admin write workflows must not be inferred to work from a 200 GET or unit tests.

The biggest product integrity concern is data provenance. O*NET and ESCO ingestion implementations include hand-authored catalog records and sample mappings; the existence of adapters and a source-health status does not establish that a current authoritative dataset was retrieved. The health service treats ESCO, DCS, and ILOSTAT as successful without a live check. BLS and Adzuna have live HTTP client code, but this audit did not establish configured working credentials or successful provider responses. Gemini's admin health endpoint timed out during the live check; real AI generation was not verified. The safe user-facing direction is to market the core as deterministic career planning over a curated catalog until ingestion provenance and freshness are measurable.

There is a material migration safety issue: V16 deletes user-linked and master data before reseeding. This is destructive on an already populated database that has not recorded V16 as applied. V10, V12, and V17 also drop tables/columns. This may be acceptable as a one-time recovery history for the intended source state, but it is not safe to treat the full migration chain as a routine upgrade on an arbitrary legacy or production database. Never point an unverified populated database at this migration chain.

**Readiness:** suitable for local development and a controlled internal demo using disposable or explicitly protected data. It is not yet suitable for a real-user pilot or production deployment until migration handling, external data claims, operational safety, and full student/admin journeys are verified and hardened.

### Test totals

| Result | Count | Meaning |
|---|---:|---|
| PASS | 298 | 254 backend automated tests plus 44 frontend automated tests; all passed |
| FAIL | 0 | No automated test failure observed |
| PARTIAL | 2 | AI admin health/live provider path; external-data status/provenance |
| BLOCKED | 5 | Student end-to-end, real browser/mobile, live email, live data providers, and MySQL migration/upgrade validation |

Additionally, 21 local HTTP smoke checks were attempted: the backend health endpoint, frontend origin, administrator login/profile, 16 admin GET endpoints, and an unauthenticated admin request. Admin read routes generally returned 200; admin AI status timed out; unauthenticated admin access returned 401. These are smoke checks, not complete functional acceptance tests.

## 2. Application architecture

### Runtime shape

- **Frontend:** React 19, TypeScript 5.8, Vite 6, Tailwind 4, Lucide icons, and an Express server at port 3000. Express proxies `/api/*` to Spring Boot at port 8080. Production serving is built into the same Express entry point.
- **Backend:** Java 17, Spring Boot 3.2.4, Spring Security, Spring Data JPA, Hibernate validation, Flyway, and MySQL 8 in the documented local runtime. Tests use H2 in MySQL compatibility mode.
- **Persistence:** 31 Flyway SQL migrations; 74 entity classes and 53 repositories. Functional data includes users, profile/skills/interests/answers, careers and skill requirements, recommendation runs/results, roadmaps and task activity, resources/interactions, support, product events, market data, AI logs/cache, and admin/operations records.
- **Backend code inventory:** 32 controllers, 70 services, 155 DTO files, 74 entities, 53 repositories, 7 security classes, and 5 configuration classes (counts from source folders; these are file counts, not necessarily independent product modules).
- **Frontend feature inventory:** 12 student-facing workflow areas and 14 admin workspace entries/components, plus shared auth, navigation, API, analytics, toast, and assistant facilities. Admin navigation exposes 14 workspace keys.

### Request and calculation flow

The frontend uses shared API client modules and feature hooks. The backend owns authoritative persistence and calculations. The core path is registration/login → profile and discovery inputs → assessment answers and skills → deterministic match results and history → target career → skill-gap analysis → adaptive roadmap and resources → progress/support. The career engine is decomposed into evidence and fit calculators; roadmap and gap calculations are backend services. Optional Gemini calls are layered on top for explanation/guidance and have deterministic fallbacks.

### Routing and state

Navigation is a custom `PageId`/History API implementation in `AppContext`, not a routing library. It normalizes several legacy URLs and maintains auth state centrally. The admin workspaces are client-side state inside `/admin`; a workspace selection is not encoded in the URL. This is simple enough for the present app but limits deep links, browser history, independent page loading, and route-level testability. Access control also needs to remain backed by API authorization; frontend role state alone is not a security boundary.

### Infrastructure and local configuration

The checked-in templates document MySQL, SMTP, Gemini, O*NET, BLS, and Adzuna configuration. A local backend and MySQL process were already listening; the frontend and backend both returned HTTP 200. The existing local database was left untouched except for authentication and GET requests. No Docker/compose infrastructure, deployment manifests, or CI workflow were found in the repository inventory. Local scripts assume Windows/PowerShell and fixed port numbers. The frontend production bundle is about 900 KB minified (about 193 KB gzip) and triggers Vite's 500 KB chunk warning.

## 3. Feature inventory

Implementation status below describes what is present in source, not a blanket claim that every operation was verified.

| Area | Features found | Implementation status |
|---|---|---|
| Public/auth | Home, registration, login, email verification/resend, forgot/reset password, session restore/logout | Implemented; admin login verified live; full student lifecycle not run live; mail delivery unverified |
| Student profile | Profile read/update; education, experience, location, skills; structured career interests | Implemented in profile/user services and APIs; live student persistence not tested |
| Discovery and assessment | Interest discovery, career direction, skill assessment, questionnaire, answer submission/reset | Implemented; frontend state and API contract tests pass; full persisted student workflow blocked |
| Career discovery | Career catalog, deterministic matching/recalculation, explanations, recommendation history/compare, saved careers | Implemented; core engine unit-tested; live student ranking/persistence not tested |
| Target and gap | Target career set/read; target-specific and career-specific skill gap analysis | Implemented; engine/service tests pass; no live student target mutation tested |
| Roadmap | Generate/regenerate, preferences, milestones, tasks, completion, move, note, skip/defer, replan, progress | Implemented and unit-tested; live student workflow and data consistency not tested |
| Learning | Governed resources by skill/task, saved resources, opened/saved interaction tracking | Implemented; unit/service tests pass; real link quality and student usage not checked |
| Market view | Career market observations/history/source health | Implemented as a data model/service/API; provenance and provider freshness are not established |
| Support | Student ticket create/list/detail/reply/close/reopen; admin queue/reply/status/assignment/stats | Implemented; service tests pass; live create/reply lifecycle not exercised |
| Product analytics | Client event queue, server ingestion, admin overview/funnels/features/career/roadmap/resource/AI/support/integrity/export | Implemented; service/client tests pass; real-user event quality not measured |
| AI | Career/gap/roadmap/market explanations, resource guidance, assistant, summary enhancement, admin status/test/toggle/model | Implemented as optional provider orchestration with validation and deterministic fallbacks; live provider path timed out in this audit |
| Admin: overview/analytics | Platform dashboard, analytics reports/export | Implemented; overview and analytics GET smoke checks returned 200 |
| Admin: master data | Career, skill, requirements, question/options/mappings, prerequisites, orientation, education, transferable roles | Implemented; reads verified, writes not tested against shared DB |
| Admin: users/support | User directory/details/status/role/reset; support queue and transitions | Implemented; reads verified, mutations not tested |
| Admin: resources/matching | Resource CRUD/verify; matching configuration publish/governance | Implemented; reads verified, writes not tested |
| Admin: ingestion/integrity | Provider sources, runs, staged records/review/bulk approve/publish, CSV import, integrity report | Implemented; read endpoints verified, real ingestion and writes not tested |
| Admin: operations/audit | Health/metrics/maintenance/restart request/errors/audit/backups/restore check | Implemented with limitations; reads verified; backup/create/maintenance writes not tested |
| Admin: AI | Status/test/configuration | Implemented; status GET timed out; mutation endpoints deliberately not called |

“Career progression” is represented by transferable-role and roadmap concepts, but no independently verified full progression UX was observed. No student notification center, file upload/storage, or general background job framework was discovered. Market scheduling is a periodic source-health check, not a full recurring ingestion scheduler.

## 4. Student functionality audit

### Observed evidence

- Registration/login and session APIs are present. The supplied admin identity authenticated successfully and `/api/auth/me` returned an administrator profile. Password was not included in this report.
- Password reset and verification flows have backend tests. Those tests do not prove SMTP delivery; test output showed mail was skipped when sender configuration was absent in the isolated test profile.
- Frontend tests validate API request shapes and state behavior for auth, discovery, matches, target, gap, roadmap, and resources. They use mocks and do not exercise a real browser or persistent live account.
- The UI uses backend data for scores and progress; frontend tests explicitly reject local fabricated match/gap formulas and verify task API mutation behavior. This is a good contract direction.
- The local admin identity is not a representative student fixture. To avoid adding a new record to the already-running database without an isolated dataset, no student account was created and no write-based student journey was run.

### Student test matrix

| Module | Test case / expected result | Actual result | Status | Severity | Evidence / notes |
|---|---|---|---|---|---|
| Authentication | Admin login returns token and profile; role is derived from API | Login succeeded; profile identified role as admin | PASS | Low | Live local `/api/auth/login`, `/api/auth/me`; credentials omitted |
| Logout/session | Logout clears token and session; expired session returns to login | Frontend architecture tests pass; live browser session transition not exercised | PARTIAL | Medium | `auth.session.test.ts`; no browser automation available |
| Registration | Valid registration creates a usable student; duplicate/invalid input is rejected | Backend registration/verification tests pass; no live record created | PARTIAL | Medium | H2 tests only; SMTP and browser workflow unverified |
| Forgot/reset password | Anti-enumeration, code validation, reset and subsequent login | Backend tests cover code mismatch/success and unknown email response; mail delivery skipped in tests | PARTIAL | High | `ForgotPasswordTest`; no real email integration verified |
| Email verification | Verify, resend, invalid/reused code handling | Backend tests pass; live SMTP/code delivery not checked | PARTIAL | High | `RegistrationVerificationTest` |
| Profile | Create/edit profile and education/experience; persisted after refresh | API/service present; no student write/readback run | BLOCKED | Medium | Shared local DB not used for student mutation |
| Skills/interests | Save/update skills and interests; input validation and reconciliation | Services and unit tests pass; live persistence not tested | PARTIAL | Medium | `UserInterestServiceTest`, reconciliation and skill tests |
| Assessment | Load questions, submit valid/invalid/duplicate answers, reset and persist | Controllers/services and integration tests exist; student browser flow not run | PARTIAL | Medium | H2 test coverage only |
| Career recommendations | Recalculate from user evidence; ranking/history reflects evidence after refresh | Engine and history tests pass; live student results not verified | PARTIAL | High | Deterministic service tests; no fabricated test result claimed |
| Target career | Set/replace target and observe dependent gap/roadmap refresh | Frontend contract tests pass; live write and dependent refresh not run | PARTIAL | Medium | `target.gap.test.ts` |
| Skill gap | Show server readiness/priority and incomplete evidence honestly | Engine and frontend contract tests pass; live data flow not run | PARTIAL | Medium | `SkillGapAnalysisEngineTest`, frontend tests |
| Roadmap | Generate/replan and persist task completion/moves/notes/status | Engine/service and frontend contract tests pass; live student journey not run | PARTIAL | High | `RoadmapGenerationEngineTest`, `RoadmapServiceTest` |
| Resources | Discover real resources, save and track interaction | Resolver/service/client tests pass; URLs and current availability not manually checked | PARTIAL | Medium | `LearningResourceResolverTest`, `LearningResourceServiceTest` |
| Dashboard/market | Correct user-specific stats and sourced market data | No full student dashboard was exercised; source status/provenance concerns remain | BLOCKED | High | Market implementation audit below |
| Notifications | User notification lifecycle | No user notification module/API was found | NOT IMPLEMENTED | Low | Feature inventory from source |
| Support | Create ticket, reply, close/reopen and persist across session | Service tests pass; live lifecycle not run | PARTIAL | Medium | `SupportTicketServiceTest` |

## 5. Administrator functionality audit

The admin navigation defines 14 workspace keys: overview, analytics, matching, AI, assessment, resources, users, support, operations, audit, careers, skills, integrity, and ingestion. Actual operations extend beyond those labels, including bulk staged-data approval and configuration publication.

| Workspace | Read-only live check | Operations present in code | Audit status |
|---|---|---|---|
| Platform overview | `/api/admin/dashboard` 200 | Summary and navigation to modules | Read verified; display accuracy/actions unverified |
| Product intelligence | `/api/admin/analytics/overview` 200 | Funnels, features, career, roadmap, resource, AI, support, integrity, export | Read verified; analytics correctness against live events unverified |
| Matching configuration | `/api/admin/matching-config` 200 | Publish governed configuration | Read verified; publish and downstream ranking effect not tested |
| AI experience | `/api/admin/ai/status` timed out | Connection test, toggle, model update | PARTIAL; endpoint can incur an actual provider generation request; no mutation made |
| Assessment | `/api/admin/questionnaire` 200 | Question/options/skill mapping CRUD | Read verified; validation, deletes, and student reflection unverified |
| Learning catalog | `/api/admin/learning-resources` 200 | Create/update/archive/verify | Read verified; writes not tested |
| User directory | `/api/admin/users?page=0&size=5` 200 | Search/page/details/status/role/reset | Read verified; status/verification indicators and state changes not validated |
| Support queue | `/api/admin/support-tickets` 200 | Stats/detail/reply/status/assignment | Read verified; transitions/audit not live-tested |
| Operations & safety | Health and metrics 200 | Maintenance, restart request, error resolve, backup/download/restore check | Reads verified; risky operations not invoked |
| Audit trail | `/api/admin/operations/audit-logs?page=0&size=5` 200 | Paginated audit read | Read verified; audit completeness for all writes not established |
| Careers & roles | `/api/admin/careers` 200 | Career CRUD/activate, requirements, orientation/education/transferable roles | Read verified; mutations not tested |
| Skills DAG | `/api/admin/skills` 200 | Skill CRUD/activation and prerequisites | Read verified; cycle prevention/impacts not live-tested |
| Dataset integrity | `/api/admin/dataset/integrity` 200 | Integrity report and impact endpoints | Read verified; data quality result not reproduced in report because response includes local data details |
| Data ingestion center | Runs/sources 200 | Trigger, source test/refresh, staging review, bulk approve, publish, CSV import | Read verified; actual import/ingestion not run |

Admin authorization was checked with an unauthenticated request to operations health, which returned 401. Backend security tests cover role/ownership contracts. A non-admin live account was unavailable, so student-to-admin access was not exercised end-to-end. No administrative mutation was attempted, so persistence and cross-module reflection remain unverified.

### Admin risks and misleading elements

- The shell contains static labels such as “Assessment (12Q)”, “Careers & Roles (12)”, and “Skills DAG (38)”; the skills badge is dynamic, but other counts should be derived or removed if they do not match current records.
- The backup endpoint returns backup entity records (including filesystem path fields in the entity model); response DTO minimization should be checked before exposing this to real users.
- “Restart” returns a restart request but the implementation does not restart the JVM. “Restore check” explicitly says automated restore is disabled. The UI should label these as request/policy functions, not completed operational capabilities.
- The backup service writes a data-only SQL export with INSERTs and no CREATE TABLE statements, so a “VERIFIED” record is not equivalent to a self-contained restorable backup. It can also fail to represent binary/temporal/vendor-specific values correctly because it converts values with `toString()`.
- The restore-check endpoint correctly communicates that restore is unavailable. The backup/restore area should not imply disaster recovery until restore has been tested in an isolated environment.

## 6. Integrations audit

| Integration | Purpose and implementation | Configuration | Observed status / limits |
|---|---|---|---|
| Gemini | Optional AI explanation/guidance through `GeminiAiProvider`, Google GenAI SDK and direct HTTP fallback; output validator and deterministic fallback service | `GEMINI_ENABLED`, `GEMINI_API_KEY`, model and timeout settings | Admin status request timed out. No successful real response verified; provider cannot be called “working” from this audit. Health test performs generation when enabled, so its endpoint is not a cheap status read. |
| SMTP/Brevo | Verification and password-reset email via `EmailService`/JavaMailSender | Spring mail host/port/user/password/from settings | Not live-tested. H2 tests logged sender-not-configured and skipped delivery. Password reset/verification cannot be called end-to-end working until a controlled mailbox test succeeds. |
| O*NET | Career ingestion adapter with API connection test plus local catalog fallback | O*NET API key/base URL optional | No successful live API test was recorded. The local catalog method includes hand-authored records; “bulk catalog” wording in docs/source does not make these records a verified full external dataset. |
| ESCO | Career ingestion adapter | No credential in template | `fetchEscoCatalog()` returns four hard-coded occupation records, not a full fetched ESCO release. Health check unconditionally treats ESCO as success. This is a curated sample, not a verified external integration. |
| BLS | OEWS labor statistics adapter with HTTP requests and in-memory cache | BLS key/base URL | Live adapter exists, but no configured successful request was verified. Provider unit/integration tests passed with simulated responses; those are not live proof. |
| Adzuna | Live job vacancy adapter, country allowlist and in-memory cache | App ID/key/base URL | Live adapter exists, but credentials and response were not verified. Code intentionally excludes Sri Lanka and returns no observation for unsupported geography. |
| Sri Lanka DCS | Listed in market-source model/docs | No DCS API client/adapter class was found in source inventory | Not a verified API integration; likely represented through curated/imported observations only. |
| ILOSTAT | Listed among source identifiers/health metadata | No dedicated adapter found | No live integration verified. Health service treats it as an open dataset success alongside ESCO/DCS. |
| CSV import | Admin import and staged market data path | Admin-authenticated multipart/text endpoints | Implemented; preview/apply behavior and validation not exercised. Some endpoints permit `apply=true` on upload, combining preview and mutation in one request. |
| Database | MySQL runtime and H2 test database | `DB_URL`, username/password | Existing MySQL process and local app responded. No MySQL schema read/write/migration test was performed to protect existing data. Automated tests isolated to H2. |

### Integration conclusion

Only local application-to-database GET behavior and test doubles were verified. No external provider is counted as successfully verified. The audit did not print, collect, or include secret values. The product should distinguish source metadata, curated snapshots, imported observations, and live-checked connections in both admin and student experiences.

## 7. Career intelligence and AI audit

### Matching and recommendations

The core is deterministic, with component calculators for skill fit, interest alignment, orientation, education, experience, confidence, and explanation. Recommendation history/versioning and governed matching configuration are modeled and covered by unit tests. This is preferable to silently replacing missing profile evidence with an invented score. The frontend test suite verifies that it consumes backend match/readiness values instead of recomputing them.

The weaknesses are upstream evidence quality and real-data validation, not a lack of algorithm classes. The career master data and skill requirements must be traceable to source, release, geography, and review status. Current hard-coded O*NET/ESCO samples and imported/manual data make the algorithm's numerical precision look stronger than the evidence warrants. Matching test results prove calculation contracts on fixtures, not that the catalog covers real careers or that recommendations are useful to students.

### Skill gaps and roadmaps

The backend contains a skill dependency graph, explicit level gaps, adaptive roadmap generation, resource associations, and task status transitions. Tests cover scoring, prerequisites, roadmap generation, task state, and service behavior. The product has enough moving parts that the user-facing workflow should be validated on one seeded student from input through persisted plan before adding more intelligence surfaces. The repository's current test evidence does not establish completion preservation across a real regeneration or cross-user access for every roadmap mutation, although ownership/security tests cover some related cases.

### AI behavior

AI is optional and is intended to explain deterministic outcomes, not authoritatively select careers or set readiness. `AiOrchestratorService` has prompt templates, response validation, cache/logging, and deterministic fallback paths. AI is configured centrally through provider properties, although admin model/toggle changes appear to mutate in-memory provider properties and may not persist across restart; verify this before presenting the admin controls as durable configuration. A timeout in the live admin status call leaves the real provider and failure UX unverified. Fallback output must continue to be labeled as deterministic fallback rather than presented as a live Gemini result.

### Market intelligence

The BLS/Adzuna classes implement provider requests and caching. ESCO and O*NET ingestion methods contain fixed catalog records, and the health service considers ESCO/DCS/ILOSTAT successful without network validation. As a result, a source label or “healthy” status is not evidence of recent external data. User-facing salary/growth/demand claims need citation, date, region, release, and confidence alongside the observation; stale/absent data must display as unavailable.

## 8. End-to-end test results

### Commands and results

| Test | Result | Evidence / scope |
|---|---|---|
| Backend `backend\\mvnw.cmd test` | PASS: 254 run, 0 failures, 0 errors, 1 skipped | H2 in-memory database under test profile; all 31 migrations executed in tests. Does not touch the local MySQL service. |
| Frontend `npm test` | PASS: 44 tests, 7 suites | Node/tsx architecture and API tests with mocks; no browser rendering. |
| Frontend `npm run lint` | PASS | Runs `tsc --noEmit`; despite the script name, it is a TypeScript check, not ESLint. |
| Frontend `npm run build` | PASS | Vite plus esbuild server; generated bundle warns that a minified JS chunk exceeds 500 KB. |
| Backend live health and frontend origin | PASS | Backend `/api/health` 200; frontend port 3000 200. |
| Admin login and `/api/auth/me` | PASS | Local admin credential verified as ADMIN; no credential recorded here. |
| Admin GET smoke requests | PASS/PARTIAL | Dashboard, users, careers, skills, questionnaire, resources, support, matching config, integrity, operations health/metrics, audit logs, ingestion runs/sources, and analytics overview returned 200. |
| Unauthenticated admin request | PASS (security behavior) | `/api/admin/operations/health` returned 401. |
| Admin AI status | PARTIAL | Request did not complete before HTTP client timeout. No provider success claimed. |
| Student E2E/browser | BLOCKED | No safe student test identity was used; no browser automation package/tool was available in this environment. |
| External APIs/email | BLOCKED | No successful live external-provider or mailbox evidence. |
| MySQL migration/upgrade | BLOCKED | Existing local MySQL database was not modified. H2 migration execution is not a substitute for MySQL upgrade validation. |

### Coverage limits

There was no browser-driven desktop/mobile run, console/network capture, accessibility audit, or direct visual verification of loading/empty/error states. There was no live student account journey (registration → profile → assessment → recommendation → target → gap → roadmap → progress → support), and no admin mutation/readback cycle. No migration was applied to the running MySQL instance. These are material coverage gaps, not passes.

## 9. Defects and problems

Severity reflects impact if the behavior reaches a populated or real-user environment. Findings are based on code and observations; no code was changed to remediate them.

| ID | Severity | Module | Description / reproduction | Likely root cause | User impact | Recommended solution |
|---|---|---|---|---|---|---|
| SP-01 | High | Migrations/data safety | On a DB where V16 is pending, applying migrations runs `V16__golden_development_dataset_reset.sql`, which deletes user answers, targets, matches, roadmaps, user skills/interests, careers, skills, and questions before reseeding. V10/V12/V17 also remove legacy tables/columns. | Recovery/reset operations are embedded in the normal versioned upgrade chain. | Existing application data can be irreversibly lost when upgrading a populated pre-V16 database. | Before any migration deployment, classify exact source schema and data state, require tested backup/restore and explicit migration rehearsal. Move one-time destructive reset to an explicit operator-controlled import/reset workflow in future versions. |
| SP-02 | High | External data/product claims | ESCO returns a fixed four-record list; O*NET fallback includes hand-authored records; ESCO/DCS/ILOSTAT health is reported successful without live verification. | “Source adapter” and “source health” mix curated fixtures and real provider connectivity. | Users/admins can mistake a sample or stale catalog for comprehensive/current official data; recommendation coverage and explanations may be misleading. | Record provenance/version/geography/ingestion timestamp per row, label curated/manual vs live, and only claim healthy after a real validation appropriate to that source. |
| SP-03 | High | AI operations | Local admin AI status GET timed out. Its provider check can perform live generation when AI is enabled, so a status read can block on an external call. | Health check synchronously invokes `generate()` using provider path and timeout behavior. | Admin workspace may hang, and status checks can incur provider quota/cost; fallback/live state remains unclear. | Separate cached configuration status from explicit active connection test; impose an endpoint-level deadline and expose a clear timeout/fallback status. |
| SP-04 | High | Backup/operations | Backup code exports INSERT statements only but records status `VERIFIED`; restore endpoint reports restore unsupported. Download trusts stored `filepath`; backup listing returns persistence entity. | Backup modeled as operational capability without a tested restore and strict DTO/path boundary. | Operators can rely on a non-self-contained backup and lose recovery time/data; path/metadata exposure increases risk. | Define and test a supported backup format and isolated restore verification; constrain files to a configured directory, return minimal DTOs, and rename status to export-created until verified. |
| SP-05 | Medium | Ingestion | CSV upload can validate and apply in one request via `apply=true`; there is no demonstrated confirmation boundary/readback audit in this audit. | Preview and mutation are combined in one endpoint. | An accidental request can publish imported values without a separate reviewed action. | Make preview immutable and separate; apply only by staged run ID with explicit admin review, idempotency key, and audit result. |
| SP-06 | Medium | Admin UI | Some visible navigation counts are static (“12Q”, “12” roles) rather than reliably derived data. | Product labels encode presumed seed catalog sizes. | Users see stale or incorrect scale indicators after data changes. | Derive counts from API or remove count text. |
| SP-07 | Medium | Frontend delivery | Admin workspaces are local state under `/admin`; no workspace deep links. Main navigation is a custom route/history layer. | Lightweight navigation abstraction grew with app scope. | Harder direct linking, browser history, isolated workspace loading, and E2E testing; direct refresh behavior needs more verification. | Introduce route definitions with explicit auth guards and stable admin workspace paths as a focused usability/testing improvement. |
| SP-08 | Medium | Auth/session | Token is stored in browser storage by the API client; app keeps the session on non-401 restoration failure. | Resilience choice favors transient backend recovery and simple SPA auth. | Persistent XSS can expose bearer tokens; stale protected UI may remain visible while backend is down. | Prefer secure HttpOnly cookie/session strategy if deployment architecture permits; otherwise establish CSP/XSS controls and make offline/stale state explicit. |
| SP-09 | Medium | Operations | `requestSystemRestart` is a request/logging operation and restore is disabled; they are surfaced in operations UI. | Operational UI was built ahead of a deployment control plane. | Admins may interpret a request as completed service action. | State “request recorded” and “restore unavailable” visibly; remove controls that cannot actually execute operational functions. |
| SP-10 | Low | Build/performance | Production JS chunk exceeds Vite 500 KB advisory threshold. | All workspaces and feature dependencies enter a single client bundle. | Slower initial load on lower-end/mobile networks; larger parse cost. | Lazy-load admin and large student pages; verify bundle budgets after split. |
| SP-11 | Low | Test tooling | `npm run lint` is TypeScript only and backend tests are H2-only; repo contains no browser E2E workflow in package scripts. | Test names and scope lag product surface. | “Lint”/passing suite can be read as broader UI or MySQL validation than it is. | Rename script to `typecheck`; add browser/API integration suite and MySQL-compatible migration validation in isolated CI. |

## 10. Security assessment

### Positive evidence

- Spring Security is stateless JWT, uses BCrypt strength 12, protects `/api/admin/**` with `ROLE_ADMIN`, protects user routes, and exposes only explicit public endpoints. Unauthenticated admin health returned 401.
- User-scoped features use authenticated principal IDs; ownership and API error/security tests exist.
- AI endpoints require authentication; secrets are configured through environment variables in active templates, not tracked `.env` files.
- CORS allows credentials only for configured local origins plus two local development origins; no wildcard origin was observed.
- Admin operations have audit services and administrative operations have method-level role checks.

### Risks to address before real users

- The default JWT secret in `application.yml` is a known development fallback. Production startup should fail closed unless a strong explicit secret is set; a length comment is not enforcement.
- Browser bearer token storage increases impact of XSS. No CSP/security header configuration or browser XSS test was identified in the reviewed runtime setup.
- Stateless JWT plus disabled CSRF is conventional for bearer tokens but requires strict storage/origin controls. The API currently accepts credentialed CORS and should be deployed only with a narrow origin list.
- No rate limiting or abuse-control layer was identified for login, registration, reset, verification, analytics ingestion, and AI calls. Anti-enumeration exists in password reset tests, but rate/lockout controls need a separate check.
- Admin maintenance/restart/backup/import endpoints have broad effect. Ensure these remain admin-only in all deployments, are audited, validated, and have separate confirmation/idempotency for high-impact operations.
- Backup metadata/file access should be restricted as described in SP-04. Error log responses include a stack trace snippet field; production policy should ensure it cannot disclose paths, SQL, tokens, or sensitive input.
- Admin user directory and analytics may expose personal data. Apply data minimization, retention, export control, and audit review before production use.
- The `start.ps1` launcher interpolates secrets into a child PowerShell command argument. Prefer process-scoped environment inheritance without embedding credential values in command text.
- No SQL concatenation issue was established from reviewed paths; no claim of comprehensive SQL injection/XSS security testing is made.

## 11. Performance and scalability

- The frontend build ships one large app bundle and includes admin modules even for student entry routes; lazy-loading is the first low-risk improvement.
- Admin list endpoints generally use pagination for users and operations logs; all entity-list endpoints should be checked for upper bounds, filtering, and DTO payload size.
- The matching/recommendation service records immutable runs and may perform repeated per-career skill/evidence loads. Review query counts at realistic catalog sizes; no production-scale profiling was possible.
- BLS/Adzuna caches are in-memory per process, so each instance duplicates requests and cache entries. No eviction/size bound is evident from the viewed map patterns; consider bounded cache and shared coordination only if usage justifies it.
- `open-in-view` is disabled, which is a sound default. Repository query plans/indexes and large relationship serialization were not validated against MySQL EXPLAIN or production-like data.
- The market scheduler runs a health check every six hours, not a full data refresh. It is a single application-local scheduler with an atomic guard, not a distributed scheduler.
- No separate metrics/tracing/deployment evidence was found. Admin “metrics” should not substitute for production telemetry, alerts, or service-level objectives.

## 12. Architecture and simplification recommendations

The broad package separation (controllers/services/repositories/DTOs/entities) is understandable, but 155 DTOs and multiple admin control areas create a large surface for a single early-stage product. Simplify around one verified user loop before adding additional operational dashboards.

1. Keep the deterministic career-fit → gap → roadmap loop as the product center. Treat AI as an optional explanation control and market intelligence as a clearly sourced context panel.
2. Consolidate external-source status and provenance into one source registry with explicit modes: curated snapshot, manual CSV, or live API. Do not duplicate the word “integration” for local fixtures.
3. Make the admin navigation groups reflect user tasks: Catalog (careers, skills, assessment, resources), Data (ingestion, integrity, mappings), Operations (users, support, system/audit), and Intelligence (matching/AI/analytics). This reduces the apparent 14-workspace command-center complexity without removing capabilities.
4. Separate data preview, review, publish, and audit lifecycle for imports. Keep destructive data operations out of routine CRUD paths.
5. Replace admin-only mutation/configuration state held in Java properties with explicit persisted config plus validation/version/audit, or label it as runtime-only and reset-on-restart.
6. Split the custom routing layer into explicit routes and lazy page boundaries. Keep the backend as the only authority for role and business rules.
7. Consolidate backup/restore as a properly tested operational capability or hide the unfinished capability from regular admin workflows.
8. Audit older compatibility aliases and duplicate endpoints after API clients are migrated; keep one canonical route per operation and document deprecation windows.

## 13. Product improvement recommendations

### Student

- Build a guided path with a visible progress state: profile evidence → interests/assessment → recommendations → select target → gap → roadmap. Keep the user able to skip uncertain fields without generating false certainty.
- Add a recommendation “why” panel that links each factor to the user's actual profile/answer/skill and shows evidence freshness and confidence. Explain missing evidence plainly.
- Show source/date/region and “not available” for market figures. Do not show inferred growth or salary if not sourced.
- Make the roadmap's next action the primary interface; keep advanced move/defer/skip controls available but secondary. Show what regeneration preserves before user confirms.
- Present resource verification date and a broken-link reporting path; a resource record existing is not evidence that the link still works.
- Run accessibility and mobile checks on profile, assessment, results, target, roadmap, and support before expanding the product.

### Administrator

- Derive displayed catalog counts from APIs and show source coverage, freshness, and provenance rather than just “healthy”.
- Make list operations visibly searchable/filterable/paginated and expose empty/error states consistently.
- Require preview → review → publish for CSV/import paths and show affected-record counts and audit record after publish.
- Separate low-risk reads from high-impact operations. Label backup export, restore availability, and restart request honestly.
- Add a compact “data quality” path that traces a career recommendation to source mappings, required skills, and last ingestion run.

## 14. Recommended development roadmap

| Priority | Work | Dependencies | Suggested order |
|---|---|---|---|
| P0 | Establish migration safety: document supported source schema, rehearse full migration on disposable copies, verify backup restoration, block destructive reset on populated unknown state | MySQL CI/test environment and recovery owner | First; before any pilot data |
| P0 | Fix data provenance truth: label curated O*NET/ESCO fixtures; stop unconditional “healthy” for sources without real validation; distinguish DCS/ILOSTAT unavailable vs imported | Source registry and admin UI | In parallel with P0 migration work |
| P0 | Remove default production JWT fallback and require explicit secret/config; review token storage, CORS, security headers, rate limits, and sensitive error/log payloads | Deployment configuration decision | Before internet-facing use |
| P0 | Make backup status honest and test a complete restore on an isolated database; secure backup paths and minimize API DTOs | Isolated restore environment | Before real-user data |
| P1 | Create disposable seeded student/admin test fixtures and run complete browser E2E for auth, profile, assessment, match, target, gap, roadmap, support, and cross-user ownership | Safe test DB, mailbox capture, browser automation | After P0 environment safety |
| P1 | Stabilize AI status/test flow with strict timeout, explicit live test, and deterministic fallback status; verify a real provider only in a controlled credentials environment | Provider credentials/approved quota | After P0 secrets and timeout work |
| P1 | Separate CSV preview, staging, approval, publish, idempotency, and audit; test duplicate and invalid imports | Ingestion fixture set | After provenance registry |
| P1 | Verify admin writes and cross-module student effects for users, careers/skills/requirements, assessment, resources, matching config, and support | E2E fixtures | After browser setup |
| P2 | Lazy-load admin/workflow pages and reduce bundle; add performance baselines and query-count checks | Stable E2E baseline | Next quality iteration |
| P2 | Replace static navigation counts; add consistent loading/empty/error states and responsive/accessibility pass | UI test fixtures | With frontend route work |
| P2 | Replace custom route switching with explicit route definitions and deep links for admin workspaces | E2E route baseline | After core workflows stable |
| P3 | Add genuinely sourced, regularly refreshed labor-market coverage and geography-aware matching only where data quality supports it | Provenance and operational ingestion maturity | Longer term |
| P3 | Consider additional AI/ML or broader data catalogs only after deterministic recommendations have measured user value and data coverage | Analytics/privacy/product evidence | Last |

## 15. Production readiness assessment

| Target | Assessment | Evidence |
|---|---|---|
| Local development | **Ready with care** | Local app and MySQL were running; frontend/backend builds and tests passed; env templates and Windows scripts exist. Test against an explicitly disposable DB because historical migrations include destructive steps. |
| Internal demonstration | **Ready for controlled demo** | Admin login and read-only admin APIs responded; student UI and backend architecture are present. Use curated/demo data and label market data as sample/unverified. |
| Controlled pilot | **Not ready yet** | No full student E2E or browser/mobile run; email, AI, and live data providers unverified; migration/backup restore safety not established; operational workflows remain partially tested. |
| Real users | **Not ready** | Security hardening, rate limiting, privacy/retention, accessible/responsive UX, real resource and data quality, and support lifecycle need validation. |
| Production deployment | **Not ready** | Known default JWT fallback, destructive migration history, unverified backup/restore, one large frontend chunk, no deployment/CI/observability evidence, and incomplete integration verification. |

## 16. Final recommendation

Use the next phase to create a safe, repeatable test environment and prove one complete student journey and one complete admin-to-student data change. In parallel, fix migration safety and make data-source status/provenance truthful. Keep the product scope centered on deterministic, evidence-backed career planning until those flows are dependable. Treat the application as a strong local prototype/internal demo rather than a pilot-ready career decision product today.

## Appendix A. Evidence sources

- Source inspected: `backend/src/main/java/com/skillpilot/controller`, `service`, `entity`, `repository`, `security`, `config`, and `backend/src/main/resources/db/migration`.
- Source inspected: `frontend/src/App.tsx`, `context/AppContext.tsx`, `api`, `features`, `pages`, `components`, tests, and `frontend/server.ts`.
- Active docs read: root `README.md`, `docs/README.md`, `docs/VALIDATION.md`, `docs/WORKING_BASELINE_V3.md`, `docs/DATABASE_RECOVERY.md`, and `docs/ADMIN_SETUP.md` (admin setup listed in active docs; historical archive treated as historical context, not a current behavior specification).
- Git check: branch/upstream/commit captured above; working tree was clean before audit. Audit report is the only intended tracked addition.
- Existing local MySQL database was not reset, migrated, or mutated by this audit. H2 test databases were isolated in-memory instances.
- No external service result is described as successful unless directly observed; none of the third-party APIs or SMTP delivery was successfully verified here.
