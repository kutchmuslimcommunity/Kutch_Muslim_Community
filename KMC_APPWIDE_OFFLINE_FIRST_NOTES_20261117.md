# Kutch Muslim Community 2.0 — App-wide offline-first performance patch
Date: 17 November 2026

## Changes actually implemented
- Added a second Room table for bounded, account-scoped, reviewed public-directory pages. Existing v1 public updates are preserved via an explicit database migration to version 2.
- One shared read-through loader for callable-backed public listings, institution directories, verified census discovery cards, and leadership. Cache-first display, 15-minute freshness, 24-hour maximum general stale retention (1 hour for census/leadership), 20–40 row pages, 180 KB/page, offline detection and selective field allowlist. Live results still show contact details; persisted copies deliberately omit phone, email, Aadhaar and private contact fields. Nonpublic approval queues, personal submissions, security, and admin are excluded.
- Connected: Jobs listings; Career candidates; Matrimonial; Blood Donors; Ambulances; Help doctors/lawyers/legal/blood/ambulance listings; institution Masjid/Madresa/Trust; public leadership.
- Firestore News/Updates obtains an SDK disk snapshot first before network, with stale results not replacing a newer response; automatic offline index creation enabled when supported.
- Family Tree: short-lived account-bound in-memory only (no persisted relatives), responsive when revisiting; server authorization remains the source of truth. Explicit refresh forces service revalidation.
- Private specialized thumbnails: a 12 MB bounded, five-minute owner-scoped memory LRU, downsampling and sign-out eviction. No private images on the new Room cache.
- Home Nearby Masjid: optional, authenticated, staging-gated V3 bounded latitude/longitude indexed search, new index definition, pure validation tests, fallback for historical/non-numeric data or unavailable backend, and cached results shown immediately. Location sent only on authorized query, never written to the new directory cache.
- Windows ADB cold-start and frame/memory collection script, with source-level checks.

## Cautions / limitations
- This is NOT an Android build-, release-, real-device-, or production-verified result. This execution environment lacks the downloaded Gradle 9.6 distribution and Android SDK; Gradle wrapper failed with UnknownHostException while downloading, so no APK or Android instrumentation tests were produced.
- The geo callable is gated to approved staging just like existing institution endpoints. No Cloud Functions or indexes were deployed and no live Firebase rules or documents were changed. On the shared live project, the V3 call is disabled; current fallback remains. To use it in an approved environment, deploy functions and indexes there first and ensure numeric latitude/longitude have been prepared. The index is defined in `security/staging/firestore.indexes.json` but the root firebase.json currently does not automatically deploy it.
- A latitude/longitude range index is not a fully populated geohash-based worldwide search. It is a bounded candidate search, limited to 180 documents per radius, and can miss closer results in dense areas; the old directory remains a fallback. Production-scale geospatial projection/backfill and query validation remain necessary.
- Offline first means previously loaded pages of eligible public listings. First-time data, uncached filters, first login, private contact requests, writes, approvals, live Safety Tracking, booking confirmation and server-side permission changes require internet. Family Tree snapshots do not survive process death.
- Offline copies may briefly show a withdrawn public listing during the bounded cache lifetime. Permission failures clear current page results and no private contacts are persisted. Security/privacy review still required before launch.
- No periodic WorkManager polling was added: unconditional polling would multiply Firebase reads and battery use at million-user scale. Read-through refresh runs on screen use and manual refresh; a usage-aware constrained sync worker is a separate feature after observing actual usage.
- The app already has app-managed cache from the previous Home patch. This is an additive patch based on that exact archive, not the much larger unpatched original ZIP.

## Verification performed here
- `npm run check --prefix functions`: PASS (JavaScript syntax check across existing Firebase functions).
- `node --test functions/masjid_geo_policy.test.js`: 2/2 PASS.
- SQLite v1 -> v2 migration DDL smoke: PASS (existing public-updates row remains; new directory page stores and queries).
- Kotlin frontend parse check (selected new/changed files): no parse errors; framework symbols could not resolve without Android/Firebase/Compose dependencies and therefore this is not Kotlin build verification.
- Full Android Gradle build and real Redmi test: NOT RUN, SDK/Gradle distribution unavailable here.

## Build on your Windows workstation
1. Extract the patch-only ZIP into `C:\Users\Javed\Documents\Projects\Enterprise\` (the PARENT of `Kutch_Muslim_Community`), so the archive’s top-level `Kutch_Muslim_Community/` files merge into your existing project. Do NOT extract it inside the project folder, which would create a duplicate nested folder. Retain your local Firebase configuration. Alternatively use the complete source ZIP in the same parent folder.
2. In Android Studio, sync Gradle, then `./gradlew.bat :app:assembleDebug` (PowerShell: `.\gradlew.bat :app:assembleDebug`). Confirm the new Room v2 schema is generated by KSP.
3. Install on Redmi. Open public directories once online (and selected filters); toggle airplane mode; reopen Home and each directory; verify offline pages appear immediately, private phone/contact fields do not appear offline, and manual refresh works online.
4. After installing, run `.\tools\measure_android_performance.ps1 -Runs 5` from project root in PowerShell (ExecutionPolicy Bypass if necessary). Compare cold starts, scrolling frame stats, memory, Firebase reads and slow-network responsiveness before versus after.
5. Do not deploy staging indexes/functions to shared live Firebase without separate review and explicit production design. Test V3 in isolated staging with numeric-coordinate historical data and indexes.

## Additional recommended release blockers
- Full device instrumentation: profile startup traces, macrobenchmark cold/warm startup, scroll jank, low-memory process death, offline-to-online reconnection, cache invalidation after opt-out, and multi-account sign-out/in.
- Measure Firebase query/read counts and account/privacy compliance on staging; tune per-endpoint TTL and selectively prefetch recently viewed directories if justified.
- Production-grade geospatial projection/geohash or locality indexing with secure backfill, indexes, status/consent propagation and bounded nearest-neighbor correctness tests.
- Confirm no private stale data in profile/photos, Safety Tracking, admin or submissions; do not implement offline queued sensitive writes without explicit idempotent server design.
