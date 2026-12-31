# Phase 7.3 — Implementation Report: Learning Resources & AI Integrity

**Date:** 2026-12-30  
**Repository:** `C:\Users\USER\Desktop\dump\skillpilot`  
**Branch:** `feat/career-guidance-redesign`  
**Baseline Commit:** `55d6b9a`  
**Live Database:** `skillpilot` (MySQL `8.0.42`, remains strictly at Flyway **`V48`**)  
**Stage Scope:** Phase 7.3 only (zero live migration, zero commits/pushes, Stage 7.1/7.2 preserved intact)

---

## 1. Initial Defects Addressed

1. **False verification badges:** All `40` existing `learning_resources` rows (`39 ACTIVE`, `1 ARCHIVED` QA record `example.com/qa-systems-guide`) had `last_verified_at` populated on seed or URL syntax check without any real HTTP check, yet `LearningResourcesModal` displayed a green `"Verified"` shield.
2. **Unsafe URL exemption in AI validator:** `AiResponseValidator` exempted any URL containing the substring `"skillpilot"` (`!foundUrl.contains("skillpilot")`).
3. **Missing skill-only resource context in AI:** `AiContextBuilder.buildResourceGuidanceContext` returned an empty resource list when `skillId` was supplied without `taskId`.
4. **Misclassified feedback events:** `LearningResourcesModal` sent `interactionType: 'OPENED'` when recording `HELPFUL` / `NOT_HELPFUL` feedback.
5. **Task ownership gap:** `LearningResourceService.getResourcesForTask` did not verify the caller owned the task's roadmap.

---

## 2. Verification Lifecycle & Schema (`V50`)

- **New additive migration:** `backend/src/main/resources/db/migration/V50__learning_resource_verification_and_trust.sql` (strictly `ALTER TABLE` + `CREATE INDEX`; zero row deletions, zero fabricated resources).
- **Columns added to `learning_resources`:**
  - `verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED'` (`UNVERIFIED`, `VERIFIED`, `UNAVAILABLE`, `CHECK_FAILED`, `REDIRECTED`, `MANUAL_REVIEW_REQUIRED`)
  - `verification_method VARCHAR(32) NOT NULL DEFAULT 'NONE'` (`NONE`, `HTTP_HEAD`, `HTTP_GET_BOUNDED`, `MANUAL_REVIEW`)
  - `last_verification_attempt_at TIMESTAMP NULL`
  - `last_http_status INT NULL`
  - `final_canonical_url VARCHAR(500) NULL`
  - `verification_failure_reason VARCHAR(500) NULL`
  - `verifier_version VARCHAR(32) NULL`
  - `source_authority VARCHAR(40) NOT NULL DEFAULT 'CURATED_REFERENCE'` (`OFFICIAL_DOCUMENTATION`, `UNIVERSITY_OR_EDUCATIONAL`, `REPUTABLE_TRAINING_PROVIDER`, `COMMUNITY_RESOURCE`, `CURATED_REFERENCE`, `UNKNOWN`)
  - Index: `idx_lr_verification_status`
- **Honest current counts (live `skillpilot` @ V48, prior to V50):**
  - `0` resources HTTP-verified
  - `39` `ACTIVE` resources (will honestly default to `UNVERIFIED` upon V50 migration)
  - `1` `ARCHIVED` QA resource (`https://example.com/qa-systems-guide`, untouched)
- `FlywayMigrationSafetyConfiguration.LATEST_SCHEMA_VERSION` updated `"49"` → `"50"` (live-DB upgrade guard intact!).

---

## 3. SSRF-Safe HTTP Verifier (`LearningResourceHttpVerifier.java`)

- `http`/`https` schemes only; rejects userinfo, malformed URLs, missing hosts, `localhost`, `.localhost`, `.local`.
- Explicit DNS resolution before every request and redirect hop; blocks loopback (`127/8`, `::1`), RFC1918 (`10/8`, `172.16/12`, `192.168/16`), link-local / metadata (`169.254/16`, `fe80::/10`), ULA (`fc00::/7`), CGNAT (`100.64/10`), multicast, unspecified, and IPv4-mapped IPv6 (`::ffff:a.b.c.d`).
- Manual redirect loop (`MAX_REDIRECTS = 3`), re-validating scheme + DNS + IP on every hop. Cross-host redirects ending in `2xx` are classified `REDIRECTED` for confirmation.
- `3s` connect timeout, `5s` read timeout; `HEAD` first, bounded `GET` fallback (`Range: bytes=0-65535`, max `64 KB`) on `405`/`501`.
- Policy: `2xx` → `VERIFIED` (same host) or `REDIRECTED` (cross host); `404`/`410` → `UNAVAILABLE`; `403`/`429` → `MANUAL_REVIEW_REQUIRED` (never assumed dead); `5xx`/IO/timeout → `CHECK_FAILED`.
- Concurrent duplicate guard via `ConcurrentHashMap.newKeySet()`.
- `lastVerifiedAt` is **only** updated when `verificationStatus == "VERIFIED"`.
- No startup mass-checking or external HTTP calls run on boot; verification is explicit admin-triggered (`POST /api/admin/learning-resources/{id}/verify`).

---

## 4. AI URL Validation, Resource Context & Feedback Fixes

- **`AiResponseValidator.java`:** Removed `!foundUrl.contains("skillpilot")` substring exemption. Added structural `isAllowedUrl(rawUrl, allowedUrls)` enforcing exact allowlist match or exact approved internal hostnames (`skillpilot.app`, `www.skillpilot.app`), rejecting lookalikes, userinfo, unsafe schemes, and private hosts.
- **`AiContextBuilder.java` & `ResourceGuidanceContext.java`:** Now loads active resources for both `taskId` and `skillId`-only requests (bounded max `5`, deterministic order, excludes `ARCHIVED`), includes `verificationStatus` and `sourceAuthority`, and handles missing duration/difficulty honestly as `null`/`UNKNOWN`.
- **`PromptTemplateRegistry.java`:** Updated resource guidance prompt to forbid claiming a resource is verified unless `verificationStatus == "VERIFIED"`, forbid inventing URLs/providers/durations/cost tiers, and forbid claiming resource completion proves proficiency or updates Phase 4 readiness.
- **Feedback Event Model:** Added `HELPFUL` and `NOT_HELPFUL` to `LearningResourceInteractionType`; updated `LearningResourceService.trackInteraction` and `LearningResourcesModal.tsx` so thumbs feedback persists as `HELPFUL` / `NOT_HELPFUL` and **never** records an `OPENED` event. Historical rows remain untouched.
- **Ownership Check:** `LearningResourceService.getResourcesForTask` now throws `ForbiddenException` if an authenticated user requests another user's roadmap task resources.
- **Modal UI:** Removed misleading green `"Verified"` shield on unverified resources; displays honest `Verified link` / `Unverified link` / `Unavailable` / `Redirected` / `Needs review` badges while preserving the Evidence Integrity Boundary footer.

---

## 5. Treatment of the 10 `V46` Skills

No resources, learning profiles, or prerequisites were fabricated or inserted for:
`automated-testing`, `digital-forensics`, `embedded-hardware-systems`, `it-governance`, `it-service-management`, `networking-fundamentals`, `operating-systems-admin`, `requirements-engineering`, `technical-documentation`, `telecom-systems`.

These remain explicitly disclosed as coverage gaps (`0` catalog resources, `PROVISIONAL_FALLBACK` effort provenance in Roadmap Engine v6.0) pending SME curation, HTTP verification, and owner approval before seeding.

---

## 6. Files Created & Modified (Stage 7.3)

**Created:**
- `backend/src/main/resources/db/migration/V50__learning_resource_verification_and_trust.sql`
- `backend/src/main/java/com/skillpilot/service/LearningResourceHttpVerifier.java`
- `backend/src/test/java/com/skillpilot/service/LearningResourceHttpVerifierTest.java`
- `backend/src/test/java/com/skillpilot/ai/AiStage73IntegrityTest.java`
- `docs/audit/PHASE_7_3_IMPLEMENTATION_REPORT.md`

**Modified:**
- `backend/src/main/java/com/skillpilot/entity/LearningResource.java`
- `backend/src/main/java/com/skillpilot/entity/LearningResourceInteractionType.java`
- `backend/src/main/java/com/skillpilot/dto/response/LearningResourceResponse.java`
- `backend/src/main/java/com/skillpilot/service/LearningResourceService.java`
- `backend/src/main/java/com/skillpilot/service/LearningResourceResolver.java`
- `backend/src/main/java/com/skillpilot/dto/ai/ResourceGuidanceContext.java`
- `backend/src/main/java/com/skillpilot/service/ai/AiResponseValidator.java`
- `backend/src/main/java/com/skillpilot/service/ai/AiContextBuilder.java`
- `backend/src/main/java/com/skillpilot/service/ai/PromptTemplateRegistry.java`
- `backend/src/main/java/com/skillpilot/config/FlywayMigrationSafetyConfiguration.java`
- `backend/src/test/java/com/skillpilot/config/FlywayMigrationSafetyConfigurationTest.java`
- `backend/src/test/java/com/skillpilot/service/LearningResourceServiceTest.java`
- `frontend/src/types.ts`
- `frontend/src/components/LearningResourcesModal.tsx`

---

## 7. Known Limitations & Safety Confirmation

- **Live `skillpilot` DB:** Remains strictly at **`V48`**. Neither `V49` nor `V50` has been applied to live `skillpilot`.
- **Verification jobs:** Explicit admin-triggered HTTP verification is implemented; no automatic background cron was added (avoiding unnecessary outbound traffic / worker complexity).
- **10 `V46` skills:** Still have `0` curated resources until real candidates are reviewed, verified, and approved.
- **No commit, push, merge, PR, or deployment occurred.** `local-data/` and backups untouched.

---

## 8. Stage 7.3 Security Corrective Pass (`http-verifier-v2`)

Following the read-only Stage 7.3 security audit, all reported SSRF, AI validator, and task/skill consistency defects were closed:

1. **Eliminated DNS rebinding / TOCTOU (`LearningResourceHttpVerifier.java`):**
   - Validates EVERY returned IPv4/IPv6 address and rejects mixed public/private responses.
   - Connects raw `Socket(Proxy.NO_PROXY)` strictly to `target.pinnedAddress()` — never re-resolves the hostname at connect time.
   - For HTTPS, wraps the connected socket with `SSLSocketFactory.getDefault().createSocket(rawSocket, originalHost, port, true)`, setting `endpointIdentificationAlgorithm = "HTTPS"` (RFC 2818 hostname verification) and `SNIHostName(originalHost)` while keeping standard certificate-chain verification enabled.
   - Re-resolves, re-validates, and re-pins every redirect hop manually (max `3` hops).
2. **Explicit proxy bypass:** Every connection uses `Proxy.NO_PROXY`, bypassing JVM/system HTTP and SOCKS proxy settings.
3. **Bounded DNS resolution:** `resolveHostWithTimeout` runs on a bounded daemon `ThreadPoolExecutor` (core `2`, max `4`, queue `16`, `AbortPolicy`) with a `2s` timeout. Limitation: native OS resolver calls inside `InetAddress.getAllByName` cannot always be forcibly interrupted on timeout, so the bounded pool prevents unbounded thread accumulation.
4. **Actual bytes-read body bound:** `parseResponse(...)` captures `int n = in.read(...)` and accumulates `totalBodyBytes += n` strictly capped at `65,536` bytes (`64 KB`).
5. **Complete IP validation & alternate encodings:** Covers full RFC1918 (`10/8`, `172.16/12`, `192.168/16`), loopback, link-local/metadata, CGNAT, ULA, multicast, unspecified, IPv4-mapped IPv6, and rejects decimal/hex/octal-padded IP encodings (`2130706433`, `0x7f000001`, `0177.0.0.1`).
6. **AI URL validator RFC1918/IPv6 completeness (`AiResponseValidator.java`):** Delegates IP-literal checks to `LearningResourceHttpVerifier.isPublicIpAddress` (covering `172.16.0.0–172.31.255.255` accurately while allowing `172.15.x.x` and `172.32.x.x`).
7. **AI task/skill consistency (`LearningResourceService.java`, `AiContextBuilder.java`):** Added `validateTaskSkillConsistency(userId, taskId, skillId)` enforcing ownership and rejecting mismatched `skillId` before loading any resources.

