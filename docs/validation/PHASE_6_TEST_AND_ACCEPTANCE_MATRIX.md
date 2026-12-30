# SkillPilot — Phase 6.4 Complete Acceptance & Test Matrix

| ID | Area | Scenario | Expected Result | Layer |
| --- | --- | --- | --- | --- |
| `P6-T01` | Profile | Update `majorFieldOfStudy` | Does **not** call V5 recalc; flags Phase 4 evaluation stale until refreshed | Unit + E2E |
| `P6-T02` | Assessment | L1 + optional L2 + consent + NULL RIASEC | Preserved verbatim; coverage % distinct from profile completeness | Unit + API |
| `P6-T03` | Evidence | Add/edit/verify skill evidence | Editing resets verification to `UNVERIFIED`; verification never changes readiness score; zero `user_skills` dependency | Unit + API |
| `P6-T04` | Guidance | Suitability vs Readiness independence | Separate scores, zero blended score, NULL-last sorting, `category` filter works | API + E2E |
| `P6-T05` | Guidance | Zero-req career (`database-administrator`) | `UNAVAILABLE_NO_REQUIREMENTS`, `NULL` readiness (never `0%`) | API + E2E |
| `P6-T06` | Target | Set target from `/guidance` | 1 active row, `selection_source = 'GUIDANCE_V2'`, `source_evaluation_id` saved | API + H2 |
| `P6-T07` | Target | Cross-user or mismatched `sourceEvaluationId` | Rejected with `400`/`403`/`404` | API + H2 |
| `P6-T08` | Target | Inactive career ID | Rejected with `400` | API + H2 |
| `P6-T09` | Target | Replace target A → B (including concurrent calls) | `PESSIMISTIC_WRITE` serializes; 1 active row (B); A recorded in `user_target_career_history` | H2 + MySQL |
| `P6-T10` | Gap | `GET /api/v2/guidance/target/gap` read-only | Never recalculates or writes `phase4_guidance_evaluations`; exact numerical parity with `/guidance` | API + H2 |
| `P6-T11` | Gap | Input edited after evaluation | `isStale = true` via SHA-256 mismatch; UI shows explicit **Refresh Evaluation** calling `POST /api/v2/guidance/evaluate` | API + E2E |
| `P6-T12` | Gap | Unassessed skills & missing reqs | Shown under **Unassessed Skills** (not weaknesses) or **No Requirements Published Yet** | UI + E2E |
| `P6-T13` | DB / V47 | Disposable MySQL 8 `V46 → V47` upgrade | FKs (`VARCHAR(36)`/`VARCHAR(64)`/`TIMESTAMP`) valid; reference data intact | MySQL IT |
| `P6-T14` | Reset Plan | Dry-run verification of reset table ordering | Admin accounts, reference catalogue, Phase 3 question bank, and Phase 4 configs preserved | Audit |
| `P6-T15` | Nav & A11y | Desktop (`1280px`), tablet (`768px`), mobile (`390px`) | Unified V2 nav; accessible table alt for 2×2 scatter plot; superseded banners on legacy URLs | Playwright |
| `P6-T16` | Phase 7 | Roadmap smoke check | `RoadmapPage` & `RoadmapService` unmodified and functional | Regression |
