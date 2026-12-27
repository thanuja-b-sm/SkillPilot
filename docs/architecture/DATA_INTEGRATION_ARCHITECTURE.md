# Data Integration Architecture

## Provider decision

The active data plan is limited to two authoritative sources with distinct jobs:

1. **O*NET Database** for occupation profiles, skills, work activities and career taxonomy. Prefer the downloadable official database as a reviewed local import because it can be used without making every student request depend on a provider call. The official O*NET Resource Center currently lists release 31.1 and downloadable CSV/JSON/SQL formats under a Creative Commons license; attribution and license conditions still apply. O*NET Web Services are free but require an approved developer account, use best-effort service, and require attribution. For this product, the database download is the stable acquisition path, with Web Services reserved for an explicit configured live connection test. References: [O*NET Database](https://www.onetcenter.org/database.html), [O*NET Web Services overview](https://services.onetcenter.org/about), [O*NET data license](https://services.onetcenter.org/help/license_data).
2. **Sri Lanka Department of Census and Statistics (DCS)** for Sri Lankan labor-force context and occupation classification. DCS publishes quarterly Labour Force Survey material, annual reports and the SLSCO-08 occupation classification. The current application has no DCS API adapter. Treat DCS as reviewed published-data imports with release/date/geography metadata, never as a live API. References: [DCS Labour Force Survey](https://www.statistics.gov.lk/LabourForce/), [DCS Labour Force Survey catalog](https://nada.statistics.gov.lk/index.php/catalog/490).

This keeps local career information distinct from local labor-market evidence. O*NET is U.S.-origin occupation evidence and must not be described as Sri Lankan labor-market statistics. DCS material is official local context but does not provide a current machine-readable occupation/skill API in the inspected sources.

## Evaluated alternatives

| Candidate | Cost/access | Coverage and fit | Decision |
|---|---|---|---|
| ESCO | European Commission states ESCO can be reused free; downloadable formats include CSV, RDF, ODS, XML and JSON-LD | Broad multilingual EU occupation/skills taxonomy; version 1.2.1 is dated 2025-12-10 on the official download page | Retire as an active provider for this update because it overlaps the O*NET taxonomy and is less aligned with the Sri Lanka-first market context. Preserve historical mappings and observations. Source: [ESCO downloads](https://esco.ec.europa.eu/en/use-esco/download), [ESCO reuse FAQ](https://esco.ec.europa.eu/en/about-esco/faq?page=3). |
| BLS | Public API; v1 has a 25-query/day unregistered limit, registered v2 lists 500/day and requires registration | High-quality U.S. statistics, not Sri Lankan coverage; series IDs and interpretation add maintenance work | Retire from active enrichment because it duplicates a U.S. market path and does not serve the main geography. Preserve existing BLS observations. Source: [BLS API FAQ](https://www.bls.gov/developers/api_faqs.htm). |
| Adzuna | API gives a free key, but the free tier is described as evaluation; other use may need a commercial license | Its current application explicitly excludes LK; job listings/vacancy coverage is not official local employment evidence | Retire from active enrichment: weak Sri Lanka fit and future license ambiguity. Preserve existing observations under their historical source. Source: [Adzuna terms](https://developer.adzuna.com/docs/terms_of_service). |
| ILOSTAT | No dedicated adapter or tested connection was found in the application | Useful international labor statistics, but no established ingestion or mapping path here | Do not list as configured or healthy; preserve historical rows if present. |

## Current implementation state

Only **O*NET** and **Sri Lanka DCS** are active providers:

- `BlsMarketAdapter`, `AdzunaMarketAdapter`, and `EscoIngestionAdapter` have been removed from the active Spring context and configuration (`application.yml`, `backend/.env.example`).
- `MarketSourceScheduler` inspects active sources (`ONET`, `DCS`) only.
- `OnetIngestionAdapter` implements `ExternalDataProvider`, provides an optional `/about/` API connectivity probe when `ONET_API_KEY` is configured, and parses official O*NET downloadable TSV/CSV files with SOC validation (`^\d{2}-\d{4}\.\d{2}$`), duplicate detection, and change detection (`NEW`/`UPDATED`/`UNCHANGED`). The synthetic `"Specialist 1..120"` generator has been removed.
- `SriLankaDcsMarketAdapter` implements `ExternalDataProvider` as a reviewed file-import-only provider (`LK` geography strictly enforced, date range validation, duplicate detection, SLSCO-08 metadata). The hard-coded single-career stub has been removed.
- Unified ingestion endpoints (`POST /api/admin/ingestion/imports/preview`, `/preview-text`, `/stage`, `/stage-text`) enforce read-only previews and explicit staging/review/publish with `DEVELOPMENT_FIXTURE` tagging when fixtures are used.
- `AdminMarketImportController` rejects `apply=true` on upload/preview requests.
- Legacy retired provider trigger/test routes return HTTP `410 Gone` (`GlobalExceptionHandler` preserves `ResponseStatusException`).

Historical observations and mappings for ESCO, BLS, Adzuna and ILOSTAT remain in place. They are not deleted or silently relabeled. Their source name is historical provenance, not a claim that the provider is still active.

## Truthful source lifecycle

Source status must describe one of these independent states: `LIVE_CONNECTION_VERIFIED`, `LOCAL_DATASET_AVAILABLE`, `DATASET_NOT_IMPORTED`, `NOT_CONFIGURED`, `AUTHENTICATION_FAILED`, `RATE_LIMITED`, `PROVIDER_UNAVAILABLE`, `UNSUPPORTED_GEOGRAPHY`, or `RETIRED`. A live connection test does not mean data has been imported; a prior successful import does not mean the provider is currently reachable. Source status endpoints must not run expensive provider downloads or AI generations.

## Import lifecycle

1. Acquire a public source release or authorized export.
2. Record source, release, geography, published/retrieved dates and license/attribution.
3. Validate fields and references.
4. Normalize occupation and skill records and detect duplicate source IDs.
5. Stage changes with explicit new/updated/unchanged counts.
6. Review unmapped or changed records.
7. Publish approved rows only.
8. Keep historical observations immutable and record the new ingestion run.

Until the release-specific importer exists, do not invoke a hard-coded catalog method and claim a successful external ingestion.
