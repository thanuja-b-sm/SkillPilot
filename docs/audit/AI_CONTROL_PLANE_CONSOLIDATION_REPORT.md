# SkillPilot — AI Control Plane Cleanup & Consolidation Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (live DB untouched at Flyway `V52`)  
**Status:** **Completed & Verified Offline**

---

## 1. Original Problems Identified

Pre-edit audit of the backend and `AiControlWorkspace.tsx` confirmed four root causes of contradictory state and duplicate configuration:

1. **Fake global master switch:** `POST /api/admin/ai/toggle` called `aiOrchestratorService.setAiEnabled(enabled)`, which called `aiProvider.setEnabled(enabled)` — it toggled **only `GeminiAiProvider`**, leaving OpenRouter and Ollama enabled and eligible.
2. **Duplicate Gemini configuration surfaces:** `AiControlWorkspace.tsx` rendered a second Gemini `Model Override & Configuration` input, Gemini `Quick Presets` (`gemini-3.8-flash`, `gemini-2.5-flash`, `gemini-2.5-pro`), a duplicate Gemini master switch, and a duplicate Gemini-only `Live Connection Probe` card alongside the Provider Registry.
3. **Live health probe on page load:** `AiOrchestratorService.getAdminAiStatus()` called `aiProvider.checkHealth()` on every `GET /api/admin/ai/status` request, which only probed Gemini and contradicted the multi-provider registry state.
4. **Conflated status concepts:** Configuration readiness, global AI state, connection-test result, and last actual response source were mixed together in one status panel.

---

## 2. Final Single Source of Truth

| Setting | Authoritative Source |
|---|---|
| Global LLM execution ON/OFF | `AiRuntimeConfigurationService.globalAiEnabled` (`AtomicBoolean`, runtime-only, default `true`) via `POST /api/admin/ai/toggle` |
| Provider enabled/disabled state | Provider Registry (`POST /api/admin/ai/providers/{providerId}/toggle`) |
| Provider model, base URL, API key, timeout | Provider Registry (`POST /api/admin/ai/providers/{providerId}/configure`) |
| Provider failover priority | `AiProviderChain.providerOrder` (`POST /api/admin/ai/providers/order`) |
| Gemini startup defaults | Existing environment variables (`GEMINI_*`), preserved untouched |
| Connection-test results | Explicit per-provider `POST /api/admin/ai/providers/{providerId}/test` (`Not Yet Tested` until run) |
| Last actual response source / model / error | Read-only from `AIGenerationLogRepository` |

---

## 3. Backend Changes

- **[AdminAiProvidersOverviewResponse.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/dto/ai/AdminAiProvidersOverviewResponse.java)** — Added `globalAiEnabled`, `globalStatus`, `lastSuccessfulProvider`, `lastSuccessfulModel`.
- **[AiTelemetryStatusResponse.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/dto/ai/AiTelemetryStatusResponse.java)** — Added `globalAiEnabled`, `fallbackActive`, `firstEligibleProvider`, `lastActualResponseSource`, `lastSuccessfulProvider`, `lastSuccessfulModel`.
- **[AiRuntimeConfigurationService.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/service/ai/AiRuntimeConfigurationService.java)** — Added thread-safe `globalAiEnabled` `AtomicBoolean` (`isGlobalAiEnabled()`, `setGlobalAiEnabled(boolean)`), clear `globalStatus` (`GLOBALLY_DISABLED`, `NO_PROVIDER_AVAILABLE`, `READY`), and `lastSuccessfulProvider`/`lastSuccessfulModel` lookup.
- **[AiOrchestratorService.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/service/ai/AiOrchestratorService.java)**
  - Enforced `isGlobalAiEnabled()` in `executeWithChain(...)`: when OFF, **no LLM provider is called** and deterministic fallback runs immediately.
  - Updated `setAiEnabled(boolean)` to control the **global** master switch instead of toggling Gemini's provider flag.
  - Updated `setAiModel(String)` to delegate to `runtimeConfigurationService.configureProvider("gemini", ...)` for backward API compatibility.
  - Removed live `aiProvider.checkHealth()` from `getAdminAiStatus()`.
  - Updated `testAdminAiConnection()` to short-circuit cleanly when global AI is OFF.
- **[AdminAiController.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/controller/AdminAiController.java)** — Updated `/api/admin/ai/toggle` response payload to include `globalAiEnabled` and clearer status message.

---

## 4. UI Restructuring ([AiControlWorkspace.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/features/admin/workspaces/AiControlWorkspace.tsx))

Consolidated into **5 clear, non-overlapping sections**:
- **Section A — Global AI Control:** Single global master ON/OFF switch, explanation, and execution state badge (`READY` / `NO LLM PROVIDER AVAILABLE` / `LLM EXECUTION DISABLED`).
- **Section B — Provider Registry & Failover Order:** Visual failover sequence (`1. OpenRouter -> 2. Google Gemini -> 3. Ollama -> Deterministic fallback`), plus provider cards with distinct `Enabled/Disabled`, `Eligible/Ineligible`, `Credentials`, `Model`, `Endpoint`, and `Last Test` (`Not Yet Tested` until explicitly run) fields.
- **Section C — Active Provider & Live Status (Read-Only):** Distinct display for Global AI State, First Eligible Provider, Last Response Source, Last Successful Provider / Model, Deterministic Fallback, and Last Provider Error.
- **Section D — Usage & Telemetry:** Total requests, successful LLM calls, deterministic fallbacks, and average latency.
- **Section E — Prompt Registry & Grounding Guardrails:** Preserved all 6 authoritative surfaces and architectural invariants.

Removed:
- Separate Gemini `Model Override & Configuration` panel and `Quick Presets`.
- Duplicate Gemini master switch.
- Duplicate Gemini `Live Connection Probe` card.
- Bundle size reduced from `37.89 kB` → **`30.90 kB`**.

---

## 5. Verification Results (Compared to Phase 9.3 Baseline)

| Suite | Phase 9.3 Baseline | After Consolidation | Result |
|---|---|---|---|
| Backend Maven tests | `337` run, `326` passed, `0` failed, `11` skipped | **`338` run, `327` passed, `0` failed, `0` errors, `11` skipped** (`BUILD SUCCESS`) | **+1 new test** |
| Frontend `npm run lint` | `exit 0` | `exit 0` | **PASS** |
| Frontend `npm test -- --run` | `56/56` | **`56/56` passed (8 suites)** | **PASS** |
| Frontend `npm run build` | `exit 0` | `exit 0` (`38.69s`) | **PASS** |
| `git diff --check` | `exit 0` | `exit 0` (`DIFF_CHECK_OK`) | **PASS** |

Tests updated/added:
- `AiProviderChainTest.globalAiMasterSwitchOffBlocksAllLlmCallsWithoutDisablingProviders` (new)
- `AiOrchestratorServiceTest.adminStatusNoKeyLengthLeak` (updated to assert `verify(aiProvider, never()).checkHealth()`, `apiKeyLength == 0`, and non-leaking `CONFIGURED` status)
- `AiRuntimeConfigurationServiceTest.overviewReturnsRuntimeOnlyWithoutLeakingKeys` (asserts `globalAiEnabled` and `globalStatus`)

---

## 6. Remaining Limitations & Boundaries

- Runtime configuration remains **`RUNTIME_ONLY`** (resets to environment defaults on backend restart).
- No live OpenRouter, Gemini, or Ollama calls were made during this consolidation.
- No DB migrations, commits, pushes, merges, or deployments occurred.
- `local-data/` and `.git/info/exclude` preserved untouched.
