# Algorithm and Business Logic Audit

Last reviewed: 2026-12-27. The source implementation is authoritative. Status words below describe code presence; they do not claim predictive validity.

## Inventory

| Area | Status | Implementation |
|---|---|---|
| Career fit/ranking | IMPLEMENTED_AND_VERIFIED by unit/service tests | `CareerMatchingEngineV5` and five dimension calculators |
| Questionnaire response aggregation | PARTIALLY_IMPLEMENTED | Persistence is dynamic; orientation scoring is static ID-map logic; editable skill mappings are not consumed |
| Skill gap/readiness | IMPLEMENTED_AND_VERIFIED by tests | `SkillGapAnalysisEngine` |
| Roadmap generation | IMPLEMENTED_AND_VERIFIED by tests | `RoadmapGenerationEngine` plus persistence/adaptation in `RoadmapService` |
| Career taxonomy/import | PARTIALLY_IMPLEMENTED | release-file parse/preview/stage exists; official import provenance depends on operator-supplied classification |
| Market metrics | MOCK_OR_SYNTHETIC_DATA in initial seed; later imports can be reviewed | V26 contains hardcoded sample observations; service reads stored metrics |
| AI explanations/guidance | IMPLEMENTED_BUT_UNVERIFIED live | Gemini provider, prompt registry, validator and deterministic fallback |
| Student/admin analytics | IMPLEMENTED_BUT_UNVERIFIED product correctness | event ingest and aggregate services, tests for selected cases |

## Career matching

V5 is the active engine invoked by `CareerDiscoveryService`; repository search found no competing V4 engine on the active runtime path. V5 defaults: skill .35, interest .20, orientation .15, experience .15, education .15. A persisted active `MatchingConfiguration` can replace those weights. The engine renormalizes over dimensions with evidence and rounds/clamps the result to 0–100. Formula, all dimension calculations, ranking tie breaks and thresholds are in [Assessment and Matching Architecture](../architecture/ASSESSMENT_AND_MATCHING_ARCHITECTURE.md).

The response exposes fit, confidence, evidence coverage, strengths, gaps and generated explanation. The score is a hand-weighted heuristic. Confidence is another hand-coded evidence-coverage heuristic, not statistical uncertainty or calibrated probability. There is no learned model or outcomes-based calibration.

## Assessment and question mapping

The active V16 seed has 12 single-choice questions, 48 options and option-to-skill mapping rows. `QuestionnaireService` stores a list of selected option IDs but does not enforce one option for `single`. `CareerEvidenceService` statically maps the `opt-N-M` IDs to orientation dimensions and calculates hit-count rates. This feeds orientation fit. It does not use the database `question_skill_mappings` to set `UserSkill` levels, nor does answer processing produce a total test score. Questions therefore influence matching through orientation signals, while the admin-editable question-skill mappings are currently disconnected from this calculation. This inconsistency is a high-priority data-model and UX risk.

## Skill gaps

`SkillGapAnalysisEngine` takes career requirements and user skill levels (0–5, null means unassessed). For each assessed item, attainment is `min(currentLevel / requiredLevel, 1)`. Essential requirements have weight 2; supporting requirements weight 1. Overall readiness is weighted attainment over all requirements, so unassessed skills contribute no attainment and lower the overall score. Demonstrated readiness divides by assessed weights only. Evidence coverage is assessed requirement count / total count. Per-skill gap is `max(required-current,0)` and gap percent is gap / required ×100. Null current level yields null gap, preserving unknown separately from explicit zero.

Priority uses essentiality, gap size and prerequisite impact. Prerequisites that unlock downstream career requirements can be elevated. This differs from V5 skill fit's essential multiplier 1.25 and coverage measure; recommendation fit and readiness are intentionally separate but their UI wording must make that distinction clear.

## Roadmap generation

`RoadmapGenerationEngine` is deterministic and gap-driven. It accepts duration 3, 6 or 12 months and weekly hours 2–60. Weeks are 12/24/52. Available hours are duration weeks × weekly hours; the planning budget and weekly capacity each use an 85% factor. It loads active skill prerequisite edges and learning profiles (fallback 12 estimated hours per proficiency level + 4 validation hours; intermediate default difficulty). Candidate gaps are ordered by prerequisites, focus rank, priority, essential status, gap and name.

Each gap becomes generic LEARN/PRACTICE/BUILD/REVIEW tasks allocated 25%, 25%, 35% and remainder, split by max task hours (at most 3.5, with a lower cap for low weekly capacity). Tasks are scheduled into weeks without exceeding the 85% weekly capacity; over-budget/unfittable gaps are deferred. If nothing schedules, a generic benchmark capstone is created. Phases group scheduled milestones. Tasks are not necessarily linked to specific learning resources by this engine; resource discovery is a separate service. Descriptions and titles are template text, not personalized curricula. Replanning/progress preservation is implemented in `RoadmapService` and should retain completed work through stable identity; full E2E should verify it.

## Career market and calculations

`MarketIntelligenceService` displays latest rows by metric and geography; salary range and projected growth are not recomputed from raw provider releases in this service. Growth values are direct stored observations. V26 inserts hardcoded “initial authoritative” DCS/BLS/Adzuna values and future-dated labels; these are synthetic seed records, not evidence of imports. V33 updates provider status, but historical market rows remain. The same O*NET IDs are assigned to multiple SkillPilot careers in V26 (for example software/backend and data analyst/data scientist pairs), so high-confidence mappings need review. `MarketIntelligenceService` also returns hardcoded employer arrays by geography, defaulting demand to `STABLE` for LK or `RISING` otherwise when no observation exists, and emits `confidence=HIGH` for any non-empty observation set. These are misleading when represented as live, measured market facts.

## AI and analytics

AI is an explanation/guidance layer, not the matching or readiness engine. `AiContextBuilder` fetches deterministic match/gap/roadmap/market/resource context; `PromptTemplateRegistry` builds operation prompts; `GeminiAiProvider` calls Google's GenAI SDK with an HTTP fallback; `AiResponseValidator` parses structured output and checks prohibited guarantees/URLs. `AiOrchestratorService` falls back to deterministic explanation text when provider output fails. Provider is disabled by default. See [AI and Integration Readiness](AI_AND_INTEGRATION_READINESS.md).

Analytics code emits product events and aggregates product/admin indicators. These metrics are behavioral telemetry, not career-market evidence or model accuracy.

## Gaps and Phase 1 implications

1. Make question-to-orientation/skill relationships data-driven and versioned; enforce answer type cardinality.
2. Resolve placeholder/hardcoded profile fallback values and substring matching limitations; validate every dimension's input and tests.
3. Distinguish fit, readiness, evidence coverage and confidence in product language; do not call confidence probability.
4. Replace synthetic market seed observations with clearly classified fixtures and import-backed data; remove hardcoded employer lists and default demand states.
5. Review career crosswalks and uniqueness/ambiguity instead of assigning one taxonomy code to multiple unrelated records as `HIGH` confidence.
6. Define measurable acceptance tests for the ten demo careers before changing weights or replacing V5.
