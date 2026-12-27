# SkillPilot — Career Guidance Methodology Specification (Phase 1)

**Date:** 2026-12-28  
**Branch:** `feat/career-guidance-redesign` (branched from `main` at `685254b`)  
**Status:** Design specification only (no code, schema, migration, or UI changes).  
**Primary Audience:** University students  
**Initial Career Scope:** ICT occupations  
**Core Product Outputs:** **Career Suitability** and **Current Career Readiness** (strictly separate results)

---

## 1. Epistemic Classification Convention

Throughout the Phase 1 specification suite, claims are explicitly tagged:
- **`[STANDARD]`** — Published international/professional standard (e.g., AERA/APA/NCME 2014, ISO 10667:2020).
- **`[INSTRUMENT]`** — Published, empirically studied assessment tool (e.g., O*NET Interest Profiler Short Form).
- **`[TAXONOMY]`** — Official occupational/skills classification (e.g., O*NET 31.1, ESCO v1.2/v1.2.1).
- **`[RESEARCH]`** — Established methodological principle (e.g., RIASEC, AHP, MCDA, IR ranking metrics).
- **`[DESIGN]`** — Proposed SkillPilot architecture/product decision requiring subsequent implementation and empirical validation.
- **`[UNRESOLVED]`** — Open decision requiring owner, academic supervisor, or expert panel approval.

---

## 2. Why Separate Suitability from Readiness?

**`[DESIGN]`** Existing SkillPilot V5 merges skill fit (`35%`), interests (`20%`), orientation (`15%`), experience (`15%`), and education (`15%`) into a single `0–100` score. For university students, that conflates two fundamentally different questions:

| Dimension | Question Answered | Primary Inputs | Must NOT Be Penalized By |
|---|---|---|---|
| **Career Suitability** | *Could this ICT occupation fit who I am, what interests me, and how I prefer to work?* | RIASEC interests, work values/preferences, education field interest, explicit exclusions | Lack of current technical skills or prior job tenure |
| **Current Career Readiness** | *How prepared am I today to perform in or apply for this ICT occupation?* | Demonstrated/assessed technical competencies, projects, certifications, relevant coursework & experience | Differing personal interest scores |

A first-year computer science student with zero cloud-engineering experience may have **high suitability** and **low current readiness** for Cloud/DevOps Engineer — a productive, honest signal that drives targeted learning rather than discouraging discovery.

---

## 3. Student Information Architecture

### 3.1 Minimal Registration Information (`[DESIGN]`)
- `email` (unique identifier, verification token support)
- `password` (BCrypt strength 12)
- `name` (display name)
- Role defaults strictly to `STUDENT`.

### 3.2 Academic Profile Fields (`[DESIGN]`)
- `degreeLevel` (e.g., Undergraduate, Bachelor, Master, Diploma)
- `majorFieldOfStudy` (structured selection + free-text fallback)
- `institutionName` (optional)
- `academicYear` / `graduationYear` (optional — distinguishes early-year exploration from final-year job readiness)
- `relevantCoursework` (optional structured tags mapped to ICT skills/knowledge)

### 3.3 Optional Personal & Career Context (With Justification)
| Field | Required? | Justification |
|---|---|---|
| `preferredWorkMode` (remote/hybrid/on-site) | Optional | Supports work-context preference filtering |
| `careerPreferences` (`INTERESTED` / `MAYBE` / `NOT_FOR_ME`) | Optional | Explicit student agency; `NOT_FOR_ME` excludes career |
| `locationPreference` | Optional | Relevant only when localized market data exists (never fakes Sri Lankan data from US BLS) |
| Demographic fields (age, gender, ethnicity) | **Not collected by default** | Avoids unnecessary sensitive data collection; only considered in anonymized fairness audits if ethically approved (`[UNRESOLVED]`) |

### 3.4 Competency & Experience Evidence (`[DESIGN]`)
- **Skills:** Self-assessed level (`0–5` or `NULL` unassessed), evidence source (`SELF_ASSESSMENT`, `QUIZ`, `PROJECT`, `CERTIFICATION`, `COURSEWORK`), and timestamp.
- **Projects:** Title, URL/repo, linked ICT skills, role, summary (evidence of applied practice).
- **Certifications:** Provider, credential name, issued date, optional verification URL.
- **Experience:** Role title, industry, duration, linked skills (optional for students).

### 3.5 Consent, Privacy, Retention & Access (`[STANDARD]` ISO 10667-2:2020)
- **Informed consent:** Clear disclosure before any assessment explaining what is measured, that results are guidance (not psychological diagnosis or hiring decisions), and how data is used.
- **Transparency & access:** Students can view, export, update, and request deletion of their own profile, assessment answers, and recommendation history.
- **Retention:** Historical recommendation snapshots retain version references so past guidance remains auditable while honoring account deletion requests.
- **Minimal access:** Only `ROLE_ADMIN` accesses governance/anonymized aggregates; strict per-user ownership checks apply to all student endpoints.

---

## 4. Related Phase 1 Specifications

- [Assessment Design](ASSESSMENT_DESIGN.md)
- [Occupational Knowledge Base](OCCUPATIONAL_KNOWLEDGE_BASE.md)
- [Matching Model Design](MATCHING_MODEL_DESIGN.md)
- [Validation Framework](VALIDATION_FRAMEWORK.md)
- [Career Guidance Development Plan (Phase 0 → Phase 8)](../architecture/CAREER_GUIDANCE_DEVELOPMENT_PLAN.md)
- [Career Guidance Redesign Architecture](../architecture/CAREER_GUIDANCE_REDESIGN.md)
- [Roadmap Integration Contract (Deferred Redesign)](../architecture/ROADMAP_INTEGRATION_CONTRACT.md)
- [System-Wide Impact Analysis (Phase 1.1)](../audit/CAREER_GUIDANCE_SYSTEM_IMPACT_ANALYSIS.md)
- [ICT Occupation Catalogue Assessment (Phase 1.1)](../audit/ICT_OCCUPATION_CATALOGUE_ASSESSMENT.md)
- [Phase 1.2 Lock Report](../audit/CAREER_GUIDANCE_REDESIGN_PHASE_LOCK_REPORT.md)
- [Phase 1 Research Report & Bibliography](../audit/CAREER_GUIDANCE_REDESIGN_RESEARCH_REPORT.md)
