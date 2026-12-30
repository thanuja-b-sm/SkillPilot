# Phase 7 — Learning Roadmap Readiness Audit (Stage 7.0 Verified)

**Date:** 2026-12-30  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `55d6b9a` (`feat(student-journey): complete Phase 6 unified career guidance experience`)  
**Live Database:** MySQL `8.0.42` (`skillpilot`, Flyway `V48`)  
**Mode:** Stage 7.0 strictly read-only audit (zero code, migration, HTTP, or DB write operations performed)

---

## 1. Environment & Git Baseline Verification (Verified Facts)

- Branch: `feat/career-guidance-redesign` @ `55d6b9a`.
- Working tree: only the 4 Phase 7 docs under `docs/architecture/` are untracked.
- `.git/info/exclude` line 8 excludes `/local-data/`.
- Backups preserved under `local-data/backups/`:
  - `skillpilot_pre_v46_20261230_143303.sql` (`8,674,706` bytes)
  - `skillpilot_pre_v47_20261230_160837.sql` (`5,518,512` bytes)
  - `skillpilot_pre_v48_20261230_172916.sql` (`4,553,463` bytes)
- MySQL `8.0.42` (`MySQL80` Windows service running) verified read-only at Flyway `V48` (`retire legacy student matching tables`).

---

## 2. Live Database Inventory (`skillpilot` @ `V48`)

| Table / Metric | Count | Verified Notes |
|---|---:|---|
| `skills` (total / active) | `48` / `48` | 38 original + 10 `V46`-approved canonical ICT skills |
| `skill_learning_profiles` (total / active) | `38` / `38` | **10 active skills missing profiles** (exact 10 `V46` skills) |
| `skill_prerequisites` (total / active) | `23` / `23` | All active, acyclic DAG (max depth 2) |
| `learning_resources` | `40` | `39 ACTIVE` (`17 OFFICIAL_DOCS`, `22 CURATED`) + `1 ARCHIVED` QA record |
| `learning_resource_skills` | `40` | `0` unlinked resources, `0` duplicate URLs |
| `roadmap_task_resources` | `0` | No explicit task-level resource pins yet |
| `user_resource_interactions` | `0` | No saved/opened/feedback interactions yet |
| `roadmaps` | `2` | `1 ARCHIVED` (`ai-solutions-engineer`), `1 ACTIVE` (`telecommunications-engineer`) |
| `roadmap_phases` / `roadmap_milestones` | `6` / `6` | Both roadmaps are `Adaptive Roadmap v5.0`, `6` mo / `8` hrs/wk / `120.0` planned hrs |
| `roadmap_tasks` | `66` | All `66` are `NOT_STARTED` |
| `roadmap_activity` | `3` | `2 ROADMAP_CREATED`, `1 TASK_REPLANNED` |
| `phase4_guidance_evaluations` | `56` | Authoritative immutable Phase 4 evaluations present |

### The 10 Active Skills Missing Profiles, Prerequisites & Resources

All 10 correspond to the `V46` canonical skill expansion. None currently have a `skill_learning_profiles` row, any `learning_resource_skills` mapping, or any `skill_prerequisites` edge (incoming or outgoing):

| Skill ID | Name | Profile | Resources | Prereqs | Blocks |
|---|---|---|---:|---:|---:|
| `automated-testing` | Automated Software Testing | NULL | 0 | 0 | 0 |
| `digital-forensics` | Digital Forensics & Incident Response | NULL | 0 | 0 | 0 |
| `embedded-hardware-systems` | Embedded & Hardware Systems | NULL | 0 | 0 | 0 |
| `it-governance` | IT Governance & Delivery | NULL | 0 | 0 | 0 |
| `it-service-management` | IT Service Management & Helpdesk | NULL | 0 | 0 | 0 |
| `networking-fundamentals` | Networking Fundamentals | NULL | 0 | 0 | 0 |
| `operating-systems-admin` | Operating Systems & Directory Admin | NULL | 0 | 0 | 0 |
| `requirements-engineering` | Requirements & Systems Analysis | NULL | 0 | 0 | 0 |
| `technical-documentation` | Technical Documentation | NULL | 0 | 0 | 0 |
| `telecom-systems` | Telecommunications & RF Systems | NULL | 0 | 0 | 0 |

The remaining **38 original skills** all have active `skill_learning_profiles` (`BEGINNER`: 8h/level, 2–3h val; `INTERMEDIATE`: 10–12h/level, 3–4h val; `ADVANCED`: 14–20h/level, 4–6h val) and at least 1 active learning resource (`sql` and `system-design` have 2 each; the other 36 have 1 each).

> **Important Finding:** The currently `ACTIVE` roadmap in live DB targets `telecommunications-engineer`, which uses `V46` skills (`telecom-systems`, etc.) that lack learning profiles and resources. These currently fall back silently to hardcoded defaults (`12h/level`, `4h val`, `INTERMEDIATE`).

---

## 3. Prerequisite Graph Integrity Audit

- **Total active edges:** `23` (all `is_active = 1`).
- **Anomalies (all verified `0`):**
  - `self_ref = 0`
  - `dup_pairs = 0`
  - `missing_skill_ref = 0`
  - `missing_prereq_ref = 0`
  - `inactive_skill_ref = 0`
  - `inactive_prereq_ref = 0`
  - `prereq_without_profile = 0`
- **Cycles:** **0** (verified directly across all 23 edges; strictly acyclic DAG of max depth `2`, only `deep-learning` depends on depth-1 node `machine-learning`).
- **Skills with zero prerequisites:** `32` of `48` (22 original + all 10 `V46` skills).
- **Root blockers:** `python` (blocks 4), `sql` (blocks 3), `security-fundamentals` (blocks 3).
- **Code gap:** `RoadmapGenerationEngine.orderGapsByPrerequisitesAndPriority` still breaks cycles silently without logging or warning if a cycle is ever introduced in the future.

---

## 4. Learning Resource Verification & AI Grounding Audit

### Current Resource State (Verified Facts)
- **Total rows:** `40` (`39 ACTIVE`, `1 ARCHIVED`).
- **All 40 rows have `last_verified_at IS NOT NULL`:**
  - `17 ACTIVE` (`OFFICIAL_DOCS`)
  - `22 ACTIVE` (`CURATED`)
  - `1 ARCHIVED` (`fca9e96a-122d-4abd-b92e-4d6d22413a43`, `"QA Systems Guide"`, `https://example.com/qa-systems-guide`, `last_verified_at = 2026-12-21 19:02:18`)
- **What `last_verified_at` actually means today:**
  - Seeded rows received `CURRENT_TIMESTAMP` directly from `V24__learning_resources_intelligence.sql`.
  - Admin `LearningResourceService.verifyResource(id)` only runs `normalizeUrl()` (syntax check) and sets `lastVerifiedAt = now()` and `status = ACTIVE`.
  - **0 of 40 resources have ever undergone an HTTP reachability check.**
  - Yet `LearningResourcesModal.tsx` displays a green shield `"Verified"` whenever `lastVerifiedAt != null`.
- **Coverage:** `10` active skills have `0` active resources; `0` unlinked resources; `0` duplicate URLs.
- **Feedback bug:** `LearningResourcesModal.tsx` sends `interactionType: 'OPENED'` when recording `HELPFUL` / `NOT_HELPFUL` feedback.

### AI Resource Guidance Grounding (Verified Facts)
- `PromptTemplateRegistry.java:166` explicitly instructs Gemini: `"Mention ONLY resources supplied in the context list above. Never invent external URLs, courses, or platforms."`
- `AiResponseValidator.java:63-71` rejects hallucinated URLs not in `allowedUrls`, **except** line 66 exempts any URL containing `"skillpilot"` (`!foundUrl.contains("skillpilot")`).
- **Bug/Gap:** `AiContextBuilder.buildResourceGuidanceContext(userId, taskId, skillId)` (lines 296–333) only populates `availableResources` when `taskId != null && !taskId.isBlank()`. Calling AI guidance with `skillId` alone passes an empty resource list.

---

## 5. Phase 4 Integration Contracts & Schema Column Types (Verified Facts)

### `INFORMATION_SCHEMA.COLUMNS` (Critical Type Check!)

| Table | Column | Exact SQL Type | Nullable | Note |
|---|---|---|---|---|
| `phase4_guidance_evaluations` | `id` | **`VARCHAR(64)`** | NO | **Earlier draft `V49` wrongly proposed `VARCHAR(36)`!** |
| `phase4_guidance_evaluations` | `user_id` | `VARCHAR(64)` | NO | |
| `phase4_guidance_evaluations` | `career_id` | `VARCHAR(64)` | NO | |
| `phase4_guidance_evaluations` | `input_snapshot_sha256` | `CHAR(64)` | NO | Full input snapshot hash |
| `phase4_guidance_evaluations` | `career_requirements_snapshot_sha256` | `CHAR(64)` | NO | Career reqs hash |
| `user_target_careers` | `source_evaluation_id` | **`VARCHAR(64)`** | YES | FK → `phase4_guidance_evaluations(id) ON DELETE SET NULL` (V47) |
| `user_target_careers` | `career_id` | `VARCHAR(64)` | NO | |
| `users` | `id` | `VARCHAR(36)` | NO | |
| `careers` | `id` | `VARCHAR(64)` | NO | |
| `skills` | `id` | `VARCHAR(64)` | NO | |
| `roadmaps` | `id` | `VARCHAR(36)` | NO | |
| `roadmaps` | `user_id` | `VARCHAR(36)` | NO | |
| `roadmaps` | `target_career_id` | **`VARCHAR(50)`** | NO | Latent mismatch vs `careers.id VARCHAR(64)` (flag for Stage 7.1) |
| `roadmaps` | `algorithm_version` | `VARCHAR(50)` | NO | Default `'Adaptive Roadmap v5.0'` |
| `roadmaps` | `weekly_capacity_hours` | `DECIMAL(4,1)` | NO | Default `6.8` |
| `roadmaps` | `planning_budget_hours` | `DECIMAL(6,1)` | NO | Default `163.2` |
| `roadmaps` | `planned_hours` | `DECIMAL(6,1)` | NO | |
| `roadmaps` | `gap_fingerprint` | `VARCHAR(128)` | YES | |

### `Phase4GuidanceEvaluationService.getTargetGapSnapshot(userId)`
- `@Transactional(readOnly = true)` — **never recalculates readiness**; returns persisted immutable `phase4_guidance_evaluations` output.
- Returns `TargetGapAnalysisDto` with:
  - `hasEvaluation`, `isStale`, `staleReason` (`"NO_EVALUATION_YET"`, `"INPUTS_CHANGED_SINCE_EVALUATION"`, `"STALE_CHECK_FAILED"`)
  - `evaluationId`, `evaluatedAt`, `configVersion`, `readinessVersion`
  - `readinessScore`, `conservativeFulfillmentScore`, `readinessBand`, `skillCoveragePct`, `verificationSummary`
  - `totalRequiredSkillsCount`, `essentialTotalCount`, `essentialMetCount`, `metSkillsCount`
  - `essentialGaps`, `supportingGaps`, `unassessedSkills`, `metSkills` (`NULL` proficiency preserved in `unassessedSkills`)
  - `snapshotChecksumValid`
- **Limitation noted:** `TargetGapAnalysisDto` does **not** currently expose `inputSnapshotSha256` directly (it is stored on `phase4_guidance_evaluations.input_snapshot_sha256`), so Stage 7.2 must either add `inputSnapshotSha256` to `TargetGapAnalysisDto` (additive field) or fetch it from the evaluation entity.

### Three Remaining `SkillGapService` (`v4.5`) Consumers

| Consumer | Usage | Migration Feasibility | Latent Defects Found |
|---|---|---|---|
| `RoadmapService.java` | 9 call sites | **Migrate in Stage 7.2** to `getTargetGapSnapshot(userId)` | Computes duplicate v4.5 readiness; no Phase 4 evaluation lineage |
| `TargetCareerController.java` | `GET /api/user/target-career/skill-gap` and `GET /api/careers/{careerId}/skill-gap` | Migrate after checking frontend callers; `/api/v2/guidance/target/gap` already supersedes target gap | Duplicate endpoint surface |
| `AiContextBuilder.java` | `buildSkillGapExplanationContext` & `buildCareerAssistantContext` | Easy migration to `Phase4GuidanceEvaluationService` | **Null-to-zero coercion** at lines 137 & 365 (`currentLevel != null ? currentLevel : 0`) |

---

## 6. Live Roadmap Data & Lifecycle Audit

- `2` total roadmaps, both owned by user `c3335eac-fbe9-4663-89e7-b832427d7fe4`:
  1. `5b7e453c-...` — `ai-solutions-engineer`, `ARCHIVED`, `Adaptive Roadmap v5.0`, `ON_TRACK`, `6` mo / `8` hrs/wk / `120.0` hrs, created `2026-12-30 10:50:35`.
  2. `d793f596-...` — `telecommunications-engineer`, `ACTIVE`, `Adaptive Roadmap v5.0`, `ADAPTED`, `6` mo / `8` hrs/wk / `120.0` hrs, created `2026-12-30 11:25:35`.
- Both have `gap_fingerprint` and `source_gap_snapshot` populated.
- All `66` tasks are `NOT_STARTED` (zero completed history at risk in live DB).
- Both existing roadmaps can cleanly support additive `version_number` / `source_evaluation_id = NULL` back-compatibility without data migration risk.

---

## 7. Readiness Decision & Blockers

### Decision: **CONDITIONAL GO — Ready for Stage 7.1 after owner approval**

No structural database corruption or prerequisite cycles exist. However, **two design corrections** and **three explicit policy decisions** must be approved before Stage 7.1 starts:

| ID | Blocker / Decision Required | Resolution |
|---|---|---|
| B-1 | `V49` FK type mismatch (`VARCHAR(36)` vs `VARCHAR(64)`) | **Fixed in updated `PHASE_7_ROADMAP_ARCHITECTURE.md`**: use `VARCHAR(64)` for `source_evaluation_id` matching `phase4_guidance_evaluations.id`. |
| B-2 | `roadmaps.target_career_id VARCHAR(50)` vs `careers.id VARCHAR(64)` | Approve whether to leave untouched or widen carefully in `V49` (non-breaking). |
| B-3 | 10 `V46` skills lack profiles, prerequisites & resources | **Policy:** Do **NOT** fabricate effort estimates or prerequisites just to hit 48/48. Either (a) keep them explicitly marked `PROVISIONAL_DEFAULT` with provenance metadata until SME-reviewed, or (b) have owner approve provisional reviewed profiles/resources before seeding. |
| B-4 | `TargetGapAnalysisDto` missing `inputSnapshotSha256` | Approve additive field `inputSnapshotSha256` on `TargetGapAnalysisDto` so `RoadmapService` can detect meaningful input changes rather than comparing evaluation IDs alone. |
| B-5 | QA archived resource (`example.com/qa-systems-guide`) | Leave untouched (archived, invisible to students); note in audit. |
