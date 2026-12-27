# V52 — Shared local decoded repository (phase 1)

Baseline: KMC V51.1 photo diagnostics complete project. Use update-only ZIP over V51.1; do not merge the full archive over obsolete source files. No deletes required.

## Scope
- Shared bounded in-process reuse infrastructure for existing sanitized Room directory rows and institution disk snapshots; no change to public field allowlists or full online payloads.
- Room is read before every lookup. Only exact JSON and requested field match. Reuse decoded rows if unchanged across refreshes; always use the current persisted cursor and refreshedAtMillis, including when rows are reused. Original expiry and size limits remain.
- Institution disk contents are reread and compared exactly; cached decoded snapshots still check savedAt and current account. Max three entries, 64,000 characters and 200 rows per entry; larger snapshots continue normal decoding. Move JSON parse outside the disk IO lock. No change to the disk format, size/age policy or live memory policy.
- Account changes clear decoded repositories, denial invalidates corresponding entries, no private/live payloads are added to them. No cache age extension, new permissions, new requests, or new database schema. Existing Room v4 / migrations and reserved FLASH tables are unchanged. No Firebase/backend deployment. Family Tree and all UI code unchanged.
- This is a shared local reuse layer, not a full normalized repository migration or a universal source of truth. Existing feature repositories and storage formats remain. No synchronization protocol changes.

## Windows test
Dedicated USB-connected unlocked signed-in test device only; no active Safety tracking, unsaved work or pending saves. Run from existing project:

    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_repositories_v52.ps1 -BuildAndInstall -TestOffline -Runs 2

Offline flag temporarily changes airplane/Wi-Fi and attempts restoration in finally. Omit it for online-only testing. Install in place; never clear data. Report: tools/offline-results/V52-*.zip. DecodedHits counts identical local snapshots after a real storage read. NonemptyDecodedHits excludes empty data. PersistentReads counts parsed Room/disk snapshots, not all disk reads. ReadP50Ms is nearest-rank successful read time within visit. Counts include prefetch; UI callbacks and cache reads are not first pixel or page readiness measurements. Cold offline authorization not tested. Small current datasets cannot demonstrate large-list performance. Endpoint NOT_FOUND and empty institution records remain separate. Test APK is optimized debug-signed, not production release.

## Verification
8 host JVM runtime smoke cases for reusable repository passed (exact content, row order, changes, LRU, invalidation, account isolation, sign-out and independent budgets, empty snapshots). 30 selected Node source contracts passed; the old V50 source assertions were updated for the new cache representation, preserving policy checks. Android SDK/Gradle dependencies and Windows PowerShell unavailable; Android compilation and script/device execution pending. No measured V52 performance yet.

Files changed: app/src/main/java/com/kutchmuslim/enterprise/features/shared/OfflineDirectoryLoader.kt; app/src/main/java/com/kutchmuslim/enterprise/features/religious/InstitutionDirectoryCache.kt; tools/v50_offline_contract.test.cjs.
New files: app/src/main/java/com/kutchmuslim/enterprise/features/shared/LocalDirectoryRepository.kt; tools/benchmark_repositories_v52.ps1; tools/v52_repository_contract.test.cjs; tools/v52_repository_smoke.kt; this handoff.
