# SkillPilot — Phase 3 Assessment Item Bank v1 Review (`sp-discovery-v1`)

**Date:** 2026-12-29
**Branch:** `feat/career-guidance-redesign`
**Baseline HEAD:** `6bf209f` (`test(okb): verify V36-to-V40 upgrade and close Phase 2`)
**Status:** **PENDING OWNER APPROVAL — STOP GATE** *(Zero V42 seed SQL created; zero items inserted into any database; Stage 3.B not started)*
**Instrument Code:** `sp-discovery-v1`
**Classification:** **Original SkillPilot Exploratory Instrument** *(not a psychometrically validated instrument; not a probability of career success; not a personality diagnosis; not derived from protected O*NET Interest Profiler items)*

---

## 1. Mandatory Exploratory Disclaimer

To be displayed verbatim before starting Level 1 and alongside every computed profile:

> **Exploratory Guidance Notice:** This short assessment explores your current activity preferences and workplace values to help you discover ICT career paths worth learning more about. It is **not** a validated psychological test, **not** a measure of your technical ability or intelligence, and **not** a prediction of career success. Missing answers are left unassessed and are never treated as low interest.

---

## 2. Shared 5-Point Response Scale

Used uniformly across all 18 Level 1 RIASEC items, all 12 Level 2 RIASEC items, and all 6 Level 1 Work-Value items (adapted label wording for Work Values shown below).

### RIASEC Interest Scale (`LIKERT_5`)
| Option Code | Label | Numeric Value |
|---|---|---:|
| `SD` | Strongly Dislike | `0` |
| `D` | Dislike | `1` |
| `N` | Neutral | `2` |
| `L` | Like | `3` |
| `SL` | Strongly Like | `4` |

### Work-Value Importance Scale (`LIKERT_5`)
| Option Code | Label | Numeric Value |
|---|---|---:|
| `NI` | Not Important | `0` |
| `SI` | Slightly Important | `1` |
| `MI` | Moderately Important | `2` |
| `VI` | Very Important | `3` |
| `EI` | Extremely Important | `4` |

All items in `sp-discovery-v1` use **`POSITIVE`** scoring direction and **`reverseScored = false`** to maximize clarity for university students and keep scoring transparent and auditable.

---

## 3. Level 1 — Quick Discovery (24 Items Total; Target: ~3–5 Minutes)

### 3.1 Level 1 RIASEC Interest Items (18 Items — 3 per Dimension)

| Item Code | Dimension | Exact Prompt | Scoring | Reverse | Est. Time | Construct Rationale |
|---|---|---|---|---|---|---|
| `L1_R_1` | **R** (Realistic) | Configuring physical network equipment such as routers or switches in a lab | `+` | No | 10s | Hands-on hardware/infrastructure setup typical of Realistic ICT work |
| `L1_R_2` | **R** (Realistic) | Assembling or troubleshooting computer hardware components | `+` | No | 10s | Concrete, physical diagnostic interaction with devices |
| `L1_R_3` | **R** (Realistic) | Setting up a small server environment with cables, power, and rack hardware | `+` | No | 10s | Practical, tangible systems deployment task |
| `L1_I_1` | **I** (Investigative) | Investigating why a software system slows down under heavy load | `+` | No | 10s | Analytical root-cause inquiry into technical behavior |
| `L1_I_2` | **I** (Investigative) | Exploring patterns inside an unfamiliar dataset to answer a question | `+` | No | 10s | Empirical, hypothesis-driven analytical exploration |
| `L1_I_3` | **I** (Investigative) | Reading technical documentation to understand how a new algorithm works | `+` | No | 10s | Deep conceptual learning and scientific/technical curiosity |
| `L1_A_1` | **A** (Artistic) | Designing the visual layout of a mobile app screen | `+` | No | 10s | Aesthetic composition and visual expression in digital products |
| `L1_A_2` | **A** (Artistic) | Creating interactive prototypes to test a new user experience concept | `+` | No | 10s | Creative ideation and open-ended interaction design |
| `L1_A_3` | **A** (Artistic) | Choosing typography, colors, and icons to give a website a cohesive identity | `+` | No | 10s | Stylistic curation and expressive communication |
| `L1_S_1` | **S** (Social) | Explaining a technical concept patiently to a classmate who is stuck | `+` | No | 10s | Teaching, mentoring, and supportive interpersonal communication |
| `L1_S_2` | **S** (Social) | Facilitating a group discussion so every teammate can contribute ideas | `+` | No | 10s | Collaborative people-oriented coordination |
| `L1_S_3` | **S** (Social) | Helping non-technical users resolve problems with software they use daily | `+` | No | 10s | Service-oriented empathy and direct user assistance |
| `L1_E_1` | **E** (Enterprising) | Pitching a project idea to persuade others to back it | `+` | No | 10s | Persuasion, advocacy, and initiative-taking |
| `L1_E_2` | **E** (Enterprising) | Taking the lead to define milestones and keep a student project moving | `+` | No | 10s | Leadership, goal setting, and project direction |
| `L1_E_3` | **E** (Enterprising) | Negotiating feature priorities with stakeholders who have competing goals | `+` | No | 10s | Influencing, decision ownership, and business-oriented trade-offs |
| `L1_C_1` | **C** (Conventional) | Organizing technical records using a clear naming scheme and folder structure | `+` | No | 10s | Orderly information management and structured consistency |
| `L1_C_2` | **C** (Conventional) | Checking a spreadsheet or database table carefully for formatting errors | `+` | No | 10s | Detail-oriented verification against established rules |
| `L1_C_3` | **C** (Conventional) | Following a standardized checklist to verify a release before submission | `+` | No | 10s | Systematic, rule-guided procedural accuracy |

### 3.2 Level 1 Work-Value Items (6 Items — 1 per Approved Domain)

> **Operational Limitation:** Each work value is measured by a **single exploratory item** in v1. It indicates stated priority only — **never** a validated psychometric scale — and is never combined into RIASEC scores.

| Item Code | Work-Value Domain | Operational Definition | Exact Prompt | Scoring | Reverse | Est. Time |
|---|---|---|---|---|---|---|
| `L1_WV_AUTONOMY` | `AUTONOMY` | Preference for self-directed decision-making over close supervision | Having freedom to decide how to complete my daily technical tasks | `+` | No | 10s |
| `L1_WV_COLLAB` | `COLLABORATION` | Preference for working closely with teammates rather than solo | Working closely with a team on shared deliverables every week | `+` | No | 10s |
| `L1_WV_STABILITY` | `STABILITY` | Preference for predictable workflows, role clarity, and steady routines | Having a predictable work schedule with clearly defined responsibilities | `+` | No | 10s |
| `L1_WV_IMPACT` | `IMPACT` | Preference for work that visibly improves outcomes for real users or society | Seeing my work directly help real users solve everyday problems | `+` | No | 10s |
| `L1_WV_CREATIVITY` | `CREATIVITY` | Preference for open-ended problem solving and original approaches | Regularly having room to experiment with unconventional solutions | `+` | No | 10s |
| `L1_WV_TECHDEPTH` | `TECHNICAL_DEPTH` | Preference for deep specialization in complex technical craft | Spending most of my time mastering complex technical fundamentals | `+` | No | 10s |

**Level 1 Estimated Completion Time:** 24 items × ~10s = **~4 minutes** (comfortably inside the 3–5 minute UX target).

---

## 4. Level 2 — Adaptive Discovery (12 Items Total; Estimated Duration: ~1–3.5 Minutes Optional)

2 original follow-up items per RIASEC dimension. Triggered deterministically by `pg_adaptive_rules` — **never** repeating any Level 1 item.

| Item Code | Dimension | Exact Prompt | Scoring | Reverse | Est. Time | Purpose & Disambiguation Rationale |
|---|---|---|---|---|---|---|
| `L2_R_1` | **R** (Realistic) | Building or wiring a sensor-based device such as a microcontroller project | `+` | No | 12s | Distinguishes embedded/hands-on prototyping interest from general lab setup |
| `L2_R_2` | **R** (Realistic) | Performing hands-on maintenance to keep physical lab machines running reliably | `+` | No | 12s | Confirms sustained operational/hardware affinity vs. one-time curiosity |
| `L2_I_1` | **I** (Investigative) | Designing a controlled benchmark to compare two competing technical approaches | `+` | No | 12s | Distinguishes structured experimentation from casual reading |
| `L2_I_2` | **I** (Investigative) | Analyzing log files systematically to trace the cause of an intermittent bug | `+` | No | 12s | Confirms persistent investigative reasoning under ambiguity |
| `L2_A_1` | **A** (Artistic) | Sketching multiple distinct interface concepts before choosing a visual direction | `+` | No | 12s | Distinguishes divergent creative exploration from following a template |
| `L2_A_2` | **A** (Artistic) | Writing clear, engaging microcopy or storytelling elements inside a digital product | `+` | No | 12s | Captures expressive verbal/content creativity beyond visual graphics |
| `L2_S_1` | **S** (Social) | Gathering feedback from users through calm, one-on-one usability conversations | `+` | No | 12s | Distinguishes active listening & user empathy from teaching alone |
| `L2_S_2` | **S** (Social) | Onboarding a new team member so they feel confident contributing early | `+` | No | 12s | Confirms mentoring & supportive team integration preference |
| `L2_E_1` | **E** (Enterprising) | Researching user demand to decide which product idea is worth pursuing first | `+` | No | 12s | Distinguishes strategic opportunity evaluation from presentation charisma |
| `L2_E_2` | **E** (Enterprising) | Coordinating timelines and expectations across two groups working on one launch | `+` | No | 12s | Confirms cross-group ownership and delivery leadership |
| `L2_C_1` | **C** (Conventional) | Maintaining a standardized documentation register so entries stay easy to audit | `+` | No | 12s | Distinguishes governance/compliance precision from ad-hoc neatness |
| `L2_C_2` | **C** (Conventional) | Reconciling data records from two tables to ensure every field matches exactly | `+` | No | 12s | Confirms rigorous consistency-checking across structured records |

**Level 2 Estimated Completion Time:** 2–12 triggered items × ~12s = **~24 seconds to ~2.4 minutes** of answering time, plus ~30–60s of intro/reflection ≈ **~1–3.5 minutes** total depending on how many rules trigger (optional).

---

## 5. Scoring & Weighting Specification

1. **Per-item numeric score:** `0..4` (`SD=0`, `D=1`, `N=2`, `L=3`, `SL=4`). All items are positive-scored (`reverseScored = false`).
2. **Dimension normalization formula (identical for Level 1 and Level 2):**
   `dimensionScore = (mean(validAnsweredResponses) / 4.0) × 100.0` (rounded `HALF_UP` to 2 decimal places).
3. **Equal item weighting across Level 1 + Level 2:** When Level 2 items are assigned to a dimension, every valid answered item (Level 1 + assigned Level 2) carries equal weight (`1.0`). Because the mean is divided by the number of *answered* items (and then scaled by `100 / 4`), completing more items refines precision without inflating scores.
4. **Minimum eligibility rule:** A RIASEC dimension becomes score-eligible only when **at least 2 of its 3 Level 1 items** have valid responses:
   - `0/3` or `1/3` Level 1 answered → **`NULL`** (never `0`, never `50`). **Dimensions with `0` or `1` Level 1 responses cannot become score-eligible through Level 2 responses alone**; students should resume or complete the missing Level 1 questions where possible.
   - `2/3` or `3/3` Level 1 answered → numeric score `0.00–100.00`.
5. **Separate coverage tracking (`dimension_coverage_json`):** Records `l1Expected` (`3`), `l1Answered`, `l2Assigned`, `l2Answered`, `totalAssigned`, `totalAnswered`, and `coveragePct` independently from score.
6. **Work-value scoring (`work_values_json`):** Each single item is normalized independently as `(numericValue / 4.0) × 100.0`, or `NULL` if unanswered. Never blended into RIASEC scores.
7. **Profile lifecycle & history preservation:**
   - Declining or abandoning Level 2 **preserves the completed Level 1 profile as `is_current = true`**.
   - **Only successful Level 2 completion** creates the updated `student_interest_profiles` row marked `is_current = true` and atomically marks the prior profile `is_current = false`.
   - All historical sessions, responses, and profiles remain immutable and queryable.

---

## 6. Adaptive Rule-to-Item Mapping (`pg_adaptive_rules`)

Evaluated deterministically in ascending `priority` order. Multiple rules (including both `TOP_DIMENSION_TIE` and `HIGH_AMBIGUITY_SPREAD`) may trigger simultaneously — priority determines **rule evaluation order**, **not** score weighting. Target item codes are merged in evaluation order, deduplicated, already-answered Level 1 items are never repeated, and total assigned Level 2 items never exceed `12`.

| Priority | Rule Code | Trigger Type | Provisional Threshold (Exploratory Heuristic) | Target Level 2 Item Codes |
|---:|---|---|---|---|
| `10` | `RULE_LOW_COVERAGE` | `LOW_COVERAGE_DIMENSION` | Any eligible dimension with **exactly `2/3`** answered Level 1 items *(dimensions with `0/3` or `1/3` remain `NULL`; students should resume/complete missing Level 1 items where possible)* | `L2_<D>_1`, `L2_<D>_2` for each `2/3`-covered dimension `D` |
| `20` | `RULE_TOP_TIE` | `TOP_DIMENSION_TIE` | `top1 - top2 <= 5.0` points (among eligible dimensions) | `L2_<top1>_1`, `L2_<top1>_2`, `L2_<top2>_1`, `L2_<top2>_2` |
| `30` | `RULE_HIGH_AMBIGUITY` | `HIGH_AMBIGUITY_SPREAD` | `top1 - top3 <= 10.0` points (among eligible dimensions, when ≥ 3 eligible) | `L2_<top1>_1`, `L2_<top1>_2`, `L2_<top2>_1`, `L2_<top2>_2`, `L2_<top3>_1`, `L2_<top3>_2` |

*(If no rule triggers, Level 2 remains optionally available upon student choice without being presented as necessary.)*

---

## 7. Originality & O*NET IP Contamination Review

- **Zero verbatim or paraphrased O*NET Interest Profiler items:** All 30 RIASEC-informed items are original ICT-university-context scenarios (hardware labs, software debugging, UI prototypes, student project facilitation, release checklists). None reuse classic O*NET IP phrasing (e.g., no "Build kitchen cabinets", "Lay brick or tile", "Develop a new medicine", etc.).
- **Zero copyrighted third-party scales:** All 6 work-value items are original single-item exploratory prompts informed conceptually by general work-context constructs.
- **No self-claimed ability measurement:** Every item asks about preference/interest or stated importance, never claiming to measure cognitive ability or skill mastery.

---

## 8. Known Limitations

1. **Unvalidated exploratory instrument:** Empirical internal consistency (Cronbach's alpha), test–retest stability, and expert content-validity review (Phase 5, `≥ 3` ICT lecturers/advisors) have not yet been conducted.
2. **Single-item work values:** Each of the 6 work-value domains uses 1 item in v1 to keep onboarding within ~3–5 minutes; treat as directional preferences only.
3. **Provisional branching heuristics:** The `5.0`-point tie threshold and `10.0`-point ambiguity spread are transparent engineering heuristics stored in `pg_adaptive_rules`, tunable in future immutable versions (`sp-discovery-v2`).

---

## 9. Owner Approval Request

Please review and reply with either:
- **Approved as written** (authorizes proceeding to `V41–V43` including `V42` seed and Stages `3.A–3.E` sequentially), **OR**
- **Specific edits** to any item prompt, dimension mapping, scale label, or branching threshold.
