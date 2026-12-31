# SkillPilot — Phase 6.4 Frontend-to-Backend Integration Contract

## 1. Reused Existing Endpoints (Unchanged)
| Action | Endpoint | Auth | Notes |
| --- | --- | --- | --- |
| Profile | `GET/PUT /api/user/profile` | `STUDENT` | Remove frontend V5 auto-recalc on save |
| Assessment (Phase 3) | `/api/v2/assessment/**` | `STUDENT` | Unchanged |
| Skill Evidence (Phase 3) | `/api/v2/evidence/**` | `STUDENT` | Unchanged |
| Evaluate all active careers | `POST /api/v2/guidance/evaluate?sortBy=` | `STUDENT` | Official explicit refresh operation |
| List current evaluations | `GET /api/v2/guidance/careers?sortBy=&category=` | `STUDENT` | Wire `category` filter in `GuidancePage.tsx` |
| Career detail | `GET /api/v2/guidance/careers/{careerId}` | `STUDENT` | Unchanged |
| Career eval history | `GET /api/v2/guidance/careers/{careerId}/history` | `STUDENT` | Unchanged |
| Admin guidance configs | `GET /api/admin/guidance/configs` | `ADMIN` | Read-only |

## 2. Modified & New Endpoints (Phase 6)
| Endpoint | Type | Purpose | Contract Summary |
| --- | --- | --- | --- |
| `PUT /api/user/target-career` | Modify (Additive) | Set single authoritative target | Optional `selectionSource` (`GUIDANCE_V2 \| MANUAL_CATALOGUE`) & `sourceEvaluationId`; validates active career & ownership; `PESSIMISTIC_WRITE` lock; records replaced target in `user_target_career_history` |
| `GET /api/user/target-career` | Modify (Additive) | Get active target | Adds `selectionSource`, `sourceEvaluationId`, `updatedAt` |
| `GET /api/user/target-career/history` | New (Read-Only) | Target change history | Returns `TargetCareerHistoryDto[]` (`selectedAt DESC`) |
| `GET /api/v2/guidance/target/gap` | New (Read-Only) | Authoritative Gap Analysis | Returns `TargetGapAnalysisDto`: target metadata, `hasEvaluation`, `isStale`, `staleReason`, `evaluationId`, `evaluatedAt`, exact Phase 4 readiness scores/band/coverage/verificationSummary, `essentialGaps`, `supportingGaps`, `unassessedSkills`, `metSkills`. **Zero recalculation; zero second formula.** `404` if no target set |

## 3. Preserved Temporarily for Phase 7 Only
- `GET /api/user/target-career/skill-gap` — kept untouched for unmodified `RoadmapService`.
- Legacy `/api/careers/matches`, `/api/questionnaire/**`, `/api/user/interests/**`, `/api/user/skills/**` — not called by any new Phase 6 student screen.
