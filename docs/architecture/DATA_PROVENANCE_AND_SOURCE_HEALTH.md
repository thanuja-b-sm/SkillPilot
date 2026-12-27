# Data Provenance and Source Health

## Active vs Retired Providers

- **Active:** `ONET` (occupation & skills taxonomy), `DCS` (Sri Lanka Department of Census and Statistics — LK labour-market context).
- **Retired:** `ESCO`, `BLS`, `ADZUNA`, `ILOSTAT` (no active HTTP clients, no scheduled checks, HTTP `410 Gone` on legacy trigger/test routes; historical observations & provenance retained verbatim).

## Truthful Provider Status Lifecycle

| Status | Meaning |
|---|---|
| `NOT_CONFIGURED` | Optional API key (`ONET_API_KEY`) is not set; downloadable release-file import remains available. |
| `CONNECTION_VERIFIED` | Live `/about/` check succeeded with configured credentials. Does not imply data was imported. |
| `AUTHENTICATION_FAILED` | Live API rejected credentials (e.g., HTTP `401`/`403`). |
| `DATASET_NOT_IMPORTED` | Provider is active (e.g., `DCS`) but no official dataset has been imported yet. |
| `IMPORTED` | A non-fixture release import completed successfully. |
| `IMPORT_FAILED` | Most recent import attempt failed validation or persistence. |
| `RETIRED` | Provider is inactive; historical data remains preserved with original attribution. |

## Freshness & Operational Metrics (`MarketSourceHealthService`)

Each source-health response reports live database-derived values:
- `acquisitionMode`: `RELEASE_FILE_IMPORT_WITH_OPTIONAL_API` (`ONET`), `RELEASE_FILE_IMPORT_ONLY` (`DCS`), or `RETIRED`.
- `freshnessStatus`: `CURRENT`, `STALE` (>365 days for O*NET, >180 days for DCS), `UNKNOWN`, `NOT_IMPORTED`, or `RETIRED`.
- `latestImportedRelease` & `lastImportedAt`: derived from the latest `COMPLETED` `data_ingestion_runs` entry.
- `publishedRecordCount`: live count of `career_external_mappings` (`ONET`) or `market_observations` (`DCS`/historical).
- `pendingReviewCount`: live count of `PENDING_REVIEW` `staged_career_records`.
- `failedRunCount`: live count of `FAILED` `data_ingestion_runs`.
- `recommendedAction`: concise operator guidance based on actual state.

## Provenance Preservation

- Uploaded release payloads carry a SHA-256 checksum (`data_ingestion_runs.checksum`), `source_version`, and explicit `DEVELOPMENT_FIXTURE` tagging when fixtures are used.
- `MarketObservation` rows are append-only and keep original `source`, `source_external_id` (e.g., SLSCO-08), `source_version`, `geography`, `period_start`, `period_end`, `methodology`, and `retrieved_at`.
- Foreign observations are never substituted for missing Sri Lanka (`LK`) observations.
