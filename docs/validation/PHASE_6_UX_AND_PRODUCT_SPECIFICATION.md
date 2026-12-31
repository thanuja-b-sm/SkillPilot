# SkillPilot — Phase 6 UX & Product Specification (Phase 6.2 Unified Student Journey)

**Architecture Reference:** [`PHASE_6_TARGET_ARCHITECTURE.md`](PHASE_6_TARGET_ARCHITECTURE.md)

## 1. New Unified Student Journey
`1. Profile (/profile) → 2. Assessment (/assessment-v2) → 3. Skill Evidence (/evidence) → 4. Career Guidance (/guidance) → 5. Detail Inspection → 6. Authoritative Target (/target-selection) → 7. Gap Analysis (/skill-gap) → [8. Roadmap — Phase 7 Handoff]`

- **Single authoritative navigation in `Header.tsx`:** remove legacy `Discovery` (5-step wizard) and `Matches (V5)` from active top navigation.
- Students are **never** forced through a rigid lockstep wizard; each step has clear status, empty states, and next-step CTAs.

## 2. Screen-by-Screen Specification

| Step / Screen | Purpose | Inputs | Outputs / Actions | Empty / Partial / Stale States |
| --- | --- | --- | --- | --- |
| **1. Profile** (`/profile`) | Identity, contact, academic major, education, experience | Profile fields (`PUT /api/user/profile`) | Updated `users` record; note that `majorFieldOfStudy` affects Suitability | Profile completeness % explicitly labeled *not* suitability/readiness; link to refresh `/guidance` |
| **2. Assessment** (`/assessment-v2`) | Formal RIASEC + work-values + consent (Phase 3) | Consent + L1 (18+6) + optional L2 (2–12) | Current `student_interest_profiles`; CTAs to **Add Skill Evidence** and **View Guidance** | Resume in-progress session; clear exploratory disclaimer |
| **3. Skill Evidence** (`/evidence`) | Canonical skill portfolio (Phase 3) | Skill, proficiency (1–5 or `NULL`), source, artifact URL, date | `student_skill_evidence`; dual verification chips; CTA to **Evaluate Readiness** | Explicitly states editing substantive fields resets verification to `UNVERIFIED` |
| **4. Guidance & Comparison** (`/guidance`) | Independent Suitability & Readiness across 28 careers | `POST /api/v2/guidance/evaluate`, `GET /api/v2/guidance/careers?sortBy=&category=` | 2×2 scatter plot (`NULL`s omitted) + accessible table alternative + NULL-last sort + category filter + **Set as Target** | Banner prompts **Run Evaluation** if inputs changed; `NULL` renders `Unavailable` / `Unassessed` (never `0%`) |
| **5. Career Detail** (modal on `/guidance`) | Inspect single career | `GET /api/v2/guidance/careers/{careerId}` + `/history` | Suitability breakdown, academic status, RIASEC note, readiness met/gaps, verification summary, snapshot history, **Set as Target** | Truthful missing-data labels (`No Requirements Yet`, `No RIASEC Profile`, `No Work-Value Profile`) |
| **6. My Target** (`/target-selection`) | Single committed career goal | `GET/PUT /api/user/target-career`, `/history` | Authoritative target + Phase 4 evaluation summary + change-target modal (reads `/guidance`, not V5) + history list | Empty state links to `/guidance`; never reads legacy V5 matches |
| **7. Gap Analysis** (`/skill-gap`) | Organize Phase 4 gaps for target career | `GET /api/v2/guidance/target/gap` | **Essential Gaps**, **Supporting Gaps**, **Unassessed Skills (Not Weaknesses)**, **Met Benchmarks**; Phase 4 readiness reused verbatim | `0` reqs → `No Requirements Published Yet` (never `0%`); stale-evaluation refresh CTA; link to `/evidence` |
| **8. Roadmap** (`/roadmap`) | **Phase 7 Handoff** | Existing Phase 6-unchanged endpoints | Clear transition banner noting Roadmap redesign happens in Phase 7 | Unmodified in Phase 6 |

## 3. Shared Design Language & Responsive Behavior
- Retain SkillPilot's blue/white palette, dark navy accents, clean rounded cards, and clear typography.
- Mobile (`390px`), tablet (`768px`), and desktop (`1280px`): zero horizontal clipping; stacked summary cards above horizontal-scroll comparison tables.
- Distinct concepts always labeled separately: **Profile Completeness**, **Assessment Coverage**, **Skill Coverage**, **Exploratory Suitability**, **Readiness on Assessed Skills**, **Overall Requirement Fulfillment**.
