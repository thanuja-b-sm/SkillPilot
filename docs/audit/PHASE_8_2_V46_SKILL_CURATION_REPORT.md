# SkillPilot — Phase 8.2: V46 Skill Curation & `V51` Report

**Date:** 2026-12-30  
**Research Date:** 2026-12-30  
**Migration File:** `backend/src/main/resources/db/migration/V51__curate_v46_skill_learning_metadata.sql`  
**Live DB Status:** **NOT applied** — `skillpilot` remains strictly at Flyway **`V50`**.

---

## 1. Summary Coverage

All **10** previously unpopulated `V46` canonical skills now have defensible, additive metadata prepared in **`V51`**:

- **`10`** `skill_learning_profiles` (`provenance = 'SME_REVIEWED'`; `8` `LOW` confidence, `2` `MEDIUM` confidence)
- **`3`** `skill_prerequisites` (strictly acyclic DAG; zero fabricated dependencies)
- **`17`** `learning_resources` (`source = 'CURATED_V51'`, `11` `STANDARDS_BODY`, `6` `OFFICIAL_DOCUMENTATION`, **ALL `UNVERIFIED` / `NONE`**)
- **`17`** `learning_resource_skills` links (`relevance = 'PRIMARY'`)

---

## 2. Per-Skill Curated Metadata

| # | Canonical Skill ID | Difficulty | Hrs/Lvl | Val Hrs | Confidence | Prerequisite | Curated Resources (All `UNVERIFIED` / `NONE`) |
|---|---|---|---:|---:|---|---|---|
| 1 | `automated-testing` | `INTERMEDIATE` | `12` | `4` | `LOW` | *(none)* | ISTQB CTFL (`https://istqb.org/`, ISTQB); Playwright Docs (`https://playwright.dev`, Microsoft/Playwright) |
| 2 | `digital-forensics` | `ADVANCED` | `16` | `5` | `LOW` | `security-fundamentals` | NIST SP 800-86 (`https://csrc.nist.gov/pubs/sp/800/86/final`); NIST SP 800-61 Rev. 3 (`https://csrc.nist.gov/pubs/sp/800/61/r3/final`) |
| 3 | `embedded-hardware-systems` | `ADVANCED` | `16` | `6` | `LOW` | *(none)* | Arduino Official Docs (`https://docs.arduino.cc/`, Arduino) |
| 4 | `it-governance` | `INTERMEDIATE` | `10` | `3` | `LOW` | *(none)* | NIST CSF 2.0 (`https://www.nist.gov/cybersecurity-framework`); ISACA COBIT (`https://www.isaca.org`) |
| 5 | `it-service-management` | `BEGINNER` | `8` | `2` | `LOW` | *(none)* | ITIL 4 Framework (`https://www.peoplecert.org`, PeopleCert, `FREEMIUM`) |
| 6 | `networking-fundamentals` | `BEGINNER` | `12` | `3` | `MEDIUM` | *(none)* | Cisco NetAcad (`https://www.netacad.com`); IETF Datatracker (`https://datatracker.ietf.org`) |
| 7 | `operating-systems-admin` | `INTERMEDIATE` | `14` | `4` | `LOW` | `linux` | Microsoft Learn AD DS (`https://learn.microsoft.com/en-us/windows-server/identity/ad-ds/active-directory-domain-services`); Red Hat Docs (`https://docs.redhat.com/`) |
| 8 | `requirements-engineering` | `INTERMEDIATE` | `10` | `3` | `LOW` | *(none)* | IREB CPRE (`https://cpre.ireb.org/`); IEEE Standards (`https://standards.ieee.org/`, `PAID`) |
| 9 | `technical-documentation` | `BEGINNER` | `8` | `2` | `MEDIUM` | *(none)* | Google Technical Writing (`https://developers.google.com/tech-writing`, Google) |
| 10 | `telecom-systems` | `ADVANCED` | `16` | `5` | `LOW` | `networking-fundamentals` | 3GPP (`https://www.3gpp.org`); ITU (`https://www.itu.int`) |

### Rationale & Honesty Notes
- **Confidence labeling:** `LOW` is intentionally used on `8` profiles where effort varies strongly by tooling/framework/hardware; `MEDIUM` is used only for structured foundational curricula (`networking-fundamentals`, `technical-documentation`).
- **Prerequisite discipline:** Only `3` defensible edges were added (`digital-forensics → security-fundamentals`, `operating-systems-admin → linux`, `telecom-systems → networking-fundamentals`). Track-dependent skills (e.g., `automated-testing`, `embedded-hardware-systems`) intentionally remain without fabricated prerequisites.
- **No fabricated verification:** Zero HTTP status codes, verification timestamps, or verified badges were invented. No bulk live HTTP verification was run.
- **Idempotency:** Every `INSERT` uses `INSERT INTO ... SELECT ... WHERE NOT EXISTS (...)` with deterministic IDs (`slp-*`, `prereq-*`, `res-v51-*`, `lrs-v51-*`) and never overwrites admin-maintained rows.

---

## 3. Disposable MySQL `8.0.42` Verification (`skillpilot_v51_scratch`)

Executed against a fresh disposable clone of live `skillpilot` (`V50`), then dropped immediately after verification:

| Check | Result |
|---|---|
| Pre-V51 `skillpilot_v51_scratch` Flyway version | **`50`** |
| `V51` apply (1st run) | Exit **`0`** |
| `V51` apply (2nd run — idempotency) | Exit **`0`** |
| `skill_learning_profiles` total | **`48`** (`38` `CURATED_V17`/`MEDIUM`, `8` `SME_REVIEWED`/`LOW`, `2` `SME_REVIEWED`/`MEDIUM`) |
| Skills missing a learning profile | **`0`** |
| `skill_prerequisites` total | **`26`** (`23` existing + `3` new) |
| Prerequisite self-refs / duplicates / cycles | **`0` / `0` / `0`** (`dag_max_depth = 2`) |
| `learning_resources` total | **`57`** (`40` existing unchanged `UNVERIFIED` + `17` new `CURATED_V51`) |
| New `CURATED_V51` status / method | **`17/17` `UNVERIFIED` / `NONE`** (`11` `STANDARDS_BODY`, `6` `OFFICIAL_DOCUMENTATION`) |
| Duplicate resource URLs | **`0`** |
| `learning_resource_skills` total / new `lrs-v51-%` | **`57`** / **`17`** |
| Orphaned `skill_learning_profiles` / `learning_resource_skills` | **`0`** / **`0`** |
| Live `skillpilot` after cleanup | **`V50`**, `38` `skill_learning_profiles`, `40` `learning_resources` (untouched) |
| Disposable scratch DB dropped | **Yes** |

---

## 4. Unresolved Gaps & Next Step
- `V51` is **NOT** yet applied to live `skillpilot` or `skillpilot_e2e` (awaiting explicit owner approval).
- `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` is updated to `"51"` to match the migration classpath while keeping the live-DB guard active (`skillpilot` remains blocked from auto-applying `V51` without `FLYWAY_ALLOW_LIVE_UPGRADE=true`).
- All `17` new resources remain `UNVERIFIED` until an admin triggers HTTP verification.
