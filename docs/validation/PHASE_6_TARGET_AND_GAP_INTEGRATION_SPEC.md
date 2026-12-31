# SkillPilot — Phase 6.4 Target & Gap Analysis Snapshot-Integrity Spec

**Status:** FINAL DESIGN SPEC (Implementation NOT yet authorized).
**Verified Sources:** `V1__initial_schema.sql:159-167`, `V45__phase4_guidance_evaluations.sql:4-45`, `Phase4GuidanceEvaluationService.java`, `TargetCareerService.java`.

---

## 1. Authoritative Target Model (`user_target_careers` + `V47`)

- **One active target per student:** Already enforced by `user_target_careers.user_id VARCHAR(36) NOT NULL UNIQUE`.
- **Active career validation:** `TargetCareerService.setTargetCareer()` enforces `career.getIsActive() == true`.
- **Provenance & ownership validation (`V47`):**
  - `selection_source VARCHAR(32) NOT NULL` (`'GUIDANCE_V2' | 'MANUAL_CATALOGUE'`).
  - `source_evaluation_id VARCHAR(64) NULL` FK → `phase4_guidance_evaluations(id) ON DELETE SET NULL`.
  - If `sourceEvaluationId` is provided, backend verifies: (a) evaluation exists, (b) `evaluation.user.id.equals(authenticatedUserId)`, and (c) `evaluation.career.id.equals(request.careerId)`.
- **Atomic, concurrency-safe replacement:**
  - Acquire `userRepo.findByIdWithLock(userId)` (`PESSIMISTIC_WRITE` — reuses existing Phase 4 lock method) inside `@Transactional`.
  - If an existing active row exists, write it into `user_target_career_history` with `replaced_at = now()`.
  - Upsert the single `user_target_careers` row with new `career_id`, `selection_source`, `source_evaluation_id`, and `updated_at`.
- **No legacy migration:** New `user_target_career_history` tracks only genuine selections/replacements made under the new architecture.

---

## 2. Gap Analysis Snapshot-Integrity Contract (`GET /api/v2/guidance/target/gap`)

### Core Invariants (Non-Negotiable)
1. **Strictly read-only (`@Transactional(readOnly = true)`):** `GET /api/v2/guidance/target/gap` **NEVER** recalculates suitability or readiness and **NEVER** inserts/updates `phase4_guidance_evaluations`.
2. **Exact Phase 4 snapshot reuse:** Reads the student's current `is_current = TRUE` row in `phase4_guidance_evaluations` for `target.careerId` (`uq_p4_eval_active` guarantees at most 1 row).
3. **Zero second readiness formula:** Returns `readinessScore`, `conservativeFulfillmentScore`, `readinessBand`, `skillCoveragePct`, `verificationSummary`, `metSkills`, and `gaps` **verbatim** from Phase 4's persisted `detailJson` (deserialized via `Phase4GuidanceEvaluationService`).
4. **Deterministic stale detection (read-only hash check):**
   - Build the current canonical input snapshot for `(userId, target.careerId)` using `Phase3StudentProfileQueryService.getEvidenceSnapshot(userId)` + active career requirements/education/RIASEC/work-values + active config, and compute its SHA-256 via `CanonicalSnapshotSerializer`.
   - Compare against `evaluation.getInputSnapshotSha256()`.
   - If hashes differ → set `isStale = true` and `staleReason = 'INPUTS_CHANGED_SINCE_EVALUATION'`. Still return the **persisted** snapshot untouched.
5. **Explicit refresh operation:** When the user clicks **Refresh Evaluation**, the frontend calls the official existing endpoint `POST /api/v2/guidance/evaluate`, then re-fetches `GET /api/v2/guidance/target/gap`.
6. **Missing evaluation state:** If the student has selected a target career but has no `phase4_guidance_evaluations` row yet, return `hasEvaluation = false` with `readinessScore = null`, `isStale = true`, and prompt the user to click **Run Evaluation**.
7. **Zero-requirement careers (`database-administrator`, `database-architect`, `information-security-engineer`):** Preserve `readinessBand = 'UNAVAILABLE_NO_REQUIREMENTS'`, `readinessScore = null`, `conservativeFulfillmentScore = null`. Never display `0%`.
8. **Unassessed ≠ weakness:** Bucket `gaps` by `status`:
   - `essentialGaps`: `isEssential == true && status != 'UNASSESSED'`
   - `supportingGaps`: `isEssential == false && status != 'UNASSESSED'`
   - `unassessedSkills`: `status == 'UNASSESSED'` (with direct CTA to `/evidence`)
   - `metSkills`: exact Phase 4 `metSkills` list
   - Verification badges shown beside proficiency without altering scores.
