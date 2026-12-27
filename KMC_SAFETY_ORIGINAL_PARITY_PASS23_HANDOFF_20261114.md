# KMC Native Android — Safety Pass 23 Continuation Handoff

**Date:** 14 Nov 2026. **Source baseline:** latest Pass 22 complete source. **Current snapshot:** Safety Parity Pass 23. **No production Firebase changes.**

## Immutable requirements

- Original Safety design: explicit opt-in timed tracking, approved watchers only, 8-digit Member ID invitation, four modes Standard/Child/Elderly/Emergency; People I Track with tools; **People Tracking Me strictly view-only** (withdrawal in separate Sharing/Privacy); live family map, places, durations, route/timeline/history, geofence 10–1,000m, speed/battery, SOS notifications and acknowledgements, offline-first caching.
- UI separate from controller / repository / backend. English and Gujarati. Do not change approved Home/Login/Registration/Profile or unrelated modules. Do not silently enable tracking, extend session, expose live location without verified consent or deploy live Firebase.
- Return *entire changed file contents with exact project-relative paths*, plus complete ZIP, patch ZIP and tests at each milestone.

## Pass 23 source changes

- Added `SafetyMotionRecognition.kt` & non-exported `SafetyActivityReceiver` to categorize detected physical movement with optional runtime permission; no fake bus/train classification.
- Added `SafetyOfflineQueue.kt` encrypted by Android Keystore AES-GCM; scoped to verified account + active session, 180 samples max/90 minutes max, network retry via foreground `SafetyLocationService`. Explicit Stop wipes; no silent background restart. High-frequency fixes safely acknowledged to avoid blocking queue.
- Backend `syncSafetyLocationBatchV4` transaction rechecks active account, watcher approval, session validity and chronology; strips stale/off-session submissions. `safety_batch_policy.js` validates 1–10 samples.
- Added owner-route configuration and advisory speed/route/nighttime/battery warnings via `configureSafetyExpectedRouteV4`, `SafetyExpectedRouteUi.kt`, `safety_alert_policy.js`.
- Added owner historical day chooser, older paging, and `SafetyTimelinePlaybackUi.kt` Google Map point playback with 1x/5x/20x increments. Backend owner retention extends to 30 days via TTL; staging indexes/TTL must be provisioned and verified.
- SOS `confirmSafetyPushReceivedV4` with private receipt records, generic data-only FCM, and owner dashboard counts for accepted/received/acknowledged. Distinguishes delivery stages; no guarantee.
- Preserved existing place/geofence, GPS, speed and People Tracking Me view-only flows.
- Updated two *stale source-only* assertions (Pass 4/18 contract tests) to reflect renamed/strengthened existing approval and FCM checks.

## Verified

- 493 backend tests; 31 staging offline security tests; 192 source contracts; syntax checks all PASS.
- Android Gradle bootstrap failed (`services.gradle.org` unreachable); **Kotlin compilation not reached**.
- No staging/emulator/physical-device validation; no live app functionality guaranteed.

## Release blockers

- On Windows JDK21/Gradle9.6/SDK: `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline` then fix actual compiler errors.
- Deploy only to isolated staging after explicit authorization and verify App Check/Firestore/Storage/TTL/indexes; run two-user consent, SOS and actual FCM tests.
- Verify Google Maps key and Play Services, Activity Recognition, Android foreground/background location restrictions and 10–1000m geofencing on physical budget/flagship devices.
- Simulate offline storage/replay, session stop, account switch, revoke while offline, staged warning thresholds, timeline pagination and playback.
- Train vs bus cannot be reliably identified by standard activity recognition; current label is `in_vehicle`. Google Timeline lifetime archive not delivered: owner history limited to 30 days. Full SOS delivery cannot be guaranteed by FCM; only receipt/ack can be measured.

## Continue

Remain on Safety until staging and device gates pass. Do not rework other screens, Loan or Donations. Refer to `SAFETY_ORIGINAL_PARITY_PASS23_STATUS_20261114.md` for complete matrix and actual validation.
