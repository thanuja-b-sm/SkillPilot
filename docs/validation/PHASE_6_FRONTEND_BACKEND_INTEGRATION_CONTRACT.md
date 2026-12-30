# SkillPilot — Phase 6 Frontend-to-Backend Integration Contract (Updated Phase 6.1)

All endpoints below **already exist** in the inspected repository. **Zero new backend endpoints required.**

| Screen / Action | Method & Endpoint | Auth | Response DTO / Key Fields | Nullability & Semantics | Current UI Status |
| --- | --- | --- | --- | --- | --- |
| Evaluate all active careers | `POST /api/v2/guidance/evaluate?sortBy=suitability` | `STUDENT` (principal) | `GuidanceEvaluationDto[]` | Explicit pull-based evaluation; `PESSIMISTIC_WRITE` lock on `users`; persists `input_snapshot_json` + SHA-256 | Integrated (`guidanceV2Api.evaluate`) |
| List current evaluations | `GET /api/v2/guidance/careers?sortBy=&category=` | `STUDENT` (principal) | `GuidanceEvaluationDto[]` | Independent NULL-last sort; `category` filter supported at `GuidanceV2Controller.java:42` | Integrated (`category` param **unwired** in UI — wire in Phase 6) |
| Career guidance detail | `GET /api/v2/guidance/careers/{careerId}` | `STUDENT` (principal) | `GuidanceEvaluationDto` | Returns `404` if no evaluation yet | Integrated (`guidanceV2Api.getDetail`) |
| Evaluation history | `GET /api/v2/guidance/careers/{careerId}/history` | `STUDENT` (principal) | `GuidanceEvaluationDto[]` | Ordered newest first | Integrated (`guidanceV2Api.getHistory`) |
| Admin guidance configs | `GET /api/admin/guidance/configs` | `ADMIN` | `GuidanceConfigDto[]` | Read-only in student flow | Integrated (`AdminGuidanceConfigWorkspace`) |

## Explicit Upstream Read Dependencies (Read-Only)
- `Phase4GuidanceEvaluationService` reads Phase 3 student inputs **exclusively** via `Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)`.
- `ProfilePage` saves `majorFieldOfStudy` via `PUT /api/user/profile` (`UserProfileController` → `UserProfileService`), which triggers **only** legacy V5 `recalculateCareerMatches()`.
- Legacy `TargetCareerController` (`PUT/GET /api/user/target-career`), `SkillGapService` (`GET /api/user/target-career/skill-gap`), and `RoadmapService` (`GET /api/user/roadmap`) remain completely decoupled from `/api/v2/guidance/**`.

## Contract Safeguards
- **No blended score field** exists in `GuidanceEvaluationDto`.
- `academicAlignment.status`: `'MATCHED' | 'UNRELATED_FIELD' | 'AMBIGUOUS_FIELD' | 'STUDENT_FIELD_MISSING' | 'CAREER_EDUCATION_PROFILE_MISSING'`.
- `readiness.band`: `'UNAVAILABLE_NO_REQUIREMENTS' | 'NO_SKILL_EVIDENCE' | 'READY' | 'APPROACHING_READY' | 'DEVELOPING' | 'EARLY_STAGE'`.
- **Proposed backend changes:** **None.**
