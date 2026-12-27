# Career Matching, Assessment, Publishing & Roadmap Logic

Last verified: **2026-12-27** against `develop` (`08eaa85`).

---

## 1. Career Matching Engine (`CareerMatchingEngineV5`)

Source: `backend/src/main/java/com/skillpilot/service/matching/CareerMatchingEngineV5.java`

`CareerMatchingEngineV5` (`config-v5.0`) computes deterministic career fit scores across five dimensions whose weights sum to `1.0` (`100%`):

| Dimension | Constant | Weight |
|---|---|---:|
| Skills | `WEIGHT_SKILL` | `0.35` (35%) |
| Interests | `WEIGHT_INTEREST` | `0.20` (20%) |
| Work Orientation | `WEIGHT_ORIENTATION` | `0.15` (15%) |
| Experience | `WEIGHT_EXPERIENCE` | `0.15` (15%) |
| Education | `WEIGHT_EDUCATION` | `0.15` (15%) |

### Scoring Formula & Missing-Dimension Handling
- Only dimensions with available student evidence contribute to `weightedScoreSum` and `activeWeightSum`.
- When `activeWeightSum > 0`, the raw fit score is normalized: `weightedScoreSum / activeWeightSum`.
- **Market intelligence is never a matching penalty.** Missing BLS market data does not lower a student's fit score.

### Confidence Semantics (Critical Invariant)
- Confidence (`HIGH`, `MEDIUM`, `LOW`, `INSUFFICIENT_EVIDENCE`) represents **evidence coverage** (how much student evidence was available to evaluate the career), **not statistical probability** of career success.
- Identical inputs always produce identical rankings, scores, and confidence levels (deterministic).

### Persistence & History
- Every evaluation executed via `CareerDiscoveryService` records a `recommendation_runs` header row and one `recommendation_results` row per active career.
- Previous runs for the same user transition to `SUPERSEDED`; exactly one run remains `CURRENT`.
- Run comparison is exposed via `/api/careers/recommendation-history/compare`.

---

## 2. Assessment Pipeline & Orientation Mappings

- Seeded assessment bank: **12 active questions / 48 options** (`questions`, `question_options`).
- Work-orientation mappings are **database-backed** via `V35` `question_option_orientations` (**59 rows**).
- `CareerEvidenceService` explicitly **skips inactive questions** so deactivated content never influences matching.
- Note: `question_skill_mappings` are editable in Admin for governance/inspection, and are **not** silently converted into fabricated proficiency scores inside V5.

---

## 3. Career Publishing Rules (`CareerMarketPublishingService`)

Source: `backend/src/main/java/com/skillpilot/service/market/CareerMarketPublishingService.java`

`publishApprovedRecords(...)` runs inside a single **`@Transactional`** boundary:

```mermaid
flowchart TD
    Approved[APPROVED staged_career_records] --> CareerCheck{Existing career?}
    CareerCheck -->|Yes| Protect[Protect blank/null desc & category;<br/>preserve existing demoScope]
    CareerCheck -->|No| Create[Validate title/category/desc non-blank;<br/>explicit demoScope = SECONDARY]
    Protect --> Map[External Mapping: validate HIGH/MEDIUM/LOW;<br/>set sourceVersion from ingestionRun;<br/>VERIFIED or PENDING_REVIEW if CONFLICT/LOW_CONFIDENCE]
    Create --> Map
    Map --> Skills[Parse & validate staged_skills_json;<br/>match existing Skill case-insensitively;<br/>preserve manually curated requirements]
    Skills -->|Any invalid/unresolved skill| Rollback[Throw BadRequestException<br/>→ Full MySQL Transaction Rollback]
    Skills -->|Valid| Finish[Mark PUBLISHED, archive old dataset version,<br/>create ACTIVE version, write admin_audit_logs,<br/>run DatasetIntegrityService]
```

### Key Publishing Invariants
- **No fabricated confidence:** Blank or invalid `confidence` throws `BadRequestException` instead of defaulting to `HIGH`.
- **Curated mapping preservation:** Existing `career_external_mappings` with non-`PENDING_REVIEW` status (e.g., `VERIFIED_AGAINST_31_1`, `SUPERSEDED_INCORRECT_CODE`, `HISTORICAL_RETIRED_PROVIDER`) are never overwritten or downgraded.
- **No duplicate or fabricated skills:** Skills are resolved via `SkillRepository.findByNameIgnoreCase`. Unresolved skill names throw `BadRequestException` rather than inventing fake `SkillCategory` rows.
- **Manual curation preserved:** Existing `career_skill_requirements` rows are never overwritten by repeated publishing.
- **Provenance note:** V36 `career_external_mappings` does not have `mapping_role` or `review_note` columns; factual provenance (`mappingStatus`, `runId`, `reviewedBy`, `reviewedAt`) is recorded in `mapping_rationale` (≤ 500 chars).

---

## 4. Demo Scope & Career Availability

- `careers.demo_scope` classifies seeded/ingested careers into `PRIMARY_DEMO` (10 curated core careers), `RETAINED_OUT_OF_SCOPE` (e.g., `ui-ux-designer`, `bi-analyst`), or `SECONDARY` (safe default for newly ingested careers).
- Student-facing `CareerResponse` DTO does not currently expose `demo_scope`.
- Setting `careers.is_active = false` excludes a career from active Student discovery (`GET /api/careers`) while keeping historical `career_external_mappings` and `recommendation_runs` intact.

---

## 5. Roadmap & Learning Resource Invariants

- Roadmaps are persisted across `roadmaps` → `roadmap_phases` → `roadmap_milestones` → `roadmap_tasks` (plus `roadmap_activity`).
- Task completion, notes, skip, move, and defer states are persisted server-side — never stored only in `localStorage`.
- `LearningResourceService` checks explicit task overrides in `roadmap_task_resources` first (currently `0` rows in `skillpilot_e2e`), then resolves active resources via skill-level `learning_resource_skills` mappings.
- **Evidence boundary invariant:** Logging resource interactions (`OPENED`, `SAVED`, `HELPFUL`, `NOT_HELPFUL`) in `user_resource_interactions` **strictly never modifies task completion or user skill proficiency**.
