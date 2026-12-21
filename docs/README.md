# SkillPilot v3 Working Documentation

This directory contains the documentation that matches the cleaned v3 baseline.

## Active

- `WORKING_BASELINE_V3.md` — current architecture, product rules, engine contracts, data rules, and known next steps.
- `DATABASE_RECOVERY.md` — Flyway migration overview (`V1`–`V30`), assessment of October 7 SQL backups, and recovery guide.
- `ADMIN_SETUP.md` — how to promote a registered user account to admin.
- `README.md` — this index.

## Archive

`archive/legacy_v2/` contains the original project documentation, audits, phase notes, implementation records, architecture notes, and historical decisions retained for reference. These documents are **not** the active specification and may describe behavior that no longer exists.

## Documentation rule

When code and documentation disagree, the current source code, database migrations, and active v3 baseline win. Update the v3 baseline when a material architecture or business-rule change is made.
