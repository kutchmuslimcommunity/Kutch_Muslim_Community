# KMC Project FLASH — permanent engineering standard

Approved direction: 30 November 2026. Applies to every existing and future Kutch Muslim Community 2.0 feature. FLASH = Fast, Lightweight, Adaptive, Synchronized, High-performance. This is an engineering contract, not a claim of current compliance. Keep the current native project, application ID and Firebase project. No new product or parallel architecture. Read this before designing or changing any feature.

## Non-negotiable product and security constraints

- Preserve approved screens, registration, OTP activation, Member ID/password, shared mobile support and independent Firebase UID per member. No new manual approval gates for existing direct-publication flows. Server validation and authorization remain mandatory. Family Tree is frozen: no source, graph, cache or UI changes without separate explicit approval.
- English/Gujarati parity for labels, values and specific actionable error messages; English digits 0–9 in both modes. Keep existing functionality and approved designs. Distinguish local pending, server confirmed, rejected and offline states.
- No network wait for previously synchronized content that is still authorized for offline display. First-time activation, restricted actions and missing cache require connectivity. Never bypass Firebase Auth, App Check, server membership checks, consent, access revocation or privacy for speed. Offline session restoration needs a documented, bounded verified-session policy and secure account switching before release. Cached UID alone does not authorize private data.
- Scope caches, in-flight requests, media, sync cursors and pending writes to authenticated UID and access/query scope, never shared mobile. No PII in logs, diagnostic files, WorkManager inputs or public caches. Use field allowlists. No plaintext private material in public storage. Purge or quarantine on sign-out, account change, denial, withdrawal or expiry as appropriate; delayed offline revocation is a known risk. Preserve authorized unsent drafts with explicit discard/recovery policy. Test races and process death.

## Required design for all new and migrated features

1. **Local-first rendering:** repositories expose observable typed local state (Room Flow for eligible structured data), ViewModel/StateFlow with lifecycle-aware collection, stable IDs and narrow immutable UI models. Network writes to the local source; it does not clear the screen. Distinguish first load, cached content, refreshing, empty and error. Preserve scroll, filter and navigation state. Never show totals for the wrong filter or account. Keep Firestore listeners where genuinely needed; avoid duplicate disk caches where safe.
2. **Bounded storage:** normalized Room tables and indexed queries, schema migrations and migration tests. Scope by account/category/query; use Paging 3 or equivalent bounded pagination. Local FTS/indexed bilingual search where appropriate; do not promise local search across never-downloaded data. Separate freshness from retention; show last sync and eligibility. Use explicit sensitivity-specific expiration/eviction, disk quotas and low-storage behavior. No global full-member download.
3. **Synchronization:** initial bounded local/region/query window, stable server-issued cursor, revision/change feed, deterministic tie-break and tombstones for deletion/revocation. Atomic upserts and checkpoint advancement, idempotent replay, bounded retries with jitter, cancellation, deduplication by account/query, invalid-cursor recovery, backward-compatible rollout. Protect against account switch during network or disk operations. Never use timestamp alone as a lossless cursor. Maintain current authorization on server reads and writes.
4. **Network and work:** user action and visible content first; defer optional prefetch until useful content is drawn. Limit concurrency by measured device/network budget, pause on metered/battery saver/thermal constraints where appropriate. WorkManager for durable eligible work with constraints, FCM as a hint not guaranteed delivery. No always-on sync service or GPS startup. Connectivity hints are not proof of internet. Timeouts and failures preserve permitted local state.
5. **Media:** shared account/scope/version-aware loader with memory and private disk cache; short-lived URLs are not cache identity. Server-generated thumbnails (typically 128–256 px list avatars, 512–720 px details, full resolution only on request); size-aware decode, bounded parallel downloads, visible-row priority, no needless crossfade on cache hits. Keep signed/authorized fetching, expiry and revocation handling. Never unconditionally bypass cache headers or access policy. No large images in list models or public cache.
6. **Startup:** minimize first-frame work; defer recovery/admin Firebase, location, nonurgent sync and uncommon feature setup. Keep main App Check before use. Optimize release with R8/resource shrinking, actual generated Baseline and Startup Profiles, release-like benchmarks. Do not replace actual login verification with a UID check. Render approved cached Home only when a secure session policy exists.
7. **Rendering:** no blocking I/O, heavy JSON parsing, bitmap decoding, graph computation or sorting on main. Use stable lazy keys/content types, measured Compose stability, bounded list state, lazy sections, narrow state reads and reduced costly effects. Adapt animations to device and accessibility. Optimize assets for actual rendered pixels/density. Do not assume large source files cause jank; prove with traces.
8. **Backend:** slim allowlisted authorized projections, indexed filters and cursor pagination, geospatial nearest queries with correctness tests, maintained/sharded aggregates or measured indexed aggregation, partitioned changes and rate limits. No repeated unbounded scans, no unlimited batches, no all-member client download. Keep existing Firebase region/project. Measure cold-start, concurrency, read/write amplification, p95 latency, costs and capacity before choosing minInstances or sharding. Server changes must be compatible and staged; never deploy implicitly.
9. **Offline writes:** encrypted account-scoped durable outbox only for eligible operations; local drafts, stable idempotency key, acknowledgement, bounded retries, field-level conflict handling, explicit rejection/retry/discard. OTP, registration, fresh private-contact authorization, admin actions and live permission decisions stay online. Safety's existing active-share queue remains separate. Do not claim pending edits are remotely published.
10. **Engineering:** separate UI, screen, logic, repository, state and Firebase responsibilities; reuse shared core abstractions rather than creating per-feature cache engines. Avoid unnecessary modules and dependencies. Each PR/feature must state cache scope, query/paging, offline read/write semantics, authorization, memory/network budgets, error behavior, tests and rollback. Exceptions require written justification and an explicit release gate.

## Performance budgets (targets, not verified results)

Measure on optimized release-like signed test builds with a dedicated test account and representative datasets. Compare same device, network, build settings and compilation state. Record P50/P95/P99, sample counts, TTID (first display) separately from TTFD (useful content), frame deadline misses, memory/PSS, cache hits, bytes and calls, battery and temperature. Median targets for previously authorized and synchronized data:

| Metric | Budget 2–3 GB | Mid-range 4–6 GB | Flagship 8+ GB |
|---|---:|---:|---:|
| Cold start to useful Home | <=2000 ms | <=1300 ms | <=900 ms |
| Warm start | <=600 ms | <=350 ms | <=250 ms |
| Cached navigation | <=200 ms | <=120 ms | <=80 ms |
| Back navigation | <=120 ms | <=80 ms | <=50 ms |
| Local search | <=150 ms | <=100 ms | <=60 ms |
| Local save acknowledgement | <=200 ms | <=120 ms | <=80 ms |
| Janky frames in scripted flows | <=3% | <=2% | <=1% |

Target smooth rendering at actual display refresh rate (60/90/120 Hz where supported); never force 120 Hz on weak devices. Start with image memory budgets 12–24/24–48/48–96 MiB and disk 50–100/100–200/200–300 MiB respectively, tuned to actual heap and pressure, not RAM alone. Initial nonurgent concurrency 2/3/4, next-page prefetch 10/20/30 rows; reduce under contention. No fixed speed promise for first-time online loads. Zero cross-account exposure and zero unapproved regression are release requirements. Scale claims need measured load and cost evidence, not theoretical registered-user count.

## Mandatory release gates

- Compile debug and optimized release; install signed test release with valid App Check setup; test OTP/recovery/admin isolation, registration, profile saves, existing directories, bilingual rendering and Family Tree regression without modifying Family Tree.
- Run Macrobenchmark/Perfetto startup, Home, list scroll, tab switching, navigation, filter and image-cache paths. Generate actual Baseline/Startup Profiles from tested journeys. Run StrictMode, heap/leak checks, Compose compiler reports and Android vitals/JankStats where practical. An ADB smoke script is not a substitute for Macrobenchmark or TTFD.
- Test budget physical device, mid-range and flagship, low storage, memory pressure, thermal/battery saver, Wi-Fi, poor/intermittent cellular, airplane mode, process death/reboot, offline writes and reconnection. Check missing cache, stale cache, revocation, same-mobile account switch and denied access. Verify no fake empty counts or misleading success.
- Backend: run existing security/source/unit/emulator checks plus index/query analysis and controlled test load with synthetic data; validate cost, quotas, read/write amplification, latency and failure recovery. Never run load tests against production without explicit approval.
- Every feature records baseline vs changed metrics, failures and unresolved risks. No production or 100M certification if build/device/security/backend tests have not passed.

## Approved migration roadmap (not yet complete)

V49 measurement foundation and policy; V50 startup/release/assets; V51 Room schema and migration; V52 scoped delta sync; V53 shared media; V54 Home and shared institution data; V55 Jobs/Matrimonial/Emergency; V56 institutions/members/indexes; V57 profiles and eligible outbox; V58 adaptive resource budgets; V59 backend capacity/cost/security; V60 full physical-device regression and release certification. Family Tree remains frozen unless separately approved. Feature work may proceed only with the above contract and explicitly tracked gaps; migrate one vertical slice at a time behind compatibility gates rather than rewrite all modules simultaneously.

## Feature acceptance record (copy into each feature handoff)

- Feature / version / owner:
- Existing behavior and regression protection:
- Local source, scope, offline retention and revocation:
- Network query, paging, change cursor, deduplication:
- Media sizes, cache budgets, resource limits:
- Offline writes, authorization and conflict/retry policy:
- Startup/navigation/scroll baseline and after metrics:
- Tests executed, device/build/network and results:
- Unverified risks, rollback and release decision:

References: Android offline-first architecture https://developer.android.com/topic/architecture/data-layer/offline-first ; R8 https://developer.android.com/topic/performance/app-optimization/enable-app-optimization ; Macrobenchmark https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview ; Baseline Profiles https://developer.android.com/topic/performance/baselineprofiles/overview .
