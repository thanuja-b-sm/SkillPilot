# SkillPilot — ICT Occupation Catalogue Assessment (Phase 1.1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Data Actually Inspected:** Local **O*NET 31.1** raw release (`local-data/01_raw/onet/`, **48 CSV files**, read-only).  
**ESCO Data Status:** **Not present locally** — zero ESCO counts are invented; ESCO v1.2/v1.2.1 integration requires downloading the official European Commission release in Phase 2.

---

## 1. Empirical O*NET 31.1 Counts (Verified Read-Only)

- **Total O*NET 31.1 occupations (`occupation_data.csv`):** **`1,016`**
- **Core `15-xxxx` (Computer & Mathematical) occupations:** **`38`**
  - With `career_interest_types.csv` (RIASEC): **`36 / 38`**
  - With `essential_skills.csv`: **`36 / 38`**
  - With `knowledge.csv`: **`36 / 38`**
  - With `software_skills.csv`: **`36 / 38`**
- **Selected ICT-adjacent occupations inspected** (`11-3021`, `17-2061`, `17-2071`, `17-2072`, `13-1111`, `13-1161`, `27-1014`, `27-1024`, `41-9031`): **`11`** (`11 / 11` have Interests, Essential Skills, Knowledge, and Software Skills).

---

## 2. Complete O*NET 31.1 `15-xxxx` Candidate Inventory (38 Codes)

| O*NET-SOC Code | Title | I / S / K / SW | Proposed Eligibility | Rationale / Notes |
|---|---|---|---|---|
| `15-1211.00` | Computer Systems Analysts | 1/1/1/1 | **INCLUDE (Core ICT)** | Enterprise systems & requirements engineering |
| `15-1211.01` | Health Informatics Specialists | 1/1/1/1 | **REVIEW (Domain-ICT)** | Healthcare + IT specialization |
| `15-1212.00` | Information Security Analysts | 1/1/1/1 | **INCLUDE (Core ICT)** | Direct match to existing `cybersecurity-analyst` |
| `15-1221.00` | Computer and Information Research Scientists | 1/1/1/1 | **INCLUDE (Core ICT)** | AI/ML research & advanced computing |
| `15-1231.00` | Computer Network Support Specialists | 1/1/1/1 | **INCLUDE (Core ICT)** | Network operations & troubleshooting |
| `15-1232.00` | Computer User Support Specialists | 1/1/1/1 | **INCLUDE (Core ICT)** | IT support / helpdesk entry pathway |
| `15-1241.00` | Computer Network Architects | 1/1/1/1 | **INCLUDE (Core ICT)** | Network design & infrastructure |
| `15-1241.01` | Telecommunications Engineering Specialists | 1/1/1/1 | **REVIEW (Adjacent)** | Telecom/network engineering overlap |
| `15-1242.00` | Database Administrators | 1/1/1/1 | **INCLUDE (Core ICT)** | Database operations & reliability |
| `15-1243.00` | Database Architects | 1/1/1/1 | **INCLUDE (Core ICT)** | Paired with `data-engineer` |
| `15-1243.01` | Data Warehousing Specialists | 1/1/1/1 | **INCLUDE (Core ICT)** | Data pipelines / warehousing |
| `15-1244.00` | Network and Computer Systems Administrators | 1/1/1/1 | **INCLUDE (Core ICT)** | Systems/infrastructure administration |
| `15-1251.00` | Computer Programmers | 1/1/1/1 | **INCLUDE (Core ICT)** | Distinct from Software Developers in O*NET |
| `15-1252.00` | Software Developers | 1/1/1/1 | **INCLUDE (Core ICT)** | Direct match to `software-engineer` (shared w/ `backend-developer`) |
| `15-1253.00` | Software Quality Assurance Analysts and Testers | 1/1/1/1 | **INCLUDE (Core ICT)** | QA / testing career path |
| `15-1254.00` | Web Developers | 1/1/1/1 | **INCLUDE (Core ICT)** | Direct match to `frontend-developer` |
| `15-1255.00` | Web and Digital Interface Designers | 1/1/1/1 | **INCLUDE (Core ICT)** | Existing `ui-ux-designer` |
| `15-1255.01` | Video Game Designers | 1/1/1/1 | **INCLUDE (Core ICT)** | Interactive media / game dev |
| `15-1299.00` | Computer Occupations, All Other | **0/0/0/0** | **EXCLUDE (Residual)** | Catch-all with zero O*NET profile evidence |
| `15-1299.01` | Web Administrators | 1/1/1/1 | **INCLUDE (Core ICT)** | Web ops / hosting administration |
| `15-1299.02` | GIS Technologists and Technicians | 1/1/1/1 | **REVIEW (Domain-ICT)** | Geospatial IT specialization |
| `15-1299.03` | Document Management Specialists | 1/1/1/1 | **REVIEW (Enterprise)** | Enterprise content systems |
| `15-1299.04` | Penetration Testers | 1/1/1/1 | **INCLUDE (Core ICT)** | Offensive security specialization |
| `15-1299.05` | Information Security Engineers | 1/1/1/1 | **INCLUDE (Core ICT)** | Security architecture & engineering |
| `15-1299.06` | Digital Forensics Analysts | 1/1/1/1 | **INCLUDE (Core ICT)** | Cyber forensics & incident response |
| `15-1299.07` | Blockchain Engineers | 1/1/1/1 | **INCLUDE (Core ICT)** | Distributed ledger engineering |
| `15-1299.08` | Computer Systems Engineers/Architects | 1/1/1/1 | **INCLUDE (Core ICT)** | Paired with `cloud-devops-engineer` |
| `15-1299.09` | Information Technology Project Managers | 1/1/1/1 | **INCLUDE (Core ICT)** | IT delivery & project management |
| `15-2011.00` | Actuaries | 1/1/1/1 | **EXCLUDE (Non-ICT)** | Actuarial/insurance math |
| `15-2021.00` | Mathematicians | 1/1/1/1 | **EXCLUDE (Non-ICT)** | Pure/applied mathematics |
| `15-2031.00` | Operations Research Analysts | 1/1/1/1 | **REVIEW (Adjacent)** | Quantitative analytics overlap |
| `15-2041.00` | Statisticians | 1/1/1/1 | **REVIEW (Adjacent)** | Shared with `data-analyst` |
| `15-2041.01` | Biostatisticians | 1/1/1/1 | **EXCLUDE (Non-ICT)** | Biomedical statistics |
| `15-2051.00` | Data Scientists | 1/1/1/1 | **INCLUDE (Core ICT)** | Direct match to `data-scientist` |
| `15-2051.01` | Business Intelligence Analysts | 1/1/1/1 | **INCLUDE (Core ICT)** | Existing `bi-analyst` |
| `15-2051.02` | Clinical Data Managers | 1/1/1/1 | **EXCLUDE (Non-ICT)** | Clinical trial data operations |
| `15-2099.00` | Mathematical Science Occupations, All Other | **0/0/0/0** | **EXCLUDE (Residual)** | Catch-all with zero O*NET profile evidence |
| `15-2099.01` | Bioinformatics Technicians | 1/1/1/1 | **EXCLUDE (Non-ICT)** | Previously mis-mapped to MLE in V26 (superseded in V36) |

### Recommended ICT-Adjacent Candidates (Outside `15-xxxx`)
- **`11-3021.00`** Computer and Information Systems Managers → **INCLUDE** (IT management pathway)
- **`17-2061.00`** Computer Hardware Engineers → **INCLUDE** (hardware/embedded systems ICT)
- **`13-1111.00`** Management Analysts, **`13-1161.01`** Search Marketing Strategists, **`27-1024.00`** Graphic Designers, **`41-9031.00`** Sales Engineers → **REVIEW** (adjacent digital/tech roles)

---

## 3. Recommended Catalogue Size & Publication Gate

Removing the artificial 12-career ceiling yields a **data-driven candidate scope of ~28–35 ICT occupations** (plus existing composite application roles such as `backend-developer`, `cloud-devops-engineer`, `machine-learning-engineer`, and `ai-solutions-engineer`).

**Minimum publication eligibility criteria (no auto-publish):**
1. Non-residual occupation code with documented ICT relevance.
2. Complete O*NET 31.1 evidence (`Interests`, `Essential Skills`, `Knowledge`, and `Software Skills` present).
3. Explicit mapping status (`DIRECT`, `ONE_TO_MANY`, or `COMPOSITE`) and `mapping_confidence` (`HIGH`/`MEDIUM`/`LOW`).
4. Human review & approval through the Admin staging workflow before appearing to students.
5. Clear alias deduplication so `15-1252.00` (`Software Developers`) does not spawn duplicate cards alongside `software-engineer` and `backend-developer` without clear scope labels.
