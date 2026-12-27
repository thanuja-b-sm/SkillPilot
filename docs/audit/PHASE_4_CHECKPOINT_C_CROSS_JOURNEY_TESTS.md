# SkillPilot — Phase 4, Checkpoint C: Cross-Journey Integration Validation

**Date:** 2026-12-27  
**Branch:** `develop`  
**Base HEAD:** `afb360a` (uncommitted Checkpoint B & C changes; no commits or pushes)  
**Target Database:** Isolated MySQL 8.0.42 — `skillpilot_e2e` (Flyway `V36`, `pendingCount=0`, `UP_TO_DATE`)  
**Test Class:** [CrossJourneyValidationIntegrationTest.java](file:///C:/Users/USER/Desktop/dump/skillpilot/backend/src/test/java/com/skillpilot/integration/CrossJourneyValidationIntegrationTest.java)  
**Prerequisite Reports:** [Checkpoint A](file:///C:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_4_CHECKPOINT_A_DATA_TO_PRODUCT_AUDIT.md), [Checkpoint B](file:///C:/Users/USER/Desktop/dump/skillpilot/docs/audit/PHASE_4_CHECKPOINT_B_PUBLISHING_FIDELITY.md)

---

## 1. Execution Summary

```text
Command: .\mvnw.cmd test "-Dskillpilot.run.e2e.db.tests=true" "-Dtest=CrossJourneyValidationIntegrationTest"
Result:  Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
Status:  BUILD SUCCESS (02:05 min, test elapsed 101.3 s)
```

Preflight log confirmed strict isolation before any test executed:
```text
Database safety preflight: product=MySQL 8.0.42, schema=skillpilot_e2e, flywayHistory=true, currentVersion=36, pendingCount=0, status=UP_TO_DATE
```

---

## 2. Scenario-by-Scenario Results & Evidence

| Scenario | Test Method | Services / Tables Exercised | Assertions Verified | Result |
|---|---|---|---|---|
| **A — Admin Publish → Student APIs** | `scenarioA_adminPublishReachesStudentApis` | `CareerMarketPublishingService.publishApprovedRecords`, `CareerService.getCareerById`, `CareerService.getSkillsForCareer`; `data_ingestion_runs`, `staged_career_records`, `careers`, `career_external_mappings`, `career_skill_requirements`, `career_aliases`, `career_dataset_versions`, `admin_audit_logs` | `createdCareers=2`, `createdMappings=2`, `createdSkillRequirements=1`; `MEDIUM` confidence preserved; `source_version='31.1'`; `review_status='VERIFIED'`; `mapping_rationale` contains actor & runId; ambiguous `LOW_CONFIDENCE` mapping kept `LOW` / `PENDING_REVIEW`; `demo_scope='SECONDARY'` in MySQL; Student API returns published skill (`requiredLevel=4`, `isEssential=true`); repeat publish with blank category/description + downgraded skill (`L2`, essential) preserved curated values (`L5`, optional) and `preservedSkillRequirements=1`. Integrity score `100/100` (`passed=14, warnings=0, errors=0`). | **PASS** |
| **Mandatory MySQL Rollback** | `realMysqlTransactionRollbackOnInvalidSkill` | `CareerMarketPublishingService.publishApprovedRecords`; `careers`, `career_external_mappings`, `career_aliases`, `career_skill_requirements`, `career_dataset_versions`, `admin_audit_logs`, `staged_career_records` | Staged record with valid career, `MEDIUM`/`31.1` mapping, valid alias, and unresolved skill `UnknownRollbackSkillXYZ` threw `BadRequestException`. Post-failure MySQL counts matched pre-test counts across all 6 tables identically (`0` partial rows committed); staged record stayed `APPROVED` (not `PUBLISHED`). | **PASS** |
| **B — Market Data → Student Career Detail** | `scenarioB_marketDataOfficialVsFixtureAndMissing` | `MarketIntelligenceService.getCareerMarketProfile(careerId, "US")`; `market_observations`, `careers` | Confirmed `OFFICIAL_RELEASE` BLS rows exist (`> 0`); response has `availability=true`, `geography='US'`, `dataClassification != 'DEVELOPMENT_FIXTURE'`, and `salaryRangeLow <= medianSalary <= salaryRangeHigh` (P25–P75 ordering). Disposable career with zero observations returned `availability=false`, `coverage='UNAVAILABLE'`, `medianSalary=null`. | **PASS** |
| **C — Student Evidence → V5 Recommendations** | `scenarioC_studentEvidenceToV5Recommendations` | `QuestionnaireService.saveUserAnswers`, `CareerDiscoveryService.calculateAndPersistCareerMatches`, `CareerDiscoveryService.recalculateMatches`; `users`, `user_question_answers`, `recommendation_runs`, `recommendation_results`, `career_match_results` | Saved full assessment answers; repeated identical run produced identical top `careerId` and `matchScore` (deterministic V5). `confidenceLevel` ∈ `{HIGH, MEDIUM, LOW}`. Changing all answers created a new run (`3` total runs, `12` results each, exactly `1` `CURRENT` run). | **PASS** |
| **D — Roadmap Persistence & Resource Isolation** | `scenarioD_roadmapPersistenceAndResourceIsolation` | `TargetCareerService.setTargetCareer`, `RoadmapService.generateAndPersistRoadmap`, `completeTask`, `addNoteToTask`, `getRoadmapById`, `LearningResourceService.trackInteraction`; `roadmaps`, `roadmap_phases`, `roadmap_milestones`, `roadmap_tasks`, `roadmap_activity`, `user_resource_interactions` | Generated roadmap, completed task #1 with note, reloaded via `getRoadmapById`: `status='COMPLETED'`, `note='Verified reload note'`, `progressPercentage > 0`. Logged `OPENED` interaction for `res-airflow-tut` on task #2; reloaded task #2 confirmed `status != 'COMPLETED'`. | **PASS** |
| **E — Withdrawal & Historical Integrity** | `scenarioE_withdrawalPreservesHistoricalMappings` | `CareerService.getActiveCareers`, `CareerRepository`, `CareerExternalMappingRepository`; `careers`, `career_external_mappings` | Disposable career visible in `getActiveCareers()` while `isActive=true`; after setting `isActive=false`, excluded from `getActiveCareers()` while its historical `ONET` `15-9998.00` mapping row remained intact in MySQL. | **PASS** |

---

## 3. Unsupported Behavior & Minor Gaps Documented

1. **No soft-withdrawal / supersede API on `AdminExternalMappingController`:**
   - `POST /api/admin/mappings/careers` creates/updates mappings.
   - `DELETE /api/admin/mappings/careers/{id}` performs a **hard delete**.
   - There is currently no REST endpoint to mark a mapping `SUPERSEDED_INCORRECT_CODE` or `WITHDRAWN` while retaining its historical row (that transition currently exists only via SQL migrations such as V36 or direct repository updates).
2. **`CareerResponse` does not expose `demoScope`:**
   - Student-facing `CareerResponse` DTO omits `demo_scope`; Scenario A verified `demo_scope = 'SECONDARY'` directly against MySQL `careers`.
3. **Prior run cleanup discovery (resolved in test harness):**
   - Test cleanup initially hit table/column mismatches (`admin_audit_logs.entity_id`, `roadmaps`/`roadmap_phases`, `recommendation_runs`/`recommendation_results`) and FK ordering (`recommendation_results` referencing `p4c-career-*`). All corrected in `CrossJourneyValidationIntegrationTest`; final run exited `0` with all `p4c-*` fixtures cleanly removed.

---

## 4. Safety & Isolation Confirmation

- **Database isolation:** Test is gated behind `@EnabledIfSystemProperty(named = "skillpilot.run.e2e.db.tests", matches = "true")` and enforces `ALLOWED_SCHEMAS = Set.of("skillpilot_e2e", "skillpilot_test")` before executing any query.
- **Active `skillpilot` (`V35`) and `skillpilot_dev`:** untouched.
- **Credentials:** Loaded in-memory from `backend/.env` without printing values.
- **No frontend changes, no Playwright changes, no Flyway migrations, no V5 changes, no commits or pushes.**
- **Note on untracked files:** `CrossJourneyValidationIntegrationTest.java` is a new test file under `backend/src/test/java/com/skillpilot/integration/` (no production code modified in Checkpoint C).

Ready to proceed to **Phase 4 Checkpoint D** (expanded Playwright Student & Admin E2E journeys) upon approval.
