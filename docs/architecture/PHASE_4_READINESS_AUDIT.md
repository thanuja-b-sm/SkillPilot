# SkillPilot — Phase 4 Stage 4.0: Readiness & Repository Audit

**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `4023af437b419dac4efab9bbdc45a176285bab10` (Phase 3 complete and pushed)  
**Schema Baseline:** Flyway `V1–V43`  
**Status:** Read-only audit and methodology preparation (no code, migration, DB, or UI changes authorized)

---

## 1. Purpose

This document records the **verified current state** of the SkillPilot codebase as the input baseline for designing Phase 4's two independent deterministic engines:

1. **Career Suitability Engine** (`suitability-v1`)
2. **Career Readiness Engine** (`readiness-v1`)

Every fact below is verified directly against the committed source code at `4023af4`. Proposed Phase 4 additions are explicitly labeled as **PROPOSED** in the companion methodology and contract documents.

---

## 2. Verified Phase 3 Inputs (`Phase3StudentProfileQueryService`)

**Source:** `backend/src/main/java/com/skillpilot/service/assessment/Phase3StudentProfileQueryService.java`

`getEvidenceSnapshot(String userId)` is a read-only (`@Transactional(readOnly = true)`) service performing zero scoring or ranking. It returns `Phase3StudentEvidenceSnapshot`:

| Field | Type | Actual Source Table / Column | Notes |
| --- | --- | --- | --- |
| `userId` | `String` | `users.id` | Fails with `ResourceNotFoundException` if missing |
| `academicProfile` | `AcademicSnapshot` | `users`: `degree_level`, `major_field_of_study`, `academic_year`, `graduation_year` | All nullable; does **not** include `experience_years` or `education` free-text |
| `latestInterestProfile` | `InterestSnapshot` (nullable) | `student_interest_profiles` where `is_current = true` | Includes `profileId`, `versionCode`, `isExploratory`, `riasecScores` (`Map<String, BigDecimal>`, `NULL` for `< 2/3` L1 answers), `workValues` (`Map<String, BigDecimal>` for `AUTONOMY`, `COLLABORATION`, `STABILITY`, `IMPACT`, `CREATIVITY`, `TECHNICAL_DEPTH`), `dimensionCoverage`, `overallCoveragePct` |
| `activeSkillEvidence` | `List<EvidenceItemSnapshot>` | `student_skill_evidence` where `is_archived = false` | Includes `id`, `skillId`, `skillName`, `proficiencyLevel` (`Integer`, nullable `0..5`), `evidenceSource` (enum), `verificationStatus` (enum), `evidenceDate` (`LocalDate`, nullable) |

### Key Phase 3 Observations
- `latestInterestProfile` is `null` if the student has not completed Level 1.
- `riasecScores` values are on a **`0.00–100.00`** normalized scale, derived from `V42` `0–4` Likert options as `(mean / 4.0) * 100.0`.
- Dimensions with `< 2/3` Level 1 responses remain **`null`** (never converted to `0`).
- `workValues` keys in `V42` are exactly: `AUTONOMY`, `COLLABORATION`, `STABILITY`, `IMPACT`, `CREATIVITY`, `TECHNICAL_DEPTH` (`0.00–100.00` scale, one item each in Level 1).
- `student_skill_evidence` is **100% isolated** from legacy `user_skills`. Multiple active evidence records may exist for the **same `skillId`** (e.g., a `COURSEWORK` record with `proficiencyLevel = null` and a `PROJECT` record with `proficiencyLevel = 3`).
- `proficiencyLevel = null` means **Unassessed**; `proficiencyLevel = 0` means **explicitly declared zero / no experience yet**.
- `SkillEvidenceSource` values (categorical, **not** an ordinal hierarchy): `SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`.
- `VerificationStatus` values (independent of proficiency and source): `UNVERIFIED`, `PARTIALLY_VERIFIED`, `VERIFIED`.

---

## 3. Verified Career & Occupational Knowledge Base (OKB) Baseline

### 3.1 Core Catalogue (`careers`)
**Source:** `backend/src/main/java/com/skillpilot/entity/Career.java`
- Fields: `id`, `title`, `category`, `description`, `typicalRoles`, `recommendedPrerequisites`, `requiredSkills` (`CareerSkillRequirement`), `externalMappings`, `aliases`, `isActive`, `demoScope` (`PRIMARY_DEMO`, `RETAINED_OUT_OF_SCOPE`, `SECONDARY`).

### 3.2 Career Skill Requirements (`career_skill_requirements`)
**Source:** `backend/src/main/java/com/skillpilot/entity/CareerSkillRequirement.java`
- Unique constraint: `uq_career_skill (career_id, skill_id)`
- Fields: `id`, `career_id`, `skill_id`, `required_level` (`Integer`, `1–5`, default `1`), `is_essential` (`Boolean`, default `false`).
- **Important gap:** `career_skill_requirements` does **not** currently contain a continuous numeric `importance_weight` column. Only `required_level` (`1–5`) and `is_essential` (`true/false`) exist on the live entity.

### 3.3 Career Education Profiles (`career_education_profiles`)
**Source:** `backend/src/main/java/com/skillpilot/entity/CareerEducationProfile.java`
- Fields: `id`, `career_id`, `field_of_study`, `relevance_tier` (`PRIMARY`, `TRANSFERABLE`, `ADJACENT`), `relevance_score` (`Double`, `0.0–1.0`).

### 3.4 OKB RIASEC Profiles (`career_riasec_profiles`) & Publications (`okb_career_publications`)
**Source:** `backend/src/main/java/com/skillpilot/entity/okb/CareerRiasecProfile.java`, `OkbCareerPublication.java`
- `career_riasec_profiles` stores curated career-level `r_score`, `i_score`, `a_score`, `s_score`, `e_score`, `c_score` (`DECIMAL(5,2)`, **not null**), `derivation_method`, `source_riasec_refs_json`, `review_status` (`PENDING_REVIEW`, `APPROVED`, etc.), `active_approved_career` (generated column ensuring at most one active approved revision per career).
- `okb_career_publications` links `career_id` to an optional `riasec_profile_id` with `publication_status`, `is_current_published`, `snapshot_json`, `snapshot_sha256`, and `active_published_career`.
- **Important gap:** While the OKB schema (`V37–V40`) and lifecycle APIs exist, active careers are **not** guaranteed to have an `APPROVED` `CareerRiasecProfile` or `PUBLISHED` `OkbCareerPublication` yet. Suitability MUST handle missing career RIASEC profiles cleanly without fabricating scores or crashing.
- **Scale note:** O*NET interest scores in `okb_source_riasec_profiles` are on the O*NET `1.00–7.00` scale, whereas Phase 3 student RIASEC scores are on `0.00–100.00`. `Suitability` MUST normalize both onto the same `0–100` scale (checking actual scale metadata or range) before comparing.

### 3.5 Career Work Values Gap
- **Does NOT exist** in the current schema (`V1–V43`). There is no `career_work_value_profiles` table yet.
- Phase 4 must either (a) add a lightweight, curated, optional `career_work_value_profiles` table in a future Phase 4 migration (recommended for full work-value alignment), or (b) treat work-value alignment as `UNAVAILABLE` / excluded from the denominator until career-side profiles are curated.

### 3.6 Legacy Career Orientation Profiles (`career_orientation_profiles`)
- Used by V5's `OrientationFitCalculator` (`expectedScore`, `importanceWeight`). Not equivalent to RIASEC and should **not** be conflated with Phase 3's exploratory RIASEC interest profile.

---

## 4. Verified V5 Career Matching Engine Baseline

**Sources:** `backend/src/main/java/com/skillpilot/service/matching/CareerMatchingEngineV5.java`, `SkillFitCalculator.java`, `InterestAlignmentCalculator.java`, `OrientationFitCalculator.java`, `EducationAlignmentCalculator.java`, `ExperienceRelevanceCalculator.java`, `ConfidenceCalculator.java`, `MatchingConfiguration.java`

### 4.1 What V5 Does Today
- Combines **5 dimensions** into one single `fitScore` (`0–100`):
  - `Skill Fit`: `0.35` (`SkillFitCalculator`, essential multiplier `1.25`, assesses only **assessed** skills so unassessed skills do not penalize the numerator/denominator of `score`)
  - `Interest Alignment`: `0.20` (`InterestAlignmentCalculator`, legacy domain selections + `CareerPreference`)
  - `Orientation Fit`: `0.15` (`OrientationFitCalculator`, legacy orientation questionnaire)
  - `Experience Relevance`: `0.15` (`ExperienceRelevanceCalculator`)
  - `Education Alignment`: `0.15` (`EducationAlignmentCalculator`, `PRIMARY`/`TRANSFERABLE`/`ADJACENT` + degree modifier `+2..+10`)
- Weights are governed by `matching_configurations` (`MatchingConfiguration.java`).
- **Critical defect in V5 for Phase 4 purposes (why V5 must remain unchanged as a historical baseline and NOT be reused as Phase 4):**
  1. **Conflates Suitability and Readiness:** `fitScore` blends interest (`0.20`), orientation (`0.15`), education (`0.15`), experience (`0.15`), and skill (`0.35`) into a single number. High skill proficiency compensates for zero career interest, and high interest compensates for low skill proficiency.
  2. **`getReadinessScore()` is only coverage:** In `CareerMatchingEngineV5.java:93`, `public int getReadinessScore() { return (int) Math.round(skillCoverage); }` returns `% of required skills assessed`, **not** demonstrated proficiency fulfillment. Assessing 100% of skills at level `0` yields `readinessScore = 100` in V5!
  3. **Uses legacy inputs:** Reads legacy `user_skills` and `user_question_answers` instead of Phase 3 `student_interest_profiles` and `student_skill_evidence`.

---

## 5. Summary of Existing Facts vs. Gaps

| Area | Existing Fact (`4023af4`) | Gap to Address in Phase 4 |
| --- | --- | --- |
| Student interests & work values | `Phase3StudentProfileQueryService.getEvidenceSnapshot` (`0–100`, `NULL`-safe) | None on student side |
| Student skill evidence | `student_skill_evidence` (orthogonal proficiency, source, verification; multiple records per skill) | Deterministic per-skill aggregation policy needed when multiple records exist |
| Career RIASEC profiles | `career_riasec_profiles` table exists (`V39–V40`) | Scale normalization contract (`1–7` vs `0–100`) & missing-profile handling |
| Career work-value profiles | **Absent** | Optional curated table (`career_work_value_profiles`) or mark dimension unavailable |
| Career skill importance | Only `required_level` (1–5) + `is_essential` (bool) | Optional importance weight later; Phase 4.0 uses `required_level` × `essentialMultiplier` |
| Independent scoring config & persistence | Only V5 `matching_configurations` & `career_match_results` | New versioned tables for Phase 4 configs and independent results (`PROPOSED`) |
| Separate UI presentation | Legacy `CareerResultsPage.tsx` shows V5 `fitScore` | New Phase 4 comparison view (`PROPOSED`; do not overwrite V5 page) |

---

## 6. Constraints Confirmed for All Phase 4 Design Docs

1. V5 remains **unchanged** as a historical/comparative baseline.
2. No AI, ML, embeddings, or probabilistic predictions in either engine.
3. Suitability and Readiness are **never** combined into a single blended score.
4. `NULL` (unassessed) and explicit `0` are strictly distinct throughout both engines.
5. `Phase3StudentProfileQueryService` remains strictly read-only.
6. Roadmap changes remain out of scope for Phase 4.
