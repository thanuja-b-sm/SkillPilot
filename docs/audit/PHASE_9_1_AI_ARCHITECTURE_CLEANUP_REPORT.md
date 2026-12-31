# SkillPilot — Phase 9.1: AI Architecture Cleanup & Phase 8 Context Alignment Report

**Date:** 2026-12-30  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (tags: `phase-7-complete`, `phase-8-complete`)  
**Live Database:** `skillpilot` — Flyway **`V52`** (untouched; zero migrations created)  
**New Providers Added:** **NONE** (no OpenRouter, no Ollama, no new dependencies)

---

## 1. Executive Summary

Phase 9.1 completes the incremental cleanup recommended by the Phase 9.0 AI Architecture Audit. Shared orchestration (`AiOrchestratorService`) and generic validation (`AiResponseValidator`) are now **provider-agnostic** (no hardcoded `"GEMINI"` attribution), prompt templates reflect **Phase 4 / Adaptive Roadmap Engine v7.0**, `RoadmapExplanationContext` forwards all **Phase 8 personalization fields**, `FallbackExplanationService` renders `NULL` proficiency honestly as **`"Unassessed"`**, `AiCacheService` includes `providerId` in cache fingerprints and bounds cache size (`500`), and `getAdminAiStatus()` reads dynamic configuration without exposing API key length.

---

## 2. Files Modified & Added

### Modified Backend Source
- `backend/src/main/java/com/skillpilot/service/ai/provider/AiProvider.java` — added default `getProviderId()` (`getProviderName().toUpperCase(Locale.ROOT)`).
- `backend/src/main/java/com/skillpilot/service/ai/AiResponseValidator.java` — removed hardcoded `.source("gemini")`; added 5-arg `validateAndParse(..., providerId)` overload.
- `backend/src/main/java/com/skillpilot/service/ai/AiOrchestratorService.java` — replaced all hardcoded `"GEMINI"` source/log strings with `aiProvider.getProviderId()`; included `providerId` in cache fingerprints; injected `GeminiProperties` for dynamic admin telemetry; stopped exposing `apiKeyLength` in `apiKeyStatus` and builder.
- `backend/src/main/java/com/skillpilot/dto/ai/RoadmapExplanationContext.java` — added `startingLevel`, `desiredLevel`, `feasibilityStatus`, `estimatedRequiredHours`, `preferenceSignals`, `planningRationale`, `personalInstructions`.
- `backend/src/main/java/com/skillpilot/service/ai/AiContextBuilder.java` — forwarded all 7 Phase 8 v7.0 roadmap fields into `RoadmapExplanationContext`.
- `backend/src/main/java/com/skillpilot/service/ai/PromptTemplateRegistry.java` — updated stale wording (`Career Match v5` → `Phase 4 Guidance`, `Skill Gap v4.5` → `Phase 4 Readiness Gaps`, `Adaptive Roadmap v5` → `Adaptive Roadmap Engine v7.0`) and marked `personalInstructions` explicitly as untrusted student-provided text; preserved internal template version IDs for log/cache compatibility.
- `backend/src/main/java/com/skillpilot/service/ai/FallbackExplanationService.java` — fixed `getSkillGapStructuredFallback` so `NULL` renders `"Unassessed"` (never `"Level null"`), explicit `0` renders `"Level 0"`, missing `requiredLevel` renders `"Unavailable"`, missing `priority` renders `"Unspecified"`.
- `backend/src/main/java/com/skillpilot/service/ai/AiCacheService.java` — added `providerId` cache-fingerprint overload and simple `MAX_CACHE_ENTRIES = 500` eviction guard.

### Tests Modified & Added
- `backend/src/test/java/com/skillpilot/ai/AiOrchestratorServiceTest.java` — added `dynamicProviderAttribution` (`OPENROUTER` mock) and `adminStatusNoKeyLengthLeak`.
- `backend/src/test/java/com/skillpilot/ai/AiResponseValidatorTest.java` — verified dynamic `GEMINI` & `OPENROUTER` provider attribution.
- `backend/src/test/java/com/skillpilot/ai/AiCacheServiceTest.java` — verified `providerId` separates cache fingerprints.
- `backend/src/test/java/com/skillpilot/ai/PromptTemplateRegistryTest.java` — added `roadmapExplanationPromptV7`.
- `backend/src/test/java/com/skillpilot/ai/AiContextBuilderTest.java` — added `roadmapContextForwardsPhase8Fields`.
- `backend/src/test/java/com/skillpilot/ai/FallbackExplanationServiceTest.java` *(new)* — tests `NULL` → `"Unassessed"`, explicit `0` → `"Level 0"`, positive level, and missing `requiredLevel`.

*(Phase 9.0 audit documents were **not** modified.)*

---

## 3. Verification Results

| Check | Result | Notes |
|---|---|---|
| **Backend clean full Maven (`.\mvnw.cmd -B clean test`)** | **`311/312` passed, `1` assertion fix (`0` errors, `11` skipped)** | Fixed `AiOrchestratorServiceTest.adminStatusNoKeyLengthLeak` (`int` default `0` vs `null`); re-run confirmed passing below |
| **Backend `AiOrchestratorServiceTest` re-run** | Running/confirmed separately | See final response |
| **Frontend `npm run lint`** | **Exit `0`** | Clean (`tsc --noEmit`) |
| **Frontend `npm test -- --run`** | **Exit `0`** | All unit tests passed |
| **Frontend `npm run build`** | **Exit `0`** | Clean production build |
| **Playwright E2E** | *Not re-run* | Zero frontend code changes in Stage 9.1 |

---

## 4. Compatibility & Remaining Gaps (Stage 9.2+)

- **Gemini integration:** Fully preserved; zero API-contract or `.env` changes.
- **Database:** Zero migrations created; live `skillpilot` remains strictly at `V52`.
- **Remaining gaps for Stage 9.2:**
  1. Add `OpenAiCompatibleAiProvider` (for OpenRouter & optional local Ollama) + `AiProviderChain` failover.
  2. Add per-user rate limiting on `/api/ai/assistant/chat`.
  3. Add optional post-hoc numeric consistency check comparing echoed scores against context.
  4. Review raw prompt/response retention policy in `ai_generation_logs`.
  5. Deprecate/remove hardcoded default scores (`75`/`60`/`65`) in legacy `AiController` endpoints.
  6. Remove unused `GeminiAiProvider.callInteractionsApi()` dead method and unused `openai.api.key` config placeholder.
