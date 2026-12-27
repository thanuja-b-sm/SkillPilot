# Test Accounts and Fixtures (`e2e` Profile Only)

Accounts below are created **exclusively** by `TestFixtureBootstrap` when `--spring.profiles.active=e2e` is active and `SafeTestEnvironmentGuard` confirms the schema is `skillpilot_e2e` or `skillpilot_test`. They are never created under the default or production profile.

## Deterministic E2E Accounts

| Role | Email | Password | Notes |
|---|---|---|---|
| `STUDENT` (A) | `student.e2e@skillpilot.test` | `E2eStudent!2026` | Verified student account for primary E2E journey |
| `STUDENT` (B) | `student.b.e2e@skillpilot.test` | `E2eStudent!2026` | Verified student account for cross-user authorization tests |
| `ADMIN` | `admin.e2e@skillpilot.test` | `E2eAdmin!2026` | Verified administrator account for 4-group admin E2E |

## Synthetic Release Fixtures (`DEVELOPMENT_FIXTURE`)

Located under `backend/src/test/resources/fixtures/`:
- `onet_sample_release.tsv`: Sample O*NET TSV release (includes synthetic `15-9999.01` E2E fixture role).
- `dcs_sample_lk.csv`: Sample valid Sri Lanka (`LK`) DCS CSV release tagged `DEVELOPMENT_FIXTURE`.
- `dcs_invalid_foreign.csv`: Negative test CSV containing `geography=US` to confirm rejection by the DCS parser.

Fixtures must always be staged with `developmentFixture=true` so they are labeled `DEVELOPMENT_FIXTURE` and never mark official providers as `IMPORTED`.
