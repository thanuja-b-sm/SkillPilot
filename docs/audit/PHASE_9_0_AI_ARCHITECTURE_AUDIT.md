# SkillPilot — Phase 9.0: Comprehensive AI Architecture & LLM Readiness Audit

**Date:** 2026-12-30  
**Scope:** Strictly read-only inspection & audit (zero source, migration, config, or dependency changes; zero external API calls)  
**Baseline:** Branch `feat/career-guidance-redesign`, commit **`35a331a`** (tags: `phase-7-complete`, `phase-8-complete`), live DB `skillpilot` at Flyway **`V52`**

---

## 1. Executive Summary

SkillPilot **already contains a functional, grounded, backend-mediated AI layer** — not a placeholder mock. It uses the official Google GenAI Java SDK (`com.google.genai:google-genai`) via a single `AiProvider` implementation (`GeminiAiProvider`), backed by deterministic context builders (`AiContextBuilder`), versioned prompt templates (`PromptTemplateRegistry`), strict structural validation (`AiResponseValidator`), in-memory caching (`AiCacheService`), DB audit logging (`AIGenerationLog`), and deterministic fallbacks (`FallbackExplanationService`).

However, the layer is **tightly coupled to Gemini** (`"GEMINI"` hardcoded in orchestrator and validator), carries **stale V4.5/V5 prompt wording**, does **not** yet pass Phase 8 personalization fields (`startingLevel`, `desiredLevel`, `feasibilityStatus`, `preferenceSignals`, `planningRationale`) into roadmap explanations, and lacks **provider failover, retry/backoff, request rate limiting, and an OpenAI-compatible adapter** (which would enable both **OpenRouter** and local **Ollama** through one minimal adapter).

---

## 2. Complete AI Implementation Inventory

| Component | Layer | Purpose | Actual Implementation | Entry Point | Provider / Model | Status | Evidence |
|---|---|---|---|---|---|---|---|
| `AiController` | Backend Controller | 6 structured + 4 legacy AI REST endpoints | Delegates to `AiOrchestratorService`; legacy endpoints supply hardcoded defaults (`75`/`60`/`65`) if request omits score | `/api/ai/**` | N/A | **Implemented** | `AiController.java` |
| `AdminAiController` | Backend Controller | Admin AI status, test, toggle, model update | `ROLE_ADMIN` guarded via `@PreAuthorize("hasRole('ADMIN')")` | `/api/admin/ai/**` | N/A | **Implemented** | `AdminAiController.java` |
| `AiOrchestratorService` | Backend Service | Orchestrates cache → prompt → provider → validate → log → fallback | Real orchestration; hardcodes `"GEMINI"` source string and static telemetry (`15000`/`0.1`/`1500`/`60`) | Called by `AiController` & `AdminAiController` | Hardwired to single `AiProvider` bean | **Implemented (needs decoupling)** | `AiOrchestratorService.java` |
| `AiProvider` | Backend Interface | Provider-agnostic LLM contract | `generate`, `checkHealth`, `getProviderName`, `getModel`, `isEnabled`, `setEnabled`, `setModel` | Injected into `AiOrchestratorService` | Interface | **Implemented** | `provider/AiProvider.java` |
| `GeminiAiProvider` | Backend Provider | Live Gemini API execution | Primary: official `com.google.genai.Client.models.generateContent`; fallback: direct HTTP `generateContent`; `callInteractionsApi()` is **unused dead code** | `AiProvider` bean | `gemini` (`gemini-3.8-flash` default) | **Implemented** | `provider/GeminiAiProvider.java` |
| `GeminiProperties` | Backend Config | `gemini.*` configuration binding | Bound from `application.yml` (`GEMINI_API_KEY`, `GEMINI_ENABLED`, etc.) | Spring config | `gemini` | **Implemented** | `config/GeminiProperties.java` |
| `AiContextBuilder` | Backend Service | Builds grounded, read-only contexts from DB | Pulls Phase 4 (`Phase4GuidanceEvaluationService`), Roadmap v7.0, Market, Learning Resources (Stage 8.1 retired `SkillGapService`) | Called by `AiOrchestratorService` | Deterministic (no LLM) | **Implemented (missing v7.0 roadmap fields)** | `service/ai/AiContextBuilder.java` |
| `PromptTemplateRegistry` | Backend Service | 6 versioned prompt templates | Strong grounding system prompt; **stale labels** (`Career Match v5`, `Skill Gap v4.5`, `Adaptive Roadmap v5`) | Called by `AiOrchestratorService` | N/A | **Implemented (stale copy)** | `service/ai/PromptTemplateRegistry.java` |
| `AiResponseValidator` | Backend Service | Validates JSON output, URLs, guarantees | Strips fences, checks summary length (`<=3000`), blocks employment guarantees, exact-host URL allowlist + RFC1918/IPv6 check; hardcodes `.source("gemini")` | Called by `AiOrchestratorService` | N/A | **Implemented** | `service/ai/AiResponseValidator.java` |
| `AiCacheService` | Backend Service | SHA-256 response cache | In-memory `ConcurrentHashMap` with TTL (`60m`); **no max-size eviction cap** | Called by `AiOrchestratorService` | N/A | **Partial** | `service/ai/AiCacheService.java` |
| `FallbackExplanationService` | Backend Service | Deterministic fallback when LLM disabled/fails | Template-based structured responses; `getSkillGapStructuredFallback` prints `null` directly instead of `"Unassessed"` | Called by `AiOrchestratorService` | Deterministic (no LLM) | **Implemented (minor NULL formatting bug)** | `service/ai/FallbackExplanationService.java` |
| `ai.api.ts` | Frontend API | Typed client for `/api/ai/**` & `/api/admin/ai/**` | Routes strictly through backend `apiClient` (no provider keys in frontend) | Imported by UI components | Backend proxy | **Implemented** | `frontend/src/api/ai.api.ts` |
| `AiAssistantWidget.tsx` | Frontend UI | Student "Ask SkillPilot" chat widget | Calls `aiApi.askAssistant` | Mounted globally | Backend proxy | **Implemented** | `frontend/src/components/AiAssistantWidget.tsx` |
| `AiExplanationModal.tsx` | Frontend UI | Structured explanation modal | Renders `AiStructuredResponse` with source/fallback badges | Guidance/Roadmap pages | Backend proxy | **Implemented** | `frontend/src/components/AiExplanationModal.tsx` |
| `AiControlWorkspace.tsx` | Frontend Admin UI | Telemetry, toggle, test, model selector | Calls `/api/admin/ai/**` | Admin dashboard | Backend proxy | **Implemented** | `frontend/src/features/admin/workspaces/AiControlWorkspace.tsx` |
| `openai.api.key` | Config | Unused placeholder in `application.yml` | Zero Java references | None | None | **Unused** | `backend/src/main/resources/application.yml` |
| `tools/data-pipeline/*.py` | Python ETL | BLS, O*NET, ESCO extraction & validation | Pure deterministic ETL; **zero AI/LLM code** | CLI | None | **Not AI** | `tools/data-pipeline/` |
| Embeddings / Vector DB / RAG | N/A | Retrieval-augmented generation | **Not present** (uses structured DB context injection instead) | None | None | **Absent (intentional)** | Repository-wide |

**Environment variable presence (redacted):** `backend/.env` defines `GEMINI_API_KEY` (`configured=True`) and `GEMINI_ENABLED` (`configured=True`). No `OPENROUTER_*`, `OLLAMA_*`, or `OPENAI_*` env vars are configured.

---

## 3. Existing Fallback & Failure Handling

| Scenario | Current Behaviour |
|---|---|
| No API key configured | `GeminiAiProvider.generate()` returns `success=false`; orchestrator falls back to `FallbackExplanationService` (`DETERMINISTIC_FALLBACK`). |
| Provider disabled (`GEMINI_ENABLED=false`) | Immediately returns `success=false`; deterministic fallback served. |
| Provider HTTP error / 429 / 403 / 404 | `classifyStatus()` maps error for health report; orchestrator serves deterministic fallback. **No retry/backoff.** |
| Request timeout | Direct HTTP uses `timeoutMs=15000`; SDK call uses SDK default timeout. No explicit circuit breaker. |
| Invalid JSON / hallucinated URL / prohibited guarantee | `AiResponseValidator.validateAndParse()` returns `Optional.empty()`; orchestrator serves deterministic fallback. |
| Excessively long summary | Rejected if `summary.length() > 3000`. |
| Conflicting with DB evidence | Prompt instructs LLM not to recalculate/override; **no post-hoc numeric consistency check** compares echoed numbers to context. |
| Secondary cloud / local fallback provider | **None.** Falls straight from Gemini to `FallbackExplanationService`. |

---

## 4. Security, Privacy & Reliability Findings

- **Strong:** Zero API keys exposed to frontend; zero direct frontend-to-provider calls; strong URL/SSRF validation in `AiResponseValidator`; `ROLE_ADMIN` protection on `/api/admin/ai/**`; `No PII` (no email/password) passed in `AiContextBuilder`.
- **Needs attention in Phase 9:**
  1. `AIGenerationLog` persists up to `2,000` chars of raw `promptText` and `responseText` (consider truncating/minimizing or opting out of raw prompt storage for privacy).
  2. No per-user request rate limit on `/api/ai/**` (especially `/assistant/chat`).
  3. `AiCacheService` has no max entry count (memory growth risk under long uptime).
  4. Prompt injection risk from free-text `personalInstructions` or untrusted external resource descriptions (delimit untrusted user text clearly).
  5. Hardcoded default scores (`75`, `60`, `65`) in legacy `AiController` endpoints should be removed or deprecated cleanly.
  6. `GEMINI_API_KEY` is passed as a query parameter (`?key=...`) in the unused/fallback HTTP methods — prefer header (`x-goog-api-key`) or OpenAI-compatible `Authorization: Bearer`.

---

## 5. Testing Findings

Existing AI tests under `backend/src/test/java/com/skillpilot/ai/`:
- `AiCacheServiceTest.java`
- `AiContextBuilderTest.java` (5 tests incl. Stage 8.1 NULL-honesty tests)
- `AiHallucinationDefenseTest.java`
- `AiOrchestratorServiceTest.java`
- `AiProviderTest.java`
- `AiResponseValidatorTest.java`
- `AiStage73IntegrityTest.java` (5 tests incl. SSRF/URL allowlist & task-skill mismatch)
- `PromptTemplateRegistryTest.java`
- `TestGeminiSdkDirect.java` (manual/direct SDK test)

**Gaps:** No mock OpenAI-compatible HTTP server tests (for OpenRouter/Ollama), no failover-chain tests (Primary → Secondary → Local → Deterministic Fallback), no retry/backoff tests, no rate-limit tests, and no numeric-consistency validator tests.

---

## 6. Readiness Scores by Category (No Arbitrary Overall Score)

| Category | Score | Reasoning |
|---|---|---|
| **Provider Abstraction Boundary** | **3.5 / 5** | `AiProvider` interface already exists, but `AiOrchestratorService` injects one bean and hardcodes `"GEMINI"` source labels. |
| **Grounding & Safety Validation** | **4.0 / 5** | Phase 4 context grounding, strict URL/IP validation, and prohibited-guarantee checks are solid; lacks post-hoc numeric consistency check and prompt-injection delimiters. |
| **Fallback & Resilience** | **3.0 / 5** | Deterministic fallback works reliably on all failure modes, but there is no provider chain, retry/backoff, circuit breaker, or rate limiting. |
| **Data Freshness (Phase 4–8 Alignment)** | **2.5 / 5** | `AiContextBuilder` uses Phase 4, but `PromptTemplateRegistry` uses stale v4.5/v5 labels and `RoadmapExplanationContext` omits Phase 8 v7.0 personalization fields. |
| **Testability Without Live Keys** | **4.0 / 5** | Strong unit test suite works offline via Mockito; needs mock OpenAI-compatible provider & failover-chain tests. |
| **Local LLM Readiness** | **2.0 / 5** | OpenAI-compatible adapter is straightforward to add, but host hardware specs (CPU/RAM/GPU/VRAM/disk) are not yet audited. |
