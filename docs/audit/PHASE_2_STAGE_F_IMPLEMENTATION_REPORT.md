# SkillPilot — Phase 2, Stage F Implementation Report

**Date:** 2026-12-28
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `08ff45d` (`feat(okb): implement curated RIASEC and publication lifecycle`)
**Schema Baseline:** Flyway `V1–V40` (unchanged)
**Status:** **Complete (uncommitted — awaiting owner review and separate commit authorization)**

---

## 1. Summary of Owner Decisions Applied

| # | Decision | Implementation |
|---|---|---|
| 1 | API namespace | All endpoints isolated under `/api/admin/okb/**`; legacy `/api/admin/mappings/**` untouched |
| 2 | Conflict resolution | Option A — read-only inspection only (`GET /api/admin/okb/conflicts`); no write-resolution service or route |
| 3 | Legacy mapping backfill | Deferred to Stage G — no backfill endpoint or execution added |
| 4 | Pagination | Default `size=25`, hard cap `size=100` enforced via `OkbPaginationSupport` (`page < 0`, `size < 1`, `size > 100` -> `400`) |
| 5 | Audit immutability | Application-layer enforcement retained; DB triggers deferred |

---

## 2. Endpoint Inventory (`/api/admin/okb/**`)

All controllers enforce class-level `@PreAuthorize("hasRole('ADMIN')")`.

### Read-Only Inspection (`OkbAdminReadController`)
| Method | Path | Behavior |
|---|---|---|
| `GET` | `/api/admin/okb/releases` | Paginated dataset releases (filter: `provider`, `importStatus`) |
| `GET` | `/api/admin/okb/releases/{id}` | Release detail (`404` if missing) |
| `GET` | `/api/admin/okb/conflicts` | Paginated raw records (defaults `resolutionStatus` to `CONFLICT_QUARANTINED`; filters: `releaseId`, `resolutionStatus`, `entityKind`) |
| `GET` | `/api/admin/okb/source/occupations` | Paginated canonical source occupations (filters: `releaseId`, `classificationPrefix`, `q`) |
| `GET` | `/api/admin/okb/source/occupations/{id}` | Source occupation detail (`404` if missing) |
| `GET` | `/api/admin/okb/source/occupations/{id}/concepts` | Paginated occupation-concept relationships (`JOIN FETCH` concept) |
| `GET` | `/api/admin/okb/source/occupations/{id}/riasec` | Source RIASEC profile (`404` if missing) |
| `GET` | `/api/admin/okb/source/concepts` | Paginated canonical source concepts (filters: `releaseId`, `conceptKind`, `q`) |
| `GET` | `/api/admin/okb/source/concepts/{id}` | Source concept detail (`404` if missing) |
| `GET` | `/api/admin/okb/audit` | Paginated append-only curation audit history (filters: `entityType`, `entityId`, `actionType`) |

### Candidate Generation, Curation, RIASEC & Publication (`OkbAdminCurationController`)
| Method | Path | Backing Service | Actor Derived |
|---|---|---|---|
| `POST` | `/api/admin/okb/candidates/generate` | `OkbCandidateGenerationService` | Read-only compute |
| `GET` | `/api/admin/okb/mappings/occupations` | `OkbOccupationMappingRepository` | Read-only (paginated) |
| `GET` | `/api/admin/okb/mappings/occupations/{id}` | `OkbOccupationMappingRepository` | Read-only |
| `GET` | `/api/admin/okb/mappings/occupations/history/{mappingKey}` | `OkbMappingCurationService` | Read-only |
| `POST` | `/api/admin/okb/mappings/occupations` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/occupations/{id}/approve` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/occupations/{id}/reject` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/occupations/{id}/withdraw` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/occupations/{id}/revise` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `GET` | `/api/admin/okb/mappings/skills` | `OkbSkillMappingRepository` | Read-only (paginated) |
| `GET` | `/api/admin/okb/mappings/skills/{id}` | `OkbSkillMappingRepository` | Read-only |
| `GET` | `/api/admin/okb/mappings/skills/history/{mappingKey}` | `OkbMappingCurationService` | Read-only |
| `POST` | `/api/admin/okb/mappings/skills` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/skills/{id}/approve` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/skills/{id}/reject` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/skills/{id}/withdraw` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/mappings/skills/{id}/revise` | `OkbMappingCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `GET` | `/api/admin/okb/riasec/careers/{careerId}` | `CareerRiasecProfileRepository` | Read-only |
| `POST` | `/api/admin/okb/riasec/careers/{careerId}/direct` | `OkbRiasecCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/riasec/careers/{careerId}/composite` | `OkbRiasecCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/riasec/{id}/approve` | `OkbRiasecCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/riasec/{id}/reject` | `OkbRiasecCurationService` | `@AuthenticationPrincipal SecurityUser` |
| `GET` | `/api/admin/okb/publications/careers/{careerId}` | `OkbCareerPublicationRepository` | Read-only |
| `GET` | `/api/admin/okb/publications/careers/{careerId}/current` | `OkbPublishedKnowledgeQueryService` | Read-only (`404` if none) |
| `POST` | `/api/admin/okb/publications/careers/{careerId}` | `OkbCareerPublicationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/publications/{id}/submit` | `OkbCareerPublicationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/publications/{id}/approve` | `OkbCareerPublicationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/publications/{id}/publish` | `OkbCareerPublicationService` | `@AuthenticationPrincipal SecurityUser` |
| `POST` | `/api/admin/okb/publications/{id}/withdraw` | `OkbCareerPublicationService` | `@AuthenticationPrincipal SecurityUser` |

---

## 3. DTO & Exception-Handling Inventory

- **`OkbPageResponse<T>`** — uniform paginated wrapper (`content`, `page`, `size`, `totalElements`, `totalPages`, `first`, `last`).
- **`OkbReadDtos`** — `DatasetReleaseDto`, `RawSourceRecordDto`, `SourceOccupationDto`, `SourceConceptDto`, `SourceOccConceptRelDto`, `SourceRiasecProfileDto`, `AuditEventDto`, `CandidateEvidenceDto`.
- **`OkbCurationDtos`** — validated request records (`GenerateCandidatesRequest`, `CreateOccupationMappingRequest`, `CreateSkillMappingRequest`, `ApproveMappingRequest`, `RationaleRequest`, `ReviseOccupationMappingRequest`, `ReviseSkillMappingRequest`, `CreateDirectRiasecRequest`, `WeightedSourceRefRequest`, `CreateCompositeRiasecRequest`) and response records (`OccupationMappingDto`, `SkillMappingDto`, `CareerRiasecProfileDto`, `CareerPublicationDto`, `PublishedCareerSnapshotDto`). Zero request DTOs accept `actorId`, `reviewerId`, or `publishedBy`.
- **`OkbAdminExceptionHandler`** — scoped `@RestControllerAdvice(basePackages = "com.skillpilot.controller.okb")` mapping `ResourceNotFoundException` -> `404`, **all** `IllegalArgumentException` -> `400 BAD_REQUEST` (zero message-based `"not found"` / `"unknown "` sniffing), `IllegalStateException` & DB/lock conflicts -> `409`.
- **`OkbAdminCurationController`** — performs explicit existence checks throwing `ResourceNotFoundException` before calling Stage D/E service mutations referencing resource IDs (`careerId`, `skillId`, `sourceOccId`, `sourceConceptId`, `sourceRiasecProfileId`, mapping `id`, profile `id`, publication `id`), preserving Stage D/E service contracts unchanged.
- **`GlobalExceptionHandler`** — verified zero message-based `"not found"` detection; added `@ExceptionHandler(NoResourceFoundException.class)` -> `404` so unmapped Spring Boot 3.2 routes (e.g., intentionally absent conflict-resolution write route) return `404` instead of `500`.

---

## 4. Verification Results

### `OkbAdminApiH2Test` (4/4 passed)
- **RBAC matrix & legacy route isolation:** Anonymous `401`, Student (`ROLE_USER`) `403`, legacy `/api/admin/mappings/careers` `403` for student and `200` for admin.
- **Read endpoints, pagination, validation & 404s:** Default `size=25`; `size=0`, `size=101`, `page=-1` rejected with `400`; empty rationale rejected with `400 VALIDATION_ERROR`; missing release/concept return `404`; unmapped `/api/admin/okb/conflicts/{id}/resolve` returns `404`.
- **Exception mapping (`400` vs `404`):** Verified `IllegalArgumentException` containing literal `"not found"` maps strictly to `400 BAD_REQUEST` (never `404`); missing write-endpoint targets (`mappings/occupations/{id}/approve`, `riasec/{id}/approve`, `publications/careers/{careerId}`) return explicit `404 RESOURCE_NOT_FOUND`; invalid composite RIASEC weights on existing source profiles return `400 BAD_REQUEST`.
- **End-to-end API workflow:** Candidate generation -> create occupation mapping (`201`, spoofed `actorId` ignored) -> duplicate `409` -> approve (`200`, `reviewedBy = adminId`) -> double-approve `409` -> history -> create direct RIASEC (`201`) -> approve (`200`) -> create draft publication (`201`) -> skip-lifecycle publish `409` -> submit (`200`) -> approve (`200`) -> publish (`200`, `snapshotSha256` present) -> inspect current (`200`) -> withdraw (`200`) -> current `404` -> audit trail (`5` publication events + `2` mapping events, all attributed strictly to `adminId`).

### Real MySQL `8.0.42` API Verification (`OkbStageFMySqlIntegrationTest`)
- Executed against fresh disposable `skillpilot_test` schema (`V1–V40` migrated in `9.073s`; schema dropped cleanly in `finally` afterward; active `skillpilot`, `skillpilot_dev`, and `skillpilot_e2e` untouched).
- Command: `.\mvnw.cmd -B test -Dtest=OkbStageFMySqlIntegrationTest -Dskillpilot.run.okb.stagef.mysql.tests=true`
- Result: **`BUILD SUCCESS`** — **Tests run: `1`, Failures: `0`, Errors: `0`, Skipped: `0`**.
- Verified on real MySQL `8.0.42`: Flyway version `40`, legacy `career_external_mappings` unchanged (`40` rows), RBAC (`401` anon, `403` student, `200` admin on `/api/admin/mappings/careers`), paginated/filtered queries (`releases`, `conflicts`, `source/occupations`, `source/concepts`), `JOIN FETCH` (`source/occupations/{id}/concepts`), `source/occupations/{id}/riasec`, mapping history, RIASEC curation/approval, publication lifecycle/current/withdrawal, and `5` audit events attributed strictly to `adminId`.

### Full Backend Maven Suite
- Command: `cd backend; .\mvnw.cmd -B test`
- Result: **`BUILD SUCCESS`** — **Tests run: `318`, Failures: `0`, Errors: `0`, Skipped: `13`** (the `13` skipped are opt-in MySQL 8 / environment-gated tests, including `OkbStageFMySqlIntegrationTest` which passed separately above).

---

## 5. Changed & New Files

### New Production Files (7)
- `backend/src/main/java/com/skillpilot/dto/okb/OkbPageResponse.java`
- `backend/src/main/java/com/skillpilot/dto/okb/OkbReadDtos.java`
- `backend/src/main/java/com/skillpilot/dto/okb/OkbCurationDtos.java`
- `backend/src/main/java/com/skillpilot/controller/okb/OkbAdminExceptionHandler.java`
- `backend/src/main/java/com/skillpilot/controller/okb/OkbPaginationSupport.java`
- `backend/src/main/java/com/skillpilot/controller/okb/OkbAdminReadController.java`
- `backend/src/main/java/com/skillpilot/controller/okb/OkbAdminCurationController.java`

### Modified Production Files (9)
- `backend/src/main/java/com/skillpilot/exception/GlobalExceptionHandler.java` (`NoResourceFoundException` -> `404`)
- `backend/src/main/java/com/skillpilot/repository/okb/OkbDatasetReleaseRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbRawSourceRecordRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbSourceOccupationRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbSourceConceptRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbSourceOccConceptRelRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbOccupationMappingRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbSkillMappingRepository.java`
- `backend/src/main/java/com/skillpilot/repository/okb/OkbCurationAuditEventRepository.java`

### New Test & Report Files (4)
- `backend/src/test/java/com/skillpilot/okb/OkbAdminApiH2Test.java`
- `backend/src/test/java/com/skillpilot/integration/OkbStageFMySqlIntegrationTest.java`
- `docs/audit/PHASE_2_STAGE_F_STAGE_READINESS_REVIEW.md`
- `docs/audit/PHASE_2_STAGE_F_IMPLEMENTATION_REPORT.md`

---

## 6. Unresolved Limitations & Deferred Items
- Interactive write resolution of `CONFLICT_QUARANTINED` raw records remains deferred (read-only inspection only per Option A).
- Legacy mapping backfill execution and endpoint remain deferred to **Stage G**.
- `okb_curation_audit_events` immutability remains enforced at the application layer only (DB triggers deferred to hardening).
- Real MySQL 8 full-upgrade (`V36 -> V40`) and live-DB API smoke testing remain part of **Stage H**.
- No frontend/Admin UI changes were included.
