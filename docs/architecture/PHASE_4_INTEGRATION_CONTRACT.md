# SkillPilot — Phase 4: Integration Contract & Persistence Design

**Status:** PROPOSED contract (Stage 4.0 design only — no migrations, code, or endpoints created)  
**Baseline:** Phase 3 at `4023af4` (`V1–V43`)

---

## 1. Read-Only Boundary with Phase 3

Phase 4 MUST obtain student data **exclusively** through:

```java
Phase3StudentProfileQueryService.Phase3StudentEvidenceSnapshot snapshot =
    phase3StudentProfileQueryService.getEvidenceSnapshot(userId);
```

- Phase 4 **never** writes to `pg_assessment_*`, `student_interest_profiles`, `student_skill_evidence`, `student_skill_evidence_audit`, `user_skills`, or `user_question_answers`.
- Phase 4 **never** calls `CareerMatchingEngineV5` to compute suitability or readiness. V5 remains accessible via its existing `/api/matches/**` routes for side-by-side historical comparison.

---

## 2. Proposed Common Result DTO (Strictly Independent Outputs)

> **Critical safeguard:** There is **NO** `combinedScore`, `overallScore`, or blended ranking field anywhere in the Phase 4 response DTO.

```json
{
  "careerId": "software-engineer",
  "careerTitle": "Software Engineer",
  "category": "Software Engineering",
  "evaluationId": "p4ev-...",
  "evaluatedAt": "2026-12-30T10:00:00Z",
  "configVersion": "phase4-v1.0",
  "suitabilityVersion": "suitability-v1",
  "readinessVersion": "readiness-v1",
  "phase3Snapshot": {
    "interestProfileId": "sip-...",
    "interestVersionCode": "sp-discovery-v1",
    "evidenceCount": 4
  },
  "careerReferenceVersions": {
    "careerRiasecProfileId": "crp-...",
    "careerRiasecSourceScale": "ONET_1_7_NORMALIZED",
    "okbPublicationId": "okbp-...",
    "careerWorkValuesVersion": null,
    "academicAliasVersion": "academic-aliases-v1.0",
    "careerRequirementsSnapshotSha256": "<64-char-hex>",
    "inputSnapshotSha256": "<64-char-hex>"
  },
  "suitability": {
    "score": 91.11,
    "coveragePct": 80.0,
    "confidence": "HIGH",
    "isExploratory": true,
    "dimensions": {
      "riasecAlignment": { "score": 91.61, "weight": 0.55, "eligibleDimensions": 6, "totalDimensions": 6, "sourceScale": "ONET_1_7_NORMALIZED" },
      "workValuesAlignment": { "score": null, "weight": 0.20, "status": "UNAVAILABLE_NO_CAREER_PROFILE" },
      "academicAlignment": { "score": 90.00, "weight": 0.25, "status": "MATCHED", "relevanceTier": "PRIMARY", "qualificationCompatibility": "NOT_EVALUATED_NO_CAREER_REQUIREMENT" }
    },
    "elevationWarning": false,
    "alignedSignals": ["Investigative (I)", "Conventional (C)", "Computer Science (PRIMARY)"],
    "mismatchSignals": [],
    "missingDimensions": ["workValuesAlignment"],
    "notice": "Exploratory alignment guidance based on self-reported interests and academic context; not a probability of career success."
  },
  "readiness": {
    "readinessScore": 72.00,
    "conservativeFulfillmentScore": 52.94,
    "band": "DEVELOPING",
    "skillCoveragePct": 75.0,
    "assessedSkillsCount": 3,
    "totalRequiredSkillsCount": 4,
    "metSkillsCount": 1,
    "essentialMetCount": 1,
    "essentialTotalCount": 3,
    "verificationSummary": {
      "verifiedAssessedCount": 1,
      "partiallyVerifiedAssessedCount": 0,
      "unverifiedAssessedCount": 2,
      "verificationRatePct": 33.3,
      "anyVerifiedAssessedCount": 1,
      "anyVerifiedScoredAssessedCount": 1,
      "anyVerifiedArtifactAssessedCount": 0,
      "anyVerifiedRatePct": 33.3
    },
    "metSkills": [
      {
        "skillId": "python",
        "skillName": "Python",
        "requiredLevel": 4,
        "effectiveProficiency": 4,
        "isEssential": true,
        "selectedSource": "PROJECT",
        "selectedVerificationStatus": "VERIFIED",
        "anyVerifiedRecord": true,
        "hasMultipleHistoricalProficiencyLevels": false
      }
    ],
    "gaps": [
      {
        "skillId": "docker",
        "skillName": "Docker",
        "requiredLevel": 3,
        "effectiveProficiency": null,
        "levelDeficit": null,
        "isEssential": true,
        "status": "UNASSESSED",
        "hasUnassessedEvidence": true
      },
      {
        "skillId": "sql",
        "skillName": "SQL",
        "requiredLevel": 3,
        "effectiveProficiency": 2,
        "levelDeficit": 1,
        "isEssential": true,
        "status": "BELOW_REQUIRED",
        "selectedSource": "COURSEWORK",
        "selectedVerificationStatus": "UNVERIFIED"
      },
      {
        "skillId": "git",
        "skillName": "Git",
        "requiredLevel": 2,
        "effectiveProficiency": 0,
        "levelDeficit": 2,
        "isEssential": false,
        "status": "BELOW_REQUIRED",
        "selectedSource": "SELF_REPORT",
        "selectedVerificationStatus": "UNVERIFIED"
      }
    ]
  }
}
```

### Independent Sorting / Comparison Contract
- **No default blended sort.** Clients explicitly pass `?sortBy=suitability|readiness|fulfillment|title` (default: `suitability`, with tie-breaker `careerTitle` ASC).
- When `sortBy=suitability`, `NULL` suitability scores sort **last** (never as `0`).
- When `sortBy=readiness`, `NULL` readiness scores sort **last** (never as `0`).

---

## 3. Proposed Database Persistence (`PROPOSED: V44–V45` — NOT Created)

### `V44__phase4_scoring_config_and_career_work_values.sql` (PROPOSED)
1. `phase4_scoring_configurations`:
   - `id`, `config_version` (UNIQUE), `suitability_version`, `readiness_version`
   - `riasec_weight`, `work_values_weight`, `academic_weight` (DECIMAL(5,3), sum = `1.000` enforced at service layer)
   - `riasec_weight_floor` (DECIMAL(5,2), default `20.00`)
   - `elevation_warning_spread_threshold` (DECIMAL(5,2), default `10.00`, provisional)
   - `essential_skill_multiplier` (DECIMAL(4,2), default `1.50`)
   - `status` (`DRAFT`, `ACTIVE`, `SUPERSEDED`), `published_at`, `created_at`
2. `career_work_value_profiles` (optional curated reference table):
   - `id`, `career_id` (FK `careers`), `value_code` (VARCHAR(32) matching Phase 3 keys), `target_score` (DECIMAL(5,2) `0..100`), `review_status`, `source_note`, UNIQUE `(career_id, value_code)`.

### `V45__phase4_guidance_evaluations.sql` (PROPOSED)
1. `phase4_guidance_evaluations` (historical immutable evaluation snapshots):
   - `id` (`VARCHAR(64)` PK)
   - `user_id` (`VARCHAR(64)` NOT NULL, FK `users`)
   - `career_id` (`VARCHAR(64)` NOT NULL, FK `careers`)
   - `config_version`, `suitability_version`, `readiness_version` (NOT NULL)
   - `interest_profile_id` (`VARCHAR(64)` **NULL**, FK `student_interest_profiles`)
   - **Career-reference reproducibility columns (hashes/IDs for indexing + immutable snapshot for true replay):**
     - `career_riasec_profile_id` (`VARCHAR(64)` **NULL**, FK `career_riasec_profiles`)
     - `career_riasec_source_scale` (`VARCHAR(24)` **NULL**)
     - `okb_publication_id` (`VARCHAR(64)` **NULL**, FK `okb_career_publications`)
     - `career_work_values_version` (`VARCHAR(64)` **NULL**)
     - `academic_alias_version` (`VARCHAR(64)` NOT NULL — e.g. `academic-aliases-v1.0`)
     - `career_requirements_snapshot_sha256` (`CHAR(64)` NOT NULL — quick fingerprint of `requiredSkills` + `educationProfiles`)
     - `input_snapshot_json` (`LONGTEXT` NOT NULL — **authoritative immutable canonical JSON snapshot** of all calculation inputs captured at evaluation time: active `phase4_scoring_configurations` weights/thresholds + alias version; career `requiredSkills` with `requiredLevel` & `isEssential`, `careerEducationProfiles` with `relevanceTier` & `relevanceScore`, career RIASEC scores & `sourceScale`, career work-value scores when available; and the student input snapshot from `Phase3StudentProfileQueryService` including `academicProfile`, `interestProfile`, and `activeSkillEvidence`)
     - `input_snapshot_sha256` (`CHAR(64)` NOT NULL — SHA-256 checksum of `input_snapshot_json` verifying integrity; database IDs/hashes alone are **not** relied upon to reproduce historical results)
   - **Nullable independent scoring outputs:**
     - `suitability_score` (`DECIMAL(5,2)` **NULL**), `suitability_coverage_pct` (`DECIMAL(5,2)` NOT NULL), `suitability_confidence` (`VARCHAR(32)` NOT NULL)
     - `readiness_score` (`DECIMAL(5,2)` **NULL**), `conservative_fulfillment_score` (`DECIMAL(5,2)` **NULL**), `readiness_band` (`VARCHAR(32)` NOT NULL), `skill_coverage_pct` (`DECIMAL(5,2)` **NULL**)
     - `verification_rate_pct` (`DECIMAL(5,2)` **NULL**), `any_verified_rate_pct` (`DECIMAL(5,2)` **NULL**)
   - `detail_json` (`LONGTEXT` NOT NULL — full deterministic dimension breakdown, met skills, gaps, explanations)
   - `is_current` (`BOOLEAN` NOT NULL DEFAULT TRUE), `created_at` (`TIMESTAMP` NOT NULL)
   - **Concurrency-safe single-current guarantee (same pattern as OKB `V39–V40`):**
     - `active_current_key VARCHAR(129) GENERATED ALWAYS AS (CASE WHEN is_current = TRUE THEN CONCAT(user_id, ':', career_id) ELSE NULL END) STORED`
     - `UNIQUE KEY uq_p4_eval_active (active_current_key)`
   - **Atomic replacement procedure:** `evaluate` executes inside `@Transactional`, acquires a `PESSIMISTIC_WRITE` lock on the `users` row, sets prior `is_current = true` rows for `(user_id, career_id)` to `is_current = false` and **flushes** (clearing `active_current_key` to `NULL` before insert), then inserts the new `is_current = true` row. Historical rows are never overwritten or deleted.

---

## 4. Proposed REST Endpoints (NOT Implemented)

| Method & Path | Role | Purpose |
| --- | --- | --- |
| `POST /api/v2/guidance/evaluate` | `STUDENT` | Re-evaluate all active careers using `Phase3StudentProfileQueryService`, persist new immutable snapshot rows, return list |
| `GET /api/v2/guidance/careers?sortBy=suitability&category=...` | `STUDENT` | Return latest independent Suitability + Readiness results (no blended score) |
| `GET /api/v2/guidance/careers/{careerId}` | `STUDENT` | Detailed breakdown for one career (both engines + met skills + gaps + disclaimer) |
| `GET /api/v2/guidance/careers/{careerId}/history` | `STUDENT` | Historical evaluations over time with `configVersion` |
| `GET /api/admin/guidance/configs` | `ADMIN` | Inspect versioned Phase 4 scoring configurations |
| `POST /api/admin/guidance/configs` | `ADMIN` | Publish a new immutable configuration version (marks prior `SUPERSEDED`) |
| `PUT /api/admin/guidance/careers/{careerId}/work-values` | `ADMIN` | Curate optional `career_work_value_profiles` |

---

## 5. V5 Coexistence Contract

- `/api/matches/**` and `CareerMatchingEngineV5` remain **100% unchanged**.
- Existing `CareerResultsPage.tsx` remains untouched; Phase 4 introduces a new `/guidance` view displaying **two separate visual axes/columns** (Suitability vs. Readiness) and optionally a side-by-side "Compare with legacy V5" link.
