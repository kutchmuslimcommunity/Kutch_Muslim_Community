# KMC Safety — Pass 24: stop hygiene and offline acknowledgement

**Date:** 15 November 2026  
**Baseline:** Safety Original Requirements Parity Pass 23 complete source  
**Scope:** Existing Safety module only. Approved UI, consent rules, server functions and original feature requirements were not changed. No live Firebase deployment.

## Changes actually made

1. **Explicit Stop cleans encrypted GPS data even if the tracking service was destroyed earlier.** `SafetyLocationService.stop(context)` now purges the app-private Safety offline queue and unregisters geofences and motion recognition before stopping the service. `SafetyOfflineQueue.clearAll(context)` affects only the dedicated Safety queue preferences, not profile records or unrelated app data.
2. **Unexpected Android termination is handled differently from an explicit Stop.** `onDestroy()` removes local subscriptions, geofences, activity updates and memory references, but does not intentionally erase encrypted queued samples. They can only be retried after a member manually resumes the *same still-active server-authorized sharing session*. No silent restart.
3. **Malformed server acknowledgements fail closed.** A new pure Kotlin `SafetyBatchAcknowledgement` contract requires the backend to acknowledge exactly the IDs sent, one time each. A partial, duplicate, missing or wrong acknowledgement stops local sharing rather than looping, purging or incorrectly treating the batch as delivered.
4. Added a runnable Kotlin/JVM smoke harness and source-level lifecycle regression tests.

## Verification actually executed here

| Check | Result |
|---|---|
| Gradle `:app:compileDebugKotlin --offline` | **Blocked before compilation**: DNS failure for `services.gradle.org` (Gradle 9.6 distribution absent) |
| Backend Node automated suite | **493 passed; 0 failed** |
| Offline Firebase security source checks | **31 passed; 0 failed** |
| Source/tool contracts (including 4 new tests) | **196 passed; 0 failed** |
| New Kotlin acknowledgement smoke scenarios | **10 passed; 0 failed** (standalone JVM compilation only) |
| JS syntax check | **Passed** |
| APK/AAB build, instrumentation, Firebase Emulator and physical GPS tests | **NOT run** |

Logs: `verification/pass24/`.

## Remaining essential release gates

- Run complete Android debug/release compilation and instrumentation on Windows with local **Gradle 9.6, JDK 21 and Android SDK 37**, resolving actual Kotlin/Compose errors from the resulting build log.
- Build isolated Firebase staging; deploy the staging-only functions/rules/indexes and verify two-member approval, revocation, timeline pagination, FCM receipt and SOS human acknowledgement.
- Test on emulator and at least two real Android phones: explicit Stop from app and notification, process kill/manual Resume, queue discard after revocation, offline 5/30/90-min, foreground/background restrictions, geofence radius, route deviation, transport labeling, GPS accuracy, SOS delivery and user confirmation.
- Never treat an FCM send receipt as guaranteed delivery or human acknowledgement; avoid life-safety promises. The app is **NOT production-ready**.

## Windows next action

From the existing project root (do not deploy to production):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Check `verification/pass24/android_compile_attempt.log` for the environment failure observed here. Only Windows/SDK build output can establish Kotlin/Compose compiler readiness.
