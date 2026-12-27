# SkillPilot — Phase 4, Checkpoint B: Publishing Fidelity Repair

**Date:** 2026-12-27  
**Branch:** `develop`  
**Base HEAD:** `afb360a` (uncommitted working changes only; no commits or pushes)  
**Schema baseline:** Flyway `V36` (no new migration added)  
**Reference audit:** [PHASE_4_CHECKPOINT_A_DATA_TO_PRODUCT_AUDIT.md](file:///C:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_4_CHECKPOINT_A_DATA_TO_PRODUCT_AUDIT.md)

---

## 1. Summary

Repaired **P4-D1**, **P4-D2**, and **P4-D3** in `CareerMarketPublishingService.publishApprovedRecords(...)` with zero schema migrations, zero changes to `CareerMatchingEngineV5`, and zero fabricated defaults. All 10 focused unit tests in `CareerMarketPublishingServiceTest` pass (`10/10`, `0` failures, `0` errors, `0` skipped).

---

## 2. Files Changed

| File | Purpose |
|---|---|
| `backend/src/main/java/com/skillpilot/repository/SkillRepository.java` | Added `Optional<Skill> findByNameIgnoreCase(String name)` for case-insensitive skill resolution without creating duplicate skill rows. |
| `backend/src/main/java/com/skillpilot/service/market/CareerMarketPublishingService.java` | Fixed P4-D1 (mapping confidence/provenance), P4-D2 (`staged_skills_json` validation & idempotent publishing), and P4-D3 (blank-field overwrite protection & explicit `demoScope`). |
| `backend/src/test/java/com/skillpilot/service/market/CareerMarketPublishingServiceTest.java` | Added 10 focused Mockito/JUnit 5 tests covering P4-D1, P4-D2, P4-D3, invalid payload rejection, and `@Transactional` boundary. |
| `docs/audit/PHASE_4_CHECKPOINT_B_PUBLISHING_FIDELITY.md` | This checkpoint report. |

---

## 3. Implementation Decisions

### P4-D1 — Mapping Fidelity & Provenance
- **Removed hardcoded `.mappingConfidence("HIGH")`.**
- Added `normalizeAndValidateConfidence(StagedCareerRecord)`: trims/uppercases `rec.getConfidence()` and accepts only `HIGH`, `MEDIUM`, or `LOW`. Blank or invalid confidence throws `BadRequestException` instead of fabricating `"HIGH"`.
- **Source version:** Populated from `rec.getIngestionRun().getSourceVersion()` when non-blank; remains `null` if unavailable (never fabricated).
- **Review status:** `determinePublishedMappingReviewStatus(rec)` assigns `"VERIFIED"` for approved non-ambiguous records and retains `"PENDING_REVIEW"` when `changeType == "CONFLICT"` or `mappingStatus == "LOW_CONFIDENCE"`.
- **Existing mappings preserved:** On repeat publishes, mappings that are already curated/historical (e.g., `VERIFIED_AGAINST_31_1`, `SUPERSEDED_INCORRECT_CODE`, `HISTORICAL_RETIRED_PROVIDER`) are **never** overwritten or downgraded; only `PENDING_REVIEW` mappings or blank `sourceVersion` fields are updated.
- **Rationale / schema note:** `career_external_mappings` in V36 does **not** have `mapping_role` or `review_note` columns. To avoid an unnecessary schema migration, factual provenance (`mappingStatus`, `runId`, `reviewedBy`, `reviewedAt`) is recorded in the existing `mapping_rationale` column (capped at 500 chars).

### P4-D2 — Safe & Idempotent Staged Skill Publishing
- **Payload shape verified against `OnetIngestionAdapter.OnetSkillRequirement`:** `skillName` (required non-blank string), `requiredLevel` (required integer `1–5`), `isEssential` (required boolean).
- **No fabricated values:** Missing/malformed JSON, blank `skillName`, out-of-range or non-integer `requiredLevel`, or missing `isEssential` throw an actionable `BadRequestException` naming the staged record and field index.
- **No duplicate or fabricated skills:** Resolves skills via `skillRepository.findByNameIgnoreCase(trimmedName)`. Unresolved skill names throw `BadRequestException` rather than inventing a fake `SkillCategory`. Duplicate skill entries within the same JSON array are deduplicated in memory via `seenSkillIds`.
- **Manual curation preserved & idempotent:** Looks up `requirementRepository.findByCareerIdAndSkillId(career.getId(), skill.getId())`. Existing rows are preserved unchanged (`preservedSkillRequirements`); only missing rows are inserted (`createdSkillRequirements`).
- **Atomic transaction:** `publishApprovedRecords` remains `@Transactional`, so any validation or lookup failure rolls back all career, mapping, alias, skill requirement, dataset version, and audit changes.

### P4-D3 — Career Data Protection & Explicit `demoScope`
- **Existing careers:** `description` and `category` are updated **only** when the staged value is non-null and non-blank. `demoScope` is never modified on existing careers.
- **New careers:** `proposedTitle`, `proposedCategory`, and `proposedDescription` must all be non-blank (otherwise `BadRequestException`). `demoScope` is explicitly set to `"SECONDARY"` so ingested records never self-promote to `PRIMARY_DEMO`.

### Backward-Compatible Response Enrichment
Added truthful counters to the publish response map while keeping all existing keys unchanged:
- `createdMappings`, `updatedMappings`, `preservedMappings`
- `createdSkillRequirements`, `preservedSkillRequirements`

---

## 4. Test Execution & Evidence

Command executed:
```powershell
cd backend; .\mvnw.cmd test -Dtest=CareerMarketPublishingServiceTest
```

Result:
```text
Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
Total time: 17.279 s
```

| # | Test | Verification |
|---|---|---|
| 1 | `preservesMediumConfidenceAndProvenance` | `MEDIUM` stays `MEDIUM`; `sourceVersion="31.1"`, `reviewStatus="VERIFIED"`, and `mappingRationale` populated. |
| 2 | `keepsPendingReviewForAmbiguousMapping` | `LOW_CONFIDENCE` mapping stays `PENDING_REVIEW` with `LOW` confidence. |
| 3 | `preservesCuratedExistingMapping` | Existing `VERIFIED_AGAINST_31_1` mapping is untouched (`preservedMappings=1`). |
| 4 | `rejectsMissingConfidence` | Blank confidence throws `BadRequestException` (no `"HIGH"` fallback). |
| 5 | `publishesValidStagedSkillsIdempotently` | Case-insensitive dedup produces 2 requirements (`Python` L4 essential, `SQL` L3 optional). |
| 6 | `preservesManuallyCuratedSkillRequirements` | Existing SQL L5 essential is preserved over staged L2 optional. |
| 7 | `rejectsInvalidSkillPayloadsAndAbortsPublish` | Malformed JSON, out-of-range level `9`, and unresolved skill throw `BadRequestException`; dataset version & audit log never written. |
| 8 | `protectsExistingCareerFromBlankOverwrites` | Blank category and null description preserve existing values and `PRIMARY_DEMO`. |
| 9 | `setsExplicitSecondaryDemoScopeForNewCareers` | New careers explicitly receive `demoScope="SECONDARY"`. |
| 10 | `publishApprovedRecordsIsTransactional` | Confirms `@Transactional` annotation on `publishApprovedRecords`. |

---

## 5. Unresolved Limitations & Follow-Up

1. **MySQL transactional rollback test against `skillpilot_e2e`:** Unit tests verify the `@Transactional` annotation and exception abort path before dataset/audit writes; an end-to-end DB rollback test will be exercised in **Checkpoint C** (Scenarios A–E on `skillpilot_e2e` V36).
2. **`mapping_role` / `review_note` columns:** Not present on V36 `career_external_mappings`. Provenance is stored in `mapping_rationale` without modifying the schema; dedicated columns can be considered only if structured querying is needed later.
3. **Unregistered skills in staged payloads:** Because `skills.category_id` is `NOT NULL`, publishing rejects unregistered skill names rather than creating fake categories. An explicit admin skill-registration step remains required before publishing new skill names.

---

## 6. Safety Confirmation

- Active `skillpilot` (`V35`) and `skillpilot_dev`: **untouched**.
- No new Flyway migrations (`V1–V36` unchanged).
- `CareerMatchingEngineV5` weights/formulas: **unchanged**.
- No commits, pushes, merges, or rebases performed.
