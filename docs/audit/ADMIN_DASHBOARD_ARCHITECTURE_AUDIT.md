# SkillPilot — Admin Dashboard Architecture Audit

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `86a4758` (live DB `skillpilot`, MySQL `8.0.42`, Flyway `V52`)  
**Status:** **Completed** *(uncommitted)*

---

## 1. Complete Admin Workspace Inventory (16 Workspaces, 14 Backend Controllers)

| Group | Workspace Key | Frontend File | Primary Backend Controller |
|---|---|---|---|
| **Catalog** | `careers` | `CareerWorkspace.tsx` | `AdminMasterDataController` |
| **Catalog** | `skills` | `SkillWorkspace.tsx` | `AdminMasterDataController` |
| **Catalog** | `assessment` | `AssessmentWorkspace.tsx` | `AdminMasterDataController` |
| **Catalog** | `evidence` | `AdminEvidenceQueueWorkspace.tsx` | `AdminPhase3Controller` |
| **Catalog** | `resources` | `LearningResourcesWorkspace.tsx` | `AdminLearningResourceController` |
| **Data** | `ingestion` | `DataIngestionCenterWorkspace.tsx` (+ `SkillCurationPanel.tsx`) | `AdminIngestionController`, `AdminExternalMappingController` |
| **Data** | `integrity` | `DatasetIntegrityWorkspace.tsx` | `AdminIntegrityController` |
| **Operations** | `overview` | `AdminOverviewWorkspace.tsx` | `AdminOperationsController` |
| **Operations** | `users` | `UserDirectoryWorkspace.tsx` | `AdminUserController` |
| **Operations** | `support` | `SupportQueueWorkspace.tsx` | `AdminOperationsController` / `SupportTicketController` |
| **Operations** | `operations` | `SystemOperationsWorkspace.tsx` | `AdminOperationsController` |
| **Operations** | `audit` | `AdminAuditWorkspace.tsx` | `AdminOperationsController` |
| **Intelligence** | `analytics` | `ProductAnalyticsWorkspace.tsx` | `AdminAnalyticsController` |
| **Intelligence** | `matching` | `MatchingConfigWorkspace.tsx` | `AdminMatchingConfigController` |
| **Intelligence** | `guidance-config` | `AdminGuidanceConfigWorkspace.tsx` | `AdminGuidanceConfigController` / `Phase4GuidanceEvaluationService` |
| **Intelligence** | `ai` | `AiControlWorkspace.tsx` | `AdminAiController` |

---

## 2. Feature Classification Matrix & Key Findings

| Workspace | Original Classification | Root Problem Found | Repair Status |
|---|---|---|---|
| `overview` (`AdminOverviewWorkspace.tsx`) | **OUTDATED / MISLEADING** | Displayed hardcoded `config-v5.0`, `Deterministic Algorithm v5.0`, `ALGORITHM_V5`, `Adaptive Roadmap v5.0`, linked to legacy `matching`, and fell back to `PASS (100/100)` when `integrityReport` was missing | **FIXED** — Updated to Phase 4 (`suitability-v1 / readiness-v1`), `Adaptive Roadmap v7.0`, links to `guidance-config`, and uses honest `UNAVAILABLE` fallback |
| `matching` (`MatchingConfigWorkspace.tsx`) | **OUTDATED / DUPLICATED** | Presented retired V5 matching weights as active alongside Phase 4 Guidance Config | **FIXED** — Added prominent `Legacy V5 Configuration — Historical Compatibility Only` banner + renamed nav label |
| `guidance-config` (`AdminGuidanceConfigWorkspace.tsx`) | **CURRENT** (unclear nav label) | Labeled `Guidance Config (V2)` instead of clearly identifying active Phase 4 | **FIXED** — Renamed nav label to `Guidance Config (Phase 4)` with clear authoritative description |
| `assessment` (`AssessmentWorkspace.tsx`) | **OUTDATED** (copy) | Stated work-orientation mappings drive V5 orientation fit | **FIXED** — Clarified legacy diagnostic role vs active Phase 3 progressive assessment & evidence |
| `users` (`UserDirectoryWorkspace.tsx`) | **DISCONNECTED** (serialization) | Jackson stripped `"is"` prefix from `boolean isActive`/`isVerified` (`"active"` vs `"isActive"`) + stale backend process + temporary `DEMO` badge | **FIXED** — `@JsonProperty` on summary/detail/request DTOs, idempotent `setUserActive`, `DEMO` badge removed, backend restarted |
| `ingestion` (`DataIngestionCenterWorkspace.tsx`) | **NEEDS_REDESIGN** (explanation) | Mappings & Aliases lacked workflow diagrams and effect timing explanation | **FIXED** — Added code-backed 3-step resolution workflows, effect timing, and upsert notes |
| `ai` (`AiControlWorkspace.tsx`) | **CURRENT** | Consolidated in prior phase (`globalAiEnabled`, local-first Ollama `qwen3:4b`, `num_ctx: 8192`, `num_predict: 3072`, `120s` timeout, idle shutdown) | **VERIFIED** — Nav renamed to `AI Control Plane` |
| `careers`, `skills`, `evidence`, `resources`, `integrity`, `support`, `operations`, `audit`, `analytics` | **CURRENT** | Integrated with authoritative services; known catalogue gap: `database-architect` & `database-administrator` have `0` rows in `career_skill_requirements` | **VERIFIED** (no fake requirements invented) |

---

## 3. Known Data / Catalogue Limitations (Preserved Honestly)

- `database-architect` and `database-administrator` currently have **`0` rows** in `career_skill_requirements` (`frontend-developer` and `software-engineer` each have `8`). This explains why `nuwan.db@example.test` has `0` seeded evidence rows and `2` roadmap tasks.
- Sri Lanka DCS data source remains deferred (O*NET 31.1 and BLS U.S. reference are active).
- Legacy V5 backend APIs (`AdminMatchingConfigController`) are preserved for historical compatibility rather than deleted.
