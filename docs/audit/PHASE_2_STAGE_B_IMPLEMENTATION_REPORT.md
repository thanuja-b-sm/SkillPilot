# SkillPilot — Phase 2, Stage B Implementation Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Starting Commit:** `47d143a` (`feat(okb): establish occupational knowledge base schema`)  
**Status:** **Stage B COMPLETE — Stage C NOT started.** (No commits, pushes, DB writes, or legacy backfills performed.)

---

## 1. Architecture & Files Created

### Python Package (`tools/data-pipeline/okb/`, 11 new files)
- `__init__.py` — package metadata (`v1.0.0`)
- `config.py` — paths, constants, `csv.field_size_limit(2**31 - 1)`, `RIASEC_ELEMENT_MAP`
- `models.py` — deterministic UTF-8 JSONL writer, canonical JSON & SHA-256 helpers, multiline label splitting, strict decimal parser (`VALID`/`ZERO`/`MISSING`/`INVALID`)
- `manifest.py` — release manifest builder & checksum verifier (timestamps live **only** in `manifest.json`, never in data files)
- `validation.py` — `PASS` / `WARNING` / `FAIL` report builder (warnings never silently become passes)
- `esco_extractor.py` — full-corpus ESCO `v1.2.1` streaming extractor with deterministic duplicate collapse & conflict quarantine
- `onet_extractor.py` — O*NET `31.1` extractor preserving `IM`/`LV` scales and verbatim `OI` RIASEC vectors without converting to SkillPilot `0–5`
- `cli.py` — `python -m okb.cli {esco|onet|all}`
- Unit tests: `test_manifest.py`, `test_validation.py`, `test_esco_extractor.py`, `test_onet_extractor.py`

### Generated Import-Ready Outputs (`local-data/05_import_ready/`, git-excluded)
- **ESCO `v1.2.1` (`local-data/05_import_ready/esco/v1.2.1/`):** `occupations.jsonl`, `concepts.jsonl`, `occupation_concept_relationships.jsonl`, `concept_concept_relationships.jsonl`, `occupation_hierarchy_relationships.jsonl`, `raw_duplicate_audit.jsonl`, `validation_report.json`, `manifest.json`
- **O*NET `31.1` (`local-data/05_import_ready/onet/31.1/`):** `occupations.jsonl`, `concepts.jsonl`, `occupation_concept_relationships.jsonl`, `source_riasec_profiles.jsonl`, `validation_report.json`, `manifest.json`

Existing `tools/data-pipeline/onet/extract_onet.py`, `bls/`, `V37–V39` migrations, and raw archives under `local-data/01_raw/` were **not** modified.

---

## 2. Real Dataset Record-Count Reconciliation

### ESCO `v1.2.1` (Source validation status: `WARNING`)
| Metric | Source Rows | Extracted / Accounted | Notes |
|---|---:|---:|---|
| Occupations (`occupations_en.csv`) | `3,043` | `3,039` canonical + `4` `IDENTICAL_DUPLICATE` (`modifiedDate`-only) | Reconciles `3,043/3,043`; `0` substantive conflicts |
| Concepts (`skills_en.csv`) | `13,960` | `13,939` canonical + `21` `IDENTICAL_DUPLICATE` (`modifiedDate`-only) | Reconciles `13,960/13,960`; `0` substantive conflicts |
| Duplicate `preferredLabel` groups (concepts) | `21` | Exact same `21` UUID pairs | `0` distinct UUIDs share a label |
| Blank `skillType` concepts | `5` | `5` preserved as `concept_kind=UNSPECIFIED` | Zero silent drops |
| Occupation-skill rels | `126,051` | `126,051` (`0` broken endpoints, `0` dup pairs) | Exact match |
| Skill-skill + broader skill pillar rels | `5,818` + `20,819` | `26,637` `concept_concept_relationships.jsonl` | Exact match |
| Broader occ pillar rels | `3,648` | `3,648` `occupation_hierarchy_relationships.jsonl` | Exact match |
| Digital skills collection | `1,284` | `1,284` matched canonical concepts | Exact match |
| Duplicate audit records | — | `25` (`4` occ + `21` concept `IDENTICAL_DUPLICATE` — `modifiedDate`-only; latest `2025-11-26` retained) | Preserved in `raw_duplicate_audit.jsonl` |

> **Corrected duplicate classification:** After independent inspection (`PHASE_2_STAGE_B_DATA_INTEGRITY_REVIEW.md`), `esco_extractor.py` now compares separate **full-row** and **substantive** (excluding `modifiedDate`) SHA-256 hashes. All `25` duplicate pairs (`4` occupations + `21` concepts, including `SQL` row `4914`) differ **only** in `modifiedDate` (`2025-07-31` → `2025-11-26`). The newer UTC timestamp is deterministically retained as `CANONICALIZED`, the older row is logged as `IDENTICAL_DUPLICATE` (DB enum-compatible with `OkbEnums.RawResolutionStatus`), and `CONFLICT_QUARANTINED` is reserved for genuine substantive conflicts (`0` found; would quarantine the entire UUID group).

### O*NET `31.1` (Source validation status: `WARNING`)
| Metric | Extracted / Accounted | Notes |
|---|---:|---|
| Total occupations | `1,016` | `0` invalid SOC codes, `0` duplicates |
| Core ICT (`15-xxxx`) occupations | `38` | `36/38` complete across all 4 major areas; 2 catch-all codes flagged in `missing_data_areas` without fabrication |
| Canonical concepts | `270` | `essential_skills`, `knowledge`, `abilities`, `work_activities`, `software_skills` |
| Occupation-concept relationships | `136,485` | Original `IM`/`LV` scales preserved verbatim (no `0–5` conversion) |
| Software skill rows | `31,821` | Digital technology examples preserved |
| Verbatim RIASEC profiles (`OI` scale) | `923` | `career_interest_types.csv` with `domain_source` preserved |

---

## 3. Deterministic Double-Run SHA-256 Verification

- **Raw ESCO archives verified** against `local-data/manifests/esco_v1_2_1_manifest.json`: **`OK`**.
- **Run 1 vs. Run 2 data-file hashes:**
  - **ESCO `v1.2.1`:** **`MATCH (TRUE)`** across all `7` files (post-correction):
    - `occupations.jsonl`: `D9F8D0A18510CC674E713C293A4A2C17FBF24AA4986ED3E2B168CE54F5A1B840`
    - `concepts.jsonl`: `63D54DA767B016636F7E5A82C4FFEA3D7D3BD4687E8C8A59D54FB73521D8AEAC`
    - `occupation_concept_relationships.jsonl`: `FBED1E51224CEE38864E1CE2B9898B70B059E0F62F8E20B1CC01F07EE4672AA2`
    - `concept_concept_relationships.jsonl`: `118613FEA932021511694C21E04C68B9229CA84DFD39038D1BCF2D94BBD7050E`
    - `occupation_hierarchy_relationships.jsonl`: `1AEED433C17A4AE31B1C91D4C8A80133B3E8902995C7139A0D9F403C10DD7B19`
    - `raw_duplicate_audit.jsonl`: `986B9726907E72E52FB4D0D3CA9D7D0C6DB121857A61076A26383CDD89826994`
    - `validation_report.json`: `98E6DF55D356FEB3B3DAE722FC77A26F68E4A3B3B15C415521BBB7A612AEFB39`
  - **O*NET `31.1`:** **`MATCH (TRUE)`** across all `5` files:
    - `occupations.jsonl`: `35C1B6A774C94648205B0379C6C7915E6FF7DCAD3C1B28D478CD829C80937DB9`
    - `concepts.jsonl`: `90E8143E1781E91D8D5E4C6CB76D3B2A705254E100438CCB8048B377F8FE0E14`
    - `occupation_concept_relationships.jsonl`: `16FC33DD58CA7B26C9A1FC49ABEFF0907BC710AAD8B475BB1641E140AD09F9FE`
    - `source_riasec_profiles.jsonl`: `6BF1689955130C93B148B7AE4AFD9445E1ABC4C571B566418D69E6BC87428287`
    - `validation_report.json`: `CE2290917BB6763C67B1C9D98CBFA3968F76317175530203CA5FC8C104069F65`

---

## 4. Test & Regression Results

| Suite | Command | Result |
|---|---|---|
| **New OKB unit tests** | `PYTHONPATH=tools/data-pipeline python -m unittest discover -s tools/data-pipeline/okb -p "test_*.py" -v` | **`10/10 OK` (`0.82s`)** |
| **Existing O*NET regression** | `python -m unittest discover -s tools/data-pipeline/onet -p "test_*.py" -v` | **`4/4 OK` (`13.40s`)** |
| **Existing BLS regression** | `python -m unittest discover -s tools/data-pipeline/bls -p "test_*.py" -v` | **`3/3 OK` (`1.27s`)** |

---

## 5. Known Warnings & Boundaries

- **Warnings (intentionally preserved, not downgraded to PASS):**
  - ESCO: `25` `modifiedDate`-only duplicate URI pairs (`4` occ + `21` concept; `0` substantive conflicts), `21` duplicate concept `preferredLabel` groups (same `21` UUID pairs), `5` blank `skillType` concepts.
  - O*NET: `2` core ICT catch-all occupations missing major data areas (preserved truthfully in `missing_data_areas`).
- **Original raw data unchanged:** ESCO raw ZIP checksums verified; zero writes to `local-data/01_raw/` or `local-data/manifests/`.
- **Strict boundaries confirmed:** Zero modifications to `V37–V39`, MySQL, existing careers/skills, V5, Roadmap, or UI. No commit, push, merge, legacy backfill, or **Stage C** work performed.
