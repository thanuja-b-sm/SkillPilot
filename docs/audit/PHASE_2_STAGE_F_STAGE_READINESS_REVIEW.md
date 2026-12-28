# SkillPilot — Phase 2, Stage F Planning & Readiness Review

**Date:** 2026-12-28
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `08ff45d` (`feat(okb): implement curated RIASEC and publication lifecycle`)
**Schema Baseline:** Flyway `V1–V40`
**Scope:** Planning and readiness review **only** — no production code, tests, migrations, or existing docs were modified; no commits, pushes, merges, or deployments were performed.
**Primary Reference:** [PHASE_2_IMPLEMENTATION_PLAN.md](file:///c:/Users/USER/Desktop/dump/skillpilot/docs/architecture/PHASE_2_IMPLEMENTATION_PLAN.md)

---

## 1. Exact Stage F Objective & Scope

Per `PHASE_2_IMPLEMENTATION_PLAN.md` (Section 3), **Stage F** is:

> **Admin review, mapping, conflict-resolution & publishing REST APIs (RBAC `ADMIN`-only).**
> **Acceptance Gate:** All endpoints enforce `ROLE_ADMIN`, validate payloads, return truthful counts/statuses, and have MockMvc/integration tests (including `401/403` for students/anon).

### In Scope for Stage F
- **Admin-only REST controllers** exposing the completed Stage C–E OKB backend capabilities over HTTP/JSON.
- **Strict RBAC:** Class-level `@PreAuthorize("hasRole('ADMIN')")` matching existing Admin controllers (`AdminIngestionController`, `AdminIntelligenceController`, `AdminExternalMappingController`, `AdminAnalyticsController`, `AdminAiController`, `AdminIntegrityController`).
- **Server-derived audit actor:** Every mutating endpoint derives `actorId` from `@AuthenticationPrincipal SecurityUser user` — never from client-supplied JSON request fields.
- **Request validation & error handling:** Jakarta Bean Validation (`@Valid`) on request DTOs, clear HTTP status codes (`200`, `201`, `400`, `401`, `403`, `404`, `409`), and truthful counts/statuses without fabricated defaults.
- **Pagination & filtering** for potentially large source-layer tables (`okb_raw_source_records`, `okb_source_occupations`, `okb_source_concepts`, `okb_source_occ_concept_rels`, `okb_curation_audit_events`).
- **MockMvc & integration tests:** Including anonymous `401`, student `403`, admin `200`/`201`, validation `400`, conflict `409`, and server-derived `actorId` verification.

### Explicitly Out of Scope for Stage F
- **No React/Admin UI changes** (UI integration is deferred past Phase 2 backend completion).
- **No Student-facing API changes** (`V5` matching engine, `RoadmapService`, `RoadmapGenerationEngine`, and existing student career endpoints remain untouched).
- **No Flyway schema changes** (`V1–V40` already covers all OKB entities, constraints, and indexes).
- **No modification to legacy `/api/admin/mappings/**` routes** or `career_external_mappings` (`V26`/`V36` records remain immutable history).
- **No Stage G final backfill execution or Stage H full `V36 → V40` upgrade rehearsal.**

---

## 2. Verified Stage A–E Dependency Matrix

All core business logic Stage F wraps is already implemented and committed on `feat/career-guidance-redesign`:

| Stage | Commit | Available Artifacts | Readiness for Stage F |
|---|---|---|---|
| **Stage A** | `47d143a` | Flyway `V37–V39`; 12 OKB entities + `OkbEnums`; 12 `JpaRepository` interfaces under `com.skillpilot.repository.okb` | **Ready** — no schema changes required |
| **Stage B** | `242bd01` | Deterministic Python extractors (`tools/data-pipeline/okb/`) producing ESCO `v1.2.1` and O*NET `31.1` manifests | **Ready** — Stage F only triggers/reports on backend import service |
| **Stage C** | `2d9f4e6` | `OkbSourceImportService`, `OkbImportReport` (preflight, dry-run, chunked `1,000`-row transactional import, idempotency) | **Ready** — can expose release listing, import status, and optional dry-run/import trigger |
| **Stage D** | `9b03b99` | `OkbCandidateGenerationService`, `OkbMappingCurationService` (occ & skill lifecycle), `OkbLegacyMappingBackfillService`, `OkbMappingKey` | **Ready** — full lifecycle + history/audit + MySQL concurrency locking already verified |
| **Stage E** | `08ff45d` | Flyway `V40`; `OkbRiasecCurationService`, `OkbCareerPublicationService`, `OkbPublishedKnowledgeQueryService` | **Ready** — Option B snapshot SHA-256 + `superseded_by_id` lineage verified |

### Key Service Inventory (`com.skillpilot.service.okb`)
1. `OkbSourceImportService.java` (+ `OkbImportReport.java`)
2. `OkbCandidateGenerationService.java`
3. `OkbMappingCurationService.java`
4. `OkbLegacyMappingBackfillService.java`
5. `OkbRiasecCurationService.java`
6. `OkbCareerPublicationService.java`
7. `OkbPublishedKnowledgeQueryService.java`
8. `OkbMappingKey.java`

### Key Repository Inventory (`com.skillpilot.repository.okb`)
- `OkbDatasetReleaseRepository`
- `OkbRawSourceRecordRepository`
- `OkbSourceOccupationRepository`
- `OkbSourceConceptRepository`
- `OkbSourceOccConceptRelRepository`
- `OkbSourceConceptRelRepository`
- `OkbSourceRiasecProfileRepository`
- `OkbOccupationMappingRepository`
- `OkbSkillMappingRepository`
- `CareerRiasecProfileRepository`
- `OkbCareerPublicationRepository`
- `OkbCurationAuditEventRepository`

### Overlap Note with Stage G
`OkbLegacyMappingBackfillService` was already implemented and tested during Stage D (`17` eligible `ONET 31.1` rows, `23` excluded, `40` legacy rows untouched). Stage F should decide whether to expose a dry-run/execute endpoint for it now or keep execution exclusively for Stage G acceptance.

---

## 3. Architectural Gaps, Collisions & Compatibility Findings

1. **Conflict-resolution service gap (Important):**
   `okb_raw_source_records` tracks `resolution_status` values such as `CONFLICT_QUARANTINED` and `PENDING` (e.g., `14,359` ESCO `SkillGroup` taxonomy edges), **but no dedicated Java `OkbConflictResolutionService` exists yet** to resolve quarantined raw conflicts interactively. Stage F must either:
   - *(Recommended minimal scope)* Expose **read-only** conflict inspection endpoints (`GET /api/admin/okb/conflicts`) in Stage F and defer write resolution until the resolution rules are explicitly approved; **or**
   - Add a narrowly scoped `OkbConflictResolutionService` with explicit resolution states, mandatory rationale, and audit events.

2. **Route namespace collision risk:**
   `AdminExternalMappingController` (`backend/src/main/java/com/skillpilot/controller/AdminExternalMappingController.java`) already owns `/api/admin/mappings` for legacy `career_external_mappings` (BLS/V26/V36).
   **Mitigation:** Use a separate, dedicated base path **`/api/admin/okb/**`** so legacy market/admin workflows remain completely unaffected.

3. **No schema changes needed:**
   `V1–V40` already provides all tables, FKs, unique constraints, and generated columns required for Stage F.

4. **Audit-table immutability limitation (Known, non-blocking):**
   `okb_curation_audit_events` immutability is currently enforced at the **application/service layer** only (no SQL `BEFORE UPDATE` / `BEFORE DELETE` triggers in `V39`). This is a documented hardening item and does not block Stage F REST APIs.

5. **V5 & Roadmap isolation:**
   All Stage F routes are `@PreAuthorize("hasRole('ADMIN')")` under `/api/admin/okb/**`. Neither `CareerMatchingEngineV5` nor `RoadmapService` / `RoadmapGenerationEngine` reads from these endpoints.

---

## 4. Proposed API Boundary (`/api/admin/okb/**`)

| Group | Example Endpoints | Backing Service / Repository | Notes |
|---|---|---|---|
| **Releases & Raw Conflicts (Read)** | `GET /api/admin/okb/releases`<br>`GET /api/admin/okb/releases/{id}`<br>`GET /api/admin/okb/conflicts` (paginated) | `OkbDatasetReleaseRepository`<br>`OkbRawSourceRecordRepository` | Read-only inspection; filter by `releaseId`, `resolutionStatus`, `entityKind` |
| **Source Layer Browser (Read)** | `GET /api/admin/okb/source/occupations` (paginated)<br>`GET /api/admin/okb/source/concepts` (paginated)<br>`GET /api/admin/okb/source/occupations/{id}/concepts`<br>`GET /api/admin/okb/source/occupations/{id}/riasec` | `OkbSourceOccupationRepository`<br>`OkbSourceConceptRepository`<br>`OkbSourceOccConceptRelRepository`<br>`OkbSourceRiasecProfileRepository` | Always paginated (`Pageable`, sane max page size e.g. `100`) to avoid loading full ESCO/O*NET corpora |
| **Candidate Generation** | `POST /api/admin/okb/candidates/generate` | `OkbCandidateGenerationService` | Two-tier ICT retrieval (`PRIMARY_ICT` / `EXTENDED_ADJACENT`); read/compute only |
| **Occupation & Skill Mappings** | `GET /api/admin/okb/mappings/occupations`<br>`POST /api/admin/okb/mappings/occupations`<br>`POST /api/admin/okb/mappings/occupations/{id}/approve`<br>`POST /api/admin/okb/mappings/occupations/{id}/reject`<br>`POST /api/admin/okb/mappings/occupations/{id}/withdraw`<br>`POST /api/admin/okb/mappings/occupations/{id}/revise`<br>`GET /api/admin/okb/mappings/occupations/{mappingKey}/history`<br>*(mirrored under `/mappings/skills`)* | `OkbMappingCurationService` | `actorId` extracted from `@AuthenticationPrincipal SecurityUser`; mandatory rationale on reject/withdraw |
| **Curated RIASEC Profiles** | `GET /api/admin/okb/riasec/careers/{careerId}`<br>`POST /api/admin/okb/riasec/careers/{careerId}`<br>`POST /api/admin/okb/riasec/{id}/approve`<br>`POST /api/admin/okb/riasec/{id}/reject` | `OkbRiasecCurationService` | Preserves `NULL` source dimensions (never coerces to `0`); enforces contributor weights = `1.00` |
| **Career Publications** | `GET /api/admin/okb/publications/careers/{careerId}`<br>`GET /api/admin/okb/publications/careers/{careerId}/current`<br>`POST /api/admin/okb/publications/careers/{careerId}/publish`<br>`POST /api/admin/okb/publications/{id}/withdraw` | `OkbCareerPublicationService`<br>`OkbPublishedKnowledgeQueryService` | Returns `snapshotSha256`, `revisionNumber`, `supersededById`, and truthful status |
| **Audit Trail (Read)** | `GET /api/admin/okb/audit` (paginated) | `OkbCurationAuditEventRepository` | Read-only append-only ledger; filter by `entityType`, `entityId`, `actionType` |
| **Backfill *(Owner Decision)*** | `POST /api/admin/okb/backfill/legacy?dryRun=true` | `OkbLegacyMappingBackfillService` | Optional in Stage F vs. deferred to Stage G |

---

## 5. Risks & Mitigations

| Risk | Severity | Mitigation |
|---|---|---|
| **RBAC bypass / missing role check** | High | Class-level `@PreAuthorize("hasRole('ADMIN')")` on every OKB controller + MockMvc tests asserting `401` (anon) and `403` (student) on **every** endpoint family. |
| **Audit `actorId` spoofing** | High | Never accept `actorId` / `reviewedBy` / `publishedBy` in request DTOs; always extract from `@AuthenticationPrincipal SecurityUser`. |
| **Route collision with legacy `/api/admin/mappings`** | Medium | Isolate all Stage F endpoints under `/api/admin/okb/**`; verify existing `AdminExternalMappingController` tests remain unchanged. |
| **Unbounded result sets on ESCO/O*NET source tables** | Medium | Enforce `Pageable` with capped page size (e.g., max `100`) on all source, conflict, and audit list endpoints. |
| **Concurrent mapping approval / publish races** | Medium | Reuse Stage D/E service methods that already enforce `FOR UPDATE` locking and unique active generated columns; map `DataIntegrityViolationException` / lock conflicts cleanly to HTTP `409 Conflict`. |
| **Conflict-resolution scope creep** | Medium | Confirm whether Stage F needs read-only conflict inspection or interactive write resolution before coding. |
| **Accidental `V5` / Roadmap / student API regression** | Low | Zero modifications to student controllers, `CareerMatchingEngineV5`, or `RoadmapService`; verify full Maven regression suite. |
| **App-layer-only audit immutability** | Low | Keep documented for a later DB-hardening phase; Stage F exposes audit events strictly read-only (`GET` only). |

---

## 6. Proposed Implementation Sequence

1. **`F.1` — DTOs & Exception Mapping:**
   Create request/response DTOs under `com.skillpilot.dto.okb` (explicit fields — never expose raw JPA entities) and map domain/conflict exceptions cleanly (`400`, `404`, `409`).
2. **`F.2` — Read-Only Query & Source Inspection Controllers:**
   Implement releases, conflicts (read-only), source occupations/concepts/rels/RIASEC, and audit trail endpoints with capped `Pageable`.
3. **`F.3` — Curation, RIASEC & Publication Write Controllers:**
   Wrap `OkbCandidateGenerationService`, `OkbMappingCurationService`, `OkbRiasecCurationService`, and `OkbCareerPublicationService` with `@Valid` DTOs and `@AuthenticationPrincipal SecurityUser` actor derivation.
   *(If owner approves interactive conflict resolution writes or legacy backfill trigger, add in this step.)*
4. **`F.4` — Security, Validation & Integration Tests:**
   - MockMvc RBAC matrix (`401` anonymous, `403` student, `200/201` admin) across all routes.
   - Payload validation (`400`) and conflict/not-found (`409`/`404`) tests.
   - End-to-end H2 API workflow test (create mapping -> approve -> curate RIASEC -> publish -> withdraw -> inspect audit).
   - Confirm full Maven regression suite (`.\mvnw.cmd -B test`) passes with zero failures/errors.

---

## 7. Acceptance Criteria & Verification Strategy

- Every endpoint under `/api/admin/okb/**` returns `401` when unauthenticated and `403` when called with `ROLE_USER` / student credentials.
- No request DTO accepts client-supplied `actorId`; audit events record the authenticated admin user's ID.
- All list endpoints for source records, conflicts, and audit events are paginated and bounded.
- Legacy `/api/admin/mappings/**` routes and `career_external_mappings` remain 100% unchanged.
- `V1–V40` migrations, `CareerMatchingEngineV5`, and Roadmap code remain untouched.
- Full Maven test suite (`.\mvnw.cmd -B test`) passes with zero failures and zero errors.

---

## 8. Owner Decisions Required Before Stage F Implementation

1. **Base route namespace:** Confirm **`/api/admin/okb/**`** (recommended to avoid colliding with `AdminExternalMappingController`'s `/api/admin/mappings/**`).
2. **Conflict-resolution scope:**
   - **Option A (Recommended for Stage F):** Read-only conflict inspection (`GET /api/admin/okb/conflicts`) now; defer interactive raw-conflict write resolution until explicit resolution semantics are approved.
   - **Option B:** Implement a minimal `OkbConflictResolutionService` with write endpoints in Stage F.
3. **Legacy backfill endpoint:** Should Stage F expose `POST /api/admin/okb/backfill/legacy` (with `dryRun=true` default), or leave backfill execution strictly to **Stage G**?
4. **Pagination defaults:** Confirm default page size (e.g., `25`) and hard max (e.g., `100`) for source/conflict/audit endpoints.
5. **Audit immutability:** Confirm keeping `V39` app-layer audit immutability unchanged for Stage F (DB triggers deferred to a hardening phase).

---

## 9. Readiness Recommendation

**Status: `READY WITH CONDITIONS`**

The underlying Stage A–E database schema (`V37–V40`), repositories, and transactional/concurrency-hardened services are complete, verified, and ready to be wrapped by Admin-only REST controllers with zero schema changes. Implementation should proceed once the owner confirms the five decisions in Section 8 (especially the `/api/admin/okb/**` namespace and read-only vs. write scope for raw conflict resolution).
