# SkillPilot — Occupational Knowledge Base Specification (Phase 1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** Design specification only (no code or migration changes).

---

## 1. Dual-Taxonomy Strategy: O*NET 31.1 + ESCO v1.2/v1.2.1

Both official taxonomies are licensed under **CC BY 4.0** (attribution required; modifications must be indicated):

| Source | Primary Strengths | Role in SkillPilot ICT Knowledge Base | Format | License |
|---|---|---|---|---|
| **O*NET 31.1** (`[TAXONOMY]`) | Standardized Content Model: Interests (RIASEC occupational codes), Work Values, Work Context, Job Zones, Skills (`IM`/`LV`), Knowledge, Abilities, Tech Skills, Tasks | **Primary occupational profile & interest reference** for ICT careers | CSV / TSV / XLSX / Web Services | **CC BY 4.0** (DB & manuals) |
| **ESCO v1.2 / v1.2.1** (`[TAXONOMY]`) | Granular EU **essential vs. optional** skills/competences, modern digital/ICT labels, multilingual support, ISCO-08 linkage | **Complementary ICT skill vocabulary & essential/optional crosswalk** *(future Phase 2+ integration)* | CSV, JSON-LD, RDF/TTL, REST API | **CC BY 4.0** (data); EUPL 1.2 / Apache 2.0 (API code) |
| **BLS May 2025 OEWS & 2025–2035 Projections** | U.S. annual wage percentiles (P25/P50/P75), employment counts, projected growth & annual openings | **U.S. reference-market context only** (never mixed into suitability/readiness scoring) | XLSX → normalized CSV | Public domain (U.S. federal) |

> **Critical rule:** Existing historical V26 `ESCO` mappings in `career_external_mappings` remain quarantined as `HISTORICAL_RETIRED_PROVIDER`. Reactivating ESCO for the redesigned ICT knowledge base requires a **new, verified, reviewed v1.2/v1.2.1 importer** — never flipping a status string alone.

---

## 2. ICT Occupational Scope (`[DESIGN]` — Revised Phase 1.1)

**No artificial 12-career ceiling.** The existing **12 seeded ICT careers** (`10` `PRIMARY_DEMO` + `2` `RETAINED_OUT_OF_SCOPE`) remain preserved as baseline IDs, while the redesigned catalogue is **data-driven and extensible**:

- Empirical inspection of local **O*NET 31.1** (`occupation_data.csv`, `1,016` occupations — re-verified exit code `0` in Phase 1.2) identified **`38` `15-xxxx` Computer & Mathematical codes** (`36 / 38` with complete Interests, Essential Skills, Knowledge, and Software Skills; only residual catch-alls `15-1299.00` and `15-2099.00` lack evidence) plus **`11` ICT-adjacent codes** (`11 / 11` with complete coverage).
- **Planning estimate (NOT a permanent limit):** ~28–35 curated ICT occupations plus existing composite roles (`backend-developer`, `cloud-devops-engineer`, `machine-learning-engineer`, `ai-solutions-engineer`). The catalogue schema imposes **no maximum career count**.
- See complete code-by-code assessment in [ICT_OCCUPATION_CATALOGUE_ASSESSMENT.md](../audit/ICT_OCCUPATION_CATALOGUE_ASSESSMENT.md).

**Mapping types supported without schema redesign:**
- **Direct 1:1:** e.g., Software Developers (`15-1252.00`), Information Security Analysts (`15-1212.00`), Data Scientists (`15-2051.00`).
- **One-to-many / Composite:** e.g., `cloud-devops-engineer`, `machine-learning-engineer`, `ai-solutions-engineer`, `data-analyst` (never forced into incorrect 1:1 codes).
- **Historical / Deprecated:** retained with explicit lifecycle status (`SUPERSEDED_INCORRECT_CODE`, `HISTORICAL_RETIRED_PROVIDER`) and never deleted.

**No automatic publication:** Every imported candidate must pass non-residual ICT relevance, complete evidence coverage, explicit mapping confidence, alias deduplication, and human Admin review before appearing to students.

---

## 3. Data Provenance & Incompatible-Scale Rules

- **Never merge incompatible numeric scales silently:** O*NET Importance (`IM`, 1–5) and Level (`LV`, 0–7) are distinct from ESCO binary `essential`/`optional` and SkillPilot's anchored `0–5` student rubric.
- **Explicit mapping rules:** Every cross-source link stores `source`, `source_version`, `external_id`, `mapping_confidence` (`HIGH`/`MEDIUM`/`LOW`), `review_status` (`VERIFIED`, `VERIFIED_AGAINST_31_1`, `PENDING_REVIEW`, `PROVISIONAL_ONE_TO_MANY`, `PROVISIONAL_SHARED_SOC`, `SUPERSEDED_INCORRECT_CODE`), and `mapping_rationale`.
- **Immutable release snapshots:** Importing O*NET `31.2` or ESCO `1.2.2` creates new versioned records; historical versions remain intact for reproducible auditability.
- **Atomic publishing:** Retain Phase 4's `@Transactional` preview → stage → review → approve → publish contract with full rollback on invalid or unresolved skills.

---

## 4. Open Decisions (`[UNRESOLVED]`)

1. Formal mapping table from O*NET Level (`0–7`) to SkillPilot anchored rubric (`0–5`) — must be documented and expert-reviewed before automating skill-level imports.
2. **Selected complementary ESCO release (Phase 1.3):** **ESCO `v1.2.1` (December 2025)**, CSV package from `https://ec.europa.eu/esco/portal/download` under **CC BY 4.0** (preserve raw files under `local-data/01_raw/esco/v1.2.1/`). Multilingual Sinhala/Tamil labels remain out of initial scope.
3. Review workflow for composite roles lacking a single standalone O*NET/SOC code (e.g., AI Solutions Engineer, DevOps Engineer).
