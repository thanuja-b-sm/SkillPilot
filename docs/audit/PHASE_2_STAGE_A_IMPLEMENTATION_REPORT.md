# SkillPilot — Phase 2, Stage A Implementation Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Starting Commit:** `bde474d` (`docs(career-guidance): freeze Phase 1 architecture and Phase 2 plan`)  
**Ending Commit:** `bde474d` (uncommitted working tree — awaiting owner review)  
**Status:** **Stage A COMPLETE — Stage B NOT started.**

---

## 1. Files Created and Modified

### Flyway Migrations (3 new)
- `backend/src/main/resources/db/migration/V37__okb_source_releases_and_raw_records.sql`
- `backend/src/main/resources/db/migration/V38__okb_canonical_source_entities.sql`
- `backend/src/main/resources/db/migration/V39__okb_curation_crosswalks_and_publication.sql`

### JPA Enums & Entities (`com.skillpilot.entity.okb`, 13 new)
- `OkbEnums.java` (`ReleaseImportStatus`, `RawResolutionStatus`, `ConceptKind`, `OccConceptRelationType`, `MappingType`, `MappingConfidence`, `ReviewStatus`, `RiasecDerivationMethod`, `PublicationStatus`)
- Layer 1: `OkbDatasetRelease.java`, `OkbRawSourceRecord.java`
- Layer 2: `OkbSourceOccupation.java`, `OkbSourceConcept.java`, `OkbSourceOccConceptRel.java`, `OkbSourceConceptRel.java`, `OkbSourceRiasecProfile.java`
- Layers 3–5: `OkbOccupationMapping.java`, `OkbSkillMapping.java`, `CareerRiasecProfile.java`, `OkbCareerPublication.java`, `OkbCurationAuditEvent.java`

### Spring Data Repositories (`com.skillpilot.repository.okb`, 12 new)
- `OkbDatasetReleaseRepository.java`
- `OkbRawSourceRecordRepository.java`
- `OkbSourceOccupationRepository.java`
- `OkbSourceConceptRepository.java`
- `OkbSourceOccConceptRelRepository.java`
- `OkbSourceConceptRelRepository.java`
- `OkbSourceRiasecProfileRepository.java`
- `OkbOccupationMappingRepository.java`
- `OkbSkillMappingRepository.java`
- `CareerRiasecProfileRepository.java`
- `OkbCareerPublicationRepository.java`
- `OkbCurationAuditEventRepository.java`

### Tests (2 new, 1 updated)
- New: `backend/src/test/java/com/skillpilot/okb/OkbSchemaConstraintH2Test.java`
- New: `backend/src/test/java/com/skillpilot/integration/OkbSchemaConstraintMySqlIntegrationTest.java`
- Updated: `backend/src/test/java/com/skillpilot/config/FlywayMigrationSafetyConfigurationTest.java` (updated `V36 → UPGRADE_ALLOWED` with 3 pending migrations and `V39 → UP_TO_DATE`; preserved `V33 → UPGRADE_ALLOWED`).

---

## 2. Schema Summary (`V37–V39`, 12 new tables)

- **`V37`:** `okb_dataset_releases` (`uq_okb_release_identity`), `okb_raw_source_records` (`fk_okb_raw_release`, `uq_okb_raw_file_row`, lookup/status/canonical indexes).
- **`V38`:** `okb_source_occupations` (`uq_okb_socc_release_ext`), `okb_source_concepts` (`uq_okb_scon_release_ext`, preserves `concept_kind`/`source_concept_type`/`reuse_level`/`is_digital_skill`), `okb_source_occ_concept_rels` (`uq_okb_ocr_unique`, `onet_importance`/`onet_level`), `okb_source_concept_rels` (`uq_okb_ccr_unique`), `okb_source_riasec_profiles` (`uq_okb_srp_release_occ`, verbatim `r_score..c_score`).
- **`V39`:** `okb_occupation_mappings` (`uq_okb_omap_key_rev`, `uq_okb_omap_active_approved`), `okb_skill_mappings` (`uq_okb_smap_key_rev`, `uq_okb_smap_active_approved`), `career_riasec_profiles` (`uq_crp_career_rev`, `uq_crp_active_approved`), `okb_career_publications` (`uq_okb_cpub_career_rev`, `uq_okb_cpub_active_published`), `okb_curation_audit_events`.

---

## 3. Verified Implementation Adjustments (Zero Constraint Weakening)

1. **Omitted `STORED` keyword in `V39` generated columns:** H2 `2.2.224` `MODE=MySQL` rejects `STORED` after `GENERATED ALWAYS AS (CASE WHEN ... THEN ... ELSE NULL END)` (`SQL State 42001`), whereas omitting `STORED` works identically on **both** H2 `2.2.224` (stored by default) and **MySQL `8.0.42` InnoDB** (virtual generated columns with full `UNIQUE` index enforcement).
2. **`@JdbcTypeCode(SqlTypes.VARCHAR)` on `@Enumerated(EnumType.STRING)` fields:** Required by Hibernate 6 `ddl-auto: validate` against MySQL 8 `VARCHAR` columns (matching existing `LearningResource` and `LearningResourceSkill` entities).
3. **`LONGTEXT` for `*_json` columns:** Matches existing `V26`/`V29`/`V32` convention for full MySQL 8 + H2 parity.

---

## 4. Test & Verification Results

| Check | Engine / Command | Result |
|---|---|---|
| **MySQL 8 fresh migration (`V1–V39`) & constraints** | MySQL **`8.0.42`**, disposable `skillpilot_test` (`-Dtest=OkbSchemaConstraintMySqlIntegrationTest -Dskillpilot.run.okb.mysql.tests=true`) | **`2/2` passed, `0` failures, `0` errors** (`BUILD SUCCESS`); `validate-on-migrate: true`; `ddl-auto: validate` passed; `skillpilot_test` dropped cleanly afterward |
| **H2 OKB schema & constraint test** | H2 `2.2.224` `MODE=MySQL` (`-Dtest=OkbSchemaConstraintH2Test`) | **`8/8` passed, `0` failures, `0` errors** |
| **Initial full backend Maven suite (H2)** | `cd backend; .\mvnw.cmd -B test` (before test update) | **`300` run, `299` passed, `1` expected failure (`FlywayMigrationSafetyConfigurationTest` asserting `V36 == UP_TO_DATE`), `0` errors, `9` skipped** |
| **Targeted test after update** | `cd backend; .\mvnw.cmd -B test -Dtest=FlywayMigrationSafetyConfigurationTest` | **`10/10` passed, `0` failures, `0` errors** (`V33 → UPGRADE_ALLOWED`, `V36 → UPGRADE_ALLOWED` with `3` pending, `V39 → UP_TO_DATE`) |
| **Final full backend Maven suite (H2)** | `cd backend; .\mvnw.cmd -B test` (after test update) | **`300` run, `0` failures, `0` errors, `9` skipped (`BUILD SUCCESS`, `06:04 min`)** |
| **V5, Roadmap, Skill-Gap, Safety & H2 OKB tests** | Inside final full Maven suite | `FlywayMigrationSafetyConfigurationTest` (`10/10`), `OkbSchemaConstraintH2Test` (`8/8`), `V5RepresentativeProfilesValidationTest` (`1/1`), `RoadmapServiceTest` (`9/9`), `SkillGapAnalysisEngineTest` (`14/14`), `QuestionnaireCardinalityTest` (`3/3`), `SafeTestEnvironmentGuardTest` (`3/3`) — **all passed** |
| **Count delta vs. Phase 1.8 (`290` run, `7` skipped)** | `+10` total tests (`+8` H2 OKB + `+2` opt-in MySQL OKB = `300`); `+2` skipped (the 2 opt-in MySQL OKB tests when flag not set) | Accounted for 100% |
| **Frontend / Python** | Not modified in Stage A | Phase 1.8 baselines remain valid (`48/48` frontend, `7/7` Python) |

### Real MySQL `8.0.42` Constraint Evidence (`SQL Error: 1062` / FK Violations)
- `okb_dataset_releases.uq_okb_release_identity` — duplicate release rejected.
- `okb_source_occupations.uq_okb_socc_release_ext` — duplicate canonical external ID rejected.
- Invalid `release_id` and `source_occ_id`/`source_concept_id` FK inserts — rejected.
- `okb_occupation_mappings.uq_okb_omap_active_approved` — historical `SUPERSEDED` row yields `NULL`, active `APPROVED` row yields `mapping_key`, 2nd active `APPROVED` rejected.
- `career_riasec_profiles.uq_crp_active_approved` — 2nd active `APPROVED` profile rejected.
- `okb_career_publications.uq_okb_cpub_active_published` — 2nd current `PUBLISHED` publication rejected.
- `okb_curation_audit_events` — persists and queries cleanly by `(entity_type, entity_id)`.

---

## 5. Safety & Scope Confirmation

- **Zero** modifications to `careers`, `skills`, `career_skill_requirements`, `career_external_mappings`, V1–V36 migrations, V5 matching engine, questionnaire, recommendation APIs, roadmap, or skill-gap engines.
- **Zero** changes to `skillpilot`, `skillpilot_dev`, or `skillpilot_e2e` databases (only disposable `skillpilot_test` was created and dropped).
- **Zero** ESCO/O*NET imports, extractors, legacy backfill executions, admin APIs, UI changes, commits, or pushes.
- **Stage B has NOT started.**
