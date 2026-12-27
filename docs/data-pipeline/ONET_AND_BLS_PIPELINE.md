# O*NET 31.1 & BLS 2025 Data Pipeline Guide

Last verified: **2026-12-27** against `tools/data-pipeline/` and `backend/src/main/java/com/skillpilot/service/market/`.

---

## 1. Provider Strategy & Status

| Provider | Role | Status | Geography |
|---|---|---|---|
| **O*NET 31.1** | Occupational taxonomy, titles, descriptions, skills, knowledge, abilities, job zones | **Active** (release-file import + optional `/about/` API probe) | US classification / taxonomy |
| **BLS May 2025 OEWS** | Occupational employment & annual wage percentiles (P25, P50/median, P75) | **Active** (release-file import only; trigger endpoint returns `501`) | **US only** (non-US rejected) |
| **BLS 2025–2035 Projections** | Base/projected employment, % change, annual openings | **Active** (release-file import only) | **US only** |
| **Sri Lanka DCS** | Future local Sri Lankan labour-market context | **Deferred** (rejected with `400` on import) | LK (future) |
| **ESCO, Adzuna, ILOSTAT** | Legacy providers | **Retired** (historical DB provenance only; `410` on active test endpoints) | — |

> **Important:** Do **not** present U.S. BLS wages or projections as Sri Lankan or global statistics.

---

## 2. Local Raw Data Workspace (`local-data/`)

Raw official files are **never committed to Git**. `local-data/` is excluded locally via `.git/info/exclude`.

```text
local-data/
├── 01_raw/                               # Read-only official downloads (never modify)
│   ├── bls/
│   │   ├── oews_2025_may/                # national_M2025_dl.xlsx
│   │   ├── employment_projections_2025_2035/  # occupation.xlsx
│   │   └── crosswalks/                   # nem-onet-to-soc-crosswalk.xlsx
│   └── onet/                             # Official O*NET 31.1 release files (CC BY 4.0)
├── 02_extracted/
├── 03_working/
├── 04_validated/
├── 05_import_ready/                      # Normalized CSV/TSV files ready for Admin import
└── manifests/                            # SHA-256 checksum & provenance manifests
```

---

## 3. Running the Deterministic Python Extractors

### Prerequisites
- Python **3.10+**
- `pip install -r tools/data-pipeline/requirements.txt` (`openpyxl>=3.1.2,<4.0.0`)

### Running Extractors & Unit Tests
```powershell
# O*NET 31.1 unit tests
Push-Location tools\data-pipeline\onet
python -B -m unittest test_extract_onet.py -v
Pop-Location

# BLS 2025 unit tests
Push-Location tools\data-pipeline\bls
python -B -m unittest test_extract_bls.py -v
Pop-Location
```

### Data Semantics Enforced
- **BLS units:** Projection employment and annual openings are converted from thousands to **persons** (`× 1000`).
- **Suppressed values:** Markers (`*`, `**`, `#`, `—`, `-`, `n/a`, blank) are preserved as **missing (`None`)**, never `0`.
- **No fabricated aggregation:** Multiple mapped SOC codes emit separate provenance-tagged observations — never summed or averaged into fake career totals.
- **Wage percentiles:** `salaryRangeLow` / `medianSalary` / `salaryRangeHigh` correspond to **P25 / P50 / P75 percentiles**, never min/max salary ranges.
- **Annual openings ≠ growth:** Projected annual openings are kept strictly distinct from projected employment change.
- **O*NET license:** Preserve **CC BY 4.0** attribution metadata recorded in manifests.

---

## 4. Admin Import, Review & Publish Workflow

```mermaid
flowchart LR
    CSV[Import-Ready CSV/TSV] --> Preview[Release Import:<br/>Validate & Preview<br/>read-only]
    Preview --> Stage[Stage Validated Import<br/>PENDING_REVIEW]
    Stage --> Review[Staging & Review:<br/>Inspect confidence, version, diff;<br/>Approve individual records]
    Review --> Publish[Publish Center:<br/>Promote & Publish<br/>@Transactional]
    Publish --> Refresh[Immediate UI Refresh:<br/>Careers, Overview & Source Health]
```

See [External Data Import Guide](../architecture/EXTERNAL_DATA_IMPORT_GUIDE.md) and [Data Provenance & Source Health](../architecture/DATA_PROVENANCE_AND_SOURCE_HEALTH.md) for additional architectural context.
