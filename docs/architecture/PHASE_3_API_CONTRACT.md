# SkillPilot — Phase 3 API Contract (`/api/v2/*` & `/api/admin/*`)

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Status:** Design contract only (no controllers implemented).

> **Namespace isolation:** All Phase 3 endpoints live under `/api/v2/assessment/**`, `/api/v2/evidence/**`, and `/api/admin/evidence/**`. Legacy `/api/questionnaire/**`, `/api/user/skills/**`, and `/api/admin/okb/**` remain untouched.

---

## 1. Security & Error Rules (All Endpoints)

- **Authentication:** Valid JWT required (`401 Unauthorized` when missing/invalid).
- **Student ownership:** Every `/api/v2/**` endpoint derives `userId` strictly from `@AuthenticationPrincipal SecurityUser user.getId()`. Never accepts `userId` or `actorId` in request payloads. Accessing another user's session or evidence returns `404` or `403` without leaking existence.
- **Admin RBAC:** `/api/admin/evidence/**` and `/api/admin/assessment/**` enforce class-level `@PreAuthorize("hasRole('ADMIN')")`.
- **Standard error envelope:** Reuses `ErrorResponse` (`timestamp`, `status`, `code`, `error`, `message`, `path`, `details`):
  - `400 BAD_REQUEST` / `VALIDATION_ERROR` — invalid input, `proficiencyLevel` outside `0..5`, malformed URL, missing consent.
  - `401 UNAUTHORIZED` — unauthenticated.
  - `403 FORBIDDEN` — non-owner or non-admin.
  - `404 RESOURCE_NOT_FOUND` — missing session, item, version, or evidence row (explicit `ResourceNotFoundException`).
  - `409 STATE_CONFLICT` — submitting answers to a `COMPLETED` session, completing an incomplete required `LEVEL_1` session, duplicate active `idempotencyKey`.

---

## 2. Student Progressive Assessment APIs (`/api/v2/assessment`)

| Method | Path | Purpose | Status Codes |
|---|---|---|---|
| `GET` | `/api/v2/assessment/versions/current` | Return active published version metadata + mandatory exploratory disclaimer + consent status (`hasConsented`, `consentAt`) | `200` |
| `POST` | `/api/v2/assessment/consent` | Record explicit informed consent (`users.assessment_consent_at = now()`) | `200`, `400` |
| `POST` | `/api/v2/assessment/sessions` | Start or resume a session (`level`: `LEVEL_1` or `LEVEL_2`, optional `parentSessionId`, optional `idempotencyKey`) | `201` (new), `200` (resumed/idempotent), `400`, `409` |
| `GET` | `/api/v2/assessment/sessions` | List authenticated student's sessions (newest first) | `200` |
| `GET` | `/api/v2/assessment/sessions/{sessionId}` | Full resumable session state: assigned items, saved responses, `answeredCount`, `totalAssignedCount`, `status` | `200`, `404` |
| `PUT` | `/api/v2/assessment/sessions/{sessionId}/responses/{itemId}` | Upsert single response while `IN_PROGRESS` (safe retry/resume; rejects items not in `assigned_item_codes_json`) | `200`, `400`, `404`, `409` |
| `POST` | `/api/v2/assessment/sessions/{sessionId}/complete` | Validate completion threshold, freeze session (`COMPLETED`), compute & persist `student_interest_profiles` (preserving `NULL` for incomplete dimensions!), and return profile + Level 2 eligibility flag | `200`, `400`, `404`, `409` |
| `GET` | `/api/v2/assessment/profile/current` | Latest `student_interest_profiles` record with `isExploratory=true`, `disclaimerText`, `dimensionCoverage`, and `NULL` preserved | `200`, `404` |

### Key Request / Response Shapes

**`POST /api/v2/assessment/sessions`**
```json
// Request
{
  "level": "LEVEL_2",
  "parentSessionId": "sess-l1-uuid",
  "idempotencyKey": "client-uuid-optional"
}
// Response (201 / 200)
{
  "sessionId": "sess-l2-uuid",
  "versionCode": "sp-discovery-v1",
  "level": "LEVEL_2",
  "status": "IN_PROGRESS",
  "isExploratory": true,
  "disclaimerText": "Exploratory interest guidance only...",
  "answeredCount": 0,
  "totalAssignedCount": 6,
  "triggeredRuleCodes": ["RULE_TOP_TIE_R_I"],
  "items": [
    {
      "itemId": "item-l2-r1",
      "itemCode": "L2_R_1",
      "constructDomain": "RIASEC",
      "dimensionCode": "R",
      "promptText": "...",
      "responseFormat": "LIKERT_5",
      "options": [{ "optionId": "opt-0", "optionCode": "SD", "label": "Strongly Dislike", "numericValue": 0 }]
    }
  ],
  "responses": {}
}
```

**`GET /api/v2/assessment/profile/current`**
```json
{
  "profileId": "sip-uuid",
  "sessionId": "sess-l2-uuid",
  "versionCode": "sp-discovery-v1",
  "isExploratory": true,
  "riasecScores": { "R": 75.0, "I": 83.3, "A": 41.7, "S": null, "E": 50.0, "C": 66.7 },
  "dimensionCoverage": {
    "R": { "answered": 3, "expected": 3 },
    "S": { "answered": 1, "expected": 3 }
  },
  "workValues": { "AUTONOMY": 75.0, "COLLABORATION": 50.0 },
  "overallCoveragePct": 88.9,
  "level2Recommended": false,
  "notice": "Scores are exploratory interest signals, not probabilities of career success or measures of ability."
}
```

---

## 3. Student Level 3 Evidence APIs (`/api/v2/evidence`)

| Method | Path | Purpose | Status Codes |
|---|---|---|---|
| `GET` | `/api/v2/evidence` | Paginated (`default=25`, `max=100`) list of authenticated student's non-archived evidence; filters: `skillId`, `evidenceSource`, `verificationStatus` | `200`, `400` |
| `GET` | `/api/v2/evidence/{id}` | Single evidence item + audit history | `200`, `404` |
| `POST` | `/api/v2/evidence` | Create evidence record (always starts `verificationStatus = 'UNVERIFIED'`; `proficiencyLevel` nullable `0..5`) | `201`, `400`, `404` |
| `PUT` | `/api/v2/evidence/{id}` | Update student-editable fields (resets `verificationStatus` to `UNVERIFIED` if substantive fields change; emits audit event) | `200`, `400`, `404` |
| `DELETE` | `/api/v2/evidence/{id}` | Soft-archive (`is_archived = true`) + emits `ARCHIVED` audit event (never hard-deletes) | `200`, `404` |
| `GET` | `/api/v2/evidence/summary` | Grouped read-only summary by `skillId` preserving `NULL` vs `0`, orthogonal source/verification, and zero automatic ranking | `200` |

### `POST /api/v2/evidence` Validation Rules
- `skillId`: required, must exist in `skills` (`404` if missing).
- `proficiencyLevel`: optional (`null` = `UNASSESSED`), or integer `0..5` (`400` otherwise).
- `evidenceSource`: required enum (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`).
- `title`: required, `1..200` chars.
- `artifactUrl`: optional; when present must be valid `http://` or `https://` URL (`<= 500` chars).
- **Never accepts** `verificationStatus`, `verifiedBy`, `verifiedAt`, or `userId` from client payload.

---

## 4. Admin Inspection & Verification APIs (`/api/admin/*`, `ROLE_ADMIN`)

| Method | Path | Purpose | Status Codes |
|---|---|---|---|
| `GET` | `/api/admin/assessment/versions` | List all `pg_assessment_versions` with item counts | `200`, `401`, `403` |
| `GET` | `/api/admin/evidence` | Paginated verification queue (filters: `verificationStatus`, `evidenceSource`, `skillId`) | `200`, `401`, `403` |
| `POST` | `/api/admin/evidence/{id}/verify` | Set `verificationStatus` (`PARTIALLY_VERIFIED` or `VERIFIED`, or reset `UNVERIFIED`) with mandatory `rationale`; `actorId` derived from `@AuthenticationPrincipal SecurityUser` | `200`, `400`, `401`, `403`, `404` |

---

## 5. Future Phase 4 Read-Only Integration Contract (Java Service)

Phase 3 exposes an internal read-only service method `Phase3StudentProfileQueryService.getEvidenceSnapshot(String userId)` returning:
- `academicProfile` (`degreeLevel`, `majorFieldOfStudy`, `academicYear`, `graduationYear`)
- `latestInterestProfile` (`riasecScores` with `NULL` preserved, `workValues`, `dimensionCoverage`, `versionCode`, `isExploratory`)
- `activeSkillEvidence` (list of non-archived `student_skill_evidence` rows with orthogonal fields)

Phase 3 implements **zero** Suitability or Readiness scoring.
