# Phase 7 — Learning Roadmap Engine Validation Strategy (Stage 7.0 Revised)

**Date:** 2026-12-30  
**Scope:** Unit, Integration (H2 + MySQL 8.0.42), Security (SSRF), AI Grounding, and Playwright E2E

---

## 1. Core Invariants

| ID | Invariant | Verification |
|---|---|---|
| I-1 | **Single Source of Truth:** `RoadmapService` reads and generates strictly from Phase 4 `TargetGapAnalysisDto` / `phase4_guidance_evaluations`. Zero calls to `SkillGapService` or `SkillGapAnalysisEngine` v4.5. | Unit + grep check |
| I-2 | **Null Preservation:** Unassessed skills (`currentLevel == null`) remain `NULL` in `RoadmapService`, `RoadmapGenerationEngine`, and `AiContextBuilder` (no coercion to `0`). | Unit + API |
| I-3 | **No Silent Fabrication:** Skills missing `skill_learning_profiles` (currently the 10 `V46` skills) explicitly carry `effort_provenance = 'PROVISIONAL_FALLBACK'`. | Unit + DB check |
| I-4 | **Exact FK Type Compatibility:** `roadmaps.source_evaluation_id VARCHAR(64)` matches `phase4_guidance_evaluations.id VARCHAR(64)` in both H2 and MySQL `8.0.42`. | Flyway + Hibernate validate |
| I-5 | **Capacity & Rounding:** Every week respects `<= round1(weeklyHours * capacityBufferRatio)` (+ `0.05` tolerance); frontend preview matches backend to `0.1h`. | Unit (FE + BE) |
| I-6 | **DAG Acyclicity & Ordering:** Zero tasks scheduled before unmet prerequisites; synthetic cycles terminate safely with structured warning. | Unit |
| I-7 | **Meaningful Stale Detection:** Re-running Phase 4 with identical `input_snapshot_sha256` does **not** falsely flag the roadmap as `STALE`; real changes report specific stale reasons (`EVIDENCE_CHANGED`, `REQUIREMENTS_CHANGED`, `CONFIG_CHANGED`, `TARGET_CHANGED`, `PREFERENCES_CHANGED`). | Integration |
| I-8 | **Replan vs. Regenerate Safety:** Replan preserves all `COMPLETED` tasks and notes while obsoleting closed gaps and adding new unmet gaps. Regenerate archives prior version and increments `version_number`. | Integration |
| I-9 | **Evidence-Integrity Boundary:** Opening, saving, giving feedback, reporting, or completing roadmap tasks never alters Phase 3 evidence or Phase 4 scores. | Integration + E2E |
| I-10 | **Resource Trust & SSRF Safety:** `NOT_HTTP_CHECKED` never shows HTTP-verified badge. SSRF guard rejects loopback, RFC1918, link-local, metadata, multicast, IPv6-mapped IPv4, non-HTTP(S) schemes, DNS rebinding, and unsafe redirects. | Unit + Mock server |
| I-11 | **AI Grounding:** `AiContextBuilder` populates resources for both `taskId` and `skillId`-only lookups; `AiResponseValidator` rejects any URL not in `allowedUrls` (no `"skillpilot"` substring bypass). | Unit |

---

## 2. Test Layers

### 2.1 Backend Unit & H2 Tests (`mvnw.cmd -B test`)
- `RoadmapGenerationEngineTest`: `TargetGapAnalysisDto` mapping, `NULL` unassessed handling, `PROVISIONAL_FALLBACK` provenance on missing profiles, configurable `capacityBufferRatio` (`0.70`, `0.85`, `1.00`), task-to-requirement traceability (`sourceRequirementSkillId`, `learningOutcome`), DAG cycle handling.
- `RoadmapServiceTest`: `sourceEvaluationId` (`VARCHAR(64)` UUID/long ID) + `sourceSnapshotSha256` persistence, meaningful stale reason classification, identical-hash non-stale invariant, replan completeness (preserves `COMPLETED`), regenerate archiving/versioning, early-completion pull-forward.
- `LearningResourceServiceTest`: SSRF blocking (`127.0.0.1`, `::1`, `::ffff:127.0.0.1`, `10.0.0.1`, `172.16.0.1`, `192.168.1.1`, `169.254.169.254`, `file://`, redirect to `127.0.0.1`), `HEAD`/`GET` 64 KB cap & timeouts, `consecutive_failures`, decoupled `FEEDBACK` (no `OPENED` row created), `resource_reports` validation.
- `AiContextBuilder` & `AiResponseValidator` tests: `skillId`-only context populates curated resources; `NULL` proficiency is not coerced to `0`; `https://evil-skillpilot.example.com` is rejected.

### 2.2 Disposable MySQL `8.0.42` Upgrade Verification
- Clone `skillpilot` (`V48`) to a disposable schema; apply `V49` and `V50`.
- Verify `Hibernate ddl-auto=validate`, FK constraint `roadmaps.source_evaluation_id → phase4_guidance_evaluations.id`, existing `2` roadmaps & `66` tasks preserved intact, and zero modification to live `skillpilot` until owner approves migration with a fresh `pre_v49` backup.

### 2.3 Frontend Checks
- `tsc --noEmit`, `npm run lint`, `npm test`, `npm run build`.
- Verify `round1` capacity preview parity, fixed hours (`4, 8, 15, 25`) vs. ranges + custom `2..60` input, honest resource trust badges, broken-link report form, and Evidence Integrity Boundary footer.

### 2.4 Playwright E2E (`frontend/e2e/phase7-roadmap.spec.ts` on `skillpilot_e2e`)
1. Profile → Phase 3 assessment → Phase 4 evaluation → Target career.
2. Configure Roadmap (`6` mo, `8` hrs/wk) → verify capacity preview → generate plan.
3. Verify Phase 4 lineage, phased milestones, task traceability/learning outcome, and `PROVISIONAL_FALLBACK` badge where applicable.
4. Open Learning Resources modal → verify honest badge → Save → thumbs Helpful → report broken link → confirm task status & Phase 3 evidence untouched.
5. Complete a task → reload → confirm persisted.
6. Update Phase 3 evidence → re-run Phase 4 evaluation → verify meaningful stale reason → Adaptive Replan → verify `COMPLETED` task preserved and closed gap marked `GAP CLOSED` / `OBSOLETE`.
7. Regenerate Roadmap → verify prior version appears in History.
