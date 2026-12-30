# SkillPilot — Phase 4 Catalogue Integration Report

**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `4023af437b419dac4efab9bbdc45a176285bab10` (Phase 3 complete)  
**Schema Changes:** **None** (reused existing `data_ingestion_runs`, `staged_career_records`, `careers`, and `career_riasec_profiles`)  
**Source Bundle (git-excluded):** `local-data/05_import_ready/phase4_expansion/ict_expansion_candidates_v1.json`  
**Working Tree Status:** Uncommitted (awaiting owner review; no commit, push, merge, PR, or deployment)

---

## 1. Architecture Reused (Zero New Tables)

| Component | Reuse Role |
| --- | --- |
| `data_ingestion_runs` | Records each `PHASE4_BUNDLE` staging run with SHA-256 checksum and counts (`record_count`, `new_count`, `unchanged_count`, `review_count`) |
| `staged_career_records` | Holds all 15 candidates individually as `PENDING_REVIEW`, deduplicated by stable `(source='ONET', source_external_id=onet_soc_code)` |
| `career_riasec_profiles` | Published **only** when an administrator approves & publishes a staged candidate (never before, because `career_id` is a `NOT NULL` FK to `careers.id`) |
| `CareerStagingReviewService` | Individual `APPROVE` / `REJECT` review lifecycle with reviewer identity and timestamp |
| `CareerMarketPublishingService` | Single `@Transactional` boundary creating canonical `careers`, external mappings, aliases, and linked `APPROVED` `career_riasec_profiles` atomically |
| `AdminIngestionController` & `DataIngestionCenterWorkspace.tsx` | Admin RBAC (`ROLE_ADMIN`) endpoint + Staging & Review UI with dedicated Phase 4 inspect view |

---

## 2. Import Mechanism & Idempotency

- **Service:** `backend/src/main/java/com/skillpilot/service/market/Phase4CandidateStagingService.java`
- **Admin Endpoint:** `POST /api/admin/ingestion/imports/stage-phase4-expansion` (`@PreAuthorize("hasRole('ADMIN')")`)
- **Validation:** Verifies `schema_version = "phase4-ict-expansion-v1.0"`, non-empty `candidates`, and complete 6/6 `riasec_raw_1_7` + `riasec_normalized_0_100` for every candidate before staging.
- **Idempotency:** Looks up `findBySourceAndSourceExternalId("ONET", onetSocCode)` (never display name). Existing records are **skipped untouched** — administrator decisions (`APPROVED`, `REJECTED`, `PUBLISHED`) always survive repeated imports.
- **Staging Payload Safety:**
  - `staged_skills_json` is left `null` so unreviewed O*NET source skills never fail existing `publishStagedSkills` validation and **never** become active `career_skill_requirements` (Readiness stays strictly unaffected).
  - `diff_summary_json` preserves `bundleType = "PHASE4_ICT_EXPANSION"`, `bundleSha256`, `sourceRelease = "31.1"`, `license = "CC BY 4.0"`, `attribution`, `riasecRaw1to7`, `riasecNormalized0to100`, and `sourceSkillsPendingReview` (with `IM`/`LV` preserved and `skillpilot_required_level = null`, `skillpilot_is_essential = null`).

---

## 3. Approval, Rejection & Rollback Lifecycle

- **Approval + Publish (atomic `@Transactional`):**
  - `CareerMarketPublishingService.publishApprovedRecords(...)` creates/activates the canonical `careers` record (`demoScope = "SECONDARY"`), persists the faithful `career_external_mappings` row, skips unreviewed source skills, and invokes `publishPhase4RiasecProfileIfPresent(...)` to persist an `APPROVED` `CareerRiasecProfile` (`derivationMethod = DIRECT_SOURCE`) storing raw `1–7` + normalized `0–100` + O*NET release metadata in `source_riasec_refs_json`.
  - Any missing/invalid RIASEC dimension throws `BadRequestException` and **rolls back both `careers` and `career_riasec_profiles` atomically**.
- **Rejection:** Marks `staged_career_records.review_status = "REJECTED"`; preserves the staged record and review audit; neither `careers` nor `career_riasec_profiles` is created or activated.
- **Pending Candidates:** Invisible to Phase 4 Suitability and Readiness evaluations until explicitly approved and published.

---

## 4. Admin Data Ingestion Center UI

Extended [DataIngestionCenterWorkspace.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/features/admin/workspaces/DataIngestionCenterWorkspace.tsx) cleanly (distinct from `/admin?workspace=guidance-config`):
- **Load Phase 4 ICT Candidates** button calls `POST /api/admin/ingestion/imports/stage-phase4-expansion` (never auto-approves).
- **Inspect Modal** detects `bundleType === 'PHASE4_ICT_EXPANSION'` and displays:
  - O*NET 31.1 release, `CC BY 4.0` license, attribution.
  - All 6 RIASEC dimensions side-by-side (**Raw 1–7** vs **Normalized 0–100**).
  - Source O*NET skills (`IM`, `LV`, `Req: Unset`) clearly labeled *Pending Review (Not Active Readiness Requirements)*.
- Existing individual `Approve` and `Reject` buttons drive review decisions.

---

## 5. Verified Test Results

| Suite | Result | Notes |
| --- | --- | --- |
| `Phase4CatalogueIntegrationH2Test` + `CareerMarketPublishingServiceTest` | **11/11 passed** | Verifies all 12 requirements: initial 15 staged, zero duplicates on rerun, admin `REJECTED` preserved, 6/6 raw+norm RIASEC distinct, reject blocks publish, approve publishes career + `APPROVED` RIASEC, corrupted RIASEC rolls back both, pending invisible to Suitability, zero unreviewed `career_skill_requirements`, core 12 careers preserved, RBAC `401/403/201` |
| Backend full suite (`.\mvnw.cmd -B test`, prior to 1-line `startedAt` fix) | `352/353` passed | Single failure (`startedAt` null in `Phase4CandidateStagingService`) fixed and re-verified green above (`11/11`) |
| Backend JAR package (`package -DskipTests`) | **BUILD SUCCESS** | Repackaged `skillpilot-backend-0.0.1-SNAPSHOT.jar` |
| Frontend (`npm run lint; npm test; npm run build`) | **0 errors, 55/55 passed, build succeeded** | `DataIngestionCenterWorkspace` compiled cleanly |
| Playwright E2E (isolated `skillpilot_e2e` at `V45`, ports `3002`/`8081`) | **12/12 passed (1.3m)** | All existing + Phase 3 + Phase 4 student/admin specs passed; `PORTS_STILL_LISTENING=[]` |
| Python pipelines (`okb`, `onet`, `bls`, `phase4_ict_expansion`) | **20/20 passed** | Unchanged from prior verified run |

---

## 6. Known Limitations

- The 15 candidate links' O*NET source skills (`150` rows) remain informational `PENDING_REVIEW` entries in `diff_summary_json`; a dedicated skill-curation editor to assign `required_level` (1–5) and `is_essential` is deferred to a future milestone.
- No candidate was auto-loaded into active `skillpilot` or `skillpilot_dev` databases; admins explicitly trigger **Load Phase 4 ICT Candidates** inside the Data Ingestion Center when ready to review.
- `skillpilot_e2e` was intentionally not auto-seeded with the 15 candidates during E2E regression to keep the existing test suite clean; staging was verified end-to-end in `Phase4CatalogueIntegrationH2Test`.
