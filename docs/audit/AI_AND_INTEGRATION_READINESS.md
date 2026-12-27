# AI and Integration Readiness

Last reviewed: 2026-12-27. Provider presence in source is not proof of live connectivity.

## Existing AI architecture

One runtime provider is implemented: Google Gemini through `GeminiAiProvider` and the Google GenAI SDK, with direct HTTP fallback for SDK initialization failure. `GEMINI_ENABLED` defaults false; model, key, timeout, temperature, maximum output tokens and cache TTL are environment-backed. No OpenRouter client, embeddings, vector database, RAG pipeline, model fine-tuning or separate OpenAI runtime provider was found. `OPENAI_API_KEY` config is present but unused by an active provider.

AI operations include match explanation, skill-gap explanation, roadmap explanation, market explanation, resource guidance and assistant chat. `AiContextBuilder` retrieves deterministic application data, `PromptTemplateRegistry` constructs prompts, `AiResponseValidator` parses structured response and rejects certain prohibited guarantees/unknown resource URLs, `AiCacheService` keys cached output by user/context/prompt version/model, and `FallbackExplanationService` supplies deterministic fallback text. `AIGenerationLog` stores prompt and response text truncated to 2,000 characters, with token usage currently null. Model/config changes in admin mutate provider properties in process; durable configuration/persistence across restart is not established.

## Data sent and safety

Prompts can include user-specific career match dimensions/strengths/gaps, skill proficiency/gap data, target career, roadmap focus, market values and available resources. These are constructed by context builders and sent externally when Gemini is enabled. No explicit prompt data minimization/redaction layer was found. Logs persist prompt and response, so retention/access controls and student disclosure need review. Admin AI health exposes whether a key is present/length, but should never expose the key itself.

`AiContextBuilder` has fallback contexts with hardcoded 50 scores, generic interests and default gap values when retrieval fails or has no data. This can cause AI to explain invented placeholder evidence. Some builder exception paths log user/career identifiers. The provider is disabled by default and errors fall back, but “AI available” UX must distinguish live Gemini output from deterministic fallback. Unit tests validate prompts, parsing, fallback and hallucination defenses; `TestGeminiSdkDirect` is opt-in and was skipped in normal tests. No live AI call was performed in Phase 0.

## Integration inventory

| Provider | Current source-backed role | Phase 0 conclusion |
|---|---|---|
| O*NET | Optional `/about/` live connection check; local TSV/CSV preview/stage/publish path | File parser exists. It validates record shapes, not file authenticity. API credentials and real 31.1 file were not tested. |
| DCS | Release-file parser and market observation import; live API explicitly absent | CSV/TSV parser enforces LK geography, metrics, dates and duplicate keys. Official source authenticity and statistical derivation cannot be inferred from supplied file/label. |
| BLS / ESCO / Adzuna / ILOSTAT | Retired legacy source provenance | Health/trigger routes report retired (410 on trigger/test). Legacy observation/mapping rows remain. |
| SMTP/Brevo | Spring Mail config | No inbox delivery test in this phase. Existing report mentions a prior accepted send; not repeated. |
| OpenAI/OpenRouter | Config string only / no active runtime provider | Not connected. |

## Official source references checked during Phase 0

- O*NET Resource Center identifies release 31.1 as current and documents downloadable databases and web services: [O*NET Database](https://www.onetcenter.org/database.html), [release archive](https://www.onetcenter.org/db_releases.html). The published database license is CC BY 4.0 with attribution and change-indication requirements: [O*NET 31.1 license](https://www.onetcenter.org/license_db.html). These references establish available official source options; they do not establish that this repository ingested or verified an official release.
- The BLS documents its public data API and signatures: [BLS developers](https://www.bls.gov/audience/developers.htm), [API v2 signatures](https://www.bls.gov/developers/api_signature_v2.htm). SkillPilot’s BLS provider is retired, so no live request was made.
- Sri Lanka DCS publishes Labour Force Survey information and statistical releases through its official site: [DCS Labour Force Survey information](https://www.statistics.gov.lk/LabourForce/StaticalInformation). SkillPilot has a file-import path, not a verified live DCS API connection.

The parser classifies an upload `OFFICIAL_RELEASE` when the operator does not select the fixture flag. This is a declaration, not authenticity verification. Keep uploader identity, file checksum, release, license and review record; require human evidence of official acquisition before publication.

## Retrieval strategy recommendation

For the ten-career demonstration, use structured database retrieval by target career/skill IDs and provider release metadata, plus conventional search over the curated career/resource catalog. Construct a small task-specific prompt from those retrieved facts and explicitly mark missing/stale data. RAG and vector search are not justified yet: the corpus is small, structured and relational, and grounded filters are more inspectable. Reconsider embeddings only if measured search failures on a larger, licensed document corpus justify them.

## Required controls before enabling AI for real users

1. Remove fallback numeric facts; only explain retrieved facts, or return “not enough data”.
2. Minimize/redact profile data and document provider processing/consent/retention.
3. Persist admin config securely and validate model allowlist, limits and changes.
4. Add rate limits, per-user quotas, token/cost telemetry, provider timeout, bounded retries and circuit breaker.
5. Keep output validation and allowed-URL resource grounding; add adversarial tests for prompt injection and sensitive data.
6. Store minimal logs or use retention/erasure controls; separate operational metadata from prompt text.
7. Measure live-provider response separately from deterministic fallback and test disabled/unavailable/quota paths in the UI.
