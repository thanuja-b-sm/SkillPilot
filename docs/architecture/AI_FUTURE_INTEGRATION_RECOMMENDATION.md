# SkillPilot — Phase 9 Future AI Integration Recommendation (Proposed)

**Date:** 2026-12-30  
**Status:** **Phases 9.1, 9.2 & 9.3 Implemented Locally (`RUNTIME_ONLY` admin provider management)**  
**Goal:** Enable **OpenRouter**, optional **secondary cloud free-tier APIs**, and optional **local Ollama fallback** through one tiny, Spring Boot-native OpenAI-compatible adapter — with **zero** enterprise overengineering and **zero** compromise to Phase 3/4/8 determinism.

---

## 1. Recommended Provider-Agnostic Architecture

Notice that **OpenRouter**, **Groq/Together/Cerebras/other free-tier APIs**, and **local Ollama** (`http://localhost:11434/v1/chat/completions`) **all speak the exact same OpenAI Chat Completions REST format**.

Instead of installing heavy frameworks (Spring AI / LangChain4j), add **one compact Java `HttpClient` adapter**:

```mermaid
flowchart LR
    ORCH["AiOrchestratorService"] --> CHAIN["AiProviderChain\n(Ordered Failover)"]
    CHAIN --> P1["OpenAiCompatibleAiProvider\n(Primary: OpenRouter)"]
    CHAIN --> P2["GeminiAiProvider\n(Secondary: Existing SDK)"]
    CHAIN --> P3["OpenAiCompatibleAiProvider\n(Local: Ollama localhost:11434)"]
    CHAIN --> FB["FallbackExplanationService\n(Guaranteed Deterministic)"]
```

### Key Design Decisions
1. **Reuse existing `AiProvider` interface** — only remove hardcoded `"GEMINI"` strings in `AiOrchestratorService` and `AiResponseValidator` so every response reports its true provider (`openrouter`, `gemini`, `ollama`, `DETERMINISTIC_FALLBACK`).
2. **One `OpenAiCompatibleAiProvider` class** (configurable `baseUrl`, `apiKey`, `model`, `timeoutMs`, `enabled`) covers:
   - OpenRouter (`https://openrouter.ai/api/v1/chat/completions`)
   - Any other OpenAI-compatible free-tier provider
   - Local Ollama (`http://localhost:11434/v1/chat/completions`, no key required)
3. **Config-driven failover chain** via `skillpilot.ai.provider-order` (e.g., `openrouter,gemini,ollama`), falling through strictly to `FallbackExplanationService` when all enabled providers fail, time out, or return invalid JSON.
4. **Local model stays strictly optional:** health check gracefully marks `ollama` `UNAVAILABLE` if not running — never blocks startup or fails user requests.

---

## 2. Data Feeding & Context Alignment Principles

- **Extend existing `AiContextBuilder` — do not create a parallel builder.**
- Add Phase 8 v7.0 fields to `RoadmapExplanationContext`: `startingLevel`, `desiredLevel`, `feasibilityStatus`, `estimatedRequiredHours`, `preferenceSignals`, `planningRationale` (and optional `personalInstructions` delimited as untrusted user input).
- Update stale wording in `PromptTemplateRegistry` (`Career Match v5` → `Phase 4 Guidance`, `Skill Gap v4.5` → `Phase 4 Readiness Gaps`, `Adaptive Roadmap v5` → `Adaptive Roadmap v7.0`).
- Fix `FallbackExplanationService.getSkillGapStructuredFallback` so `null` `currentLevel` renders `"Unassessed"` instead of `"Level null"`.
- **Keep authoritative invariants absolute:**
  - Never pass email, password, JWT, or raw internal IDs unnecessary for explanation.
  - Never let the LLM recalculate suitability, readiness, proficiency, effort hours, or prerequisites.
  - Never coerce `NULL`/`UNASSESSED` to `0`.
  - Never mark a resource `VERIFIED` unless its DB status is `VERIFIED`.
  - Never allow LLM output to mutate Phase 3 evidence or Phase 4 evaluations.

---

## 3. Reliability, Security & Observability (University-Project Scope)

- **Timeout & single bounded retry:** Configurable connect/read timeout (`10–15s`); retry once only on transient `429`/`5xx` with short jittered backoff (`<1s`). No heavy resilience4j cluster needed.
- **Bounded cache:** Add simple max-size guard (e.g., `500` entries) to `AiCacheService`.
- **Lightweight rate limiting:** Simple per-user token/window limit on `/api/ai/assistant/chat` to protect free-tier quotas.
- **Privacy-safe logging:** Log `provider`, `model`, `promptVersion`, `contextType`, `latencyMs`, `status`, `tokenUsage`, `errorCode` — avoid storing raw multi-kilobyte prompt/response bodies by default.
- **Header-based auth:** Use `Authorization: Bearer <key>` for OpenAI-compatible providers and keep all keys strictly server-side.
- **Prompt injection defense:** Wrap user questions and `personalInstructions` inside clear delimiters and reinforce read-only system rules.

---

## 4. Local Model Feasibility (Requires Host Hardware Audit)

Before choosing a local model, inspect host machine specs (not assumed in Phase 9.0):
- **CPU cores & architecture**
- **System RAM** (e.g., 8 GB vs 16 GB vs 32 GB)
- **GPU & VRAM** (dedicated NVIDIA/AMD vs integrated)
- **Available disk space** (small quantized 3B–8B models require ~2–6 GB)

If GPU/RAM is limited, a 1B–3B quantized model (via Ollama's OpenAI-compatible endpoint) can handle concise JSON explanations slowly, while OpenRouter/Gemini serves as the fast primary cloud path.

---

## 5. Testing Strategy (Zero Live API Keys Required)

1. Unit tests for `OpenAiCompatibleAiProvider` using Java's built-in `HttpServer` mock (200 JSON, 429 rate limit, 500 error, malformed JSON, timeout).
2. `AiProviderChain` tests verifying `openrouter → gemini → ollama → deterministic fallback` order and accurate `source` attribution.
3. Context & prompt alignment tests verifying Phase 8 v7.0 roadmap fields and `"Unassessed"` formatting.
4. `AiResponseValidator` tests for numeric/URL/guarantee invariants across all providers.

---

## 6. Incremental Implementation Stages (Updated after Phase 9.3)

| Stage | Scope | Status |
|---|---|---|
| **9.1** | Decouple `"GEMINI"` hardcoding, update stale prompt labels, fix `FallbackExplanationService` NULL formatting, add Phase 8 v7.0 fields to `RoadmapExplanationContext`, read dynamic config in `getAdminAiStatus()`. | **Implemented & verified (offline)** |
| **9.2** | Implement `OpenAiCompatibleAiProvider` (for OpenRouter & Ollama) + `AiProviderChain` failover + bounded cache/logging + mock HTTP server tests. | **Implemented & verified (offline)** |
| **9.3** | Admin AI Provider Management & Runtime Configuration (`AiRuntimeConfigurationService`, `AdminAiController` endpoints, `AiControlWorkspace.tsx` provider cards/order/configure modal/connection test, `RUNTIME_ONLY` in-memory key storage). | **Implemented & verified (offline)** |
| **9.4** | Optional live OpenRouter smoke test (when owner supplies key) and optional host hardware check + local Ollama fallback smoke test. | Pending owner environment / credentials |
