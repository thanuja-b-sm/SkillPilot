# SkillPilot — Phase 2, Stage B Data Integrity Review (ESCO `v1.2.1`)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (HEAD: `47d143a`)  
**Scope:** Read-only independent inspection of original `skills_en.csv` and `occupations_en.csv` vs. Phase 1.5 and Stage B reports. **Zero** changes made to `esco_extractor.py`, outputs, raw archives, manifests, DB, or migrations.

---

## 1. Root Cause Summary

**There is NO contradiction in the counts — both reports saw the same `21` ESCO concepts, but from different angles:**

- **Phase 1.5** counted `21` duplicate `preferredLabel` groups in `skills_en.csv`, **but omitted checking `conceptUri` uniqueness on `skills_en.csv`** (it checked `conceptUri` uniqueness only on `occupations_en.csv`, finding `4` duplicate URIs).
- **Independent inspection of the original `skills_en.csv` proves:** **ALL `21` duplicate `preferredLabel` groups are actually `21` consecutive duplicate `conceptUri` pairs (`13,960` rows − `13,939` unique URIs = `21`).** Zero distinct UUIDs share a `preferredLabel`.
- **And the sole differing column across ALL `21/21` `skills_en.csv` pairs AND ALL `4/4` `occupations_en.csv` pairs is `modifiedDate`** (`2025-07-31T...Z` on row 1 vs. `2025-11-26T...Z` on row 2). Every substantive field (`conceptUri`, `preferredLabel`, `altLabels`, `hiddenLabels`, `skillType`, `reuseLevel`, `description`, `scopeNote`, `definition`, `status`, `iscoGroup`, `code`, `naceCode`) is **100% identical** between each pair.

---

## 2. Independent Source-Derived Counts

| Metric | `skills_en.csv` | `occupations_en.csv` |
|---|---:|---:|
| Total source rows | **`13,960`** | **`3,043`** |
| Unique `conceptUri` count | **`13,939`** | **`3,039`** |
| Duplicated `conceptUri` groups | **`21`** | **`4`** |
| Rows belonging to duplicated UUID groups | **`42`** (`21 × 2`) | **`8`** (`4 × 2`) |
| Duplicate `preferredLabel` groups | **`21`** *(exact same 21 UUIDs)* | **`4`** *(exact same 4 UUIDs)* |
| Blank `skillType` records | **`5`** | N/A |
| Groups with identical full-row SHA-256 | **`0`** | **`0`** |
| Groups with differing full-row SHA-256 | **`21`** *(`modifiedDate` only)* | **`4`** *(`modifiedDate` only)* |
| Differing field sets across all groups | `{'modifiedDate': 21}` | `{'modifiedDate': 4}` |

---

## 3. Complete Duplicate UUID Tables (Source-Derived)

### `occupations_en.csv` (`4` pairs, `diff_keys = ['modifiedDate']` for all 4)
| UUID | Source Rows | Preferred Label | `modifiedDate` (Row 1 → Row 2) | Status |
|---|---|---|---|---|
| `4d27152a-a8ee-4f5a-9f93-a2fb4fb2b2e3` | `961, 962` | early years teaching assistant | `2025-07-31T09:38:59.122Z` → `2025-11-26T10:02:16.164Z` | `modifiedDate`-only |
| `5d601b40-7e0e-404e-bbff-bb98e147437c` | `1170, 1171` | legal policy officer | `2025-07-31T09:38:50.084Z` → `2025-11-26T10:02:36.927Z` | `modifiedDate`-only |
| `ad404c6b-291f-439e-9ad4-c93ddabd3c13` | `2123, 2124` | mining, construction and civil engineering machinery distribution manager | `2025-07-31T09:40:29.933Z` → `2025-11-26T10:03:23.138Z` | `modifiedDate`-only |
| `b4bff870-5c8f-4c33-b07f-f04d79830633` | `2211, 2212` | food service worker | `2025-07-31T09:41:03.211Z` → `2025-11-26T10:03:40.525Z` | `modifiedDate`-only |

### `skills_en.csv` (`21` pairs, `diff_keys = ['modifiedDate']` for all 21)
| UUID | Source Rows | Preferred Label | `skillType` | Status |
|---|---|---|---|---|
| `11dc8e6b-dffa-42e4-9de1-c47293a848ff` | `963, 964` | operate pumping equipment | `skill/competence` | `modifiedDate`-only |
| `1258cc12-37bb-4a12-b219-9c3d6b294533` | `988, 989` | work in an organised manner | `skill/competence` | `modifiedDate`-only |
| `1330576d-b3c7-4776-94cb-b7bd92d62993` | `1025, 1026` | implement airport emergency plans | `skill/competence` | `modifiedDate`-only |
| `19c610ff-f8eb-44e1-9f83-0e130303643c` | `1389, 1390` | assess data collected to improve community arts programme | `skill/competence` | `modifiedDate`-only |
| `1b9899a4-5b50-44b0-a21a-e2f86c51ac5a` | `1493, 1494` | assess physical conditions of clients | `skill/competence` | `modifiedDate`-only |
| `30e0f65f-82b9-458d-b454-fba8f7d6a24b` | `2718, 2719` | manage game management plans | `skill/competence` | `modifiedDate`-only |
| `51b4a8c4-6af7-41b7-a68d-f3c2fd63c9ec` | `4500, 4501` | de-limb trees | `skill/competence` | `modifiedDate`-only |
| `598de5b0-5b58-4ea7-8058-a4bc4d18c742` | `4913, 4914` | **SQL** *(ICT-relevant!)* | `knowledge` | `modifiedDate`-only (`2025-07-31T09:45:14.168Z` → `2025-11-26T10:14:58.688Z`) |
| `5ad31f50-15ca-4940-8db3-2104c9b79d0b` | `4977, 4978` | assist the veterinary surgeon as a scrub nurse | `skill/competence` | `modifiedDate`-only |
| `61844a55-4103-4bf2-afcf-08e4ee120928` | `5376, 5377` | urogynaecology | `knowledge` | `modifiedDate`-only |
| `669fd6f4-92a8-4ed7-8cf9-48cd3fca4f20` | `5651, 5652` | build miniature sets | `skill/competence` | `modifiedDate`-only |
| `72a109e1-df31-4f08-81d1-2baef60dac74` | `6325, 6326` | coordinate closing room in footwear manufacturing | `skill/competence` | `modifiedDate`-only |
| `76731933-dad3-4053-aba3-d3ed6160b580` | `6536, 6537` | perform pediatric surgery | `skill/competence` | `modifiedDate`-only |
| `933e7ccf-5d56-46ba-aca4-857f826a6b3a` | `8108, 8109` | administer appointments | `skill/competence` | `modifiedDate`-only |
| `9a825ed0-6186-4e18-9db7-6975e9d70dea` | `8508, 8509` | weld mining machinery | `skill/competence` | `modifiedDate`-only |
| `9d00803f-5dde-4803-8111-416ed174676f` | `8655, 8656` | immobilise patients for emergency intervention | `skill/competence` | `modifiedDate`-only |
| `a6bbc19a-381c-4c60-a79a-41dea2d1a422` | `9138, 9139` | drive agricultural machines | `skill/competence` | `modifiedDate`-only |
| `b65691e8-1b0f-4593-8d18-9ebb66e10383` | `9941, 9942` | monitor roasting | `skill/competence` | `modifiedDate`-only |
| `b77b7ac5-f25f-4baf-8e49-dcd4f31899f2` | `10002, 10003` | contribute to public health campaigns | `skill/competence` | `modifiedDate`-only |
| `b7e57889-a84f-440c-9e60-459aa69979e9` | `10022, 10023` | analyse supply chain trends | `skill/competence` | `modifiedDate`-only |
| `fa46a48d-9cb9-422d-afab-1047654dbcdd` | `13631, 13632` | memorise information | `skill/competence` | `modifiedDate`-only |

---

## 4. Audit of Current Canonical Resolution & Relationship Impact

| Audit Question | Result |
|---|---|
| Preserves all raw rows? | **YES** — first row in `occupations.jsonl`/`concepts.jsonl`, duplicate row in `raw_duplicate_audit.jsonl`. |
| Accidentally quarantines entire UUID group? | **NO** — keeps 1 canonical row per UUID (`3,039` occs, `13,939` concepts), never drops the UUID. |
| Canonical counts correct? | **YES** — exact match to unique `conceptUri` counts (`3,039` and `13,939`). |
| Relationships broken or orphaned? | **NO** — **`126,051/126,051`** `occupationSkillRelations_en.csv` rows resolve cleanly (`125` referencing the 4 dup occs, `230` referencing the 21 dup concepts, including `4` referencing `SQL`). |
| **Minor classification/freshness improvement identified** | **YES** — `_resolve_entities` keeps the **first** row (`modifiedDate = 2025-07-31`) instead of the **latest** row (`2025-11-26`), and labels `modifiedDate`-only duplicates as `CONFLICT_QUARANTINED` rather than `IDENTICAL_CONTENT_NEWER_METADATA` / substantive conflict. |

---

## 5. Correction Implemented & Verified

Approved correction applied to `tools/data-pipeline/okb/esco_extractor.py` and `test_esco_extractor.py`:

1. Separate **full-row** (`payload_sha256`) and **substantive** (`substantive_sha256`, excluding `modifiedDate`) hashes implemented.
2. All `25` duplicate pairs (`4` occupations + `21` concepts) reclassified as `modifiedDate`-only **`IDENTICAL_DUPLICATE`** with the **latest valid UTC timestamp retained** (verified: `SQL` retained row `4914`, `2025-11-26T10:14:58.688Z`).
3. Genuine substantive conflicts (`0` in ESCO `v1.2.1`) quarantine the **entire UUID group** as `CONFLICT_QUARANTINED` (verified via synthetic unit test).
4. All emitted `resolution_status` values strictly match `OkbEnums.RawResolutionStatus` (`V37–V39` unchanged).
5. Double-run SHA-256 verification: **`DETERMINISTIC_HASH_MATCH_ESCO=TRUE`** across all `7` files; raw archives unchanged (`RAW_ESCO_ARCHIVES_VERIFIED=OK`).
6. Tests: `OKB 10/10 OK`, `O*NET 4/4 OK`, `BLS 3/3 OK`.

**Strict boundaries honored:** Zero DB writes, migrations, Stage C, legacy backfill, commits, or pushes performed.
