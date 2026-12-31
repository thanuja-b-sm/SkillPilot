# SkillPilot — Phase 9.4.3 Native Ollama Integration, Real AI Demonstration & Context Audit

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (live DB untouched at Flyway `V52`)  
**Status:** **Native Ollama `/api/chat` Implemented & Verified (Live `/api/chat` GPU Probe Passed; Full Student UI Click Pending Backend Restart)**

---

## 1. End-to-End Context Flow Diagram

```mermaid
flowchart LR
    UI["Student UI (RoadmapPage)"] --> CTRL["AiController (/api/ai/explain/roadmap)"]
    CTRL --> ORCH["AiOrchestratorService"]
    ORCH --> CTX["AiContextBuilder.buildRoadmapExplanationContext(userId)"]
    CTX --> SVC["RoadmapService.getRoadmapForUser(userId)"]
    ORCH --> PRM["PromptTemplateRegistry (roadmap-explanation-v1)"]
    ORCH --> CH["AiProviderChain (1. OLLAMA -> 2. OPENROUTER -> 3. GEMINI)"]
    CH --> OL["OpenAiCompatibleAiProvider (local=true -> POST /api/chat)"]
    OL --> VAL["AiResponseValidator (JSON schema, URL & guarantee guardrails)"]
    VAL --> MODAL["AiExplanationModal (source=OLLAMA, model=qwen3:4b)"]
    VAL -. fail/empty/invalid .-> FB["FallbackExplanationService (DETERMINISTIC_FALLBACK, model=null)"]
```

---

## 2. Field-Level Context Inventory (`RoadmapExplanationContext`)

| Field | Source | Notes / Privacy |
|---|---|---|
| `targetCareerTitle` | `CareerRoadmapResponse.careerTitle` | Authoritative career title |
| `currentFocusTaskTitle` | First `IN_PROGRESS` / `READY` / `NOT_STARTED` task | Authoritative task title |
| `nextBestAction` | Derived string (`"Execute task: ..."`) | Deterministic guidance hint |
| `milestoneTitle`, `milestoneOrder` | `RoadmapMilestoneResponse` / `taskOrder` | Authoritative sequence |
| `taskDependencies` | Currently `List.of()` | Not populated yet (minor gap noted) |
| `taskState` | `task.status` | Authoritative status |
| `availableCapacityHours` | `roadmap.weeklyHours` | **Fixed:** preserves `null` (was coerced to `8`) |
| `baselineReadiness` | `roadmap.overallReadiness` | **Fixed:** preserves `null` (was coerced to `0`) |
| `estimatedHours` | `task.estimatedHours` | Task effort estimate |
| `startingLevel`, `desiredLevel` | Phase 8 Roadmap v7.0 fields | Read-only; preserves `UNASSESSED` |
| `feasibilityStatus`, `estimatedRequiredHours` | Phase 8 Roadmap v7.0 fields | Read-only authoritative feasibility |
| `preferenceSignals`, `planningRationale` | Phase 8 Roadmap v7.0 fields | Read-only deterministic rationale |
| `personalInstructions` | Student free text | Explicitly delimited as **untrusted** text in prompt |

### Privacy & Integrity Audit Findings
- **PASS:** No passwords, API keys, emails, JWTs, or unnecessary internal DB IDs enter `RoadmapExplanationContext`.
- **PASS:** Context is built strictly server-side from the authenticated `userId` (`RoadmapService`). Frontend cannot override scores or roadmap fields.
- **PASS:** `GLOBAL_SYSTEM_INSTRUCTION` enforces read-only behavior, forbids recalculation, forbids inventing facts, and forbids employment guarantees.
- **PASS:** `AiResponseValidator` enforces valid JSON schema, blocks unverified URLs, and rejects guarantee language.
- **Defect found & fixed:** `AiContextBuilder.buildRoadmapExplanationContext(...)` previously coerced `null` `overallReadiness` to `0` and `null` `weeklyHours` to `8`. Changed to preserve `null` cleanly.
- **Minor non-blocking gap noted:** `taskDependencies` in `RoadmapExplanationContext` is currently passed as an empty list (`List.of()`).

---

## 3. Native Ollama Implementation

Updated **[OpenAiCompatibleAiProvider.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/service/ai/provider/OpenAiCompatibleAiProvider.java)** (for **`local = true` Ollama only**):
- Resolves `http://localhost:11434/v1` → **`POST http://localhost:11434/api/chat`**.
- Request payload:
  - `model`: configured model (`qwen3:4b`)
  - `messages`: `[system, user]`
  - `stream: false`
  - **`think: false`** (eliminates the Qwen3 reasoning loop that exhausted `2,048` tokens on `/v1/chat/completions`)
  - **`format: "json"`** (omitted only for `HEALTH_CHECK` probes)
  - `options`: `{ temperature, num_predict: maxOutputTokens, num_ctx: contextWindowTokens }`
- Native response parser reads `message.content`, `done_reason`, and `model`, returning a clear truncation error when `done_reason == "length"` and content is empty.
- **OpenRouter and Google Gemini are completely untouched** on their existing endpoints/SDK.

---

## 4. Live Evidence vs Offline Verification

| Test / Check | Type | Result |
|---|---|---|
| Live `POST http://localhost:11434/api/chat` (`qwen3:4b`, `think: false`, `format: json`, `num_ctx: 8192`) | **Live GPU** | **PASS** — `size_vram: 3.60 GiB` (100% RTX 3050 GPU), **`49.2 tok/s`**, **`11,432 ms` cold (`4,288 ms` eval)**, `done_reason: stop`, valid structured JSON (`211` tokens) |
| Backend AI, context & validator tests (7 classes) | **Offline** | **`47/47` passed (`BUILD SUCCESS`, `10.2s`)** |
| Frontend `npm run lint`, `npm test -- --run`, `npm run build` | **Offline** | **`lint` exit 0, `56/56` tests passed, `build` exit 0 (`16.50s`)** |
| `git diff --check` | **Hygiene** | **PASS (`DIFF_CHECK_OK`)** |
| Failure cases (unavailable, timeout, empty, malformed JSON, invalid schema, truncation) | **Offline** | **PASS** (`OpenAiCompatibleAiProviderTest`, `AiResponseValidatorTest`, `AiProviderChainTest`) |
| Full authenticated student UI Focus Task click through restarted backend | **Pending** | **Restart backend on port `8080`** to load native `/api/chat` and verify `OLLAMA` / `qwen3:4b` badge in UI |

---

## 6. Phase 9.4.4 Live Restart & Demonstration Status

- **Backend restarted cleanly:** `PID 13796` on port `8080` (`Started SkillPilotApplication in 16.432 seconds`, loading native Ollama `/api/chat` adapter, `think: false`, `format: "json"`, `num_ctx: 8192`, `num_predict: 2048`, `timeoutMs: 120000`, and `null`-safe fallback attribution).
- **`taskDependencies` audit:** Confirmed `RoadmapTaskResponse` has no task-dependency or prerequisite field; preserving `List.of()` is accurate and avoids inventing dependencies.
- **Browser subagent check:** Could not attach to Chrome (`DevToolsActivePort` missing / remote debugging disabled). No credentials were invented and no fake student data was created.
- **Final 1-click user verification:** Sign into `http://localhost:3000` with a real student account, open **Roadmap**, click **Explain** on the current Focus Task, and verify `OLLAMA`, `qwen3:4b`, `CONNECTED`, and latency (~4–12s).
- **Backup providers:** OpenRouter (awaiting manual API key) and Google Gemini remain unverified in this phase.

- Runtime provider config remains `RUNTIME_ONLY` (resets to `application.yml` defaults on restart).
- `taskDependencies` is not yet populated in `RoadmapExplanationContext` (minor context enrichment opportunity).
- No OpenRouter/Gemini calls, no RAG/vector DB/LangChain, no DB migrations, no commits, and no pushes were performed.
- `D:\AI\Ollama\models`, `local-data/`, and `.git/info/exclude` preserved untouched.
