# SkillPilot — Phase 1.4 Data Acquisition & Readiness Report

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (from `main` at `685254b`)  
**Status:** Rubric & expert protocol **COMPLETE**; ESCO `v1.2.1` CSV/delta package acquisition **BLOCKED (manual portal email-link required)** — **zero fabricated counts**.

---

## 1. ESCO `v1.2.1` Acquisition Status (Honest Result)

- **Target directory created (git-excluded):** `local-data/01_raw/esco/v1.2.1/`
- **Probe executed:** `Invoke-WebRequest https://esco.ec.europa.eu/en/use-esco/download` → `HTTP 200`, `75,860 bytes`, **`0` static `.zip`/`.csv` links**.
- **Root cause verified:** The official European Commission ESCO portal does **not** publish a static direct HTTP download URL for `v1.2.1` CSV or delta packages. It requires an **interactive portal form submission** (selecting dataset version `ESCO dataset - v1.2.1`, format `CSV`, language `en`, accepting the privacy statement, and providing an email address) which sends a personalized download link.
- **No bypass attempted; zero files downloaded; zero ESCO counts fabricated.**

### Exact Manual Steps for Project Owner
1. Visit https://esco.ec.europa.eu/en/use-esco/download
2. Request **both** packages:
   - **ESCO dataset – `v1.2.1` – Classification – English – CSV**
   - **ESCO dataset – `v1.2.1` – Delta – CSV** (language-independent)
3. Place the unmodified `.zip` files into:
   ```text
   local-data/01_raw/esco/v1.2.1/
   ```
4. Once placed, Phase 1.4 structural inspection can generate SHA-256 checksums + manifest under `local-data/manifests/`, inspect actual CSV headers/counts, and run the verified O*NET `31.1` ↔ ESCO `v1.2.1` ICT comparison.

---

## 2. Deliverables Completed in Phase 1.4

| File | Status | Purpose |
|---|---|---|
| [SKILL_PROFICIENCY_RUBRIC.md](../methodology/SKILL_PROFICIENCY_RUBRIC.md) | **Created (DRAFT)** | Observable `0–5` (plus `NULL` unassessed) ICT student capability rubric. Explicitly **does not** mathematically convert O*NET `0–7` LV into `0–5`; preserves original O*NET values; keeps orthogonal evidence fields (`proficiency`, `source`, `verification_status`, `quality/provenance`). Requires ICT lecturer review. |
| [EXPERT_VALIDATION_PROTOCOL.md](../methodology/EXPERT_VALIDATION_PROTOCOL.md) | **Created (DRAFT)** | Reviewer selection criteria, occupational/skill/rubric/assessment review, AHP elicitation & `CR < 0.10` reporting, disagreement handling, sensitivity & `NDCG@K` benchmarking. Explicitly notes that 3 experts or `CR < 0.10` alone do **not** establish assessment validity. |
| `docs/audit/PHASE_1_4_DATA_ACQUISITION_REPORT.md` | **Created** | This acquisition & readiness verification report. |

---

## 3. Existing Verified O*NET `31.1` Baseline (Unchanged)

- **`local-data/01_raw/onet/`:** `48` CSV files, read-only, untouched.
- **Counts (exit-0 verified in Phase 1.2):** `1,016` total occupations → **`38` `15-xxxx` core codes** (`36/38` with full Interests, Essential Skills, Knowledge, Software Skills; only catch-alls `15-1299.00` & `15-2099.00` lack evidence) + **`11` ICT-adjacent codes** (`11/11` complete).

---

## 4. Remaining Blockers Before Phase 2

1. **Manual ESCO `v1.2.1` English CSV + Delta CSV download** into `local-data/01_raw/esco/v1.2.1/` (followed by SHA-256 manifest, structural analysis, and O*NET–ESCO comparison).
2. **ICT lecturer review** of [SKILL_PROFICIENCY_RUBRIC.md](../methodology/SKILL_PROFICIENCY_RUBRIC.md).
3. **Confirm expert panel** (3–5 reviewers) per [EXPERT_VALIDATION_PROTOCOL.md](../methodology/EXPERT_VALIDATION_PROTOCOL.md).
4. **Approve committing Phase 1–1.4 documentation** on `feat/career-guidance-redesign`.

---

## 5. Git & Safety Confirmation

- **Branch / HEAD:** `feat/career-guidance-redesign` at `685254b`.
- **Zero application code, database schema, migration, seed-data, V5, or UI files modified.**
- **Zero commits, pushes, merges, or deployments performed.**
- `local-data/` remains git-excluded via `.git/info/exclude`.
