# SkillPilot — Phase 2 Checkpoint C: BLS Labour-Market Foundation

Last updated: 2026-12-27
Branch: `develop` | Base HEAD: `8d6a8e6` | Schema: Flyway `V35` (no `V36` required) | Status: **CHECKPOINT C COMPLETE — Awaiting Review Before Checkpoint D**

---

## 1. Objective & Architecture

Built a deterministic Python extraction pipeline converting official **BLS May 2025 OEWS** (`national_M2025_dl.xlsx`) and **BLS 2025–2035 Employment Projections** (`occupation.xlsx`, Tables 1.2 & 1.10) into validated, import-ready CSVs under `local-data/05_import_ready/bls/` with full SHA-256 provenance manifests.

- **No schema changes required** — existing Flyway `V35` `market_observations`, `data_ingestion_runs`, and `BlsMarketAdapter` handle all fields cleanly.
- **No modifications to `local-data/01_raw/`.**
- **No changes to active `skillpilot` or `skillpilot_dev` databases.**
- **No `V26` synthetic records modified or deleted.**
- **No commits or pushes performed.**
- **`local-data/` remains excluded via `.git/info/exclude`.**

---

## 2. Files Created

- [extract_bls.py](../../tools/data-pipeline/bls/extract_bls.py) — deterministic extraction, suppressed-value preservation, unit normalization (`THOUSANDS → PERSONS × 1000`), and SHA-256 manifest generation.
- [test_extract_bls.py](../../tools/data-pipeline/bls/test_extract_bls.py) — unit & determinism tests (`3/3 PASS`).
- [BlsRealReleasePreviewTest.java](../../backend/src/test/java/com/skillpilot/service/market/BlsRealReleasePreviewTest.java) — Java preview validation against SkillPilot's `BlsMarketAdapter` (`1/1 PASS`).

### Generated Artifacts (git-excluded under `local-data/`)
- `local-data/03_working/bls/oews_may_2025_extract.json`
- `local-data/03_working/bls/projections_2025_2035_extract.json`
- `local-data/04_validated/bls/bls_mapping_review_report.json`
- `local-data/05_import_ready/bls/bls_oews_may_2025.csv` (`64` rows)
- `local-data/05_import_ready/bls/bls_projections_2025_2035.csv` (`32` rows)
- `local-data/manifests/bls_manifest.json`

---

## 3. Extraction & Validation Counts

| Metric | Count | Notes |
|---|---:|---|
| Target unique 6-digit SOC codes | `10` | `10/10` matched in both OEWS & Projections |
| OEWS rows scanned (`national_M2025_dl`) | `1,401` | U.S. national `PRIM_STATE=US`, `NAICS=000000` |
| OEWS suppressed cells | `0` | Suppressed tokens (`*`, `**`, `#`, `—`) preserved as `None`, never `0` |
| OEWS import-ready observations | **`64`** | `MEDIAN_SALARY`, `SALARY_RANGE_LOW` (P25), `SALARY_RANGE_HIGH` (P75), `EMPLOYMENT_COUNT` |
| Projections suppressed cells | `0` | Converted from **thousands** to `PERSONS` (`× 1000`) |
| Projections import-ready observations | **`32`** | `PROJECTED_GROWTH` (`PERCENT`) & `PROJECTED_ANNUAL_OPENINGS` (`OPENINGS_PER_YEAR`) kept distinct |
| Java `BlsMarketAdapter` validation | **`96/96`** | **`0` rejected, `0` duplicates, `OFFICIAL_RELEASE`, `isValid=true`** |

---

## 4. Occupational Mapping & Semantic Safeguards

- Overlapping SOC employment figures are **never summed or averaged** into fabricated career totals.
- Every observation carries explicit `(career_id, soc_code, geography=US, period_start, period_end, methodology, is_projection)`.
- `machine-learning-engineer` (`15-1221`, `15-2051`) and `cloud-devops-engineer` (`15-1299`, `15-1244`) remain clearly marked **`PROVISIONAL_ONE_TO_MANY`** (`confidence=MEDIUM`), replacing the erroneous `V26` mappings (`15-2099.01` Bioinformatics Technicians and `15-1254` Web Developers).
- **Important honest publication note:** Both CSVs are **validated and import-ready** and passed Java `BlsMarketAdapter` preview validation. Live staging/publication into a running MySQL `skillpilot_e2e` instance is deferred to Checkpoint F verification so no unapproved database mutations occur prematurely.

---

## 5. Verification Results

- **Python unit & determinism tests:** **`3/3 PASS`** (byte-identical SHA-256 outputs across consecutive runs).
- **Java `BlsMarketAdapter` validation (`BlsRealReleasePreviewTest`):** **`1/1 PASS`** (`64` OEWS + `32` Projections valid, `0` rejected, `0` duplicates).

---

## 6. Reproduction Commands

```powershell
python tools/data-pipeline/bls/extract_bls.py
python -m unittest discover -s tools/data-pipeline/bls -v
Set-Location backend; .\mvnw.cmd test -Dtest=BlsRealReleasePreviewTest
```

---

## 7. Ready for Checkpoint D?

Please confirm to proceed with **Checkpoint D — Legacy Logic Replacement** (updating legacy Javadoc in `MarketIntelligenceService.java`, removing dead `DCS` active branch in `MarketSourceHealthService.java`, updating `CsvImportService.java` sample CSV from `DCS`/`LKR`/`LK` to `BLS`/`USD`/`US`, and updating `MarketSnapshot.tsx` subtitles to reflect real source/period metadata).
