# API & Authentication Overview

Last verified: **2026-12-27** against `SecurityConfig.java` and `backend/src/main/java/com/skillpilot/controller/`.

Interactive OpenAPI documentation is available while the backend is running at:
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`

---

## 1. Authentication & Authorization (`SecurityConfig`)

- **Session policy:** Stateless (`SessionCreationPolicy.STATELESS`).
- **Password hashing:** `BCryptPasswordEncoder(12)`.
- **Tokens:** Signed JWT (HS512, JJWT `0.12.5`), passed as `Authorization: Bearer <token>`.
- **Filters:** `JwtAuthenticationFilter` runs before `UsernamePasswordAuthenticationFilter`; `MaintenanceFilter` runs immediately after JWT auth.

| Access Rule | Routes |
|---|---|
| **Public (`permitAll`)** | `GET /api/health`, `/api/auth/{register,login,forgot-password,reset-password,verify-email,resend-verification}`, `POST /api/analytics/events`, `GET /api/careers/**`, `GET /api/questionnaire/**`, `GET /api/skills/**`, `POST /api/skills/relevant`, Swagger/OpenAPI endpoints |
| **Authenticated** | `/api/auth/me`, `/api/user/**`, `/api/ai/**`, `/api/careers/matches/**`, `/api/careers/recommendation-history/**`, `/api/careers/*/skill-gap`, and any other unspecified route |
| **Admin only (`ROLE_ADMIN`)** | `/api/admin/**` |

---

## 2. Primary REST Endpoint Groups

### Student & Public Endpoints
| Domain | Controller | Key Endpoints |
|---|---|---|
| Auth | `AuthController` | `/api/auth/{register,login,me,forgot-password,reset-password,verify-email,resend-verification}` |
| Careers | `CareerController` | `GET /api/careers`, `/api/careers/categories`, `/api/careers/{id}`, `/api/careers/{id}/skills` |
| Discovery & V5 | `CareerDiscoveryController` | `/api/careers/matches`, `/api/careers/matches/recalculate`, `/api/user/career-results`, `/api/careers/recommendation-history[/{runId}\|/compare]` |
| Market Intel | `CareerMarketIntelligenceController` | `GET /api/careers/{careerId}/market`, `/api/careers/{careerId}/market/history`, `/api/market/sources` |
| Assessment | `QuestionnaireController` | `GET /api/questionnaire`, `GET/POST /api/questionnaire/answers` |
| Roadmap | `RoadmapController` | `/api/user/roadmap[s]`, `/api/user/roadmaps/{roadmapId}`, `/api/user/roadmap/{generate,regenerate,preferences}`, `/api/user/roadmap/tasks/{taskId}/{complete,move,note,skip,defer}` |
| Resources | `LearningResourceController` | Resource lookup by skill/task and `POST` interaction tracking (`OPENED`, `SAVED`, feedback) |
| Profile / Support | `UserProfileController`, `UserSkillController`, `UserInterestController`, `TargetCareerController`, `SavedCareerController`, `SupportTicketController` | Student profile, skills, interests, targets, saved careers, support tickets |

### Admin Endpoints (`/api/admin/**`)
| Domain | Controller | Key Responsibilities |
|---|---|---|
| Data Ingestion | `AdminIngestionController` | `/api/admin/ingestion/{runs,trigger,imports/preview,imports/preview-text,imports/stage,imports/stage-text,staged,staged/{id},staged/{id}/review,staged/bulk-approve,publish,sources,sources/{source}/test,sources/{source}/refresh}` |
| External Mappings | `AdminExternalMappingController` | `GET/POST /api/admin/mappings/careers`, `DELETE /api/admin/mappings/careers/{id}`, alias CRUD |
| Market Imports | `AdminMarketImportController` | BLS release-file market observation imports |
| Master Data | `AdminMasterDataController`, `AdminLearningResourceController` | Careers, skills, requirements, questions, learning catalog |
| Operations | `AdminOperationsController`, `AdminIntegrityController`, `AdminUserController`, `AdminSystemConfigController` | Database safety, backups/restore, integrity checks, user directory, maintenance/config |
| Intelligence | `AdminMatchingConfigController`, `AdminAnalyticsController`, `AdminAiController`, `AdminIntelligenceController` | V5 config governance, product analytics, AI controls |

---

## 3. Known API Gaps & Intentional Status Codes

- **`POST /api/admin/ingestion/trigger?source=BLS` → `501 Not Implemented`:** BLS supports reviewed release-file imports only; automated pull triggering is intentionally unimplemented.
- **Retired providers (`ESCO`, `ADZUNA`, `ILOSTAT`) → `410 Gone`** on active source test endpoints.
- **Deferred provider (`DCS`) → `400 Bad Request`** on preview/import requests (`deferred`).
- **Missing soft-withdrawal API:** `AdminExternalMappingController` only supports `POST` (create/update) and `DELETE` (hard delete). There is no REST endpoint to mark a mapping `SUPERSEDED_INCORRECT_CODE` or `WITHDRAWN` while retaining its historical row.
- **`demo_scope` omitted from `CareerResponse`:** Student-facing career responses do not include `demo_scope`.
