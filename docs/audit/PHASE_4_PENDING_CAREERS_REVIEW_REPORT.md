# SkillPilot — Phase 4 Pending ICT Candidates Career Review Report

**Database:** `skillpilot` (read-only audit; zero approvals, rejections, or publications executed)  
**Source Release:** O*NET `31.1` (CC BY 4.0, bundle SHA-256 `F3A9DE5C62555918593EC69B7A43EAB2A148FCAD2DF3FA649650C7C2EA9366A8`)  
**Ingestion Run:** `p4run-8adee21b258a432d` (11 newly staged) + prior runs `p4run-6e45a6062351415d` (15 staged) & `p4run-69fa867c383e471b` (0 new, 15 skipped)  
**Totals:** **26 distinct Phase 4 candidates** (`4` `APPROVED` unpublished, **`22` `PENDING_REVIEW`**); **all `26/26`** carry complete `6/6` raw `1–7` & normalized `0–100` RIASEC profiles and **`10` pending informational O*NET source skills** (`skillpilot_required_level = null`, `skillpilot_is_essential = null`, zero active requirements).

---

## Group 1 — Strong ICT Catalogue Candidates (`13` candidates, no mapping conflict)

These candidates represent distinct, well-established ICT occupations with complete `6/6` RIASEC profiles, zero existing `careers` conflicts, and zero existing `career_external_mappings` conflicts.

| SOC Code | Canonical ID | Title | Category | RIASEC | Pending Skills | Historical `31.0` Rows | Notes |
| --- | --- | --- | --- | :---: | :---: | :---: | --- |
| `11-3021.00` | `it-systems-manager` | Computer and Information Systems Managers | IT Management & Delivery | `6/6` | `10` | `0` | Strong leadership/management ICT role distinct from `it-project-manager`. |
| `15-1211.00` | `computer-systems-analyst` | Computer Systems Analysts | Systems & Architecture | `6/6` | `10` | `0` | Core enterprise systems analysis & requirements role. |
| `15-1231.00` | `computer-network-support-specialist` | Computer Network Support Specialists | Networks & Support | `6/6` | `10` | `0` | Distinct entry-to-mid network troubleshooting role. |
| `15-1232.00` | `computer-user-support-specialist` | Computer User Support Specialists | IT Support & Operations | `6/6` | `10` | `0` | High-volume university-student entry ICT role. |
| `15-1241.00` | `computer-network-architect` | Computer Network Architects | Networks & Infrastructure | `6/6` | `10` | `0` | Distinct network architecture/design specialization. |
| `15-1241.01` | `telecommunications-engineer` | Telecommunications Engineering Specialists | Networks & Infrastructure | `6/6` | `10` | `0` | Distinct telecom/wireless/network engineering role. |
| `15-1251.00` | `computer-programmer` | Computer Programmers | Software Engineering | `6/6` | `10` | `0` | Implementation-focused coding role distinct from `software-engineer` / `backend-developer`. |
| `15-1253.00` | `software-qa-analyst-tester` | Software Quality Assurance Analysts and Testers | Quality Assurance | `6/6` | `10` | `0` | Distinct QA/testing role (separate from deactivated `qa-platform-architect`). |
| `15-1299.01` | `web-administrator` | Web Administrators | IT Support & Operations | `6/6` | `10` | `0` | Web platform deployment/operations role. |
| `15-1299.04` | `penetration-tester` | Penetration Testers | Cybersecurity | `6/6` | `10` | `0` | High-demand offensive security specialization. |
| `15-1299.06` | `digital-forensics-analyst` | Digital Forensics Analysts | Cybersecurity | `6/6` | `10` | `0` | Distinct incident investigation & forensics role. |
| `17-2061.00` | `computer-hardware-engineer` | Computer Hardware Engineers | Systems & Architecture | `6/6` | `10` | `0` | Distinct hardware/embedded systems engineering role. |
| `27-3042.00` | `technical-writer` | Technical Writers | Product & Documentation | `6/6` | `10` | `0` | Strong ICT-adjacent technical documentation role. |

---

## Group 2 — Candidates Needing Additional Administrator Investigation (`6` candidates)

These are legitimate ICT/applied-informatics roles, but each has either an existing `PENDING_REVIEW` mapping to a core career or specialized domain scope that merits explicit reviewer confirmation.

| SOC Code | Canonical ID | Title | Category | Existing Mapping / Overlap | Concern for Review |
| --- | --- | --- | --- | --- | --- |
| `15-1221.00` | `computer-information-research-scientist` | Computer and Information Research Scientists | AI & Research | `ai-solutions-engineer` (`LOW`, `PENDING_REVIEW`), `machine-learning-engineer` (`LOW`, `PENDING_REVIEW`), `3` prior `31.0` rows | Research-focused role; decide whether to add as standalone career alongside applied AI/ML engineering roles. |
| `15-1243.01` | `data-warehousing-specialist` | Data Warehousing Specialists | Data & Databases | `data-engineer` (`MEDIUM`, `PENDING_REVIEW`) | Closely adjacent to `data-engineer` and `database-architect`. |
| `15-1244.00` | `network-systems-administrator` | Network and Computer Systems Administrators | Networks & Infrastructure | `cloud-devops-engineer` (`MEDIUM`, `PENDING_REVIEW`) | Distinct on-prem/network sysadmin role; existing mapping links to `cloud-devops-engineer`. |
| `15-1299.08` | `computer-systems-architect` | Computer Systems Engineers/Architects | Systems & Architecture | `cloud-devops-engineer` (`MEDIUM`, `PENDING_REVIEW`), `3` prior `31.0` rows | Overlaps partially with `cloud-devops-engineer`; decide standalone vs mapped. |
| `15-1299.07` | `blockchain-engineer` | Blockchain Engineers | Distributed Systems | `3` prior `31.0` rows (`career-site-reliability-engineers` — erroneous historical proposal, **no** matching `careers` row) | Legitimate niche specialization; ignore erroneous historical `31.0` proposed ID. |
| `15-1211.01` | `health-informatics-specialist` | Health Informatics Specialists | Applied Informatics | None | Domain-hybrid (nursing/healthcare + informatics); confirm university ICT scope. |

---

## Group 3 — Possible Duplicates or Niche/Outside-Core ICT Scope (`3` candidates)

| SOC Code | Canonical ID | Title | Category | Existing Mapping / Overlap | Recommendation |
| --- | --- | --- | --- | --- | --- |
| `15-1254.00` | `web-developer` | Web Developers | Web & Frontend | **`frontend-developer` (`VERIFIED_AGAINST_31_1`, `MEDIUM`)**; `cloud-devops-engineer` (`SUPERSEDED_INCORRECT_CODE`); `3` prior `31.0` rows | **High duplicate risk** with existing active `frontend-developer`. Prefer keeping `frontend-developer` unless full-stack/generalist web distinction is desired. |
| `15-1299.02` | `gis-technologist` | Geographic Information Systems Technologists and Technicians | Applied Informatics | None | Specialized geospatial domain; evaluate whether within initial general ICT catalogue scope. |
| `15-1255.01` | `video-game-designer` | Video Game Designers | Interactive & Design | None | Creative/game-production specialization; evaluate whether within initial general ICT catalogue scope. |

---

## Already `APPROVED` Unpublished Phase 4 Candidates (`4` candidates — Preserved Untouched)

| Staged Record ID | SOC Code | Canonical ID | Title | Overlap / Conflict | Publication Readiness |
| --- | --- | --- | --- | --- | --- |
| `cf5e8622-835a-48e0-b111-f06e10e31b94` | `15-1299.05` | `information-security-engineer` | Information Security Engineers | `3` prior `31.0` rows (`career-information-security-engineers`), **0** `careers` or `career_external_mappings` conflicts | **READY** (`6/6` RIASEC, `0` active unreviewed skills) |
| `d84cc415-71f4-4be0-9de8-58ef3ef832fc` | `15-1242.00` | `database-administrator` | Database Administrators | None | **READY** (`6/6` RIASEC, `0` active unreviewed skills) |
| `d8e5bfc3-9b15-4855-81e3-a6bc0f0c4421` | `15-1243.00` | `database-architect` | Database Architects | Existing `PENDING_REVIEW` mapping `cem-deng-onet` (`data-engineer`, `31.1`, `MEDIUM`); `3` prior `31.0` rows | **READY** (`6/6` RIASEC; `cem-deng-onet` remains untouched) |
| `dd53803c-53c7-42ea-b733-824d2ad36c50` | `15-1299.09` | `it-project-manager` | Information Technology Project Managers | None | **HOLD** — complete & conflict-free, excluded until owner confirms approval |

> **Unrelated historical approved row (exclude from ICT release):** `0951a44a-d974-4f85-bd6c-ac79f7037b5d` (`51-1970.00`, `Production Occupations Specialist 97`, `MANUAL` O*NET `31.0`).
