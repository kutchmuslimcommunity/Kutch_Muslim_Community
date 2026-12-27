# KMC V50 — FLASH Offline Loading, phase 1

Base: KMC_V49_2_FLASH_STARTUP_COMPLETE_PROJECT.zip, with the user's tested V49.2.1 class-level profile correction incorporated. Redmi A7 budget phone is the primary physical-device benchmark. No new project.

## Changes
- `OfflineDirectoryLoader.kt`: at most four small (<=64,000 serialized characters each) already-sanitized decoded Room pages may be reused. Every read still consults Room, verifies original expiry, record equality (including cursor, contents and timestamp), field and current UID. Account change and denial evict decoded entries. The disk schema, persisted fields, cache keys, age limits, server calls, freshness rules and existing authorization behavior are unchanged. SHA-256 conversion uses direct hex rather than formatting each byte; same lowercase cache keys. No additional offline permissions or disk persistence.
- `InstitutionDirectoryCache.kt`: rows read/decode within a single IO context; totals decoding also stays on IO. Existing atomic-file lock, row/byte limits, field allowlist, account scoping and 24-hour expiry retained.
- `InstitutionDirectoryRepository.kt` and `OfflinePerf.kt`: aggregate, non-identifying cache read/emit timing diagnostics. Silent Home prefetch is not counted as UI emission. These are callback metrics, not displayed-frame timing.
- V49.2.1: restore tested class-level seed profiles and adjust the associated source contract check. Existing R8/profile setup retained.
- `tools/benchmark_offline_v50.ps1`: build optimized debug-signed APK, in-place install, profile compilation, online verified Home, prime Jobs/Matrimony/Emergency/Institutions, repeat online and offline visits, reconnect and revisit. Uses accessibility labels; may stop if the OS/Compose exposes different UI semantics or a modal blocks navigation. It records cache callbacks, not pixel-level display. Logs only aggregate cache fields; temporary UI dumps are deleted and are not in report. No automatic editing or saving.

## Windows command
From the current project directory, back up the working version and extract the ZIP over the current source (preserve local configuration/signing/debug keystore). Connect a dedicated, unlocked, signed-in USB test phone on a stable network with airplane mode OFF. Ensure no active Safety tracking, pending saves, calls or unsaved forms. The `-TestOffline` option temporarily toggles airplane mode and Wi-Fi; the script attempts restoration in `finally`. Android may change Bluetooth behavior during airplane mode. Check the final radio settings if interrupted or restoration fails. Do not use wireless ADB.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\benchmark_offline_v50.ps1 -BuildAndInstall -TestOffline -Runs 2
```

The report ZIP is under `tools\offline-results\V50-<timestamp>.zip`. `CACHE_ROWS_EMITTED` means a nonempty permitted cached payload reached the existing UI callback while activeNetwork was absent. `EMPTY_CACHE_EMITTED` is a valid cached empty result; `NOT_CONFIRMED` does not prove a regression (cache may be absent, expired, UI state may be retained, or OS connectivity checks may differ). The test does not grant cold offline authentication or simulate permission revocation. Read timings are cache retrieval/decoding time, not full screen loading time. The primary institution status is Masjid; Madresa/Trust events are additionally recorded in CSV.

If network restoration fails, return the test phone to its prior airplane mode and Wi-Fi state. No Firebase deployment, uninstall or data clear. Production Firebase configuration, functions, rules, permissions, authentication, approval, page designs, and frozen Family Tree are unchanged. No new offline writes or private media authorization. This is the first scoped offline improvement, not universal offline support.

## Verification
21 selected Node source-level tests passed (V49/V49.1/V49.2 startup, shared offline regressions, V50 contracts). Archive comparison shows no missing original files. Android SDK/Gradle and Windows PowerShell/physical device not available in this environment, so APK build, ADB script execution and device performance are pending. The source tests do not certify runtime authorization, UI display, or all-feature regression. No speed improvement is claimed until measured.
