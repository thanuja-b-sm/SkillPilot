# SkillPilot — Phase 2 Checkpoint D: Legacy Logic Replacement

Last updated: 2026-12-27
Branch: `develop` | Base HEAD: `8d6a8e6` | Schema: Flyway `V35` | Status: **CHECKPOINT D COMPLETE — Awaiting Review Before Checkpoint E**

---

## 1. Targeted Legacy Logic Replaced

| File | Removed / Replaced Logic | New Behaviour |
|---|---|---|
| `MarketIntelligenceService.java` | Outdated Javadoc describing legacy `DCS > ILOSTAT` & `Adzuna` precedence | Updated to Phase 2 model (`O*NET 31.1` + `BLS` U.S. May 2025 OEWS & 2025–2035 Projections; `DCS` deferred; `ESCO`/`Adzuna`/`ILOSTAT` retired; no cross-geo fallback; `topEmployers` remains empty) |
| `MarketSourceHealthService.java` | Dead/unreachable active `DCS` `else` branch recommending DCS LFS import | Replaced with safe generic fallback; `DCS` remains explicitly handled as `DEFERRED` |
| `CsvImportService.java` | Misleading sample CSV template with hardcoded `DCS`/`LKR`/`LK` numeric values | Replaced with `BLS`/`USD`/`US` header & format-only example (`FORMAT_EXAMPLE_ONLY`, empty numeric values — never mistaken for real observations) |
| `MarketSnapshot.tsx` | Hardcoded `"Historical US observation"` / `"DCS Labour Force Survey"` subtitles, blind `+` prefix on growth, `"N/A"` vs `"Unavailable"`, inaccurate `"Projected new positions/yr"` | Provenance-derived subtitle (`${selectedGeography} · ${sourcesList}`), signed growth formatting, `"Unavailable"` labels, and accurate `"Avg annual openings (incl. replacements)"` |

---

## 2. Retained Dormant / Deferred Components

- **`SriLankaDcsMarketAdapter.java`** — retained cleanly as dormant/deferred adapter for future Sri Lanka DCS integration (not deleted).
- **`V26` synthetic `market_observations` (`26` rows)** — preserved unchanged and quarantined by `V34` (`data_classification = 'DEVELOPMENT_FIXTURE'`, `is_synthetic_fixture = TRUE`, `confidence = 'INSUFFICIENT_DATA'`).
- **`CareerMarketProfileResponse.topEmployers`** — DTO field retained for backward compatibility, always returning an empty list until a genuine employer source exists.

---

## 3. BLS Metric Semantics Findings

- **P25 / P75 wage fields:** `extract_bls.py` maps OEWS `A_PCT25` and `A_PCT75` into `SALARY_RANGE_LOW` / `SALARY_RANGE_HIGH` (`CURRENCY_ANNUAL`, `USD`) for API backward compatibility with existing `V35` DTO fields (`salaryRangeLow`, `salaryRangeHigh`). Note for Checkpoint E: UI labels should display these explicitly as **25th / 75th percentile** (not min/max).
- **Annual openings vs. growth:** Kept strictly distinct (`PROJECTED_ANNUAL_OPENINGS` in `OPENINGS_PER_YEAR`, `is_projection=true`, **including replacements/separations** vs. `PROJECTED_GROWTH` in `PERCENT`).
- **Missing vs. zero:** Both backend and frontend preserve `null` as `"Unavailable"`, distinct from numeric `0`.

---

## 4. Verification Results

- **Backend focused market & preview suite (`BlsMarketAdapterTest`, `BlsRealReleasePreviewTest`, `MarketProviderIntegrationTest`, `OnetRealReleasePreviewTest`):** **`17` run, `0` failures, `0` errors — PASS.**
- **Frontend `npm run lint` (`tsc --noEmit`):** **PASS.**
- **Frontend `npm test`:** **`44/44` passed (7 suites).**
- **Frontend `npm run build`:** **PASS** (`249.22 kB` / `74.96 kB` gzip initial bundle; `dist/server.js` built).
- **Migrations `V1–V35`, `local-data/01_raw/`, active DBs untouched. No commits or pushes performed.**

---

## 5. Ready for Checkpoint E?

Please confirm to proceed with **Checkpoint E — Full Application Integration** (updating UI percentile wording where relevant, documenting end-to-end integration across career intelligence, market intelligence, recommendations, student UI, admin panel, and AI context, and verifying no regression across the stack).
