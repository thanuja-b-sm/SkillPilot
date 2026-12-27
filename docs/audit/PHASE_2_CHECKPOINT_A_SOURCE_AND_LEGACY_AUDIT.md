# SkillPilot — Phase 2 Checkpoint A: Source & Legacy Logic Audit

Last updated: 2026-12-27
Branch: `develop` | HEAD: `8d6a8e6` | Schema: Flyway `V35` | Status: **CHECKPOINT A COMPLETE — Awaiting Review Before Checkpoint B**

---

## 1. Repository & Local Workspace Verification

| Check | Result |
|---|---|
| Active branch | `develop` |
| HEAD commit | `8d6a8e6` (`docs(phase1): add Checkpoint A baseline and Phase 1 completion reports`) |
| Working tree | Clean (0 modified, 0 untracked files) |
| `local-data/` exclusion | **Verified ignored** via `.git/info/exclude:8:/local-data/` |
| Original `01_raw` files | **Untouched** (read-only inspection only) |
| Active `skillpilot` / `skillpilot_dev` DBs | **Untouched** |

---

## 2. Official Local Source Inventory (`local-data/01_raw/`)

### A. O*NET 31.1 Database (`local-data/01_raw/onet/`)
- **Release confirmed from `Read Me.txt`:** `O*NET 31.1 Database — December 2026 Release`
- **License:** Creative Commons Attribution 4.0 International (`https://www.onetcenter.org/license_db.html`)
- **Files present:** **50 files** (49 CSV files + `Read Me.txt`)
- **Key files selected for Phase 2 ingestion** *(not importing every auxiliary reference table indiscriminately)*:

| File | Rows | Key Columns | Role in SkillPilot |
|---|---:|---|---|
| `occupation_data.csv` | `1,016` | `O*NET-SOC Code`, `Title`, `Description` | Canonical occupational taxonomy |
| `job_titles.csv` | `54,295` | `O*NET-SOC Code`, `Title`, `Job Title`, `Short Title`, `Source(s)` | Alternate titles / aliases for normalization |
| `essential_skills.csv` | `18,200` | `O*NET-SOC Code`, `Element ID`, `Element Name`, `Scale ID`, `Data Value`, `Recommend Suppress`, `Not Relevant` | Core occupational skill ratings (Importance/Level) |
| `knowledge.csv` | `60,060` | Same rating schema | Knowledge requirements |
| `abilities.csv` | `94,640` | Same rating schema | Abilities (optional enrichment / detail view) |
| `work_activities.csv` | `74,702` | Same rating schema | General work activities (optional detail view) |
| `software_skills.csv` | `31,821` | `O*NET-SOC Code`, `Workplace Example`, `Hot Technology`, `In Demand` | Technology / tool skills mapping |
| `task_statements.csv` | `18,838` | `O*NET-SOC Code`, `Task ID`, `Task`, `Task Type` | Core vs. supplemental occupation tasks |
| `job_zones.csv` | `923` | `O*NET-SOC Code`, `Job Zone` | Education/preparation level context |
| `related_occupations.csv` | `18,460` | `O*NET-SOC Code`, `Related O*NET-SOC Code`, `Relatedness Tier`, `Index` | Adjacent career exploration |

### B. BLS May 2025 OEWS (`local-data/01_raw/bls/oews_2025_may/`)
- **File:** `national_M2025_dl.xlsx` (`289,615 bytes`, SHA-256: `852250997CEFF9B721FF68F63E877D818F9C1EC8B1B69DD367958FAEDD5282B2`)
- **Primary sheet:** `national_M2025_dl` (`1,402` rows × `32` columns; U.S. national `AREA=99`, `AREA_TITLE='U.S.'`, `PRIM_STATE='US'`, cross-industry `NAICS='000000'`).
- **Contains:** `OCC_CODE`, `OCC_TITLE`, employment counts, mean & percentile annual/hourly wages. *(Exact May 2025 OEWS column definitions confirmed in sheet `'Field Descriptions'`.)*

### C. BLS 2025–2035 Employment Projections (`local-data/01_raw/bls/employment_projections_2025_2035/`)
- **File:** `occupation.xlsx` (`413,911 bytes`, SHA-256: `3C3DFEB1EB0B151884A3937CF288D869EDB4E85EE06C0845958E54D6AF9F8F5F`)
- **Relevant sheets:**
  - `Table 1.2` (`1,119` rows × `17` cols): 2025 employment, 2035 projected employment, numeric & percent change 2025–35, median annual wage 2025 (units: **employment in thousands** — must multiply by `1,000` when normalizing to `PERSONS`!).
  - `Table 1.10` (`1,117` rows × `14` cols): occupational separations and **annual openings** projected 2025–35 *(distinct from newly created jobs!)*.

### D. BLS O*NET-SOC to SOC Crosswalk (`local-data/01_raw/bls/crosswalks/`)
- **File:** `nem-onet-to-soc-crosswalk.xlsx` (`94,441 bytes`, SHA-256: `CF3C6E6CF1198F9896A0E280C7503F6CC2202BE0660D5DECFF9C4562C78556E3`)
- **Header date:** `As of 08/27/2026`
- **Primary sheet:** `Crosswalk` (`1,001` rows × `10` cols; maps O*NET-SOC 2019 Taxonomy codes to 2025 National Employment Matrix / SOC codes with OOH coverage).

> **Blocker / Missing Dataset Note:** None of the four required official releases are missing. All four official releases are present locally and verified by internal headers and `Read Me.txt`. Only **Sri Lanka DCS** remains intentionally **deferred**.

---

## 3. Legacy & Obsolete Logic Audit Matrix

| Location | Legacy / Obsolete Behavior | Still Used? | Influence | Replacement Plan |
|---|---|---|---|---|
| `MarketIntelligenceService.java` (line 24 Javadoc) | Comments still mention legacy Sri Lanka `DCS > ILOSTAT > Admin Verified CSV` precedence | Comment only | Confusing docs | Update Javadoc to Phase 2 U.S. `ONET` + `BLS` model |
| `MarketIntelligenceService.java` (`topEmployers`) | Returns empty list; field kept for DTO compatibility | DTO field | None (safe) | Keep empty list until a real employer source exists; never fabricate |
| `CsvImportService.java` (lines 304–305) | Sample template CSV still uses hardcoded `DCS`/`LKR`/`LK` example values | Admin sample template | Low (example text) | Replace example CSV with explicit `BLS`/`USD`/`US` template tagged as format example |
| `MarketSourceHealthService.java` (lines 297–309) | Unreachable `else` branch for active `DCS` (`recommendedAction = "Import an official Sri Lanka DCS..."`) | Dead branch | Low | Remove dead `DCS` active branch; `DCS` already handled by `DEFERRED_SOURCES` |
| `SriLankaDcsMarketAdapter.java` | Full active-style adapter still registered as Spring bean while `DCS` is deferred | Injected for `DEFERRED` check | Low | Retain cleanly as dormant/deferred adapter for future Phase 3+ LK integration (do not delete) |
| `V26` synthetic `market_observations` (`26` rows) | Seeded fake `DCS`/`BLS`/`ADZUNA` numbers | Quarantined by `V34` (`DEVELOPMENT_FIXTURE`) | Excluded from student API | **Preserve rows** for history; replace live display with genuine ingested BLS May 2025 OEWS + 2025–2035 Projections observations |
| `V26` `career_external_mappings` | Shared/ambiguous `ONET` codes (`15-1252.00`, `15-1254.00`, `15-2051.01`) | Flagged by `V34` (`AMBIGUOUS_SHARED_CODE`) | Crosswalk uncertainty | Replace/supplement via **reviewed** O*NET 31.1 + BLS `nem-onet-to-soc-crosswalk.xlsx` mappings with explicit rationale & confidence |
| `MarketSnapshot.tsx` (line 262) | Subtitle `"Historical US observation"` / `"DCS Labour Force Survey"` | Active UI | Minor copy mismatch | Display actual source name, release period (`May 2025 OEWS`, `2025–2035 Projections`), and geography from API provenance |
| `OnetIngestionAdapter.java` | Expects simplified custom CSV (`soc_code,title,description,category,job_zone`) | Active importer | **Gap:** cannot directly ingest raw O*NET 31.1 multi-file CSVs | Build a reproducible preprocessing/normalization script in `local-data/02_extracted → 05_import_ready` + manifest generator emitting import-ready CSV/TSV validated by the backend pipeline |
| `BlsMarketAdapter.java` | Expects normalized flat CSV (`career_id,soc_code,metric_type,value,...`) | Active importer | **Gap:** raw BLS files are `.xlsx` with thousands units | Build deterministic Python normalization scripts producing `05_import_ready/` BLS OEWS + Projections CSVs with exact SHA-256 manifests and feed them through `preview → stage → review → publish` |

---

## 4. Proposed Replacement Architecture & Migration Strategy

```text
local-data/01_raw/  (READ-ONLY official files + SHA-256 manifests)
        │
        ▼  [Python extraction & normalization scripts — reproducible, logged]
local-data/03_working/ & 04_validated/  (crosswalk resolution, unit conversion, suppress/null checks)
        │
        ▼  [Import-ready normalized CSV/TSV + JSON provenance manifest]
local-data/05_import_ready/
        │
        ▼  [Backend preview → stage → admin review → publish (idempotent)]
MySQL (isolated skillpilot_e2e first; never auto-touch active skillpilot)
        │
        ▼  [Central Services: MarketIntelligenceService, CareerDiscoveryService, AiContextBuilder]
Student UI, Admin Panel, Career Matching (decoupled from market stats), AI Context
```

### Key Design Decisions (Proposed for Approval)

1. **No giant raw-Excel dependency inside Spring Boot:** Use deterministic, audited Python extraction scripts reading `01_raw/` → writing `05_import_ready/` normalized CSVs + SHA-256 provenance manifests. Keep Spring Boot importing clean, validated, versioned CSV/TSV via existing `OnetIngestionAdapter` and `BlsMarketAdapter`.
2. **Unit normalization explicit and lossless:** Convert BLS Table 1.2 / 1.10 employment values (`in thousands`) to `PERSONS` (`× 1000`), keeping the original raw sheet/row reference and unit in the manifest.
3. **One-to-many career mappings allowed where honest:** Never force an artificial 1:1 mapping for roles like `Cloud / DevOps Engineer`, `Backend Developer`, or `AI Solutions Engineer` — record explicit rationale and `mapping_confidence` in `career_external_mappings`.
4. **Preserve all historical `V26` rows:** Keep `V26` `DEVELOPMENT_FIXTURE` rows intact and quarantined; genuine `OFFICIAL_RELEASE` observations from May 2025 OEWS and 2025–2035 Projections live alongside them with explicit `data_classification = 'OFFICIAL_RELEASE'`.
5. **No schema churn beyond what's strictly needed:** Prefer existing `V35` tables (`careers`, `career_external_mappings`, `career_aliases`, `market_observations`, `market_source_metadata`, `data_ingestion_runs`, `staged_career_records`). Add a forward-only `V36` migration **only** if needed for source-file/manifest metadata or extra projection columns.

---

## 5. Ready for Checkpoint B?

Please review and confirm to proceed with **Checkpoint B — O*NET 31.1 Occupational Foundation** (extracting and validating the 10 primary demo careers + retained 2 careers against `01_raw/onet/` and `nem-onet-to-soc-crosswalk.xlsx`, producing `05_import_ready/` files + SHA-256 manifest, testing idempotent staging/import against `skillpilot_e2e`, and delivering `docs/audit/PHASE_2_CHECKPOINT_B_ONET_IMPLEMENTATION.md`).
