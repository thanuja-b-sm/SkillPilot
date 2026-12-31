# SkillPilot — Existing 12 Active Careers RIASEC Audit (`O*NET 31.1`)

**Status:** **READ-ONLY AUDIT — ZERO MAPPINGS ALTERED, ZERO PROFILES PUBLISHED**  
**Live DB State:** `0/12` existing active careers currently have published rows in `career_riasec_profiles`.  
*(Note: `qa-platform-architect` is intentionally deactivated and excluded.)*

---

## Career-by-Career O*NET `31.1` Mapping Assessment

| Career ID | Title | Existing O*NET `31.1` Mapping(s) | Confidence / Status | Match Classification | Direct RIASEC Defensible? | Recommendation |
| --- | --- | --- | --- | --- | :---: | --- |
| `software-engineer` | Software Engineer | `15-1252.00` (Software Developers) | `HIGH` / `VERIFIED_AGAINST_31_1` | Direct 1:1 | **YES** | Eligible for direct O*NET `31.1` `15-1252.00` RIASEC profile after admin approval. |
| `cybersecurity-analyst` | Cybersecurity Analyst | `15-1212.00` (Information Security Analysts) | `HIGH` / `VERIFIED_AGAINST_31_1` | Direct 1:1 | **YES** | Eligible for direct O*NET `31.1` `15-1212.00` RIASEC profile after admin approval. |
| `data-scientist` | Data Scientist | `15-2051.00` (Data Scientists) | `HIGH` / `VERIFIED_AGAINST_31_1` | Direct 1:1 | **YES** | Eligible for direct O*NET `31.1` `15-2051.00` RIASEC profile after admin approval. |
| `bi-analyst` | Business Intelligence Analyst | `15-2051.01` (Business Intelligence Analysts) | `HIGH` / `VERIFIED_AGAINST_31_1` | Direct 1:1 | **YES** | Eligible for direct O*NET `31.1` `15-2051.01` RIASEC profile (retained out of demo scope). |
| `ui-ux-designer` | UI/UX Designer | `15-1255.00` (Web and Digital Interface Designers) | `HIGH` / `VERIFIED_AGAINST_31_1` | Direct 1:1 | **YES** | Eligible for direct O*NET `31.1` `15-1255.00` RIASEC profile (retained out of demo scope). |
| `frontend-developer` | Frontend Developer | `15-1254.00` (Web Developers) | `MEDIUM` / `VERIFIED_AGAINST_31_1` | Approximate (broader web dev) | **YES (with note)** | Defensible proxy; document that `15-1254.00` spans both frontend and generalist web dev. |
| `backend-developer` | Backend Developer | `15-1252.00` (Software Developers) | `MEDIUM` / `PENDING_REVIEW` | Shared specialization | **YES (with caveat)** | Shares `15-1252.00` with `software-engineer`; RIASEC alone won't differentiate them — document shared proxy. |
| `data-engineer` | Data Engineer | `15-1243.00` (Database Architects) + `15-1243.01` (Data Warehousing) | `MEDIUM` / `PENDING_REVIEW` | Composite (2 codes) | **COMPOSITE** | Use reviewed weighted composite (Stage E model) rather than single arbitrary code. |
| `data-analyst` | Data Analyst | `15-2051.01` (BI Analysts) + `15-2041.00` (Statisticians) | `MEDIUM` / `PENDING_REVIEW` | Composite (2 codes) | **COMPOSITE** | Use reviewed weighted composite rather than assuming equivalence to `bi-analyst`. |
| `cloud-devops-engineer` | Cloud / DevOps Engineer | `15-1244.00` (Net/Sys Admins) + `15-1299.08` (Systems Engineers) | `MEDIUM` / `PENDING_REVIEW` | Composite (2 codes; old `15-1254.00` superseded) | **COMPOSITE** | Requires expert-curated composite weighting; do not auto-assign single code. |
| `ai-solutions-engineer` | AI Solutions Engineer | `15-1221.00` (CS Research) + `15-1252.00` (Software Dev) | `LOW` / `PENDING_REVIEW` | Composite / Ambiguous | **NO (direct)** | Needs curated composite or expert RIASEC review before publishing. |
| `machine-learning-engineer` | Machine Learning Engineer | `15-1221.00` (CS Research) + `15-2051.00` (Data Scientists) | `LOW` / `PENDING_REVIEW` | Composite / Ambiguous (old `15-2099.01` superseded) | **NO (direct)** | Needs curated composite or expert RIASEC review before publishing. |

### Summary
- **`5` Direct 1:1** (`HIGH` / `VERIFIED_AGAINST_31_1`): safe for direct O*NET `31.1` RIASEC curation after owner approval.
- **`2` Approximate / Shared** (`MEDIUM`): defensible with explicit caveat (`frontend-developer`, `backend-developer`).
- **`3` Composite** (`MEDIUM`, 2-code blend): `data-engineer`, `data-analyst`, `cloud-devops-engineer`.
- **`2` Composite / Ambiguous** (`LOW`): `ai-solutions-engineer`, `machine-learning-engineer` — **do not auto-assign** a single O*NET profile.
