# External Data Import Guide (O*NET & Sri Lanka DCS)

## Unified Workflow

1. Navigate to **Admin → Data → Data Ingestion & Releases** (`/admin?workspace=ingestion`).
2. Select **Release Import (Preview -> Stage)**.
3. Choose provider (`ONET` or `DCS`), enter the official release identifier (e.g., `31.1` or `LFS-2026-Q2`), and check **Dev Fixture** only when testing synthetic fixtures.
4. Click **Validate & Preview (Read-Only)** (`POST /api/admin/ingestion/imports/preview` or `/preview-text`). Zero database writes occur.
5. Inspect validation issues, duplicates, and `NEW`/`UPDATED`/`UNCHANGED` counts.
6. Click **Stage Validated Import** (`POST /api/admin/ingestion/imports/stage` or `/stage-text`). Records are hashed (SHA-256), logged in `data_ingestion_runs`, and audited.
7. For `ONET` records, review and approve rows in **Staged Queue**, then promote explicitly in **Publish Center**.

## Supported Formats

### O*NET (`TSV` or `CSV`)
Required columns: `O*NET-SOC Code` (or `soc_code`/`external_id`, format `NN-NNNN.NN`), `Title`, `Description`.  
Optional columns: `Category`, `Job Zone` (`1`–`5`), `Alternate Titles` (`;`-delimited), `Skills` (`Name:Level:Essential`, `;`-delimited).

### Sri Lanka DCS (`CSV` or `TSV`)
Required columns: `career_id`, `metric_type`, `value`, `geography` (**must equal `LK`**).  
Optional columns: `slsco_code`, `text_value`, `unit`, `currency`, `period_start` (`YYYY-MM-DD`), `period_end` (`YYYY-MM-DD`, must be `>= period_start`), `sample_size`, `coverage`, `methodology`, `confidence`.  
Allowed `metric_type` values: `MEDIAN_SALARY`, `SALARY_RANGE_LOW`, `SALARY_RANGE_HIGH`, `EMPLOYMENT_COUNT`, `EMPLOYMENT_TREND`, `UNEMPLOYMENT_RATE`, `LABOUR_FORCE_PARTICIPATION`.

## Guardrails

- `AdminMarketImportController` rejects `apply=true` on upload/preview endpoints.
- Legacy synthetic `POST /api/admin/ingestion/trigger` returns `410 Gone` for retired providers (`ESCO`, `BLS`, `ADZUNA`, `ILOSTAT`) and `501 Not Implemented` for automated pulls of `ONET`/`DCS`.
- Test fixtures (`backend/src/test/resources/fixtures/`) are strictly labeled `DEVELOPMENT_FIXTURE` and never mark official provider metadata as `IMPORTED`.
