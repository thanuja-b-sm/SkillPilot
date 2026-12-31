# SkillPilot — Phase 9.4.5 AI Attribution Cleanup & Explanation Quality Upgrade Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `35a331a` (live DB untouched at Flyway `V52`)  
**Status:** **Completed & Verified**

---

## 1. Student-Facing Branding Cleanup (Zero Remaining Leaks)

Full regex scan across all student `.tsx` files (`frontend/src` excluding `features/admin/` and `__tests__/`) confirmed **zero** remaining occurrences of `gemini`, `ollama`, `openrouter`, `qwen`, `Google AI`, or `providerStatus`.

| File | Removed | Replaced With |
|---|---|---|
| [AiExplanationModal.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/components/AiExplanationModal.tsx) | `data.source` (`OLLAMA`/`OPENROUTER`/`GEMINI`), `data.model` badge, `data.providerStatus`, `src:{data.source}`, `Gemini Verified`, `Gemini Intelligence` | **`SkillPilot AI`** / **`AI Explanation`** (or **`Rule-Based Summary`** / **`Standard Fallback Summary (AI unavailable)`** on deterministic fallback) |
| [AiAssistantWidget.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/components/AiAssistantWidget.tsx) | `{turn.structured.source \|\| 'GEMINI'}`, `providerStatus` badge, `{source} • {model}` telemetry line | **`SkillPilot AI`** / **`AI explanation`** (or **`Rule-Based Summary`** / **`fallback summary`** on fallback) |
| [LearningResourcesModal.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/components/LearningResourcesModal.tsx#L507) | `"contextualized by Gemini"` | `"explained by SkillPilot AI"` |
| [MarketSnapshot.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/features/market/components/MarketSnapshot.tsx#L362) | `"explained by Gemini"` | `"explained by SkillPilot AI"` |
| [CareerResultsPage.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/pages/CareerResultsPage.tsx#L1121) | `"explained using Gemini intelligence"` *(Phase 9.4.1)* | `"explained by SkillPilot AI"` |
| [RoadmapPage.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/pages/RoadmapPage.tsx#L2102) | `"explained using Gemini intelligence"` *(Phase 9.4.1)* | `"explained by SkillPilot AI"` |

**Separation preserved:** Admin AI Control Plane (`AiControlWorkspace.tsx`) and backend telemetry DTOs retain **full truthful provider/model attribution** (`OLLAMA` / `qwen3:4b`, `OPENROUTER`, `GEMINI`, `DETERMINISTIC_FALLBACK`).

---

## 2. Explanation Quality Upgrade ([PromptTemplateRegistry.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/service/ai/PromptTemplateRegistry.java))

Kept the exact existing JSON response contract (`title`, `summary`, `keyPoints`, `nextStep`, `limitations`, `groundedFacts`) — zero breaking API changes — while upgrading `buildRoadmapExplanationPrompt(...)` so explanations are practical and non-repetitive instead of paraphrasing JSON fields:
- **Summary (2–3 sentences):** plain-language meaning of the task, why it matters for the target career, and why it comes now.
- **Key Points (4 targeted items):**
  1. Why it matters (task → milestone → target career).
  2. Learning objective (what to understand or demonstrate).
  3. How to approach it (2–3 general study steps, zero invented URLs/prerequisites).
  4. Progress check (observable completion indicators).
- **Next Step:** concrete immediate action tied to roadmap state and capacity.
- **Limitations:** explicit mention of unassessed/null values or missing task dependency data.
- Grounding invariants and untrusted `personalInstructions` delimiting preserved untouched.

---

## 3. RTX 3050 6GB VRAM Benchmark (`Baseline Diagnostic & Review: Design Systems`)

Native Ollama `POST http://localhost:11434/api/chat` (`think: false`, `format: "json"`, `num_predict: 3072`, `137` prompt tokens):

| `num_ctx` | Model + KV Size | VRAM Used | **100% GPU?** | Eval Speed | Cold Load | Eval Time | `done_reason` |
|---|---|---|---|---|---|---|---|
| **`8,192`** | **`3.60 GB`** | **`3.60 GB`** | **YES** | **`49.9 tok/s`** | `3.8s` | **`6.5s`** (`326` tok) | **`stop`** |
| `12,288` | `4.44 GB` | `4.00 GB` | NO (`0.44 GB` CPU spill) | `46.0 tok/s` | `6.4s` | `5.5s` (`252` tok) | `stop` |
| `16,384` | `5.04 GB` | `3.99 GB` | NO (`1.05 GB` CPU spill) | `31.8 tok/s` (`-36%`) | `6.5s` | `7.7s` (`244` tok) | `stop` |

### Final Configuration Decision ([application.yml](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/resources/application.yml))
- **Context window (`num_ctx`):** Kept at **`8,192`** — highest context that fits **100% in RTX 3050 VRAM** (`3.60 GB / 6.0 GB`, `49.9 tok/s`). `12,288` and `16,384` spill onto CPU RAM and slow generation by up to `36%`.
- **Generation budget (`num_predict`):** Raised local Ollama default from `2,048` → **`3,072`** tokens (zero extra VRAM cost since `num_ctx` stays `8,192`).
- **Cloud providers:** OpenRouter and Gemini budgets (`1,500` tokens) and timeouts (`30s`) remain untouched.

---

## 4. Verification Results

- **Student-facing provider branding scan:** **0 hits** (completely clean).
- **Git hygiene:** `git diff --check` → **`DIFF_CHECK_OK`**.
- **Backend AI, prompt, context & validator tests (8 classes):** **`54/54` passed (`BUILD SUCCESS`, `10.5s`)**.
- **Frontend `npm run lint`, `npm test -- --run`, `npm run build`:** **`lint` exit 0, `56/56` tests passed, `build` exit 0 (`13.61s`)**.

---

## 5. Remaining Limitations & Next Step

- **Restart the SkillPilot backend** on port `8080` to load the upgraded roadmap explanation prompt and `3,072`-token Ollama budget.
- `taskDependencies` remains `List.of()` (confirmed absent from `RoadmapTaskResponse`).
- No DB migrations, no model downloads, no paid/cloud calls, no commits, and no pushes occurred.
