# SkillPilot — Phase 2, Stage D Research Report (Mapping & Crosswalk Methodology)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (HEAD: `2d9f4e6` — Stage C committed)  
**Scope:** Research & planning ONLY — **zero** Java, frontend, DB, migration, backfill, commit, or push changes.

---

## 1. Existing Architecture & Schema Findings (Verified)

- **`V39__okb_curation_crosswalks_and_publication.sql`** already provides the complete Stage D foundation:
  - `okb_occupation_mappings` & `okb_skill_mappings`: `mapping_key`, `revision_number`, `is_current`, `review_status` (`PENDING_REVIEW`, `APPROVED`, `SUPERSEDED`, `WITHDRAWN`, `REJECTED`), `mapping_type` (`DIRECT`, `ONE_TO_MANY`, `MANY_TO_ONE`, `COMPOSITE`), `confidence` (`HIGH`, `MEDIUM`, `LOW`), `rationale`, `legacy_mapping_id`, `reviewed_by`, `reviewed_at`, `superseded_by_id`.
  - ANSI `CASE WHEN` generated column `active_approved_key` (`UNIQUE`) guarantees at most **one** active `APPROVED` revision per `mapping_key` while preserving unlimited historical revisions.
  - `okb_curation_audit_events`: append-only ledger indexed by `(entity_type, entity_id, created_at)` and `(action_type, created_at)`.
- **No schema changes required for Stage D.**

---

## 2. Live Dataset & ICT Coverage Findings

From the verified Stage B/C releases (`ESCO v1.2.1` and `O*NET 31.1`):
- **ESCO `v1.2.1`:** `3,039` canonical occupations; **`110` ICT** (`ISCO 25*`: `75`, `35*`: `22`, `133*`: `13`).
- **O*NET `31.1`:** `1,016` canonical occupations; **`38` core ICT (`15-xxxx`)** (`36/38` complete across Interests, Skills, Knowledge, Software Skills; `15-1299.00` & `15-2099.00` incomplete catch-alls).

### Per-Career Candidate Coverage (13 Existing SkillPilot Careers)

| SkillPilot Career | V36 O*NET `31.1` Links | ESCO `v1.2.1` ICT Candidates (Keyword Probe) | Mapping Pattern / Risk |
|---|---|---|---|
| `software-engineer` | `1` (`15-1252.00`) | `9` (incl. `embedded system designer`, `cloud engineer`, `IoT developer`) | 1:N granularity gap; avoid broad substring match |
| `backend-developer` | `1` (`15-1252.00` shared) | `8` (overlaps `software-engineer`) | Many-to-one specialization in O*NET |
| `frontend-developer` | `1` (`15-1254.00`) | `2` (`user interface developer`, `web developer`) | Scope overlap with UI/UX & full-stack |
| `cybersecurity-analyst` | `1` (`15-1212.00`) | `8` (`ICT security admin`, `cyber incident responder`, `digital forensics`, ...) | ESCO splits analyst/engineering/forensics |
| `data-scientist` | `1` (`15-2051.00`) | `1` (`data scientist`) | Clean direct candidate (still requires review) |
| `data-engineer` | `2` (`15-1243.00`, `15-1243.01`) | `6` (`data engineer`, `data warehouse designer`, `knowledge engineer`, ...) | 1:N / composite across DB & pipeline roles |
| `data-analyst` | `2` (`15-2051.01`, `15-2041.00`) | `1` (`data analyst`) | ESCO has direct code; O*NET is 1:N |
| `cloud-devops-engineer` | `2` (`15-1299.08`, `15-1244.00`) | `6` (`cloud architect`, `cloud engineer`, ...) | Composite role; **zero** standalone O*NET/SOC |
| `machine-learning-engineer` | `2` (`15-1221.00`, `15-2051.00`) | `1` (`artificial intelligence engineer`) | Composite; V26 erroneously used `15-2099.01` |
| `ai-solutions-engineer` | `2` (`15-1221.00`, `15-1252.00`) | `1` (`artificial intelligence engineer`) | Composite; overlaps `machine-learning-engineer` |
| `ui-ux-designer` | `1` (`15-1255.00`) | `12` (**false positives!** `"ui"` matched `telecommunications manager`, `performance rental technician`) | Demonstrates why naive substring matching fails |
| `bi-analyst` | `1` (`15-2051.01`) | `0` under strict ICT `"business intelligence"` filter | Needs broader label/description & alt-label search |
| `qa-platform-architect` | `0` | `3` (`software tester`, `ICT system tester`, `ICT quality assurance manager`) | Missing O*NET V36 link; ESCO fills gap |

---

## 3. Mapping Methodology Comparison

| Approach | Strengths | Limitations | Recommendation |
|---|---|---|---|
| **Exact ID match** (legacy crosswalk / official URIs) | Deterministic, zero label ambiguity | Fails across ESCO↔O*NET (different ID schemes); V26 ESCO IDs are invalid stubs | Use **only** for same-provider `ONET 31.1` legacy backfill |
| **Naive substring title match** | Fast to implement | Severe false positives (e.g., `"ui"` → `telecommunications manager`) | **REJECT** |
| **Tokenized normalized label + alt-label matching** (word boundaries, stopword removal, taxonomy filter) | Transparent, explainable, fast, zero external deps | Misses semantic synonyms; cannot prove equivalence | **ADOPT for Stage D candidate generation (Tier 1)** |
| **Skill/description lexical overlap (Jaccard / TF-IDF cosine)** | Surfaces roles with shared core competencies beyond title | Uncalibrated scores; sensitive to corpus size; ESCO vs. O*NET granularity | **ADOPT as supporting review evidence only (Tier 2)** — never auto-approves |
| **Embeddings / LLM / ML classifiers** | Handles paraphrases | Non-deterministic, opaque, adds infra/cost/bias; still cannot prove equivalence | **DEFER** (not justified for 13–35 ICT careers) |
| **Human expert review (mandatory gate)** | Captures scope, seniority, regional & composite-role nuance | Manual effort | **MANDATORY** before any `APPROVED` transition |

**Authoritative reference principles (published practice vs. recommendation):**
- **Published guidance:** European Commission ESCO portal (UUID URIs as canonical IDs, ISCO-08 grouping, distinction between `essential` vs. `optional` skills); U.S. DOL/ETA O*NET Resource Center Content Model & NEM-O*NET-to-SOC crosswalks (one-to-many roll-ups, residual catch-all codes excluded from direct role definitions).
- **Project recommendation:** Lexical similarity and title match are **candidate-ranking signals only** — equivalence requires documented human review recorded in `okb_occupation_mappings` + `okb_curation_audit_events`.

---

## 4. Concrete Ambiguous Mapping Examples

1. **Composite overlap (`machine-learning-engineer` vs. `ai-solutions-engineer`):** Both point to ESCO `artificial intelligence engineer` (`2511:35553663`) and share O*NET `15-1221.00`. **Handling:** Create separate `mapping_key` entries per `(career_id, provider, external_id)` with `mapping_type = COMPOSITE`, `confidence = LOW/MEDIUM`, and explicit rationale differentiating model-research focus vs. applied-integration focus.
2. **Substring collision (`ui-ux-designer`):** Naive `"ui"` search returns `telecommunications manager`. **Handling:** Token-boundary matching + `ISCO 2512/2513/2166` scope check prevents non-design roles from ranking; human reviewer rejects spurious candidates with `REJECTED` + rationale.
3. **One-to-many granularity (`data-analyst`):** ESCO has a direct `data analyst` (`2511:d3edb8f8`), while O*NET splits across `15-2051.01` (*BI Analysts*) and `15-2041.00` (*Statisticians*). **Handling:** Store `DIRECT` for ESCO (subject to review) and two `ONE_TO_MANY` rows for O*NET — never force O*NET into a false 1:1.

---

## 5. Legacy `career_external_mappings` Reassessment (`40` rows)

Verified against `V26` and `V36` migrations:
- **Keep ALL `40` rows untouched** in `career_external_mappings` (read-only historical provenance + active BLS market link).
- **Eligible for Stage D backfill (`17` `ONET 31.1` rows):** `10` updated V26 rows + `7` inserted V36 rows. Import as `PENDING_REVIEW`, `revision_number = 1`, `mapping_key = 'legacy:' + legacy_id`, preserving `legacy_mapping_id`, `source_version`, `confidence`, and `rationale`. **Zero auto-approvals.**
- **Excluded (`23` rows):**
  - `5` retired `ESCO` rows (V26 uses legacy short URIs like `.../2512.1` that do **not** exist in ESCO `v1.2.1` UUID space).
  - `2` `SUPERSEDED_INCORRECT_CODE` `ONET` rows (`cem-mle-onet` `15-2099.01`, `cem-cld-onet` `15-1254.00`).
  - `16` `BLS NEM-2025` rows (labour-market SOC crosswalks used by `MarketIntelligenceService`).

---

## 6. Risks & Unresolved Decisions

1. **`ui-ux-designer` & `bi-analyst` scope outside strict `ISCO 25*/35*/133*`:** Some legitimate design/analytics roles sit in neighboring ISCO groups (e.g., `2166`, `2120`, `2421`). Reviewer must confirm whether candidate retrieval searches adjacent ISCO groups as read-only suggestions.
2. **Non-ICT exclusion vs. expansion:** Keep candidate generation ICT-scoped while allowing full ESCO `v1.2.1` source records to remain searchable for future catalogue growth.
3. **Human reviewer authority:** Only `ROLE_ADMIN` / designated curators should transition `PENDING_REVIEW → APPROVED / REJECTED / SUPERSEDED / WITHDRAWN`.
