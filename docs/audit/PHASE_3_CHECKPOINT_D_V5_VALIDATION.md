# SkillPilot — Phase 3 Checkpoint D: V5 Matching Validation

Last updated: 2026-12-27
Branch: `develop` | Base HEAD: `751ba5a` | Schema: Flyway `V36` | Engine: `CareerMatchingEngineV5` (**unchanged**) | Status: **CHECKPOINT D COMPLETE — Awaiting Review Before Checkpoint E**

---

## 1. Execution Flow Verified (Actual Source)

`CareerDiscoveryService` → `CareerEvidenceService` (DB `question_option_orientations` V35 + `user_skills` + interests + education + experience, skipping inactive questions) → `CareerMatchingEngineV5` (`Skill 0.35`, `Interest 0.20`, `Orientation 0.15`, `Experience 0.15`, `Education 0.15`; renormalized over evidenced dimensions, clamped 0–100) → `ConfidenceCalculator` (evidence coverage heuristic, **not** statistical probability) → `CareerRecommendationExplainer`.

**Confirmed:** Market observations (`BLS` / `O*NET` / `V26` fixtures) **never** enter V5 matching.

---

## 2. Representative 9-Profile Validation Results (Real DB `PRIMARY_DEMO` Careers)

Automated test: [V5RepresentativeProfilesValidationTest.java](../../backend/src/test/java/com/skillpilot/service/matching/V5RepresentativeProfilesValidationTest.java)

| # | Profile | Actual Top 3 (Score, Confidence, Coverage) | Bottom | Verdict |
|---|---|---|---|---|
| 1 | Software-focused | `backend-developer=79`, `frontend-developer=79`, `software-engineer=79` (`HIGH`, `74–78%`) | `data-scientist=46` | **PASS** |
| 2 | Data science/analytics | `data-analyst=71`, `ai-solutions-engineer=66`, `data-engineer=66` (`HIGH`, `69–75%`) | `frontend-developer=47` | **PASS** |
| 3 | Cloud/DevOps | `cloud-devops-engineer=86` (`HIGH`, `91%`), `ai-solutions-engineer=66`, `backend-developer=66` | `frontend-developer=47` | **PASS** |
| 4 | Cybersecurity | `cybersecurity-analyst=82` (`HIGH`, `80%`), `backend-developer=65`, `cloud-devops-engineer=65` | `software-engineer=46` | **PASS** |
| 5 | Balanced student | `software-engineer=78`, `backend-developer=68`, `frontend-developer=66` (`HIGH`, `65–78%`) | `data-analyst=45` | **PASS** |
| 6 | Incomplete evidence | All `0` (`INSUFFICIENT_EVIDENCE`, `cov=0%`) | `software-engineer=0` | **PASS** (zero fabricated scores!) |
| 7 | Conflicting answers & skills | `ai-solutions-engineer=64`, `data-analyst=64`, `data-engineer=64` | `frontend-developer=45` | **PASS** (appropriately suppressed fit) |
| 8 | Strong skills, weak orientation | `cloud-devops-engineer=74` (`HIGH`, `cov=67%`), `backend-developer=74` (`MEDIUM`, `54%`), `ai-solutions-engineer=74` (`MEDIUM`, `49%`) | `frontend-developer=53` | **PASS** (coverage differentiates tie!) |
| 9 | Strong orientation, weak skills | `backend-developer=39`, `cloud-devops-engineer=39`, `cybersecurity-analyst=39` (`LOW`, `35%`) | `machine-learning-engineer=29` | **PASS** (enthusiasm alone never inflates fit) |

---

## 3. Observed Weaknesses & Future Recommendations (No V5 Changes Made)

1. **Tie frequency in low-differentiation profiles (`1_software`, `8_strong_skills_weak_orient`, `9_strong_orient_weak_skills`):** Because `CareerMatchingEngineV5` rounds `fitScore` to integers, multiple related roles can tie; the UI should always show **evidence coverage and confidence** alongside `fitScore` (and break ties by coverage rather than alphabetical `careerId`).
2. **Data-side note on `2_data`:** `data-scientist` finished slightly behind `data-analyst` when the profile lacked career-specific `orientationProfiles` / `educationProfiles` loaded in the synthetic wrapper; full `CareerDiscoveryService` hydrates those profiles from DB.
3. **Reliability assessment:** **V5 is reliable, deterministic, explainable, and safe to proceed to Checkpoint E.** It handles zero/incomplete evidence (`INSUFFICIENT_EVIDENCE`, `0%`), conflicting evidence, and orientation-only inflation accurately without needing an algorithm rewrite.

---

## 4. Safety Confirmation

- `CareerMatchingEngineV5` weights and scoring logic: **unchanged**.
- Active `skillpilot` DB: **untouched**.
- **No commits or pushes performed.**
