# Phase 7 — Learning Roadmap Engine Architecture (Stage 7.0 Corrected)

**Date:** 2026-12-30  
**Status:** Corrected Proposed Architecture (Pending Owner Approval before Stage 7.1)  
**Baseline:** `55d6b9a` | Live Schema: `V48` (`MySQL 8.0.42`) → Proposed Additive `V49`–`V50`

---

## 1. Non-Negotiable Architectural Principles

1. **Single Authoritative Readiness & Gap Source:** Phase 4 (`Phase4GuidanceEvaluationService.getTargetGapSnapshot(userId)` / `phase4_guidance_evaluations`) is the **only** source of career readiness, skill requirements, essential/supporting classifications, and gap status. Never introduce a second readiness formula.
2. **Preserve `NULL` / Unassessed Proficiency:** Unassessed skills (`currentLevel == null`) remain `NULL` end-to-end (including `AiContextBuilder` fixes) and are never silently coerced to `0`.
3. **No Fabricated Reference Metadata:** Do **not** fabricate effort estimates, prerequisite edges, or learning resources merely to force `48/48` coverage. Missing `skill_learning_profiles` must explicitly carry `metadata_provenance` / `PROVISIONAL_FALLBACK` markers in planning output and confidence disclosures.
4. **Exact Evaluation Lineage & Meaningful Stale Detection:** Persist `source_evaluation_id VARCHAR(64)` (matching `phase4_guidance_evaluations.id`), `source_snapshot_sha256 CHAR(64)`, and `source_config_version VARCHAR(64)`. Distinguish meaningful stale reasons (`TARGET_CHANGED`, `EVIDENCE_CHANGED`, `REQUIREMENTS_CHANGED`, `CONFIG_CHANGED`, `PREFERENCES_CHANGED`, `NO_EVALUATION_YET`) from merely running a new evaluation with identical inputs (`input_snapshot_sha256` unchanged).
5. **Evidence-Integrity Boundary:** Opening, saving, giving feedback, reporting a broken link, or completing a roadmap task **never** mutates Phase 3 skill evidence or Phase 4 scores.
6. **Deterministic Planning vs. Optional AI Explanation:** All scheduling, ordering, capacity buffering, and resource ranking remain 100% deterministic. AI explains only DB-grounded tasks and curated catalog resources; it never alters plans, scores, or URLs.

---

## 2. Target Architecture Diagram

```mermaid
flowchart TD
    subgraph Phase3["Phase 3 — Authoritative Student Evidence"]
        P3S["Phase3StudentProfileQueryService\ngetEvidenceSnapshot(userId)"]
    end

    subgraph Phase4["Phase 4 — Authoritative Suitability & Readiness"]
        P4E["phase4_guidance_evaluations\n(id VARCHAR(64), input_snapshot_sha256 CHAR(64))"]
        P4S["Phase4GuidanceEvaluationService\ngetTargetGapSnapshot(userId)"]
        P4S --> P4E
        P4S --> P3S
    end

    subgraph Phase7["Phase 7 — Learning Roadmap Engine"]
        RS["RoadmapService\n(lineage, stale reasons, replan vs regenerate)"]
        RGE["RoadmapGenerationEngine v6.0\n(DAG cycle check, configurable buffer,\nprovenance tracking, task->req traceability)"]
        SLP["skill_learning_profiles\n(38 curated + explicit provisional flag for 10 V46)"]
        SPR["skill_prerequisites\n(23 verified active acyclic edges)"]
        RM["roadmaps / phases / milestones / tasks / activity"]
        RS --> P4S
        RS --> RGE
        RGE --> SLP
        RGE --> SPR
        RS --> RM
    end

    subgraph Resources["Learning Resources Subsystem"]
        LRS["LearningResourceService\n(honest verification state, SSRF guard,\ndecoupled feedback, broken-link reports)"]
        LRR["LearningResourceResolver\n(deterministic ranking)"]
        LR["learning_resources\n(+ verification_method, last_http_status)"]
        RR["resource_reports"]
        LRS --> LRR
        LRS --> LR
        LRS --> RR
    end

    subgraph AI["Optional Grounded AI Explanation"]
        ACB["AiContextBuilder\n(fixed skillId-only + NULL-safe)"]
        ARV["AiResponseValidator\n(strict allowedUrls check)"]
        ACB --> LRS
        ACB --> P4S
        ARV --> ACB
    end
```

---

## 3. Corrected Additive Database Schema (Proposed `V49` & `V50`)

### `V49__roadmap_phase4_lineage_and_versioning.sql`
Uses **verified live MySQL `8.0.42` types**:
- `roadmaps`:
  - `source_evaluation_id VARCHAR(64) NULL` — **exact match** to `phase4_guidance_evaluations.id VARCHAR(64)` (`FOREIGN KEY ... ON DELETE SET NULL`)
  - `source_snapshot_sha256 CHAR(64) NULL` — exact match to `phase4_guidance_evaluations.input_snapshot_sha256`
  - `source_config_version VARCHAR(64) NULL`
  - `capacity_buffer_ratio DECIMAL(4,2) NOT NULL DEFAULT 0.85`
  - `version_number INT NOT NULL DEFAULT 1`
  - `supersedes_roadmap_id VARCHAR(36) NULL` — links regeneration chain (`FOREIGN KEY ... REFERENCES roadmaps(id) ON DELETE SET NULL`)
  - `INDEX idx_roadmaps_eval (source_evaluation_id)`
- Optional non-breaking alignment: widen `roadmaps.target_career_id` from `VARCHAR(50)` to `VARCHAR(64)` to match `careers.id` (`VARCHAR(64)`).
- `skill_learning_profiles` provenance (additive nullable/defaulted columns):
  - `provenance VARCHAR(32) NOT NULL DEFAULT 'CURATED_V17'` (`CURATED_V17`, `SME_REVIEWED`, `PROVISIONAL_DEFAULT`)
  - `confidence VARCHAR(20) NOT NULL DEFAULT 'MEDIUM'` (`HIGH`, `MEDIUM`, `LOW`, `PROVISIONAL`)
  - **No fabricated rows** inserted for the 10 `V46` skills unless explicitly SME-reviewed and owner-approved.
- `roadmap_tasks` traceability (additive nullable columns):
  - `source_requirement_skill_id VARCHAR(64) NULL` — matches `skills.id VARCHAR(64)`
  - `learning_outcome VARCHAR(500) NULL` — concise, deterministic outcome statement tied to the career requirement
  - `effort_provenance VARCHAR(32) NULL` — `CURATED_PROFILE` vs `PROVISIONAL_FALLBACK`

### `V50__learning_resource_verification_and_reports.sql`
- `learning_resources`:
  - `verification_method VARCHAR(30) NOT NULL DEFAULT 'NOT_HTTP_CHECKED'` — explicit state model (see Section 5)
  - `last_http_status INT NULL`
  - `last_checked_at TIMESTAMP NULL` (separate from `last_verified_at` so syntax checks never masquerade as HTTP verification)
  - `consecutive_failures INT NOT NULL DEFAULT 0`
- `resource_reports` table:
  - `id VARCHAR(36) PRIMARY KEY`, `resource_id VARCHAR(36) NOT NULL`, `user_id VARCHAR(36) NOT NULL`, `task_id VARCHAR(36) NULL`, `reason VARCHAR(32) NOT NULL` (`BROKEN_LINK`, `OUTDATED`, `PAYWALL_CHANGED`, `WRONG_TOPIC`), `note VARCHAR(500) NULL`, `status VARCHAR(20) NOT NULL DEFAULT 'OPEN'`, `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP`.
- Decouple feedback (`HELPFUL` / `NOT_HELPFUL`) from `OPENED` via explicit `interaction_type = 'FEEDBACK'`.

---

## 4. Meaningful Stale Detection & Replan vs. Regeneration

### Meaningful Stale Reasons (not raw evaluation ID inequality)
A new Phase 4 evaluation ID alone **must not** trigger a stale banner if `input_snapshot_sha256` is identical. Compare:
1. `TARGET_CHANGED` — `user_target_careers.career_id != roadmap.target_career_id`.
2. `PREFERENCES_CHANGED` — user's `durationMonths` or `weeklyHours` changed.
3. `NO_EVALUATION_YET` — no current Phase 4 evaluation exists for the target career.
4. `INPUTS_CHANGED` (refined when diffing stored lineage):
   - `EVIDENCE_CHANGED` — Phase 3 student evidence hash changed.
   - `REQUIREMENTS_CHANGED` — `career_requirements_snapshot_sha256` changed.
   - `CONFIG_CHANGED` — `config_version` changed.
5. `LEGACY_LINEAGE_MISSING` — existing `v5.0` roadmap has `source_evaluation_id IS NULL` (informational prompt, not error).

### Adaptive Replan vs. Full Regeneration
- **Adaptive Replan (`POST /api/user/roadmap/replan`):** Same target career only. Preserves **all** `COMPLETED` tasks and user notes, marks closed gaps `OBSOLETE`, schedules newly unmet requirements into remaining capacity (or deferred list), and updates `source_evaluation_id` / `source_snapshot_sha256` / `source_config_version`.
- **Full Regeneration (`POST /api/user/roadmap/generate`):** Archives prior active roadmap (`status = ARCHIVED`), increments `version_number`, sets `supersedes_roadmap_id`, and builds a fresh plan. Historical roadmaps remain readable via `GET /api/user/roadmap/history`.

---

## 5. Resource Verification State Model & SSRF Security Requirements

### Recommended Verification States
| State (`verification_method`) | Meaning | UI Badge |
|---|---|---|
| `NOT_HTTP_CHECKED` | Seeded or syntax-checked only (`normalizeUrl`) | `"Curated · Link not checked"` (neutral) |
| `HTTP_VERIFIED` | Live `HEAD`/`GET` returned `2xx`/`3xx` within policy | `"Link verified <date>"` (green shield) |
| `HTTP_FAILED` | Timeout, DNS failure, `4xx`/`5xx` recorded | `"Link check failed"` (amber/rose warning) |
| `MANUAL_REVIEW` | Admin manually confirmed live destination | `"Manually verified <date>"` (blue shield) |

### Mandatory SSRF Protection Requirements (for future HTTP check implementation)
1. **Scheme allowlist:** Strictly `http` and `https` only; reject `file`, `ftp`, `gopher`, `data`, `javascript`.
2. **DNS resolution & IP validation before connect:** Resolve hostname explicitly and reject loopback (`127.0.0.0/8`, `::1`), private (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`, `fc00::/7`), link-local / cloud metadata (`169.254.0.0/16`, `fe80::/10`), multicast, unspecified (`0.0.0.0`, `::`), and IPv4-mapped IPv6 addresses (`::ffff:127.0.0.1`).
3. **DNS rebinding defense:** Pin the HTTP client connection to the exact validated resolved IP address (with original `Host` header / SNI) rather than re-resolving on connect.
4. **Redirect validation:** Disable automatic redirects; follow manually up to max `3` hops, re-running full scheme + DNS + IP validation on every `Location` target.
5. **Timeouts & response-size limits:** Connect timeout `<= 3s`, read timeout `<= 5s`, max body read `<= 64 KB` (prefer `HEAD`, fallback to ranged `GET`), never persist response bodies.
6. **Execution isolation:** Explicit admin trigger or scheduled background job only — never synchronously on student page loads.

### AI Grounding Tightening
- Fix `AiContextBuilder.buildResourceGuidanceContext` to also populate `availableResources` when called with `skillId` alone (without `taskId`).
- Review `AiResponseValidator.java:66` so the `"skillpilot"` substring bypass cannot allow arbitrary attacker/hallucinated domains containing the word `skillpilot`.
