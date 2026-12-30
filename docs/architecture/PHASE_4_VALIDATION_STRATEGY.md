# SkillPilot — Phase 4 Validation Strategy

**Status:** PROPOSED strategy (Stage 4.0 design only — not implemented)

---

## 1. Core Independence Invariants (Must Never Be Violated)

| # | Invariant | Verification Test |
| --- | --- | --- |
| I1 | **No blended score** | Assert DTO JSON schema has no `combinedScore`, `overallScore`, or `fitScore` property |
| I2 | **Changing skill evidence NEVER changes Suitability** | Run evaluation before and after adding/editing/verifying 5 skills; assert `suitability.score`, `coveragePct`, `confidence`, and `dimensions` are byte-identical |
| I3 | **Changing interests/work values/academic profile NEVER changes Readiness** | Run evaluation before and after updating Level 1 profile or degree/major; assert `readiness.*` is byte-identical |
| I4 | **Changing verification status NEVER alters proficiency, selection, or readiness** | Flip `UNVERIFIED → VERIFIED` on any record (selected or unselected, including conflicting records); assert `effectiveProficiency`, `readinessScore`, `conservativeFulfillmentScore`, and `band` are byte-identical while verification metadata updates |
| I5 | **Missing evidence ≠ explicit zero** | Compare Career A with `skill = NULL` vs. Career B with `skill = 0`: Career A has lower `skillCoveragePct` and unchanged assessed `readinessScore`; Career B counts as assessed at `0.00` fulfillment |
| I6 | **Certification with `proficiencyLevel = NULL` remains `UNASSESSED`** | Add `CERTIFICATION` (`VERIFIED`, `proficiencyLevel = NULL`); assert `effectiveProficiency = null`, `hasUnassessedEvidence = true`, and `readinessScore` unchanged |
| I7 | **Strict determinism** | Run both engines twice on identical snapshot + config version; assert identical scores, bands, ordering, and explanation lists |
| I8 | **Legacy & Phase 3 isolation** | Assert row counts and checksums of `user_skills`, `user_question_answers`, `career_match_results`, `student_skill_evidence`, and `student_interest_profiles` are unchanged before/after evaluation |

---

## 2. Worked Golden Test Cases (Exact Expected Outputs)

### Suitability Golden Tests (`CareerSuitabilityEngineTest`)
| Case | Inputs | Expected Outputs |
| --- | --- | --- |
| **S-1: Full match** | `u=(25,90,40,30,45,70)`, `c=(35,95,30,20,35,80)`, `W_V=90.00`, `CS Bachelor's (PRIMARY 0.90)` | `S_R=91.61`, `S_W=90.00`, `S_A=90.00`, **`suitability=90.89`**, `coverage=100%`, `HIGH`, `qualificationCompatibility=NOT_EVALUATED_NO_CAREER_REQUIREMENT` |
| **S-2: Missing work-value career profile (`4023af4` baseline)** | Same as S-1, `career_work_value_profiles` empty | `S_W=NULL`, **`suitability=91.11`**, `coverage=80%`, `HIGH` |
| **S-3: `S=NULL` vs `E=0`** | `u=(25,90,40,NULL,0,70)`, same `c` | `S` excluded from `Σw`, `E=0` included (`sim_E=65`), **`S_R=88.55`**, `|E|=5/6` |
| **S-4: `< 3` eligible RIASEC dims** | Only 2 non-null student RIASEC dims | `S_R=NULL`, `UNAVAILABLE` |
| **S-5: Empty snapshot** | No interest profile, no degree/major | `suitability=NULL`, `coverage=0%`, `INSUFFICIENT_EVIDENCE` |
| **S-6: High interest, zero skill evidence** | Full RIASEC/Academic match, `activeSkillEvidence=[]` | High `suitability` + `readiness=NULL` (`NO_SKILL_EVIDENCE`, `verificationRatePct=NULL`) |
| **S-7: O*NET `1–7` normalization** | `c_raw=7.0 → 100.0`, `c_raw=1.0 → 0.0`, `c_raw=4.0 → 50.0` | Matches `0–100` equivalent exactly |
| **S-8: Elevation-warning boundary (provisional `< 10.0`)** | Student RIASEC spreads of `9.99`, `10.00`, `10.01` across `≥ 4` dims | `9.99 → elevationWarning=true`; `10.00 → false`; `10.01 → false` |
| **S-9: Two-career RIASEC floor ranking sensitivity** | `u=(35,90,30,95,35,80)` vs Career A `(35,95,30,5,35,80)` and Career B `(35,95,30,35,35,75)` | Floor `0`: A=`96.70` > B=`90.33`; Floor `10`: A=`95.18` > B=`90.33`; Floor `20`: A=`92.29` > B=`90.33`; Floor `30`: **B=`90.33` > A=`89.59` (rank flip)** |
| **S-10: Academic alias governance, ambiguity & non-equivalence** | Valid `"cs"` vs `"Computer Science"`; Ambiguous `"computing"`; Non-equivalent `"software engineering"` vs `"computer science"`; Unrelated `"Classical Literature"`; Missing career profile | `"cs"` → `MATCHED` (`90.00`, `academicAliasVersion="academic-aliases-v1.0"`); `"computing"` → `NULL` (`AMBIGUOUS_FIELD`); `"software engineering"` ≠ `"computer science"` → no auto-equivalence (`UNRELATED_FIELD`, `NULL`); Unrelated PhD → `NULL` (`UNRELATED_FIELD`, mismatch emitted); Missing career profile → `NULL` (`CAREER_EDUCATION_PROFILE_MISSING`) |

### Readiness Golden Tests (`CareerReadinessEngineTest`)
| Case | Inputs | Expected Outputs |
| --- | --- | --- |
| **R-1: Mixed assessed/unassessed/zero** | Python `4/4` (ess, VER), SQL `2/3` (ess, UNV), Docker `NULL/3` (ess), Git `0/2` (opt, UNV); `essentialMultiplier=1.50` | **`readiness=72.00`**, **`conservative=52.94`**, `coverage=75.0%`, `met=1/4`, `essentialMet=1/3`, `verificationRate=33.3%`, `band=DEVELOPING` |
| **R-2: All skills unassessed (`\|S\|>0`)** | `activeSkillEvidence=[]` | `readiness=NULL`, `conservative=0.00`, `coverage=0.0%`, `verificationRatePct=NULL` (`NOT_APPLICABLE`), `band=NO_SKILL_EVIDENCE` |
| **R-3: Over-proficiency cap** | Python `5/4` (ess), SQL `0/3` (ess) | Python capped at `f_s=1.0`; SQL `0.0`; cannot mask SQL gap |
| **R-4: Single easy skill at 5/5** | 10 required skills, only 1 optional skill assessed at `5/5` | `readiness=100.00` (assessed), `conservative` very low, `coverage=10.0%`, `band=EARLY_STAGE` |
| **R-5: Historical proficiency variation (verification-independent)** | (a) `2026-01-01` `VERIFIED` level `4` vs `2026-06-01` `UNVERIFIED` level `2`; (b) Two undated records level `3` (`UNVERIFIED`) vs level `4` (`VERIFIED`) | (a) Selects **`2026-06-01` level `2`** (newer date wins regardless of verification!), `hasMultipleHistoricalProficiencyLevels=true`, `anyVerifiedRecord=true`; (b) Selects level **`4`** (highest proficiency tie-break), flipping verification on either leaves scores unchanged |
| **R-6: Certification with `NULL` proficiency & verification count overlap** | (a) Sole `CERTIFICATION/VERIFIED/NULL`; (b) Verified `NULL` cert + separate `SELF_REPORT/UNVERIFIED/3`; (c) One skill with a `VERIFIED` scored record (`3`, older), a `VERIFIED` `NULL`-proficiency record, AND a newer `UNVERIFIED` scored record (`4`) | (a) `effectiveProficiency=NULL`, `hasUnassessedEvidence=true`; (b) `effectiveProficiency=3`, `selectedVerificationStatus=UNVERIFIED`, `anyVerifiedAssessedCount=1`, `anyVerifiedArtifactAssessedCount=1`, `anyVerifiedScoredAssessedCount=0`; (c) `effectiveProficiency=4` (`selectedVerificationStatus=UNVERIFIED` — **not** verified!), `anyVerifiedAssessedCount=1` (unique skill!), `anyVerifiedScoredAssessedCount=1` **AND** `anyVerifiedArtifactAssessedCount=1` (independent overlapping counts), `hasMultipleHistoricalProficiencyLevels=true` |
| **R-7: Essential gate & coverage gate on `READY` band** | (a) `conservative=90.0`, 1 essential skill at `2/3`; (b) `9/10` met, 1 optional unassessed, `conservative=90.0`, `coverage=90%`; (c) `conservative=86.0`, all essentials met, `coverage=75%` | (a) **Cannot** be `READY` (essential unmet); (b) **`READY` allowed**; (c) **Cannot** be `READY` (`coverage < 80%`) |
| **R-8: Career with zero required skills** | `career.requiredSkills = []` | `readiness=NULL`, `conservative=NULL`, `coverage=NULL`, `verificationRatePct=NULL`, `band=UNAVAILABLE_NO_REQUIREMENTS` |

---

## 3. Integration, MySQL & E2E Validation Plan

1. **Backend H2 MockMvc (`Phase4GuidanceApiH2Test`):**
   - Auth/RBAC (`401` anonymous, `403` student on `/api/admin/guidance/**`, `200` admin).
   - Ownership isolation (student B cannot read student A's evaluations or history).
   - Re-evaluation preserves prior history rows (`is_current=false` on previous, `true` on latest), stores immutable `input_snapshot_json` + `input_snapshot_sha256` (sufficient to replay original scores even after reference/student rows later change), records `academic_alias_version` + career-reference versions, and allows concurrent calls safely via `PESSIMISTIC_WRITE` + `uq_p4_eval_active` generated unique key.
   - Sorting (`suitability`, `readiness`, `fulfillment`, `title`) puts `NULL` scores last.
   - Zero writes to Phase 3 or legacy tables.
2. **MySQL 8.0.42 Upgrade (`Phase4V43ToV45UpgradeMySqlIntegrationTest`):**
   - Opt-in (`-Dskillpilot.run.phase4.mysql.tests=true`), strictly disposable `skillpilot_test`.
   - Verifies `UPGRADE_ALLOWED`, `V43 → V45`, legacy & Phase 3 row preservation, `Hibernate ddl-auto=validate`, and drops `skillpilot_test` in `finally`.
3. **Full Regressions:**
   - Complete Maven suite (including existing V5, Roadmap, Auth, OKB, Phase 3 tests).
   - Frontend `lint`, `test` (`guidanceV2.test.ts` + all existing), `build`.
   - Python data pipeline tests (`17/17`).
4. **Playwright E2E (`frontend/e2e/phase4-guidance.spec.ts`):**
   - Isolated `skillpilot_e2e` (`V45`), ports `3002`/`8081`.
   - Student views independent Suitability vs. Readiness across desktop (`1280×800`), tablet (`768×1024`), mobile (`390×844`).
   - Confirms `Unassessed` never renders as `0`, disclaimer is visible, sorting switches cleanly, and legacy V5 `/matches` remains unchanged.
