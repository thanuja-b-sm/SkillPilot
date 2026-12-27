# SkillPilot — Phase 2 Checkpoint B: O*NET 31.1 Occupational Foundation

Last updated: 2026-12-27
Branch: `develop` | Base HEAD: `8d6a8e6` | Schema: Flyway `V35` | Status: **CHECKPOINT B COMPLETE — Awaiting Review Before Checkpoint C**

---

## 1. Objective & Architecture

Established a reproducible, deterministic preprocessing pipeline converting official **O*NET 31.1 (December 2026 Release, CC BY 4.0)** CSVs under `local-data/01_raw/onet/` into validated intermediate JSONs and backend-compatible import-ready CSV under `local-data/05_import_ready/onet/`, with full SHA-256 provenance manifests.

- **No changes to historical migrations `V1–V35`.**
- **No modifications to `local-data/01_raw/`.**
- **No changes to active `skillpilot` or `skillpilot_dev` databases.**
- **No commits or pushes performed.**
- **`local-data/` remains excluded via `.git/info/exclude`.**

---

## 2. Pipeline Files Created

- [extract_onet.py](../../tools/data-pipeline/onet/extract_onet.py) — deterministic extraction, validation, crosswalk enrichment, and SHA-256 manifest generator.
- [test_extract_onet.py](../../tools/data-pipeline/onet/test_extract_onet.py) — unit and determinism tests (`4/4 PASS`).
- [OnetRealReleasePreviewTest.java](../../backend/src/test/java/com/skillpilot/service/market/OnetRealReleasePreviewTest.java) — Java preview validation against SkillPilot's actual `OnetIngestionAdapter` (`PASS`, skips cleanly when `local-data/` is absent).

### Outputs Generated (git-excluded under `local-data/`)
- `local-data/03_working/onet/`: `essential_skills.json`, `knowledge.json`, `abilities.json`, `work_activities.json`, `software_skills.json`, `task_statements.json`, `related_occupations.json`, `job_zones.json`.
- `local-data/04_validated/onet/career_mapping_report.json` (12 careers enriched with BLS `nem-onet-to-soc-crosswalk.xlsx` matches).
- `local-data/05_import_ready/onet/onet_31_1_occupations.csv` (12 unique target O*NET-SOC occupations formatted for `OnetIngestionAdapter`).
- `local-data/manifests/onet_31_1_manifest.json` (input + output SHA-256 checksums, release & CC BY 4.0 attribution).

---

## 3. Extraction & Validation Counts (Real O*NET 31.1 Release)

| Metric | Count | Notes |
|---|---:|---|
| Valid occupations in full O*NET 31.1 release | `1,016` | `0` rejected, `0` duplicates |
| Target unique O*NET-SOC codes (12 careers) | `12` | All present in `occupation_data.csv` |
| Essential skill rows (`IM` & `LV` preserved separately) | `240` | `4` `Recommend Suppress = Y` flagged |
| Knowledge rows | `792` | `35` suppressed flagged |
| Abilities rows | `1,248` | `1` suppressed flagged |
| Work activities rows | `984` | `13` suppressed flagged |
| Software skill rows | `2,695` | `Hot Technology` & `In Demand` flags preserved |
| Task statement rows | `245` | `Task ID` & `Task Type` preserved |
| Related occupation rows | `240` | `Relatedness Tier` preserved |
| Job zone records | `12` | Official job zone values |
| Import-ready CSV validated by Java `OnetIngestionAdapter` | **`12`** | **`0` rejected, `0` duplicates, `isValid=true`** |

*Note on scales:* The import-ready CSV uses **only non-suppressed, relevant `IM` (Importance)** scale rows for `Skills` — never mixing `IM` and `LV` (Level) scales.

---

## 4. Twelve-Career Mapping Outcomes & Critical V26 Errors Caught

| Career ID | Demo Scope | O*NET 31.1 Code(s) | Type | Confidence | Status |
|---|---|---|---|---|---|
| `software-engineer` | `PRIMARY_DEMO` | `15-1252.00` | `EXACT_SINGLE` | `HIGH` | `VERIFIED_AGAINST_31_1` |
| `backend-developer` | `PRIMARY_DEMO` | `15-1252.00` | `MANY_TO_ONE_SPECIALIZATION` | `MEDIUM` | `PENDING_REVIEW` (shared code) |
| `frontend-developer` | `PRIMARY_DEMO` | `15-1254.00` | `SPECIALIZATION_SINGLE` | `MEDIUM` | `VERIFIED_AGAINST_31_1` |
| `data-analyst` | `PRIMARY_DEMO` | `15-2051.01`, `15-2041.00` | `ONE_TO_MANY` | `MEDIUM` | `PENDING_REVIEW` |
| `data-scientist` | `PRIMARY_DEMO` | `15-2051.00` | `EXACT_SINGLE` | `HIGH` | `VERIFIED_AGAINST_31_1` |
| `data-engineer` | `PRIMARY_DEMO` | `15-1243.00`, `15-1243.01` | `ONE_TO_MANY` | `MEDIUM` | `PENDING_REVIEW` |
| `machine-learning-engineer` | `PRIMARY_DEMO` | `15-1221.00`, `15-2051.00` | `ONE_TO_MANY` | `LOW` | **`REQUIRES_CORRECTION_FROM_V26`** |
| `cloud-devops-engineer` | `PRIMARY_DEMO` | `15-1299.08`, `15-1244.00` | `ONE_TO_MANY` | `MEDIUM` | **`REQUIRES_CORRECTION_FROM_V26`** |
| `cybersecurity-analyst` | `PRIMARY_DEMO` | `15-1212.00` | `EXACT_SINGLE` | `HIGH` | `VERIFIED_AGAINST_31_1` |
| `ai-solutions-engineer` | `PRIMARY_DEMO` | `15-1221.00`, `15-1252.00` | `ONE_TO_MANY` | `LOW` | `PENDING_REVIEW` |
| `ui-ux-designer` | `RETAINED_OUT_OF_SCOPE` | `15-1255.00` | `EXACT_SINGLE` | `HIGH` | `VERIFIED_AGAINST_31_1` |
| `bi-analyst` | `RETAINED_OUT_OF_SCOPE` | `15-2051.01` | `EXACT_SINGLE` | `HIGH` | `VERIFIED_AGAINST_31_1` |

### Critical `V26` Mapping Errors Identified
1. **`machine-learning-engineer`:** `V26` mapped this to **`15-2099.01`**, which in official O*NET 31.1 is **`Bioinformatics Technicians`**!
2. **`cloud-devops-engineer`:** `V26` mapped this to **`15-1254.00`** (`Web Developers`) instead of systems/infrastructure roles (`15-1299.08` / `15-1244.00`).

---

## 5. Verification Results

- **Python pipeline & determinism tests (`python -m unittest discover -s tools/data-pipeline/onet -v`):** **`4/4 PASS`** (confirmed byte-identical SHA-256 outputs across two consecutive runs).
- **Java adapter validation (`.\mvnw.cmd test -Dtest=OnetRealReleasePreviewTest`):** **`1/1 PASS`** (`12` valid rows, `0` rejected, `0` duplicates, `OFFICIAL_RELEASE`).
- **`git status -s`:** Confirmed zero files leaked from `local-data/`.

---

## 6. Reproduction Commands

```powershell
# 1. Extract, normalize, validate & generate SHA-256 manifest
python tools/data-pipeline/onet/extract_onet.py

# 2. Run pipeline unit + determinism tests
python -m unittest discover -s tools/data-pipeline/onet -v

# 3. Validate import-ready CSV via SkillPilot's Java OnetIngestionAdapter
Set-Location backend
.\mvnw.cmd test -Dtest=OnetRealReleasePreviewTest
```

---

## 7. Decisions Required Before Checkpoint C

1. Confirm the corrected **one-to-many** O*NET 31.1 mappings for `machine-learning-engineer` (`15-1221.00`, `15-2051.00`) and `cloud-devops-engineer` (`15-1299.08`, `15-1244.00`) so Checkpoint C can align BLS OEWS May 2025 and 2025–2035 Employment Projections observations cleanly to the approved SOC codes.
2. Confirm whether to proceed directly with **Checkpoint C — BLS Labour-Market Foundation** (`national_M2025_dl.xlsx` + `occupation.xlsx` Table 1.2 & Table 1.10 → `05_import_ready/bls/` → validated via `BlsMarketAdapter`).
