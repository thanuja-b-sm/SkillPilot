# SkillPilot — Phase 9.4 Local-First AI Configuration, Performance & Power Management Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (live DB untouched at Flyway `V52`)  
**Status:** **Implemented & Verified Offline (Ready for Backend Restart & Live UI Check)**

---

## 1. Local Environment & `qwen3:4b` Audit

- **Installed model:** `qwen3:4b` (`4,022,468,096` params, `2.49 GB`), native `qwen3.context_length: 262,144`.
- **`gemma4:cloud`:** Strictly ignored and never configured.
- **Direct live probes (`http://localhost:11434/v1/chat/completions`):**
  - `max_tokens: 16` → empty `message.content` (`reasoning` consumed all 16 tokens).
  - `max_tokens: 256` → **`{"title":"Test","summary":"Hello from Qwen3."}`**.
  - `options.num_ctx: 8192` → exceeded a 30s shell timeout during cold KV-cache load/reasoning (confirming the need for the `120s` local request timeout).
- **Existing idle shutdown logic:** None existed prior to this change; added cleanly inside `AiRuntimeConfigurationService` (`RUNTIME_ONLY`, zero new DB tables).

---

## 2. Final Token Budgets, Context Window & Request Timeouts

| Setting | Ollama (Local) | OpenRouter (Cloud) | Google Gemini (Cloud) |
|---|---|---|---|
| **Priority** | **1** | **2** | **3** |
| **Connection probe** | `256` tokens / `25s` max | `256` tokens / `8s` max | Existing SDK probe |
| **Generation budget (`maxOutputTokens`)** | **`2048` tokens** (configurable `256–3072`) | `1500` tokens (independent) | `1500` tokens (independent) |
| **Context window (`num_ctx`)** | **`8192` tokens** (configurable `1024–32768`, local only) | Provider default (never sent `num_ctx`) | Provider default |
| **Request timeout (`timeoutMs`)** | **`120s` (`120000 ms`)** | **`30s` (`30000 ms`)** | **`30s` (`30000 ms`)** |
| **Default enabled** | `true` (`qwen3:4b`, no key) | `false` (`google/gemma-4-26b-a4b-it:free`, manual key) | Env-driven (`GEMINI_*`) |

- Raised `AdminAiProviderConfigRequest.timeoutMs` validation ceiling from `60000 ms` → `180000 ms` and added `maxOutputTokens` (`256–3072`) and `contextWindowTokens` (`1024–32768`).
- Added clear truncation error in `OpenAiCompatibleAiProvider.parseSuccessResponse(...)` when `finish_reason == "length"` leaves `message.content` empty.

---

## 3. AI Automatic Idle Shutdown (Hours & Minutes)

Implemented inside **[AiRuntimeConfigurationService.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/service/ai/AiRuntimeConfigurationService.java)** (`POST /api/admin/ai/idle-shutdown`, `@PreAuthorize("hasRole('ADMIN')")`):
- Single daemon `ScheduledExecutorService` (`ai-idle-shutdown`), cleanly terminated in `@PreDestroy`.
- Default: **OFF** (`idleShutdownEnabled = false`, duration `1 hour`). Configurable **`1 minute – 24 hours`** via **hours (`0–24`)** and **minutes (`0–59`)**.
- **Active request protection:** `AiOrchestratorService.executeWithChain(...)` calls `onRequestStart()` / `onRequestEnd()` in `try/finally`. Timer is cancelled while any request is in flight and restarted only when `inFlightRequests == 0`.
- **Stale timer protection:** Monotonic `timerGeneration` ensures a cancelled earlier timer can never shut down AI after new activity.
- **Scoped impact:** Disables **only** the global AI master switch and records `globalDisabledReason` (e.g., `"Automatically disabled after 2 hours and 30 minutes of inactivity."`). Never disables individual providers, erases credentials, or changes priority order. Manual re-enabling clears the reason.

---

## 4. UI Changes ([AiControlWorkspace.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/features/admin/workspaces/AiControlWorkspace.tsx))

- **Section A — Global AI Control:** Added **AI Automatic Idle Shutdown** (Enable toggle, Hours, Minutes, Save Timer, live summary such as `AI automatically disables after 2 hours and 30 minutes of inactivity.`, and `globalDisabledReason` display when auto-disabled).
- **Section B — Provider Cards:** Added concise `Budget` (`tok`) and `Timeout` (`s`) line.
- **Configure Provider Modal:** Separated **Generation Budget (tokens)**, **Request Timeout (seconds)**, and **Context Window (tokens, local Ollama only)** with clear helper text distinguishing all three from Idle Auto-Shutdown.

---

## 5. Verification Results

| Suite | Result |
|---|---|
| Targeted AI backend tests (5 classes, incl. 4 new tests) | **`35/35` passed (`BUILD SUCCESS`, `03:13 min`)** |
| Frontend `npm run lint` | **Passed (exit 0)** |
| Frontend `npm test -- --run` | **`56/56` passed (8 suites, exit 0)** |
| Frontend `npm run build` | **Passed (`50.58s`, exit 0)** |
| `git diff --check` | **Passed (`DIFF_CHECK_OK`)** |
| Live Ollama `GET /api/tags` & `max_tokens: 256` JSON probe | **PASS** |
| Live Ollama `num_ctx: 8192` 30s shell probe | Timed out at 30s (cold reload / KV cache); `120s` backend timeout covers this |

New tests added:
- `AiRuntimeConfigurationServiceTest.localProviderTokenBudgetAndContextWindowValidation`
- `AiRuntimeConfigurationServiceTest.idleShutdownDisablesGlobalOnlyAndPreservesProviders`
- `AiRuntimeConfigurationServiceTest.idleTimerSchedulesAndResetsCleanly`
- `OpenAiCompatibleAiProviderTest.truncationWithEmptyContentReturnsClearDiagnostic`

---

## 6. Known Limitations & Next Step

- **Restart the SkillPilot backend** on port `8080` so it loads the consolidated AI Control Plane, local-first defaults (`ollama,openrouter,gemini`), `2048`-token Ollama budget, `120s` local timeout, `num_ctx: 8192`, and idle auto-shutdown endpoint.
- Runtime settings remain **`RUNTIME_ONLY`** (reset to `application.yml`/env defaults on restart).
- Full live `qwen3:4b` student-workflow walkthrough (Career, Skill Gap, Roadmap, Assistant) and optional OpenRouter/Gemini failover verification remain ready to execute after restarting the backend.
- No DB migrations, commits, pushes, merges, or deployments occurred; `local-data/` and `D:\AI\Ollama\models` preserved untouched.
