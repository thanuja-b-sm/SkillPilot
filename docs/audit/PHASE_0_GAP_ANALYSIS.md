# Phase 0 Gap Analysis

Last reviewed: 2026-12-27. Priorities reflect demonstration reliability, not feature count.

## Product readiness

SkillPilot has a broad, working product skeleton and deterministic career-fit/gap/roadmap algorithms, a 14-workspace admin surface, release-file import workflows and optional Gemini explanations. The major gap is trustworthiness of data and end-to-end validation: the seeded dataset includes hardcoded DCS/BLS/Adzuna observations, career crosswalk ambiguity, and an assessment map independent from admin-editable question-skill mappings. The current E2E suite does not cover the complete intended student journey. The product is suitable for controlled QA/demo with explicit fixture/historical labeling, not real-user decision support yet.

## Prioritized findings

| Priority | Area | Evidence | Recommended action |
|---|---|---|---|
| MUST FIX | Market data trust | V26 inserts sample numeric observations with source/method labels; E2E schema has 26 rows though DCS source says not imported. `MarketIntelligenceService` returns hardcoded employer lists, fallback demand and HIGH confidence. | Suppress/mark demo values as `DEVELOPMENT_FIXTURE`; remove unsupported defaults; import verified releases and calculate only documented metrics. |
| MUST FIX | Question/assessment consistency | Static `opt-N-M` orientation map vs editable `question_skill_mappings`; list submission not constrained to single type. | Version and validate questions/mappings; choose explicit construct and scoring; align UI/API; audit answer recalculation. |
| MUST FIX | Career crosswalk correctness | V26 maps same O*NET codes to multiple SkillPilot careers as HIGH confidence. | Verify occupation code/alias fit and represent one-to-many mapping as explicit ambiguity with rationale, not false certainty. |
| MUST FIX | Full student E2E | Current Playwright student spec stops after login/profile/support/admin block; no assessment→roadmap path. | Implement asserted end-to-end journey with deterministic test fixtures and persistence checks. |
| MUST FIX | Safe migration | Preflight blocks some destructive historical migrations but does not migrate populated legacy schemas; only explicit V10/12/13/15/16/17 guards exist. | Rehearse version-specific forward migration on representative snapshots; refuse unsupported source versions. |
| MUST FIX | Recovery | Backup can produce/verify native restore but schedule, off-host copy, retention, cutover and app-level check missing; successful isolated restore not rerun here. | Complete authenticated drill, operational backup policy and off-host restore procedure. |
| SHOULD FIX | AI factual grounding | Context builder creates 50-valued fallback match and default level values on missing data; prompt/response text is persisted. | Return not-enough-data, minimize prompts/log retention, and disclose live vs fallback. |
| SHOULD FIX | Matching score meaning | Weights and thresholds are hand-coded/configurable; confidence is evidence coverage, not probability; substring domain/role matching can misfire. | Validate ten-career data, add input validation and empirical review; retain deterministic engine until evidence supports recalibration. |
| SHOULD FIX | Import authenticity | `OFFICIAL_RELEASE` is assigned from operator flag, parser cannot authenticate origin. | Require provenance artifact/checksum, acquisition note and second-person review before publication. |
| SHOULD FIX | Operations/security | Default JWT secret fallback, no rate limit found, broad sensitive AI logs; incomplete endpoint authorization matrix. | Fail startup on weak production secret; add rate limits and privacy/security tests. |
| NICE TO HAVE | Simplification | 12 careers, 38 skills, 143 question-skill links, large admin architecture; demo target is ~10 careers. | Curate supported ten without deleting legacy records; hide deprecated catalog entries through status. |
| NICE TO HAVE | AI platform | Single Gemini provider; unused OpenAI env key but no OpenRouter/RAG/vector store. | Keep simple Gemini adapter and structured retrieval; no vector database yet. |
| DO NOT IMPLEMENT NOW | ML/vector complexity | Current corpus is small, structured and relational; no validated outcomes/data volume. | Do not replace V5 with ML or introduce embeddings/RAG absent measured need. |
| DO NOT IMPLEMENT NOW | Microservices | Current service/controller/repository modular monolith can support ten-career demonstration. | Keep monolith and isolate packages/contracts; no distributed architecture. |

## Migration impact and rollback principles

Do not edit historical V1–V33 migrations. Each Phase 1 data/schema change must be additive and forward-only where possible, tested from empty and V33 schemas, and exercised on anonymized copies representing each supported pre-V16 version. For mapping corrections, preserve old mappings and observations with retired/invalid provenance rather than deleting. Roll back application version only when schema remains backward compatible; otherwise restore a verified backup to a new schema and planned cutover target. Never roll back by deleting rows or rewriting Flyway history.

## Release gate

The demo gate is ten approved careers with reviewed skill requirements/crosswalks, a meaningful assessment whose answer effects are tested, trustworthy provenance states, full browser journey with persistence, and a verified backup restore. All numeric career-market claims need source/date/geography and documented method or must be absent.
