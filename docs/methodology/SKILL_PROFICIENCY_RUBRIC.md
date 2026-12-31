# SkillPilot — Draft 0–5 ICT Skill Proficiency Rubric

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign`  
**Status:** **DRAFT — Requires ICT lecturer & practitioner review before Phase 3/4 activation.**

---

## 1. Non-Conversion Rule (Critical)

- **Do NOT mathematically convert O*NET's `0–7` Level (`LV`) scale into SkillPilot's `0–5` scale** (e.g., never apply `round(lv * 5 / 7)`).
- O*NET `LV` values measure task-complexity anchors specific to the U.S. occupational survey (with separate `IM` Importance ratings). Preserve original O*NET `LV` and `IM` values unchanged in provenance records.
- SkillPilot's `0–5` rubric describes **observable university-student capabilities** and is authored independently.

---

## 2. Draft SkillPilot 0–5 Proficiency Rubric

| Level | Label | Observable Capability | Illustrative Supporting Evidence *(source is orthogonal, NOT ranked)* |
|---:|---|---|---|
| `NULL` | **Unassessed** | Not yet rated or demonstrated. | No record (reduces coverage; never treated as `0`). |
| `0` | **No Exposure** | Explicitly confirms no prior exposure or hands-on experience. | Explicit student `SELF_REPORT` selection of `0`. |
| `1` | **Foundational Awareness** | Recognizes core terminology, purpose, and basic concepts; cannot apply independently. | Intro lecture notes, reading log, conceptual quiz (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`). |
| `2` | **Guided Application** | Applies basic features/syntax in structured exercises or following step-by-step instructions. | Completed lab sheets, guided tutorials, introductory coursework (`COURSEWORK`, `PRACTICAL_ASSESSMENT`). |
| `3` | **Independent Academic Application** | Designs and implements small-to-medium solutions independently with standard documentation and debugging. | Standalone coursework assignment, personal project, hackathon prototype (`PROJECT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`). |
| `4` | **Applied / Team-Grade Execution** | Delivers reliable, tested, maintainable solutions within realistic constraints, code reviews, or team workflows. | Capstone system, internship deliverable, open-source contribution, verified applied credential (`PROJECT`, `EMPLOYMENT`, `CERTIFICATION`). |
| `5` | **Advanced / Evaluative Mastery** | Diagnoses subtle trade-offs, optimizes complex systems, evaluates alternatives, and guides/reviews others' work. | Production architecture ownership, published technical work, peer mentoring, senior practical review (`EMPLOYMENT`, `PROJECT`, `PRACTICAL_ASSESSMENT`). |

---

## 3. Self-Reported vs. Demonstrated Proficiency

- Every stored competency keeps **four orthogonal fields**:
  - `proficiency_level` (`0–5` or `NULL`)
  - `evidence_source` (`SELF_REPORT`, `COURSEWORK`, `PRACTICAL_ASSESSMENT`, `PROJECT`, `EMPLOYMENT`, `CERTIFICATION`)
  - `verification_status` (`UNVERIFIED`, `PARTIALLY_VERIFIED`, `VERIFIED`)
  - `quality_and_provenance` (artifact URL, issuer, reviewer, date)
- A `CERTIFICATION` does **not** automatically imply Level `4` or `5` practical proficiency without matching observable evidence.
- Self-reported ratings are clearly marked `UNVERIFIED` / `SELF_REPORT` in student and reviewer views.

---

## 4. Lecturer Review Checklist (Required Before Phase 3)

- [ ] Are observable verbs unambiguous between adjacent levels (`1→2`, `2→3`, `3→4`, `4→5`)?
- [ ] Does the rubric generalize cleanly across software, data/AI, cybersecurity, cloud/networking, and UX/product ICT skills?
- [ ] Are entry-level graduate expectations appropriately anchored around Level `3` (rather than inflating to `4–5`)?
