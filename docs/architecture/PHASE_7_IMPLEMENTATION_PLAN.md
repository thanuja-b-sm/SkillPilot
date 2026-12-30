# Phase 7 — Learning Roadmap Engine Implementation Plan (Stage 7.0 Revised)

**Date:** 2026-12-30  
**Status:** Planning Complete — Awaiting Explicit Owner Approval for Stage 7.1  
**Baseline:** `55d6b9a` | Live Schema: `V48` (`MySQL 8.0.42`)

---

## 1. Retain / Refactor / Retire Matrix

| Component | Decision | Stage 7.0 Rationale |
|---|---|---|
| `RoadmapController` & task endpoints | **Retain + Extend** | Add `GET /history` and task traceability fields. |
| `roadmaps` / `phases` / `milestones` / `tasks` / `activity` | **Retain + Additive `V49`** | Fix `source_evaluation_id` to `VARCHAR(64)`; add `source_snapshot_sha256`, `capacity_buffer_ratio`, `version_number`, `supersedes_roadmap_id`, and task traceability. |
| `skill_learning_profiles` | **Retain + Provenance (`V49`)** | Do **not** fabricate profiles for the 10 `V46` skills; mark provenance explicitly. |
| `skill_prerequisites` | **Retain as-is (23 edges)** | Verified clean acyclic DAG (`0` anomalies, `0` cycles). Add cycle detection in engine + admin APIs. |
| `RoadmapService` | **Refactor (`v6.0`)** | Replace all 9 `SkillGapService` calls with `Phase4GuidanceEvaluationService.getTargetGapSnapshot(userId)`. Implement meaningful stale reasons and complete replan vs. regeneration. |
| `RoadmapGenerationEngine` | **Refactor (`v6.0`)** | Consume `TargetGapAnalysisDto`, inject `RoadmapProperties` (`0.85` default), detect DAG cycles with warning, record `effort_provenance` & `learning_outcome`. |
| `SkillGapService` / `SkillGapAnalysisEngine` (v4.5) | **Retire in follow-up** | First migrate `RoadmapService` (Stage 7.2) and `AiContextBuilder` (Stage 7.3, fixing `NULL`→`0` coercion), then check `TargetCareerController` frontend callers before removal. |
| `LearningResourceService` & `Modal` | **Refactor (`V50`)** | Honest `verification_method` states, SSRF-safe `HTTP_CHECK`, decoupled `FEEDBACK`, `resource_reports`. |
| `AiContextBuilder` & `AiResponseValidator` | **Fix** | Populate resources for `skillId`-only requests; remove overly broad `"skillpilot"` URL substring bypass; preserve `NULL` proficiency. |
| `RoadmapPage.tsx` | **Refine** | Align `round1` capacity math, clarify fixed hours (`4, 8, 15, 25`) vs. ranges + optional custom input (`2..60`), match regeneration modal, show Phase 4 lineage, provisional metadata badge, and history drawer. |

---

## 2. Staged Execution Plan

### Stage 7.0 — Read-Only Live DB & Architecture Verification (**COMPLETE**)
- Verified `48` active skills, `38` profiles (`10` `V46` missing), `23` clean acyclic prerequisite edges, `40` resources (`0` HTTP-checked), exact `VARCHAR(64)` FK types, `2` live roadmaps (`66` `NOT_STARTED` tasks), and all 3 `SkillGapService` consumers.

### Stage 7.1 — Additive Schema & Provenance (`V49`)
- **Precondition:** Fresh `pre_v49` backup of live `skillpilot` (only when authorized to migrate live DB); develop & verify first on H2 + disposable MySQL `8.0.42`.
- Add `source_evaluation_id VARCHAR(64)`, `source_snapshot_sha256 CHAR(64)`, `source_config_version VARCHAR(64)`, `capacity_buffer_ratio DECIMAL(4,2)`, `version_number INT`, `supersedes_roadmap_id VARCHAR(36)` on `roadmaps` (optionally widen `target_career_id` to `VARCHAR(64)`).
- Add provenance/confidence columns on `skill_learning_profiles` and traceability columns (`source_requirement_skill_id`, `learning_outcome`, `effort_provenance`) on `roadmap_tasks`.
- **Do not** fabricate rows for the 10 `V46` skills unless SME-reviewed values are supplied and approved.
- **Gate:** Flyway `V48→V49` + `Hibernate ddl-auto=validate` pass on H2 and disposable MySQL `8.0.42`.

### Stage 7.2 — Phase 4 Integration & Engine v6.0
- Add additive `inputSnapshotSha256` (and `careerRequirementsSnapshotSha256`) to `TargetGapAnalysisDto`.
- Add `RoadmapProperties` (`skillpilot.roadmap.capacity-buffer-ratio = 0.85`).
- Refactor `RoadmapGenerationEngine` (`v6.0`) and `RoadmapService` to consume Phase 4 exclusively, emit meaningful stale reasons, preserve `COMPLETED` tasks on replan, add newly unmet gaps, and archive/version on regenerate.
- **Gate:** Zero `SkillGapService` references in `RoadmapService`; updated unit & H2/MySQL tests pass.

### Stage 7.3 — Learning Resources Hardening & AI Fixes (`V50`)
- Add `verification_method`, `last_http_status`, `last_checked_at`, `consecutive_failures` to `learning_resources` and create `resource_reports`.
- Implement SSRF-safe HTTP check (DNS pinning, IPv4/IPv6/mapped-IPv6 blocking, manual redirect validation, timeouts, `64 KB` cap).
- Decouple `FEEDBACK` from `OPENED`; add broken-link report endpoint.
- Fix `AiContextBuilder` (`skillId`-only lookup + `NULL` preservation) and tighten `AiResponseValidator` URL check.
- **Gate:** SSRF unit tests, resource tests, and AI grounding tests pass.

### Stage 7.4 — Frontend UX Alignment
- Preserve Phase 6.F blue/sky-blue design system.
- Update `RoadmapPage.tsx`: `round1` consistency, preset vs. range clarity + custom `2..60` input, regeneration modal parity, meaningful stale banner, task-to-requirement outcome display, provisional-effort badge, history drawer.
- Update `LearningResourcesModal.tsx`: honest verification badge, decoupled feedback, broken-link report modal, Evidence Integrity Boundary notice.
- **Gate:** `tsc --noEmit`, `npm run lint`, `npm test`, `npm run build` pass.

### Stage 7.5 — E2E Validation & Legacy Retirement Proposal
- Add `frontend/e2e/phase7-roadmap.spec.ts` on isolated `skillpilot_e2e`.
- Audit any remaining frontend callers of `TargetCareerController`'s legacy `/skill-gap` endpoints and propose retirement of `SkillGapService` / `SkillGapAnalysisEngine` v4.5.
- **Gate:** Full backend, frontend, and Playwright suites green.

---

## 3. Open Questions Requiring Owner Decision Before Stage 7.1
1. **10 `V46` skills metadata:** Should Phase 7 ship with those 10 skills explicitly marked `PROVISIONAL_FALLBACK` (no fabricated rows), or will you provide SME-reviewed profiles/resources to seed in `V49`/`V50`?
2. **`roadmaps.target_career_id` width:** Approve widening `VARCHAR(50)` → `VARCHAR(64)` in `V49` to match `careers.id`?
3. **TargetCareerController legacy endpoints:** Confirm whether `GET /api/user/target-career/skill-gap` and `GET /api/careers/{careerId}/skill-gap` can be deprecated once Phase 7 migrates `RoadmapService` and `AiContextBuilder`.
4. **Optional pause/resume:** Confirm whether explicit roadmap pause/resume is deferred to post-Phase 7 (recommended) or required now.
