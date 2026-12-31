# SkillPilot — Phase 7 Closure Report

**Date:** 2026-12-30  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `55d6b9a` (Phase 7 work remains uncommitted pending owner authorization)  
**Final Live Schema Version:** Flyway **`V50`** (`MySQL 8.0.42`, database `skillpilot`)

---

## 1. Phase 7 Objectives & Delivered Stages

Phase 7 replaced the legacy skill-gap-driven roadmap generator with a deterministic, Phase 4-backed **Adaptive Roadmap Engine v6.0**, honest learning-resource verification, SSRF hardening, and a refined student roadmap experience.

| Stage | Status | Key Deliverables |
|---|---|---|
| **7.0** | Complete | Read-only live MySQL `8.0.42` inventory (`48` skills, `38` learning profiles, `10` V46 skills unpopulated, `23` acyclic prereq edges, `40` resources). |
| **7.1** | Complete | `V49__roadmap_phase4_lineage_and_versioning.sql` + `FlywayMigrationSafetyConfiguration` live-DB upgrade guard (`PROTECTED_LIVE_SCHEMA = "skillpilot"`). |
| **7.2** | Complete | `RoadmapGenerationEngine` v6.0 (Kahn's DAG sort, `BigDecimal.HALF_UP`, `PROVISIONAL_FALLBACK`), `RoadmapService` migrated off `SkillGapService` onto `Phase4GuidanceEvaluationService.getTargetGapSnapshot`, `RoadmapProperties`, history/config endpoints, persisted `deferredGaps`. |
| **7.3** | Complete | `V50__learning_resource_verification_and_trust.sql`, SSRF-hardened `LearningResourceHttpVerifier` (`http-verifier-v2`), honest `UNVERIFIED` defaults, decoupled feedback (`HELPFUL`/`NOT_HELPFUL`), `AiResponseValidator` exact-host allowlist, `AiContextBuilder` consistency validation. |
| **7.4** | Complete | `RoadmapPage.tsx` & `LearningResourcesModal.tsx` UX polish (dynamic buffer preview, custom `2–60` hrs/wk, Progress vs. Evidence hero, lineage bar, provisional badges, deferred requirements card, Roadmap Version History modal, accessibility & honest verification badges). |
| **7.5** | Complete | Dedicated isolated E2E stack (`scripts/e2e/start-e2e.ps1`, `skillpilot_e2e` at `V50`, `:8081`/`:3002`), `phase7-roadmap.spec.ts` passing, fixed History modal `Escape` key handler and `390×844` mobile overflow. |
| **7.6** | Complete | Read-only live `V48` audit, backup verification, fresh pre-V49/V50 dump (`skillpilot_pre_v49_v50_20261230_200900.sql`), V49/V50 compatibility matrix. |
| **7.7** | Complete | Authorized live `skillpilot` migration `V48 → V50`, data-preservation audit, normal startup verification (`UP_TO_DATE`), Phase 7 closure, and Phase 8 readiness audit. |

---

## 2. Live Migration Results (`V48 → V50`)

- **Database:** `skillpilot` (`MySQL 8.0.42`)
- **Pre-migration state:** `currentVersion=48`, `pendingCount=2`, `status=UPGRADE_ALLOWED` (only under temporary `$env:FLYWAY_ALLOW_LIVE_UPGRADE="true"`).
- **Migrations applied:**
  - `V49` — `roadmap phase4 lineage and versioning` (`success = 1`, `checksum = 1214159748`)
  - `V50` — `learning resource verification and trust` (`success = 1`, `checksum = 74313312`)
- **Execution time:** `00:01.674s`
- **Hibernate validation (`ddl-auto: validate`):** Passed with zero errors/warnings.
- **Failed migrations:** `0`
- **Schema objects verified:**
  - `roadmaps`: `source_evaluation_id`, `source_snapshot_sha256`, `source_config_version`, `capacity_buffer_ratio`, `version_number`, `supersedes_roadmap_id`, widened `target_career_id VARCHAR(64)`, FKs `fk_roadmaps_source_eval`, `fk_roadmaps_supersedes`, `fk_roadmaps_career`, index `idx_roadmaps_source_eval`.
  - `roadmap_tasks`: `source_requirement_skill_id`, `learning_outcome`, `effort_provenance`, FK `fk_tasks_source_req_skill`, index `idx_tasks_source_req_skill`.
  - `skill_learning_profiles`: `provenance` (`CURATED_V17`), `confidence` (`MEDIUM`).
  - `learning_resources`: `verification_status` (`UNVERIFIED`), `verification_method` (`NONE`), `last_verification_attempt_at`, `last_http_status`, `final_canonical_url`, `verification_failure_reason`, `verifier_version`, `source_authority` (`CURATED_REFERENCE`), index `idx_lr_verification_status`.

---

## 3. Backup Verification

| Backup | Bytes | SHA-256 | Status |
|---|---:|---|---|
| `local-data/backups/skillpilot_pre_v48_20261230_172916.sql` | `4,553,463` | `57CB1365F55EF02552E5435F118312CC1FB3EA9FA6514A1FEDC43ACE62D996EE` | Preserved untouched |
| `local-data/backups/skillpilot_pre_v49_v50_20261230_200900.sql` | `3,145,221` | `BEB74E9A0814A287A278B0506C7149D39E1838AE11CF3D6133A74105B595B511` | Verified pre-migration (`MATCH=True`) |

---

## 4. Pre- & Post-Migration Data Preservation (`skillpilot`)

| Table / Metric | Pre-Migration (`V48`) | Post-Migration (`V50`) | Match |
|---|---:|---:|---|
| `users` (total / `ADMIN`) | `2` / `2` | `2` / `2` | Exact |
| `careers` (total / active) | `29` / `28` | `29` / `28` | Exact |
| `skills` | `48` | `48` | Exact |
| `skill_learning_profiles` | `38` | `38` (`CURATED_V17` / `MEDIUM`) | Exact |
| `skill_prerequisites` | `23` | `23` | Exact |
| `career_skill_requirements` | `179` | `179` | Exact |
| `phase4_guidance_evaluations` | `56` | `56` | Exact |
| `roadmaps` | `2` | `2` (`capacity_buffer_ratio=0.85`, `version_number=1`, `source_evaluation_id=NULL`) | Exact |
| `roadmap_phases` | `6` | `6` | Exact |
| `roadmap_milestones` | `6` | `6` | Exact |
| `roadmap_tasks` | `66` | `66` | Exact |
| `learning_resources` | `40` | `40` (`UNVERIFIED`: `40`, `CURATED_REFERENCE`: `40`) | Exact |
| `user_resource_interactions` | `0` | `0` | Exact |
| `pg_assessment_sessions` | `1` | `1` | Exact |
| `student_skill_evidence` | `0` | `0` | Exact |
| `user_target_careers` | `1` | `1` | Exact |

No data was cleared, reseeded, fabricated, or re-verified.

---

## 5. Normal Startup & Live Smoke Tests

With `FLYWAY_ALLOW_LIVE_UPGRADE` **unset**:
- Backend (`backend\start-dev.ps1`) started cleanly in `12.951s` on port `8080`.
- Preflight logged: `product=MySQL 8.0.42, schema=skillpilot, flywayHistory=true, currentVersion=50, pendingCount=0, status=UP_TO_DATE`.
- `GET http://localhost:8080/api/health` → `200 UP` (`v3.0-spring`).
- `GET http://localhost:3000` → `200` (existing Vite dev server running).
- `GET http://localhost:8080/api/careers` → `200`, `28` active careers.
- `GET http://localhost:8080/api/user/roadmap/config` (unauthenticated) → `401`.
- `GET http://localhost:8080/api/user/roadmap/history` (unauthenticated) → `401`.

### Executed vs. Not Executed Smoke Tests
- **Executed against live `skillpilot` (`V50`):** health, public careers catalogue (`28`), frontend HTTP `200`, auth enforcement (`401`) on protected roadmap endpoints, and clean Hibernate/Flyway startup.
- **NOT re-executed with new accounts against live `skillpilot`:** Authenticated interactive student flows (`login`, `dashboard`, `assessment`, `guidance`, `skills/evidence`, `target career`, `roadmap`, `roadmap history`, `learning resources feedback`), because live `skillpilot` holds only `2` `ADMIN` accounts and Stage 7.7 prohibits unnecessary live data mutation. Full interactive student E2E was verified in Stage 7.5 against isolated `skillpilot_e2e` (`V50`) via `phase7-roadmap.spec.ts` (`1/1` passed), `phase6g-skills-lifecycle.spec.ts` (`1/1` passed), and `phase4-guidance.spec.ts` admin flow (`1/1` passed).

---

## 6. Remaining Limitations & Technical Debt

1. `10` `V46` canonical skills lack `skill_learning_profiles`, prerequisites, and curated learning resources (transparently surfaced as `PROVISIONAL_FALLBACK`).
2. All `40` `learning_resources` remain `UNVERIFIED` until an administrator authorizes HTTP verification.
3. `TargetCareerController.java` and `AiContextBuilder.java` still retain legacy `SkillGapService` (`v4.5`) references outside Phase 7 scope.
4. `skill_learning_profiles.skill_id` is `varchar(50)` vs `skills.id` `varchar(64)` (max live length `26`, low priority).
5. Two pre-existing non-Stage-7 Playwright assertion mismatches (`phase6-unified-journey.spec.ts` Vite HMR console noise; `phase4-guidance.spec.ts` student test expecting old label `"Readiness on Assessed Skills"`).
6. Native OS DNS lookup inside `InetAddress.getAllByName` cannot always be forcibly interrupted on timeout; mitigated by the bounded daemon executor (`max 4`, queue `16`).
7. All Phase 7 working-tree changes remain uncommitted pending owner authorization.
