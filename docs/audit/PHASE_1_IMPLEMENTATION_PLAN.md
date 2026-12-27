# Phase 1 Implementation Plan — Trusted Data and Ten-Career Demonstration

Last reviewed: 2026-12-27. This is a proposal, not authorization to start implementation. Phase 0 found concrete contradictions; owner review should set the supported ten careers and confirm source-release/licensing policy first.

## Goals and proposed ten-career shortlist

Demonstrate a coherent IT career journey for: Software Engineer, Backend Developer, Frontend Developer, Data Analyst, Data Scientist, Data Engineer, Machine Learning Engineer, Cloud / DevOps Engineer, Cybersecurity Analyst and AI Solutions Engineer. Current V16 also has UI/UX Designer and Business Intelligence Analyst; retain those records but mark demo scope separately. Product owner should confirm this selection and whether overlap among these roles is acceptable.

## Work order

### 0. Baseline and data contract (blocking)

- Freeze current `develop` at its Phase 0 starting commit and keep a copy of the existing safe E2E schema.
- Specify one canonical SkillPilot career ID per demo role; identify official O*NET code(s), alternate title, source release, review confidence and rationale. Do not reuse a code across distinct records without explicit many-to-one/one-to-many reasoning.
- Define metric types, geography, period, units, license and source release for every admitted market observation. Specify `OBSERVED`, `PROJECTED`, `ESTIMATE`, `DEVELOPMENT_FIXTURE`, and unavailable semantics.
- Decide whether the ten roles can use O*NET taxonomy only or whether another official classification/mapping is needed. Do not infer Sri Lankan salary/growth at career granularity without a source that supports it.

**Acceptance:** reviewed mapping and metric specification approved; no numeric source facts inferred from current V26 seeds.

### 1. Quarantine seeded synthetic market values and clean surface semantics

- Files: `V26__career_market_intelligence.sql` (historical; leave unchanged), new migration, `MarketIntelligenceService`, market DTOs, `MarketSnapshot.tsx`, source health DTO/service.
- New migration adds explicit `data_classification`/fixture status if current `methodology` cannot carry it cleanly, and marks existing V26 sample observations as `DEVELOPMENT_FIXTURE`/legacy seed. Keep rows and provenance; do not delete.
- Remove hardcoded employer lists, fallback demand values and unconditional HIGH confidence. Return unavailable/insufficient evidence when no valid observation exists.
- Preserve historical non-fixture observations and do not convert a retired provider row into current source health.

**Acceptance:** student UI never labels seed fixture as official/current/live; missing metrics are null with an explanatory state; tests cover classification and geography.

### 2. Validate O*NET release acquisition and occupation crosswalk

- Files likely: `OnetIngestionAdapter`, `CareerIngestionPipelineService`, provider-specific parser/service tests, external mapping entities/DTOs, `AdminIngestionController`, import UI.
- Verify supported official O*NET release schema, occupation title, alternate title, skills/knowledge/abilities/activities and license attribution from a supplied approved release sample. Keep API call as optional connectivity test only.
- Add explicit per-record validation: source release, valid SOC code, known/unique IDs, normalization, mapping ambiguity, valid SkillPilot career, duplicate detection and source hash. Missing fields should be rejected or surfaced, never filled with guessed mappings.
- Produce review preview and stage only; publish through reviewed transaction/audit path. Keep source record IDs and version in crosswalk.

**Acceptance:** representative release sample preview matches independently counted rows; malformed/duplicate/ambiguous rows reject; no import is called “official” absent provenance evidence; staging/publish requires authorized admin and creates audit events.

### 3. BLS acquisition and calculation methodology (conditional)

- Confirm licensing/public-domain attribution and exact current release files/schema before implementation; data must be U.S. geography only.
- Define a reviewed occupation crosswalk from SkillPilot roles to SOC and OES/projection occupation groups; preserve one-to-many ambiguity explicitly.
- Import annual median wages/employment counts and official projected growth/openings with publication period and source table. Do not derive unrelated vacancy demand from employment projections.
- Store raw source measure and derived display value with method/version; no unsupported global or Sri Lanka extrapolation.

**Acceptance:** each displayed BLS metric can be reconstructed from source row, release and formula; US values never appear as Sri Lankan values; stale/future/invalid periods reject.

### 4. DCS local data capability decision

- Current `SriLankaDcsMarketAdapter` handles reviewed tabular input but parser label is an operator declaration. Determine whether official DCS publication has career/occupation-resolution granularity for any desired metric. If it does not, do not invent career-specific DCS rows.
- Files likely: DCS parser and tests, `MarketIntelligenceService`, `MarketObservation`, source docs and student market UI.
- Keep DCS only for measures actually supported by the publication and preserve SLSCO code, sample, coverage, dates and methodology. If no role-level metric exists, show aggregate local context separately from individual occupation detail.

**Acceptance:** source schema validated, all uploaded records trace to publication/table, and no inferred per-career metric is represented as observed DCS data.

### 5. Assessment and career-skill remapping

- Files likely: question entities/DTOs, `QuestionnaireService`, `CareerEvidenceService`, orientation profile entities, V16 seed model (do not rewrite historical migration), admin question workspace, frontend assessment, new additive migration.
- Decide actual constructs (interests, work orientation, knowledge/skill self-assessment) and distinguish them. Make question-to-dimension mappings database-backed and versioned. Either use question-skill map to create explicit evidence with clear semantics or remove the UI claim that it affects scoring; do not turn preference into proficiency.
- Enforce question type cardinality and validate option count, active status and mapping completeness on publish. Keep historical answer mapping snapshots so old recommendation runs can be explained.
- Review 38 current skills against ten careers; merge/retire only through explicit migration and with user evidence preserved. Establish essentiality and levels via documented rubric, not arbitrary tuning.

**Acceptance:** each active question has a defined construct, score mapping, valid options and version; answer API rejects invalid cardinality/foreign options; sample answer profiles produce deterministic, explainable signal changes; no answer can silently set skill proficiency unless explicitly designed and disclosed.

### 6. Matching input validation and evidence explainability

- Files likely: `CareerDiscoveryService`, `CareerEvidenceService`, V5 calculator tests and match DTO/UI.
- Validate every skill level and career preference; distinguish missing, null and explicit zero; canonicalize categories rather than substring compare. Establish behavior for no career requirements, stale preferences and no assessment evidence.
- Keep current V5 scoring initially; add per-dimension calculated-input snapshots and tests for all missing-data combinations. Do not change weights until ten-career benchmark cases are reviewed.

**Acceptance:** stable results for fixed evidence/config/version; every result explains contributing evidence; user can see confidence is evidence coverage, not employment likelihood; invalid profile evidence is rejected or explicitly unavailable.

### 7. End-to-end demonstration and operations

- Expand Playwright student journey: registration or fixture login → profile/skills → assessment → matches → explanation → target → gaps → roadmap → resources/task progress → reload persistence.
- Expand admin journey for question/mapping preview, source release preview/stage/review/publish, data integrity, audit and source health.
- Keep database guard allowlist. Run only against `skillpilot_e2e` and confirm schema with the test guard. Add backup restore verification test against a generated isolated schema, not the application DB.

**Acceptance:** all journeys pass in isolated test stack at desktop/mobile; direct API unauthorized/ownership cases fail correctly; no route silently displays mock data; logs/console/network failures reviewed; a backup archive restores and passes app-level smoke checks.

## Dependencies

1. Product owner confirms ten careers and user outcomes.
2. Data owner approves O*NET/BLS/DCS source releases, licenses and source-retrieval evidence.
3. Phase 1 baseline data contract gates new schema/API work.
4. Migration and seed quarantine precede UI trust labels.
5. Assessment mapping choices precede weight/calibration work.
6. Provider data and source mapping precede recommendation benchmark changes.
7. Browser journey and restore drill are final release gates.

## Migration, API and rollback

All schema work uses new forward-only Flyway versions; do not modify V1–V33. Support empty schema and current V33, and explicitly block unsupported populated legacy source versions until their backfill plan is tested. Add API fields compatibly and preserve old response readers until frontend deploy is coordinated. Seed corrections should be additive/versioned and idempotent, retaining old observations/answers with explicit historical classification. On failure, stop import transaction, retain source file hash/error summary without leaking raw PII, and roll back the application only if backward compatible. For irrecoverable schema issues, restore verified backup to a new isolated schema, validate application, then execute a separately approved cutover.

## Test requirements

- Unit tests for each parser, normalization, dedupe, units, boundaries and source lifecycle.
- Migration tests from empty, V33, and representative blocked legacy versions with data preservation assertions.
- Repository tests for uniqueness/FK/ambiguous crosswalk and immutable snapshots.
- Service tests for match score/coverage and assessment mapping versions.
- API auth, validation, ownership and admin audit tests.
- E2E full student/admin journeys and mobile breakpoints.
- Controlled provider integration tests only with approved data/credentials; report actual provider output separately from fixtures.
- Native backup + isolated restore + application smoke test.
