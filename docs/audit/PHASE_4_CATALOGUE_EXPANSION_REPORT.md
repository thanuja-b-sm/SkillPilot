# SkillPilot — Phase 4 Controlled ICT Catalogue Expansion Report

**Source Release:** O*NET 31.1 (December 2026 Release, CC BY 4.0)  
**Builder:** `tools/data-pipeline/okb/phase4_ict_expansion.py` (deterministic, idempotent, tested)  
**Output Bundle (git-excluded):** `local-data/05_import_ready/phase4_expansion/ict_expansion_candidates_v1.json`  
**Output SHA-256:** `39A759421675A3D671CEB30D2BA448F98C7DBA5F1142E2A0EF86B11E31D43C54`  
**Publication Status:** **`PENDING_REVIEW` (0 auto-published rows)**

---

## 1. Verified Summary Counts

| Metric | Count | Status |
| --- | :---: | --- |
| Existing active SkillPilot careers preserved | **12** | Untouched (`APPROVED` / active) |
| New high-value ICT career candidates staged | **15** | `PENDING_REVIEW` |
| Missing O*NET source codes | **0** | Verified present in O*NET 31.1 |
| Complete 6/6 RIASEC profiles (raw `1–7` + normalized `0–100`) | **15** | `PENDING_REVIEW` |
| Unique O*NET essential source skills extracted | **10** | `SOURCE_UNMAPPED` (`PENDING_REVIEW`) |
| Career–skill candidate links (with IM/LV preserved separately) | **150** | `PENDING_REVIEW` (`skillpilot_required_level = null`, `is_essential = null`) |
| Work-value career profiles created | **0** | Intentionally empty (no fabricated mappings) |
| Auto-published records | **0** | Strict manual review gate preserved |
| Rejected / out-of-scope ICT codes documented | **6** | Excluded with explicit rationale |

---

## 2. New ICT Career Candidates (`15` — All `PENDING_REVIEW`)

| O*NET-SOC Code | Canonical Career ID | Display Title | Category | RIASEC Dims | Source Skills |
| --- | --- | --- | --- | :---: | :---: |
| `15-1211.00` | `computer-systems-analyst` | Computer Systems Analysts | Systems & Architecture | 6/6 | 10 |
| `15-1221.00` | `computer-information-research-scientist` | Computer and Information Research Scientists | AI & Research | 6/6 | 10 |
| `15-1231.00` | `computer-network-support-specialist` | Computer Network Support Specialists | Networks & Support | 6/6 | 10 |
| `15-1232.00` | `computer-user-support-specialist` | Computer User Support Specialists | IT Support & Operations | 6/6 | 10 |
| `15-1241.00` | `computer-network-architect` | Computer Network Architects | Networks & Infrastructure | 6/6 | 10 |
| `15-1242.00` | `database-administrator` | Database Administrators | Data & Databases | 6/6 | 10 |
| `15-1243.00` | `database-architect` | Database Architects | Data & Databases | 6/6 | 10 |
| `15-1243.01` | `data-warehousing-specialist` | Data Warehousing Specialists | Data & Databases | 6/6 | 10 |
| `15-1244.00` | `network-systems-administrator` | Network and Computer Systems Administrators | Networks & Infrastructure | 6/6 | 10 |
| `15-1253.00` | `software-qa-analyst-tester` | Software Quality Assurance Analysts and Testers | Quality Assurance | 6/6 | 10 |
| `15-1299.04` | `penetration-tester` | Penetration Testers | Cybersecurity | 6/6 | 10 |
| `15-1299.05` | `information-security-engineer` | Information Security Engineers | Cybersecurity | 6/6 | 10 |
| `15-1299.06` | `digital-forensics-analyst` | Digital Forensics Analysts | Cybersecurity | 6/6 | 10 |
| `15-1299.08` | `computer-systems-architect` | Computer Systems Engineers/Architects | Systems & Architecture | 6/6 | 10 |
| `15-1299.09` | `it-project-manager` | Information Technology Project Managers | IT Management & Delivery | 6/6 | 10 |

---

## 3. Rejected / Out-of-Scope Codes (`6`)

| O*NET-SOC Code | Reason |
| --- | --- |
| `15-1299.00` | Catch-all bucket (`Computer Occupations, All Other`) |
| `15-1211.01` | Domain niche (`Health Informatics Specialists`) |
| `15-1299.02` | Domain niche (`GIS Technologists and Technicians`) |
| `15-1299.03` | Non-core ICT (`Document Management Specialists`) |
| `15-2051.02` | Domain niche (`Clinical Data Managers`) |
| `15-2051.01` / `15-1255.01` | Video Game Designers (`15-1255.01`) excluded as niche |

---

## 4. Provenance, Governance & Limitations

- **Source Attribution:** *O*NET 31.1 Database, U.S. Department of Labor, Employment and Training Administration (USDOL/ETA). Used under Creative Commons Attribution 4.0 International (CC BY 4.0).*
- **No fabricated requirements:** O*NET Importance (`IM`) and Level (`LV`) values are preserved verbatim; `skillpilot_required_level` and `skillpilot_is_essential` remain `null` until human domain curation maps them.
- **No auto-publishing:** All 15 candidate careers, 15 RIASEC profiles, and 150 skill links remain `PENDING_REVIEW` and do **not** alter active Phase 4 Suitability or Readiness evaluations until reviewed and approved.
- **BLS Market Data:** Kept strictly outside Suitability/Readiness scoring and never presented as Sri Lankan salary data.
