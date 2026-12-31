# SkillPilot — Phase 4 Revised Occupational Skill Proposal & Review Package
## Evidence-Based Reassessment of 13 Strong ICT Candidates (`O*NET 31.1`)

**Status:** **REVIEW PACKAGE ONLY — NOT APPROVED, NOT ACTIVATED, NOT WRITTEN TO DATABASE**  
**Source Assets Inspected (Local `local-data/01_raw/onet/` — O*NET `31.1`, CC BY 4.0):**
- `occupation_data.csv` (SOC codes, titles, descriptions)
- `career_interest_types.csv` (`OI` RIASEC `1–7` profiles)
- `essential_skills.csv` (10 basic/cross-functional skills — insufficient alone for technical readiness)
- `knowledge.csv` (domain knowledge `IM`/`LV`)
- `transferable_skills.csv` (systems, technical, programming, troubleshooting, quality-control skills `IM`/`LV`)
- `software_skills.csv` (`Hot Technology` and `In Demand` workplace examples)

*(Note: ESCO v1.2.1 raw archive is present locally under `local-data/01_raw/esco/v1.2.1/` and remains available for supplementary cross-checking during future curation; no unreviewed ESCO mappings are auto-asserted here.)*

---

## 1. Defensible SkillPilot `1–5` Proficiency Methodology

SkillPilot **never** directly converts O*NET `IM` (`1–5`) or `LV` (`0–7`) scores into SkillPilot proficiency. Instead, O*NET `knowledge`, `transferable_skills`, and `software_skills` establish **salience and scope**, while SkillPilot levels describe **expected university-student capability**:

| Level | Label | Expected Student Capability | Foundational vs. Practical |
| :---: | --- | --- | --- |
| **1** | Awareness | Recognizes core terminology and purpose in guided contexts. | Foundational only |
| **2** | Foundational | Explains concepts and performs small, heavily guided exercises. | Foundational + trivial practice |
| **3** | Working / Applied | Independently applies the skill to routine course/project tasks with standard documentation. | Practical (entry-level ICT) |
| **4** | Proficient | Designs, debugs, evaluates, and defends non-trivial project solutions independently. | Strong practical (target core) |
| **5** | Advanced / Specialist | Optimizes complex/production-grade systems or leads architecture-level decisions. | Specialist (rarely required pre-graduation) |

**Calibration against the 12 core active careers (`92` rows in `career_skill_requirements`):**
- Existing roles average **`7.67` requirements** (`7–8` each), **`4–6` essential / `1–4` optional**, mean required level **`3.25–3.75`** (`L4 essential` = `49`, `L3 optional` = `28`, `L3 essential` = `11`, `L5 essential` = `2`, `L4 optional` = `1`, `L2 optional` = `1`).

---

## 2. Proposed Canonical Skill Taxonomy Additions (`10` Non-Duplicate ICT Skills)

Currently active in `skills`: **`38` canonical skills**. Reusing existing IDs wherever accurate, the following **`10` genuinely missing ICT skills** eliminate the largest technical readiness gaps without duplicating existing concepts:

| Proposed Skill ID | Name | Clear Definition | Related Existing Skills (Non-Duplicate) | Occupations Requiring It | Supporting O*NET `31.1` Evidence |
| --- | --- | --- | --- | --- | --- |
| `networking-fundamentals` | Networking Fundamentals | TCP/IP, subnetting, DNS/DHCP, LAN/WAN, routing/switching concepts (BGP/OSPF). | `network-security` (security controls only) | `15-1231.00`, `15-1241.00`, `15-1241.01`, `15-1299.04` | `Telecommunications` IM `3.79–4.87`; SW: `Border Gateway Protocol BGP` |
| `operating-systems-admin` | Operating Systems & Directory Admin | Windows Server, Active Directory, macOS/Linux host configuration, patching, user/access admin. | `linux` (Unix CLI/shell only) | `15-1231.00`, `15-1232.00`, `15-1299.01`, `15-1299.04` | SW: `Active Directory`, `Windows Server`, `macOS`, `PowerShell` |
| `it-service-management` | IT Service Management & Helpdesk | Incident triage, ticketing workflows, SLA escalation, user support diagnostics. | `communication` (general soft skill) | `15-1231.00`, `15-1232.00`, `15-1211.00` | `Customer and Personal Service` IM `3.45–4.12`; SW: `ServiceNow`, `Atlassian JIRA` |
| `requirements-engineering` | Requirements & Systems Analysis | Eliciting stakeholder needs, modeling workflows/data flows, evaluating system alternatives. | `system-design` (technical architecture) | `11-3021.00`, `15-1211.00` | `Systems Analysis` IM `3.62–3.75`; `Systems Evaluation` IM `3.62–3.75` |
| `it-governance` | IT Governance & Delivery | IT budgeting, risk/compliance alignment, vendor/resource coordination, service portfolios. | `collaboration` (teamwork only) | `11-3021.00`, `15-1299.09` | `Administration and Management` IM `3.70`; `Coordination` IM `3.75` |
| `automated-testing` | Automated Software Testing | Test-case design, unit/integration/E2E automation, regression suites, defect triage. | `ci-cd` (pipeline execution only) | `15-1251.00`, `15-1253.00` | `Quality Control Analysis` IM `3.38–3.50`; SW: `Jenkins CI`, `JIRA`, `GitLab` |
| `digital-forensics` | Digital Forensics & Incident Response | Evidence acquisition/preservation, chain of custody, log/disk/memory timeline analysis. | `siem` (monitoring/alerting), `vulnerability-assessment` | `15-1299.06` | `Law and Government` IM `3.72`; SW: `Splunk Enterprise`, `PowerShell` |
| `telecom-systems` | Telecommunications & RF Systems | Wired, wireless, optical, and satellite transmission design and signal planning. | `networking-fundamentals` (IP layer) | `15-1241.01` | `Telecommunications` IM `4.87`, LV `6.06`; `Design` IM `4.00` |
| `embedded-hardware-systems` | Embedded & Hardware Systems | Digital logic, computer architecture, C/C++ firmware, hardware verification/CAD/simulation. | `system-design` (software architecture) | `17-2061.00` | `Engineering & Tech` IM `4.66`; `Physics` IM `3.43`; SW: `C`, `C++`, `MATLAB` |
| `technical-documentation` | Technical Documentation | Structured API/user/ops docs, XML/Markdown/Confluence authoring, diagramming. | `communication` (broad verbal/written) | `27-3042.00`, `15-1253.00` | `English Language` IM `4.81`, LV `5.39`; SW: `Confluence`, `XML`, `Visio` |

---

## 3. Reassessed 13-Candidate Skill Matrix (Key Changes vs. Initial Proposal)

- **Removed overly generic duplicates:** dropped redundant `problem-solving` + `critical-thinking` double-stacking where domain-specific O*NET `transferable_skills` (`Systems Analysis`, `Quality Control Analysis`, `Troubleshooting`) distinguish roles better.
- **Readiness Completeness Definitions:**
  - **`COMPLETE`**: `7–8` distinct non-overlapping requirements, both domain-technical and cross-functional skills backed by O*NET `31.1` `knowledge` + `transferable_skills` + `software_skills` (matches Core 12 baseline quality).
  - **`PARTIALLY COMPLETE`**: `5–6` solid requirements OR missing 1–2 niche domain skills pending curation/approval.
  - **`INSUFFICIENT EVIDENCE`**: `<5` grounded technical requirements or no approved RIASEC/skill evidence.

| SOC Code | Career (Canonical ID) | Reused Canonical Skills (Level, Ess/Opt) | Proposed New Skills (Level, Ess/Opt) | Total (E/O) | Readiness Class (Pre-New / Post-New) | Key Evidence & Distinction |
| --- | --- | --- | --- | :---: | :---: | --- |
| `11-3021.00` | Computer & Info Systems Managers (`it-systems-manager`) | `system-design`(L4,E), `communication`(L4,E), `aws`(L3,O), `sql`(L3,O), `security-fundamentals`(L3,O) | `it-governance`(L4,E), `requirements-engineering`(L4,E) | `7` (`4`/`3`) | PARTIAL → **COMPLETE** | `Admin & Mgmt` IM `3.70`, `Systems Eval` IM `3.62`, SW: AWS/Azure/SQL. |
| `15-1211.00` | Computer Systems Analysts (`computer-systems-analyst`) | `system-design`(L4,E), `sql`(L3,E), `python`(L3,O), `data-analysis`(L3,O), `communication`(L4,E) | `requirements-engineering`(L4,E), `it-service-management`(L3,O) | `7` (`4`/`3`) | PARTIAL → **COMPLETE** | `Systems Analysis` IM `3.75`, SW: Python/SQL/Power BI/JIRA/ServiceNow. |
| `15-1231.00` | Computer Network Support Specialists (`computer-network-support-specialist`) | `linux`(L3,E), `network-security`(L3,O), `communication`(L4,E), `problem-solving`(L3,E) | `networking-fundamentals`(L4,E), `operating-systems-admin`(L3,E), `it-service-management`(L3,O) | `7` (`5`/`2`) | INSUFFICIENT → **COMPLETE** | `Telecom` IM `3.79`, SW: Linux, Windows Server, Active Directory, ServiceNow. |
| `15-1232.00` | Computer User Support Specialists (`computer-user-support-specialist`) | `communication`(L4,E), `linux`(L3,O), `problem-solving`(L3,E), `security-fundamentals`(L2,O) | `it-service-management`(L4,E), `operating-systems-admin`(L3,E) | `6` (`4`/`2`) | INSUFFICIENT → **PARTIAL** | `Customer Service` IM `4.12`, SW: Active Directory, macOS, Windows, JIRA. |
| `15-1241.00` | Computer Network Architects (`computer-network-architect`) | `network-security`(L4,E), `system-design`(L4,E), `linux`(L4,E), `aws`(L3,O), `terraform`(L3,O), `python`(L3,O) | `networking-fundamentals`(L4,E) | `7` (`4`/`3`) | PARTIAL → **COMPLETE** | `Telecom` IM `4.25`, SW: **BGP**, Terraform, Ansible, Linux, AWS, Azure, Python. |
| `15-1241.01` | Telecommunications Engineering Specialists (`telecommunications-engineer`) | `system-design`(L4,E), `problem-solving`(L3,E), `network-security`(L3,O) | `telecom-systems`(L4,E), `networking-fundamentals`(L4,E), `technical-documentation`(L3,O) | `6` (`4`/`2`) | INSUFFICIENT → **PARTIAL** | `Telecom` IM `4.87`, LV `6.06`; `Design` IM `4.00`; AutoCAD/Revit/Visio. |
| `15-1251.00` | Computer Programmers (`computer-programmer`) | `data-structures-algorithms`(L4,E), `git`(L4,E), `python`(L3,E), `java`(L3,O), `linux`(L3,O), `rest-apis`(L3,O) | `automated-testing`(L3,E) | `7` (`4`/`3`) | **COMPLETE** → **COMPLETE** | `Programming` IM **`4.75`**, LV `4.88`; `QC Analysis` IM `3.50`; SW: Git/C#/C++/JS/Linux. |
| `15-1253.00` | Software QA Analysts & Testers (`software-qa-analyst-tester`) | `git`(L3,E), `python`(L3,O), `ci-cd`(L3,E), `sql`(L3,O), `linux`(L3,O) | `automated-testing`(L4,E), `technical-documentation`(L3,O) | `7` (`4`/`3`) | INSUFFICIENT → **COMPLETE** | `Programming` IM `3.62`, `QC Analysis` IM `3.38`; SW: Jenkins CI, GitLab, JIRA. |
| `15-1299.01` | Web Administrators (`web-administrator`) | `linux`(L4,E), `security-fundamentals`(L3,E), `docker`(L3,O), `ci-cd`(L3,O), `aws`(L3,O), `network-security`(L3,O) | `operating-systems-admin`(L3,E) | `7` (`3`/`4`) | PARTIAL → **COMPLETE** | SW: Apache Tomcat, Linux, Azure, HTML/CSS/JS, PHP, Google Analytics. |
| `15-1299.04` | Penetration Testers (`penetration-tester`) | `penetration-testing`(L4,E), `vulnerability-assessment`(L4,E), `network-security`(L4,E), `linux`(L4,E), `python`(L3,O), `security-fundamentals`(L4,E) | `networking-fundamentals`(L3,E), `operating-systems-admin`(L3,O) | `8` (`6`/`2`) | **COMPLETE** → **COMPLETE** | `Computers` IM `4.95`, `Telecom` IM `4.15`; SW: Linux, AD, PowerShell, Bash, Go, Python. |
| `15-1299.06` | Digital Forensics Analysts (`digital-forensics-analyst`) | `security-fundamentals`(L4,E), `linux`(L4,E), `siem`(L3,E), `python`(L3,O), `sql`(L3,O), `network-security`(L3,O) | `digital-forensics`(L4,E) | `7` (`4`/`3`) | PARTIAL → **COMPLETE** | `Law & Gov` IM `3.72`; SW: **Splunk Enterprise**, PowerShell, Linux, Python, SQL. |
| `17-2061.00` | Computer Hardware Engineers (`computer-hardware-engineer`) | `system-design`(L4,E), `linux`(L3,O), `python`(L3,O), `problem-solving`(L4,E) | `embedded-hardware-systems`(L4,E), `networking-fundamentals`(L3,O) | `6` (`3`/`3`) | INSUFFICIENT → **PARTIAL** | `Eng & Tech` IM `4.66`, `Design` IM `4.14`, `Physics` IM `3.43`; SW: C, C++, MATLAB. |
| `27-3042.00` | Technical Writers (`technical-writer`) | `communication`(L4,E), `collaboration`(L3,E), `git`(L3,O), `rest-apis`(L2,O) | `technical-documentation`(L4,E) | `5` (`3`/`2`) | INSUFFICIENT → **PARTIAL** | `English` IM **`4.81`**, LV `5.39`; SW: Confluence, XML, Visio, SharePoint. |

**Suitability Coverage:** ALL **`13/13`** have complete `6/6` O*NET `31.1` RIASEC profiles in staging (pending manual career approval & publish).  
**Readiness Coverage Post-Taxonomy Approval:** **`9/13` `COMPLETE`**, **`4/13` `PARTIALLY COMPLETE`**, **`0/13` `INSUFFICIENT EVIDENCE`**. (Existing 12 active careers: `12/12` have `7–8` curated skill requirements, `0/12` have published `career_riasec_profiles` yet.)

---

## 4. Human Approval Workflow Design (Smallest Safe Architecture — No Schema Change Implemented Yet)

Current constraint: `staged_career_records.staged_skills_json` promotes **directly** to active `career_skill_requirements` on publish — there is no per-skill approval gate today.

**Recommended minimal additive design (for owner approval before implementation):**
1. **Option 1 (Zero Migration — smallest safe change):**
   - Store proposed new canonical skills and per-career requirement proposals inside `diff_summary_json.proposedSkillRequirements[]`, each carrying `{skillId, proposedNewSkill, requiredLevel, isEssential, rationale, evidenceSources, reviewStatus: 'PENDING_REVIEW'}`.
   - Only items explicitly flipped to `APPROVED` by an admin are copied into `staged_skills_json` (or promoted on publish).
2. **Option 2 (Additive Table — better for large-scale ongoing curation):**
   - Add one small Flyway migration (`V46`) creating `staged_skill_proposals` and `staged_career_skill_requirements` with independent `review_status` (`PENDING_REVIEW`, `APPROVED`, `REJECTED`), `reviewed_by`, `reviewed_at`, `evidence_json`, and `rationale`.
   - Never blocks or alters existing `career_skill_requirements`, Phase 3, V5, or Roadmap.

---

## 5. Decisions Requiring Owner Approval

1. **Approve or revise the `10` proposed new canonical skills** (Section 2) — especially `telecom-systems`, `embedded-hardware-systems`, and `technical-documentation`.
2. **Choose approval workflow storage:** Option 1 (zero migration via `diff_summary_json`) vs. Option 2 (additive `V46` staging tables).
3. **Confirm career approvals** in the Data Ingestion Center (starting with the `3` already-approved ready roles: `15-1299.05`, `15-1242.00`, `15-1243.00`, and deciding on `15-1299.09` `it-project-manager` + the `13` Group 1 strong candidates).
4. **Decide whether to also backfill O*NET `31.1` `career_riasec_profiles` for the existing 12 core active careers** so Suitability works across the entire published catalogue (currently `0/12` published).
