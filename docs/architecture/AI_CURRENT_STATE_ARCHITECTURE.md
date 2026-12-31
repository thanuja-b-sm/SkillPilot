# SkillPilot — Current AI Architecture (As-Is, Phase 8 Complete)

**Date:** 2026-12-30  
**Scope:** Strictly **existing, implemented** components verified in commit `35a331a` (no proposed components mixed in).

---

## 1. End-to-End Request & Data Flow

```mermaid
flowchart LR
    FE["Frontend (React)\nai.api.ts / AiAssistantWidget /\nAiExplanationModal"] --> CTRL["AiController\n/api/ai/**"]
    ADM["Admin Dashboard\nAiControlWorkspace"] --> ACTRL["AdminAiController\n/api/admin/ai/**"]
    CTRL --> ORCH["AiOrchestratorService"]
    ACTRL --> ORCH
    ORCH --> CACHE["AiCacheService\n(In-memory SHA-256 + TTL)"]
    ORCH --> CTX["AiContextBuilder"]
    CTX --> P4["Phase4GuidanceEvaluationService\n(Authoritative)"]
    CTX --> RM["RoadmapService\n(v7.0 - partial fields mapped)"]
    CTX --> MKT["MarketIntelligenceService"]
    CTX --> LRS["LearningResourceService"]
    ORCH --> PRM["PromptTemplateRegistry\n(6 versioned templates)"]
    ORCH --> PROV["AiProvider -> GeminiAiProvider\n(Google GenAI SDK)"]
    PROV -->|Raw JSON| VAL["AiResponseValidator\n(Schema, URLs, Guarantees)"]
    PROV -->|Disabled/Error| FB["FallbackExplanationService\n(Deterministic Templates)"]
    VAL -->|Invalid| FB
    ORCH --> LOG["AIGenerationLogRepository\n(MySQL V52)"]
```

---

## 2. Existing Interfaces & Dependencies

- **Backend dependency:** Only `com.google.genai:google-genai` in `backend/pom.xml`. Zero OpenAI, LangChain, Spring AI, OpenRouter, or Ollama dependencies exist today.
- **Provider interface:** `com.skillpilot.service.ai.provider.AiProvider` (`generate`, `checkHealth`, `getProviderName`, `getModel`, `isEnabled`, `setEnabled`, `setModel`).
- **Single implementation:** `GeminiAiProvider` (`@Component`, bound to `GeminiProperties` prefix `gemini`).
  - Primary path: `Client.builder().apiKey(...).build().models.generateContent(...)`.
  - Secondary path: Direct HTTP `POST .../models/{model}:generateContent?key=...` only if SDK returns `null`.
  - Dead method: `callInteractionsApi()` is defined but never invoked.
- **Authoritative data boundary:** All deterministic scores, rankings, skill proficiencies, and roadmaps originate in Phase 3/4/8 MySQL-backed services. The LLM is strictly read-only and explanatory.
- **Frontend boundary:** All AI calls pass through the Spring Boot backend via JWT-authenticated `apiClient`. No provider keys exist in `frontend/`.

---

## 3. Data Currently Passed to Each AI Use Case

| Use Case | Context Builder Method | Source | Notable Omissions / Notes |
|---|---|---|---|
| `CAREER_EXPLANATION` | `buildCareerExplanationContext` | Phase 4 `getCurrentForCareer` | Does **not** pass email/PII; uses `suitability` & `readiness` |
| `SKILL_GAP_EXPLANATION` | `buildSkillGapExplanationContext` | Phase 4 `getCurrentForCareer` / `getTargetGapSnapshot` | Preserves `currentLevel = null` for `UNASSESSED` |
| `ROADMAP_EXPLANATION` | `buildRoadmapExplanationContext` | `RoadmapService.getRoadmapForUser` | **Omits** Phase 8 `startingLevel`, `desiredLevel`, `feasibilityStatus`, `estimatedRequiredHours`, `preferenceSignals`, `planningRationale` |
| `MARKET_EXPLANATION` | `buildMarketExplanationContext` | `MarketIntelligenceService` | Preserves `OBSERVED`/`PROJECTED`/`LIVE`/`UNAVAILABLE` provenance |
| `RESOURCE_GUIDANCE` | `buildResourceGuidanceContext` | `LearningResourceService` | Excludes `ARCHIVED`, caps at `5`, passes `verificationStatus` & `sourceAuthority` |
| `CAREER_ASSISTANT` | `buildCareerAssistantContext` | Phase 4 + `RoadmapService` | Caps chat history at last `4` messages; formats `NULL` as `"Unassessed"` |
