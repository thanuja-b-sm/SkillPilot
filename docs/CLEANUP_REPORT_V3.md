# SkillPilot v3 Cleanup Report

Date: 2026-10-05

This repository is the cleaned working baseline produced from the original SkillPilot ZIP. The original archive was left untouched.

## Removed / disabled

- Frontend career-scoring, skill-gap and roadmap calculation fallbacks.
- Frontend mock career/master-data fallback source.
- Fake profile defaults such as `Student Profile`, empty-string pseudo-facts, 10 weekly hours, Steady pace and 6-month roadmap defaults from application code.
- Automatic fixed-password demo-user seeding.
- Committed backend `.env` file from the working baseline.
- Duplicate/obsolete roadmap-template Java entities and repositories.
- Legacy roadmap-template database data.
- Unsourced career growth, salary and demand fields from the active career domain.
- Career-results compensation shortcut and unsourced market placeholder UI.
- Guest sample career calculations.

## Reworked

- Career Fit Engine v3: deterministic, bounded 0–100, skill-primary and assessment-aware.
- Skill Gap Engine v3: explicit requirement-versus-current-level gaps; missing data is not positive evidence.
- Roadmap Engine v3: gap-driven, 3/6/12-month planning, no fake course titles, new milestones start as `not_started`.
- Roadmap progress preservation by stable skill/task identity rather than array position.
- Career match calculation now refreshes from current user inputs instead of silently serving stale persisted results.
- Assessment flow now keeps a local draft and submits once as a batch; authenticated reset also clears persisted answers.
- Target-career flow now guards against stale asynchronous responses.
- Profile update flow is treated as an explicit full replacement of editable profile fields.
- Backend API error paths now clear stale derived results instead of showing them as current.
- Roadmap GET is read-only and no longer creates an unexpected default roadmap.
- AI endpoint access is authenticated; AI remains an optional explanation layer rather than the source of scores.
- System scoring settings now enforce that the two primary weights total 100%.

## Database migration

`V12__skillpilot_v3_cleanup_and_scoring_defaults.sql`:

- Updates default scoring configuration to v3 values.
- Removes legacy unsourced market columns.
- Removes legacy profile defaults from schema defaults and clears known legacy default values.
- Removes known demo accounts.
- Drops obsolete roadmap-template tables that are no longer part of the v3 architecture.

Existing Flyway migrations are preserved; the new migration is the cleanup boundary.

## Validation performed in this environment

- Frontend TypeScript/TSX syntax transpilation: PASS (17 files).
- Frontend local-import resolution: PASS (17 files).
- Backend internal `com.skillpilot` import-name consistency: PASS (143 Java files).
- Stale-reference scan for removed engines, market fields, demo seeders and v2.4 markers: PASS.
- Generated build folders and `.git` history removed from the distribution copy.

A full Maven build/test and full Vite build were not executed here because the environment could not complete dependency downloads. Run the commands in `docs/VALIDATION.md` on a machine with Maven/npm dependency access before merging to production.
