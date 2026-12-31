# SkillPilot — Admin Governance Repair & Full 10-Student Database Verification Report

**Date:** 2026-12-31  
**Branch:** `feat/career-guidance-redesign`  
**Committed Baseline:** `86a4758` (live DB `skillpilot`, MySQL `8.0.42`, Flyway `V52`)  
**Status:** **Completed & Verified** *(uncommitted, awaiting owner review)*

---

## PART 1 — `DEMO` Badge Removal

- Removed the `DEMO` badge and `@example.test` conditional styling from [UserDirectoryWorkspace.tsx](file:///c:/Users/USER/Desktop/dump/skillpilot/frontend/src/features/admin/workspaces/UserDirectoryWorkspace.tsx).
- Frontend scan confirmed **zero** remaining `DEMO` labels or `@example.test` checks in any `.ts`/`.tsx` file.
- All 10 student accounts now display identically to ordinary `STUDENT` accounts. No accounts were deleted, recreated, or renamed.

---

## PART 2 — Account Status & Reactivate User Account Fix

### Root Causes
1. **Stale running backend process:** Port `8080` was still running `PID 3116` (started `2:16:06 PM`, before the `@JsonProperty("isActive")` fix at `2:28 PM`), so `GET /api/admin/users` and `PUT /api/admin/users/{id}/status` still serialized Jackson's stripped keys (`"active"`/`"verified"`) while `UserDirectoryWorkspace.tsx` read `u.isActive` (always `undefined` → **`Disabled`**).
2. **Deserialization & idempotency hardening:**
   - Added `@JsonProperty("isActive")` on [UserStatusUpdateRequest.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/dto/request/UserStatusUpdateRequest.java) so `{"isActive": true/false}` deserializes unambiguously.
   - Added `@JsonProperty("isActive")` & `@JsonProperty("isVerified")` on both `AdminUserSummary` and `AdminUserDetail` in [AdminUserManagementService.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/main/java/com/skillpilot/service/AdminUserManagementService.java).
   - Made `setUserActive(...)` idempotent: repeated reactivation/deactivation skips redundant DB writes and duplicate audit events while preserving roles, password hashes, and email-verification status.
3. **Backend restarted** cleanly on port `8080` (`task-7332`) to activate all fixes live.

### Regression Tests
- [AdminUserDirectorySerializationTest.java](file:///c:/Users/USER/Desktop/dump/skillpilot/backend/src/test/java/com/skillpilot/service/AdminUserDirectorySerializationTest.java) — **`4/4` passed (`BUILD SUCCESS`, `6.55s`)**:
  - `activeUserSummaryAndDetailSerializeIsActiveAndIsVerified`
  - `securityUserReflectsAuthoritativeIsActiveFlag`
  - `statusUpdateRequestDeserializesIsActiveExplicitly`
  - `reactivateAndDeactivatePersistStatusPreserveCredentialsAndSkipDuplicateAudit`

---

## PART 3 — Full Read-Only MySQL Verification of All 10 Student Accounts

Direct query against `127.0.0.1:3306/skillpilot` (`MySQL 8.0.42`, `V52`):

| Student | Account | Profile | Skills / Evidence | Target Career | Phase 4 Eval | Roadmap |
|---|---|---|---|---|---:|---|
| Nethmi Perera (`nethmi.frontend@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | CS, Yr 2, 0y exp, 10h/wk | `4` (`SELF_REPORT`, `UNVERIFIED`, 1–2) | `frontend-developer` | `28` | `6m`, `INTERMEDIATE`, `NOT_FEASIBLE` (**4** phases, **4** milestones, **61** tasks) |
| Kasun Jayawardena (`kasun.backend@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | SE, Yr 3, 1y exp, 20h/wk | `5` (`SELF_REPORT`, `UNVERIFIED`, 1–3) | `backend-developer` | `28` | `3m`, `ADVANCED`, `STRETCHED` (**2** phases, **4** milestones, **44** tasks) |
| Dilini Fernando (`dilini.data@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | DS, Yr 3, 0y exp, 12h/wk | `5` (`SELF_REPORT`, `UNVERIFIED`, 1–3) | `data-analyst` | `28` | `6m`, `INTERMEDIATE`, `REALISTIC` (**3** phases, **6** milestones, **61** tasks) |
| Ravindu Silva (`ravindu.ml@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | AI, Yr 4, 1y exp, 15h/wk | `5` (`SELF_REPORT`, `UNVERIFIED`, 1–3) | `machine-learning-engineer` | `28` | `12m`, `VERY_ADVANCED`, `REALISTIC` (**4** phases, **7** milestones, **109** tasks) |
| Amaya Wijesinghe (`amaya.uiux@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | Interactive Media, Yr 2, 0y, 8h/wk | `4` (`SELF_REPORT`, `UNVERIFIED`, 1–3) | `ui-ux-designer` | `28` | `6m`, `INTERMEDIATE`, `NOT_FEASIBLE` (**3** phases, **3** milestones, **47** tasks) |
| Tharindu Bandara (`tharindu.devops@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | IS, Yr 3, 1y exp, 14h/wk | `5` (`SELF_REPORT`, `UNVERIFIED`, 1–3) | `cloud-devops-engineer` | `28` | `6m`, `ADVANCED`, `STRETCHED` (**3** phases, **5** milestones, **68** tasks) |
| Ishara Gunasekara (`ishara.security@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | Cybersec, Yr 3, 0y exp, 12h/wk | `5` (`SELF_REPORT`, `UNVERIFIED`, 1–2) | `cybersecurity-analyst` | `28` | `12m`, `ADVANCED`, `REALISTIC` (**4** phases, **7** milestones, **96** tasks) |
| Sahan Wickramasinghe (`sahan.qa@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | SE, Yr 2, 0y exp, 16h/wk | `4` (`SELF_REPORT`, `UNVERIFIED`, 1–2) | `software-qa-analyst-tester` | `28` | `3m`, `INTERMEDIATE`, `STRETCHED` (**3** phases, **5** milestones, **48** tasks) |
| Oshadi Ratnayake (`oshadi.mobile@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | CS, Yr 4, 0y exp, 22h/wk | `5` (`SELF_REPORT`, `UNVERIFIED`, 1–3) | `software-engineer` *(closest to Mobile App Dev)* | `28` | `6m`, `ADVANCED`, `REALISTIC` (**4** phases, **7** milestones, **64** tasks) |
| Nuwan Dissanayake (`nuwan.db@example.test`) | `STUDENT`, `is_active=1`, `is_verified=1` | IT, Yr 4, 2y exp, 6h/wk | `0` *(catalogue limitation — see below)* | `database-architect` | `28` | `12m`, `BEGINNER`, `REALISTIC` (**1** phase, **1** milestone, **2** tasks) |

### Catalogue Limitation Confirmed (`database-architect` & `database-administrator`)
Direct query on `career_skill_requirements`:
- `frontend-developer`: **`8`** requirements
- `software-engineer`: **`8`** requirements
- **`database-architect`:** **`0`** requirements
- **`database-administrator`:** **`0`** requirements

`nuwan.db@example.test` has `0` seeded evidence rows strictly because neither database career currently has canonical rows in `career_skill_requirements` — **no fake skills or evidence were fabricated**.

---

## PART 4 — Database Integrity Checks (All 0 Issues)

| Check | Issues Found |
|---|---:|
| `duplicate_emails` | **`0`** |
| `orphan_evidence` | **`0`** |
| `orphan_targets` | **`0`** |
| `orphan_roadmaps` | **`0`** |
| `invalid_proficiency` (outside `0–5`) | **`0`** |
| `demo_admins` (non-`STUDENT` `@example.test`) | **`0`** |
| `verified_demo_evidence` (non-`UNVERIFIED`) | **`0`** |

---

## PART 5 — Build & Hygiene Results

- Backend `AdminUserDirectorySerializationTest`: **`4/4` passed (`BUILD SUCCESS`, `6.55s`)**
- Frontend `npm run lint` (`tsc --noEmit`): **Passed (exit 0)**
- Frontend `npm test -- --run`: **`56/56` passed (8 suites, exit 0)**
- Frontend `npm run build`: **Passed (`2.70s`, exit 0)**
- Backend restarted cleanly on port `8080` (`task-7332`).
- Zero DB migrations, zero commits, zero pushes, `local-data/` excluded via `.git/info/exclude`.

### Remaining Manual Note
- Refresh the Admin User Directory in your browser (`http://localhost:3000`): all active accounts (including `QA Admin`, `Thanuja Bandara`, and all 10 students) will now display **`Active`** with zero `DEMO` badges, and **Deactivate / Reactivate** persist cleanly end-to-end.
- Local-only credentials remain in `local-data/demo-student-credentials.txt` (excluded by `.git/info/exclude`).
