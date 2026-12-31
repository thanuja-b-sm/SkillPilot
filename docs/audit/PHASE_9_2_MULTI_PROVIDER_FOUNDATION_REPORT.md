# SkillPilot — Phase 9.2: Multi-Provider AI Integration Foundation Report

**Date:** 2026-12-30  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (tags: `phase-7-complete`, `phase-8-complete`)  
**Live Database:** `skillpilot` — Flyway **`V52`** (untouched; zero migrations created)  
**New Dependencies:** **NONE** (Java 17 built-in `java.net.http.HttpClient` + `com.sun.net.httpserver.HttpServer` for tests)  
**Live OpenRouter / Ollama calls:** **NOT tested** (disabled by default; no live keys configured; Ollama not installed)

---

## 1. Architecture Summary

```mermaid
flowchart LR
    CTRL["AiController /\nAdminAiController"] --> ORCH["AiOrchestratorService"]
    ORCH --> CHAIN["AiProviderChain\n(skillpilot.ai.provider-order)"]
    CHAIN --> GEM["GeminiAiProvider\n(Existing SDK)"]
    CHAIN --> OR["OpenAiCompatibleAiProvider\n(OpenRouter / Cloud)"]
    CHAIN --> OL["OpenAiCompatibleAiProvider\n(Ollama Local)"]
    ORCH --> VAL["AiResponseValidator\n(Schema, URLs, Guarantees)"]
    CHAIN -->|All fail / invalid| FB["FallbackExplanationService\n(DETERMINISTIC_FALLBACK)"]
```

---

## 2. New & Modified Files

### New Classes
- `backend/src/main/java/com/skillpilot/config/AiMultiProviderProperties.java` — binds `skillpilot.ai.provider-order` and `skillpilot.ai.providers.*`.
- `backend/src/main/java/com/skillpilot/service/ai/provider/OpenAiCompatibleAiProvider.java` — OpenAI Chat Completions-compatible adapter on Java 17 `HttpClient` (`POST {baseUrl}/chat/completions`, `Authorization: Bearer`, optional `HTTP-Referer`/`X-Title`, bounded single retry on `429`/`5xx`, no retry on `400`/`401`/`403`/timeout/malformed JSON, strict SSRF base-URL validation, API key redaction).
- `backend/src/main/java/com/skillpilot/service/ai/provider/AiProviderChain.java` — ordered failover chain skipping disabled, unconfigured, or invalid providers without unnecessary external calls; exposes lightweight `getProviderStatusSummaries()`.
- `backend/src/test/java/com/skillpilot/ai/OpenAiCompatibleAiProviderTest.java` — 8 test methods covering all 16 scenarios via local `com.sun.net.httpserver.HttpServer`.
- `backend/src/test/java/com/skillpilot/ai/AiProviderChainTest.java` — 4 test methods covering ordering, failover (`openrouter → gemini → ollama → fallback`), disabled skipping, and invalid-response advancement.

### Modified Files
- `backend/src/main/java/com/skillpilot/service/ai/AiOrchestratorService.java` — unified all 6 use cases onto `executeWithChain(...)` (cutting ~100 lines of duplication), accurate provider attribution, and added lightweight `providers` list to `getAdminAiStatus()`.
- `backend/src/main/java/com/skillpilot/dto/ai/AiTelemetryStatusResponse.java` — added optional `providers` list.
- `backend/src/main/resources/application.yml` — added disabled-by-default `skillpilot.ai` placeholders (`OPENROUTER_*`, `OLLAMA_*`); existing `GEMINI_*` untouched.
- `frontend/src/api/ai.api.ts` — added optional `providers` array type on `AiTelemetryStatusResponse`.

*(Phase 9.0 and Phase 9.1 audit reports were **not** modified.)*

---

## 3. Configuration Placeholders (Disabled by Default)

```yaml
skillpilot:
  ai:
    provider-order: ${AI_PROVIDER_ORDER:gemini,openrouter,ollama}
    providers:
      openrouter:
        base-url: ${OPENROUTER_BASE_URL:https://openrouter.ai/api/v1}
        api-key: ${OPENROUTER_API_KEY:}
        model: ${OPENROUTER_MODEL:}
        enabled: ${OPENROUTER_ENABLED:false}
      ollama:
        base-url: ${OLLAMA_BASE_URL:http://localhost:11434/v1}
        model: ${OLLAMA_MODEL:}
        enabled: ${OLLAMA_ENABLED:false}
        local: true
        require-api-key: false
```

---

## 4. Security Controls

- `Authorization: Bearer <key>` header only (never query strings).
- API keys never logged, never included in exception messages (`[REDACTED]`), and never exposed in admin status responses.
- Cloud providers (`local = false`) strictly reject `localhost`, `.local`, and private/loopback/link-local/CGNAT/ULA IPs via `LearningResourceHttpVerifier.isPublicIpAddress`.
- Local provider (`local = true`, e.g., Ollama) permits explicitly configured `localhost`/`127.0.0.1`/`::1` only.
- Existing `AiResponseValidator` URL allowlist and employment-guarantee protections preserved unchanged.

---

## 5. Verification Results

| Suite | Result |
|---|---|
| **Backend clean full Maven (`.\mvnw.cmd -B clean test`)** | **`324` run, `313` passed, `0` failures, `0` errors, `11` skipped (`BUILD SUCCESS`, `01:30 min`)** |
| **Frontend `npm run lint`** | **Exit `0`** |
| **Frontend `npm test -- --run`** | **`56/56` passed (`exit 0`)** |
| **Frontend `npm run build`** | **Exit `0`** (`3.32s`) |
| **Playwright E2E** | *Not re-run* (zero UI component changes in Stage 9.2) |

---

## 6. Readiness & Remaining Limitations

- **OpenRouter:** **Ready for real API configuration** (set `OPENROUTER_ENABLED=true`, `OPENROUTER_API_KEY`, `OPENROUTER_MODEL`, and desired `AI_PROVIDER_ORDER`). *Live connectivity has NOT yet been tested.*
- **Ollama:** **Ready for later local configuration** (requires host hardware audit, installing Ollama, pulling a model, and setting `OLLAMA_ENABLED=true` + `OLLAMA_MODEL`). *Local connectivity has NOT yet been tested.*
- **Remaining gaps:** No per-user rate limit on `/api/ai/assistant/chat`, no post-hoc numeric consistency validator, raw prompt/response truncation policy in `ai_generation_logs`, and no admin UI controls for switching providers dynamically yet.
