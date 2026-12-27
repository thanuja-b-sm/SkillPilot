# SkillPilot — Phase 3 Checkpoint B: Career & Skill Mapping Reconstruction

Last updated: 2026-12-27
Branch: `develop` | Base HEAD: `751ba5a` | Schema: Flyway `V36` | Status: **CHECKPOINT B COMPLETE — Awaiting Review Before Checkpoint C**

---

## 1. Migration & Non-Destructive Changes

Created forward-only migration [V36__phase3_career_crosswalk_reconstruction.sql](../../backend/src/main/resources/db/migration/V36__phase3_career_crosswalk_reconstruction.sql) *(zero deletions, zero edits to `V1–V35`, active `skillpilot` DB untouched)*:

- **Historical `ESCO` rows (`5`):** Marked `review_status = 'HISTORICAL_RETIRED_PROVIDER'` (preserved for audit provenance).
- **Erroneous `V26` O*NET codes superseded (not deleted):**
  - `cem-mle-onet` (`machine-learning-engineer` → `15-2099.01` *Bioinformatics Technicians*): `SUPERSEDED_INCORRECT_CODE`, `LOW`.
  - `cem-cld-onet` (`cloud-devops-engineer` → `15-1254.00` *Web Developers*): `SUPERSEDED_INCORRECT_CODE`, `LOW`.
- **Added 7 legitimate one-to-many O*NET 31.1 mappings** (`PENDING_REVIEW`, honest `LOW`/`MEDIUM` confidence).
- **Added 16 evidence-based BLS 6-digit SOC crosswalk rows (`NEM-2025`)** covering all 12 careers.
- Updated `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` to `"36"`.

---

## 2. Before / After Crosswalk Summary (All 12 Careers + 1 Active Secondary)

| Career ID | Scope | Req / Essential Skills | Before (`V26`/`V34`) | After (`V36`) — O*NET 31.1 | After (`V36`) — BLS SOC |
|---|---|---:|---|---|---|
| `software-engineer` | `PRIMARY_DEMO` | `8 / 4` | `15-1252.00` (`LOW` shared) | `15-1252.00` (`HIGH`, `VERIFIED_AGAINST_31_1`) | `15-1252` (`HIGH`, `VERIFIED`) |
| `backend-developer` | `PRIMARY_DEMO` | `8 / 5` | `15-1252.00` (`LOW` shared) | `15-1252.00` (`MEDIUM`, `PENDING_REVIEW`) | `15-1252` (`MEDIUM`, `PROVISIONAL_SHARED_SOC`) |
| `frontend-developer` | `PRIMARY_DEMO` | `8 / 5` | `15-1254.00` (`LOW` shared) | `15-1254.00` (`MEDIUM`, `VERIFIED_AGAINST_31_1`) | `15-1254` (`HIGH`, `VERIFIED`) |
| `cybersecurity-analyst` | `PRIMARY_DEMO` | `7 / 5` | `15-1212.00` (`HIGH`, pending) | `15-1212.00` (`HIGH`, `VERIFIED_AGAINST_31_1`) | `15-1212` (`HIGH`, `VERIFIED`) |
| `data-scientist` | `PRIMARY_DEMO` | `8 / 6` | `15-2051.00` (`HIGH`, pending) | `15-2051.00` (`HIGH`, `VERIFIED_AGAINST_31_1`) | `15-2051` (`HIGH`, `VERIFIED`) |
| `data-engineer` | `PRIMARY_DEMO` | `8 / 5` | `15-1243.00` (`HIGH`, pending) | `15-1243.00`, `15-1243.01` (`MEDIUM`, `PENDING_REVIEW`) | `15-1243` (`HIGH`, `VERIFIED`) |
| `data-analyst` | `PRIMARY_DEMO` | `7 / 5` | `15-2051.01` (`LOW` shared) | `15-2051.01`, `15-2041.00` (`MEDIUM`, `PENDING_REVIEW`) | `15-2051`, `15-2041` (`MEDIUM`, `PROVISIONAL_ONE_TO_MANY`) |
| `machine-learning-engineer` | `PRIMARY_DEMO` | `8 / 5` | **`15-2099.01` (WRONG)** | `15-1221.00`, `15-2051.00` (`LOW`, `PENDING_REVIEW`) + old superseded | `15-1221`, `15-2051` (`MEDIUM`, `PROVISIONAL_ONE_TO_MANY`) |
| `cloud-devops-engineer` | `PRIMARY_DEMO` | `8 / 6` | **`15-1254.00` (WRONG)** | `15-1299.08`, `15-1244.00` (`MEDIUM`, `PENDING_REVIEW`) + old superseded | `15-1299`, `15-1244` (`MEDIUM`, `PROVISIONAL_ONE_TO_MANY`) |
| `ai-solutions-engineer` | `PRIMARY_DEMO` | `8 / 6` | `15-1221.00` (`HIGH`, pending) | `15-1221.00`, `15-1252.00` (`LOW`, `PENDING_REVIEW`) | `15-1221`, `15-1252` (`MEDIUM`, `PROVISIONAL_ONE_TO_MANY`) |
| `ui-ux-designer` | `RETAINED_OUT_OF_SCOPE` | `7 / 6` | `15-1255.00` (`HIGH`, pending) | `15-1255.00` (`HIGH`, `VERIFIED_AGAINST_31_1`) | `15-1255` (`HIGH`, `VERIFIED`) |
| `bi-analyst` | `RETAINED_OUT_OF_SCOPE` | `7 / 4` | `15-2051.01` (`LOW` shared) | `15-2051.01` (`HIGH`, `VERIFIED_AGAINST_31_1`) | `15-2051` (`MEDIUM`, `PROVISIONAL_SHARED_SOC`) |
| `qa-platform-architect` *(active `skillpilot` only)* | `SECONDARY` | N/A | None | Unresolved — left untouched for human review | None |

---

## 3. Verification Results

- **New test [CareerCrosswalkValidationTest.java](../../backend/src/test/java/com/skillpilot/service/market/CareerCrosswalkValidationTest.java):** **`3/3 PASS`** (verifies `15-2099.01` & `15-1254.00` superseded without deletion, `5` `ESCO` rows preserved as `HISTORICAL_RETIRED_PROVIDER`, and all `12` careers have active O*NET 31.1 & BLS SOC mappings).
- **Updated [FlywayMigrationSafetyConfigurationTest.java](../../backend/src/test/java/com/skillpilot/config/FlywayMigrationSafetyConfigurationTest.java):** `UPGRADE_ALLOWED` (`V33 → V36`), `UP_TO_DATE` (`V36`).
- **Full backend Maven suite (`.\mvnw.cmd test`):** **`270` run, `0` failures, `0` errors, `1` skipped (`TestGeminiSdkDirect`) — `BUILD SUCCESS`.**
- Active `skillpilot` DB untouched. **No commits or pushes performed.**

---

## 4. Ready for Checkpoint C?

Please confirm to proceed with **Checkpoint C — Assessment Mapping Reconstruction** (auditing all `12` active questions, `48` options, `59` `question_option_orientations`, and `143` `question_skill_mappings`, adding automated integrity tests, and clarifying in Admin Assessment UI that `question_skill_mappings` do not drive V5 skill proficiency).
