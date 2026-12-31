# SkillPilot — Phase 1.5: ESCO v1.2.1 Acquisition Verification & Structural Analysis

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Verified acquisition & analysis complete — **zero application code, schema, migration, seed-data, V5, or UI changes**.

---

## 1. Archive Verification & SHA-256 Checksums

Both official ESCO `v1.2.1` archives were verified intact (`zipfile.testzip() == None`) and extracted without modifying originals into `local-data/02_extracted/esco/v1.2.1/`. Machine-readable manifest written to `local-data/manifests/esco_v1_2_1_manifest.json` (git-excluded).

| Filename | Size (Bytes) | SHA-256 | Files | Integrity |
|---|---:|---|---:|---|
| `ESCO dataset - v1.2.1 - classification - en - csv.zip` | `10,045,670` | `F9761B0B52BE1828B38A3E5E0AE59A93A7B0CE358BC800F52F57A8B002ADEB3E` | `19` CSVs | **PASS** |
| `ESCO dataset - v1.2.1 - delta - delta - csv.zip` | `10,751,364` | `D6FAE397CB49EF6F21665369100E162E567C1C7339095733808FAC009DD829C9` | `2` files (`delta.csv` + metadata) | **PASS** |

- **Source:** `https://esco.ec.europa.eu/en/use-esco/download`
- **License:** **CC BY 4.0** (attribution required; modifications indicated)

---

## 2. Verified Dataset Counts & CSV Headers (Exit Code `0`)

| File | Rows | Key Columns (Verified) |
|---|---:|---|
| `occupations_en.csv` | **`3,043`** | `conceptType`, `conceptUri`, `iscoGroup`, `preferredLabel`, `altLabels`, `hiddenLabels`, `status`, `modifiedDate` *(15 cols)* |
| `skills_en.csv` | **`13,960`** | `conceptType`, `conceptUri`, `skillType`, `reuseLevel`, `preferredLabel`, `altLabels`, `hiddenLabels`, `status` *(13 cols)* |
| `occupationSkillRelations_en.csv` | **`126,051`** | `occupationUri`, `occupationLabel`, `relationType`, `skillType`, `skillUri`, `skillLabel` *(6 cols)* |
| `digitalSkillsCollection_en.csv` | **`1,284`** | `conceptType`, `conceptUri`, `preferredLabel`, `status`, `skillType`, `reuseLevel`, `altLabels`, `description` *(10 cols)* |
| `skillSkillRelations_en.csv` | **`5,818`** | `originalSkillUri`, `originalSkillType`, `relationType`, `relatedSkillType`, `relatedSkillUri` *(5 cols)* |
| `broaderRelationsOccPillar_en.csv` | **`3,648`** | `conceptType`, `conceptUri`, `conceptLabel`, `broaderType`, `broaderUri`, `broaderLabel` *(6 cols)* |
| `broaderRelationsSkillPillar_en.csv` | **`20,819`** | `conceptType`, `conceptUri`, `conceptLabel`, `broaderType`, `broaderUri`, `broaderLabel` *(6 cols)* |
| `ISCOGroups_en.csv` | **`619`** | `conceptType`, `conceptUri`, `code`, `preferredLabel`, `status`, `altLabels`, `inScheme`, `description` *(8 cols)* |
| `delta.csv` *(delta archive)* | **`163,559`** | `concept URI`, `concept prefLabel`, `field`, `old value`, `new value`, `action`, `language` *(7 cols)* |

### Key Structural Breakdown & Data-Quality Findings
- **Occupations (`3,043` total):** All `status = 'released'`.
  - **ICT subset (`ISCO-08 25*`, `133*`, `35*`):** **`110` occupations** — `25*` ICT professionals (**`75`**), `35*` ICT technicians (**`22`**), `133*` ICT managers (**`13`**).
  - **Real data-quality defect caught:** **`4` duplicate `conceptUri` rows** and **`4` duplicate `preferredLabel` rows** inside `occupations_en.csv` — the Phase 2 ESCO importer **must** deduplicate by `conceptUri` deterministically and log duplicates!
- **Skills & Knowledge (`13,960` total):**
  - `skill/competence`: **`10,734`**
  - `knowledge`: **`3,221`**
  - **Blank `skillType`: `5` rows** (must be quarantined/flagged for review, never assumed to be `skill/competence`).
  - Duplicate `preferredLabel`: **`21`** (never merge by label alone — always key by `conceptUri`!).
- **Occupation-Skill Relations (`126,051` total, `0` duplicate pairs):**
  - `essential`: **`67,600`** | `optional`: **`58,451`**
  - **For the `110` ICT occupations:** **`6,613` relations** (`essential`: **`2,553`**, `optional`: **`4,060`**).
- **CSV parsing caveat:** At least one field exceeds Python's default `131,072`-byte limit — the Phase 2 `extract_esco.py` pipeline must explicitly raise `csv.field_size_limit`.

---

## 3. O*NET `31.1` ↔ ESCO `v1.2.1` Comparison (ICT Scope)

| Mapping Pattern | Example Pairings (Source IDs Preserved) | Status / Rationale |
|---|---|---|
| **Direct / Close Semantic** | O*NET `15-1252.00` (*Software Developers*) ↔ ESCO `2512` group (*software developer*) | Review per specialization; never auto-merge on label |
| **Direct / Close Semantic** | O*NET `15-1212.00` (*Information Security Analysts*) ↔ ESCO `2529` ICT security roles | Preserve distinct security engineering vs. analyst scopes |
| **One-to-Many (O*NET → ESCO)** | O*NET `15-1252.00` covers multiple finer-grained ESCO `2512` developer roles | Keep `1:N` links; never force `1:1` |
| **Composite Application Role** | SkillPilot `cloud-devops-engineer`, `ai-solutions-engineer`, `machine-learning-engineer` | Combine curated subsets of O*NET & ESCO relations explicitly with human approval |
| **ESCO-Only Granularity** | `1330` managers (`chief technology officer`, `chief data officer`, `ICT product manager`, `digital transformation manager`, `ICT environmental manager`) | Broader coverage than O*NET `15-xxxx`; candidate future expansion |
| **No Reliable Mapping** | O*NET `15-1299.00` / `15-2099.00` (residual catch-alls with zero evidence) | Exclude from catalogue |

---

## 4. Review of Methodology Drafts

### `SKILL_PROFICIENCY_RUBRIC.md`
- **Level 4–5 realism for undergraduates:** Levels `4` (*Applied / Team-Grade Execution*) and `5` (*Advanced / Evaluative Mastery*) are intentionally **stretch/post-graduate** descriptors; entry-level university target proficiency should stay anchored around **Level `3` (*Independent Academic Application*)** (or Level `2` for secondary/optional skills) so students are not unfairly scored as unready.

### `EXPERT_VALIDATION_PROTOCOL.md`
- **Small-panel CVI limits:** With `N = 3` experts, I-CVI takes only discrete values `{0.00, 0.33, 0.67, 1.00}` — meaning **unanimous agreement (`1.00`)** is required to exceed standard `0.78` thresholds. Recommend **≥ 5 reviewers** where practical, or report exact raw ratings alongside I-CVI.
- **Individual vs. aggregated AHP `CR`:** Report **both** each individual expert's `CR` and the geometric-mean group `CR` (an acceptable group `CR < 0.10` can mask an inconsistent individual matrix).
- **NDCG ground-truth procedure:** Require **blind, independent** relevance grades (`0–3`: irrelevant / weak / good / top-tier fit) assigned **before** experts see any SkillPilot or V5 output; report inter-rater agreement (Fleiss' κ / weighted κ) separately from ranking accuracy (`NDCG@K`).
- **Three distinct concepts:** Never conflate **expert agreement** (reliability among raters), **content validity** (curriculum/occupation coverage), and **empirical predictive validity** (longitudinal student outcomes).

---

## 5. Phase 2 Data Model Implications

1. Key all ESCO records by **`conceptUri`** (never `preferredLabel` — `21` skill label collisions exist!).
2. Deduplicate `occupations_en.csv` (`4` duplicate URIs) and flag `5` blank-`skillType` rows during staging.
3. Preserve `skillType` (`skill/competence` vs. `knowledge`), `reuseLevel`, and `relationType` (`essential` vs. `optional`) separately from O*NET `IM`/`LV` numeric scales.
4. Set `csv.field_size_limit(2**31 - 1)` in the future `tools/data-pipeline/esco/extract_esco.py` extractor.
5. Keep historical V26 `ESCO` rows quarantined as `HISTORICAL_RETIRED_PROVIDER`; tag new ESCO `v1.2.1` records explicitly with `source_version = '1.2.1'`.

---

## 6. Git & Safety Confirmation

- **Branch / HEAD:** `feat/career-guidance-redesign` at `685254b`.
- **Original ZIPs untouched** under `local-data/01_raw/esco/v1.2.1/`; extracted copies under `local-data/02_extracted/esco/v1.2.1/`; manifest under `local-data/manifests/esco_v1_2_1_manifest.json` (all git-excluded).
- **Zero** database, migration, schema, importer, backend, frontend, V5, commit, push, or merge changes performed.
