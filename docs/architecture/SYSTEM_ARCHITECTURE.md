# System Architecture

Last reviewed: 2026-12-27. This document describes current source, not a deployment guarantee.

## Components

```mermaid
flowchart LR
  Student[Student / Admin browser] --> SPA[React 19 + TypeScript + Vite]
  SPA --> Proxy[Express development / API proxy]
  Proxy --> API[Spring Boot REST API]
  API --> Sec[JWT + Spring Security]
  Sec --> Services[Application services]
  Services --> DB[(MySQL + Flyway)]
  Services --> Gemini[Google Gemini provider, optional]
  Services --> SMTP[SMTP provider, configured]
  Services --> FileImport[Admin-reviewed O*NET / DCS release files]
```

The repository is a modular monolith. Spring MVC controllers define REST routes, services own business workflows, Spring Data repositories persist JPA entities, and DTOs form the API boundary. The React SPA consumes those endpoints through API client modules. There is no evidence that microservices are needed for the current demonstration.

## Technology and entry points

- Backend: Java 17, Spring Boot 3.2, Spring MVC, Spring Security, Hibernate/JPA, Flyway, MySQL connector, Google GenAI SDK.
- Frontend: React 19, TypeScript, Vite, Express proxy, Playwright for browser tests.
- Runtime entry points: `SkillPilotApplication`; frontend `App.tsx`/`server.ts`; root PowerShell and CMD launch scripts.
- Database schema: Flyway V1–V33. `ddl-auto: validate`; migrations are schema authority.
- External operations: optional Gemini calls, configured SMTP, O*NET connection test, and file-based O*NET/DCS preview/stage/import flows.

## Main request paths

1. Auth/profile requests go through auth/profile controllers and services; authenticated routes derive actor identity from `SecurityUser`.
2. Matching requests enter `CareerDiscoveryController` → `CareerDiscoveryService` → `CareerEvidenceService` → V5 calculators → recommendation history persistence.
3. Skill gaps enter `SkillGapService` → `SkillGapAnalysisEngine`, returning target-specific skill requirements and readiness diagnostics.
4. Roadmaps enter `RoadmapService` → `RoadmapGenerationEngine`, with tasks persisted and later updated through task mutation endpoints.
5. AI routes enter `AiController`/`AdminAiController` → `AiOrchestratorService` → `AiContextBuilder`/prompt registry → Gemini provider → response validator or deterministic fallback.
6. Admin data imports enter `AdminIngestionController` → provider parser/preview → stage run and records → review/publish services. File imports require an operator-provided release label and fixture flag.
7. Market views read stored observations. They do not need to call BLS/Adzuna; those providers are retired.

## Admin workspaces

The 14 workspaces are grouped in `AdminDashboardPage`/`AdminShell` into Catalog, Data, Operations and Intelligence, with URL workspace state. The prior report records browser tests for group navigation and deep links. The current E2E student test is smaller than a complete career journey.

## Boundaries and architecture risks

- `CareerEvidenceService` contains a large static option-ID mapping, so assessment content and runtime mapping can drift.
- `AiOrchestratorService` duplicates much of the cache/provider/validate/fallback/log workflow across operation types.
- Market service responses mix stored observations with hardcoded employer labels/default demand/confidence, a data-trust issue.
- `MarketIntelligenceService` source/metric queries should be profiled as history grows; current design reads full career observation lists.
- Ingestion has both legacy generic CSV and provider-specific release import paths; document which one is authoritative per provider.
- Admin system state and AI model toggles are in-memory properties in current process; persistence/restart semantics need verification before operational use.

## Tests and limits

Backend unit/integration tests use H2. Frontend tests assert API/state contracts. Playwright config has desktop project defaults and responsive specs create additional viewports. No Docker/Compose deployment stack is present in root file inventory. The running ports 8080 and 3000 during Phase 0 were already occupied by a default-profile backend and frontend, so the E2E browser suite was not rerun against them.
