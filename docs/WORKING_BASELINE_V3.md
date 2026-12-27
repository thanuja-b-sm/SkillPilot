# SkillPilot v3 — Working Baseline

> Historical baseline dated 2026-10-05. It predates matching V5, Flyway V32/V33, the Major Update 2 admin/data work and current Phase 0 findings. Preserve it as a record; use [current docs index](README.md) and the current source-backed audit for present behavior.

Date: 2026-10-05
Status: cleaned development baseline; core architecture stabilized, further product hardening still required.

## 1. Product definition

SkillPilot is a career-fit and growth-planning application for students and early-career users.

Core promise:

1. Understand the user.
2. Recommend careers using deterministic, explainable logic.
3. Show the skill gaps for a selected target career.
4. Turn those gaps into a realistic learning roadmap.
5. Track progress without losing history.

The system must not invent user facts, scores, courses, market statistics, or readiness values.

## 2. Authoritative architecture

React is the presentation layer. Spring Boot owns business logic and authoritative calculations. MySQL + Flyway own persistent data. The optional AI layer explains deterministic outputs; it does not select careers, calculate scores, decide gaps, or generate authoritative progress state.

Flow:

React → Spring Boot API → deterministic services → MySQL
                                         ↘ optional AI explanation

There is no frontend career-scoring, skill-gap, or roadmap fallback engine.

## 3. User flow

Register → Profile → Assessment → Career Results → Target Career → Skill Gap → Roadmap → Progress

Registration collects only account essentials. Profile and assessment own the richer career inputs.

The assessment saves a local draft while the user works through the wizard and submits the completed set in one batch. Reset for an authenticated user clears the persisted answers as well as local state.

## 4. Career intelligence

### Career fit engine v3

The engine is deterministic and bounded to 0–100.

Default configuration:

- Skill fit: 65%
- Assessment / interest fit: 35% when relevant assessment evidence exists
- Essential-skill multiplier: 15%
- Minimum match threshold: 55

When assessment evidence is absent, missing evidence is not treated as negative or positive evidence; the engine can calculate from available skill evidence but confidence is reduced.

Every future recommendation version should be traceable to:

- user input state/version
- career/master-data version
- algorithm version
- configuration version

## 5. Skill gap engine v3

Gap is based on explicit skill evidence:

`gap = required level - current level`

Missing user evidence is not converted into positive evidence. A career with no requirements does not produce 100% readiness; the result is considered incomplete.

Education and experience are profile information but are not currently used as hidden readiness multipliers.

## 6. Roadmap engine v3

Roadmaps are generated from actual skill gaps. Supported durations are 3, 6 and 12 months.

Roadmap output consists of learning milestones/tasks tied to stable skill identifiers. Newly generated milestones start as `not_started`.

There are no generated placeholder course titles such as “Mastering X”. Resource recommendations must eventually point to real, maintained resources; otherwise the roadmap should state a learning objective instead.

Progress must attach to stable milestone identity, not array position, so regeneration can preserve completed work.

## 7. State and UX rules

UI state has four honest states:

- Loading
- Success
- Empty / insufficient data
- Error

Do not display fabricated fallback numbers when an API request fails.

Server data should be refreshed through the API rather than maintaining a second business-logic implementation in React.

Target-career selection must persist successfully before navigation proceeds. Target-dependent data is refreshed together and stale requests are ignored.

## 8. Market intelligence / Career Growth

The current baseline intentionally does not present unsourced growth percentages as intelligence.

A future market-data layer should store:

- career
- geography/market
- period
- growth signal
- demand signal
- salary signal where available
- source name and URL
- source publication date
- ingestion timestamp
- confidence
- data version

Admins should review imports and data quality; they should not manually type career growth percentages every day.

A market outlook should remain separate from personal career fit until the data pipeline is strong enough to justify combining them.

## 9. Security baseline

- Credentials come from environment variables.
- Committed secrets must be rotated if they were previously exposed.
- The production application does not seed known users with fixed passwords.
- AI endpoints require authentication.
- Error responses should avoid leaking stack traces or internal exception details.

## 10. Database direction

Existing Flyway history is retained. Migration `V12__skillpilot_v3_cleanup_and_scoring_defaults.sql` removes obsolete roadmap-template data and normalizes the new scoring defaults.

Future work should introduce explicit versioning for recommendation runs, career datasets, roadmap versions, and assessment attempts before adding large-scale intelligence features.

## 11. What is intentionally deferred

Do not add ML recommendations, broad external course catalogs, large AI career-decision flows, social features, or daily manual market-data editing until the deterministic core and data pipeline are stable.

## 12. Working rule

For every derived number or recommendation, the team must be able to answer:

1. What input produced it?
2. Where did that input come from?
3. Which algorithm calculated it?
4. Which data version was used?
5. What happens when the input is missing or stale?

If those answers are not clear, the feature is not ready.
