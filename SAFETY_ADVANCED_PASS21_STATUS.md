# KMC 2.0 — Safety Advanced Implementation / Pass 21

Date: 14 November 2026. Baseline: `KMC_SAFETY_COMPLETION_COMPLETE_SOURCE_20261114.zip` (which incorporates Feature UI Pass 20). **Source improvements and local tests only. NOT production-ready.** The baseline remains the original; no live Firebase changes or remote deployments were performed.

## Implemented in source

- Preserved explicit tracking invitations, target approval/rejection, consent revocation, SAFE/HELP, opt-in generic FCM, owner-only 24-hour history, timed visible foreground GPS service, App Check, staging gating and identity verification.
- Backend trip analysis from consecutive fresh **precise** samples: estimated speed, maximum speed, accumulated travel distance, moving and stationary time. Approximate mode intentionally does not calculate speed/trip analytics; poor accuracy, implausible jumps and long pauses are ignored.
- User-selected advisory speed thresholds: off/40/60/80/100/120 km/h. A warning requires at least two consecutive credible overspeed estimates and a five-minute cooldown. Warning is delivered as an owner-device notification if Android notification permission is granted; it is not a legal speed-limit detector or emergency service.
- Named geofences: up to three per owner, choose 100/200/500/1000m radius; entry/exit and approximate dwell duration are evaluated on received samples. A new session resets prior inside state to prevent phantom overnight durations. **Not Android OS geofences**; detection stops when user-enabled sharing stops or GPS becomes unavailable.
- Automatic anonymous stop recognition: approximate arrival after two minutes of credible stationary samples; departure records estimated visit duration and GPS coordinates, not a reverse-geocoded place name. GPS outages reset unfinished stop candidates to avoid fabricated dwell times.
- Private chronological timeline contains sampled coordinates, visit events, estimated duration and any speed warnings; owner's last session summary is available even after Stop. Location history remains 24-hour privacy-limited, owner-accessible only, and can be erased (including derived metrics).
- Owner-side route sketch drawn locally and external map action. This is **not** a street basemap, turn-by-turn route or Google Maps Timeline equivalent.
- Live watcher checks and owner's visible dashboard poll approximately every 20 seconds while the Safety screen is resumed; the backend only returns the newest fresh point to a currently authorized viewer. It never returns speed, geofence or history to viewers.
- Extended consent recheck in the location-publish Firestore transaction, to prevent a revoked relationship from authorizing a concurrent GPS update. Device-local service provides persistent Stop and short generic event notifications; it never silently boots, restarts or requests background-location permission.
- Added Android instrumentation test for service privacy/permission declarations and opt-in emulator GPS route script. Neither was run in this environment.

## Tests actually executed

| Check | Result |
|---|---|
| Backend Node automated tests | **472 passed, 0 failed** |
| Offline staging security policy tests | **31 passed, 0 failed** |
| Source/tool regression contracts | **177 passed, 0 failed** |
| JavaScript syntax checks | Passed |
| UI separation/static bilingual checker | Passed; safety overall still flagged partial pending runtime verification |
| Kotlin SafetyLocationRepository compilation against minimal test stubs | Passed; **not** Android compile |
| Android assembleDebug | **BLOCKED** before Kotlin compilation: `UnknownHostException: services.gradle.org` |
| Firebase Rules/Functions Emulator integration, real Android GPS/geofences/FCM, battery/lock screen, signed AAB, Play policies | **NOT RUN** |

## Release blockers / limitations

1. No fully compilable Android APK/AAB is verified here: JDK 21 is available, but Gradle 9.6 wrapper download and Android SDK/Firebase runtime are not.
2. All new Safety callables remain protected by a **separate isolated Firebase staging project gate** (`KMC_ENABLE_SAFETY_V2`, `KMC_SAFETY_STAGING_PROJECT_ID`); no authorized staging deployment exists in this workspace.
3. GPS and geofence results depend on Android providers, battery optimization and permissions; an explicitly user-started foreground service can stop without restoring automatically. No background location permission is requested. Do not claim always-on tracking or guaranteed immediate push delivery.
4. No Google Maps SDK/API key or reverse-geocoder is configured; visited automatic stops are anonymous until named by the owner. Playback/routing/long-term retention like Google Maps Timeline is not implemented.
5. Overspeed is an **estimate**, not a legal speed limit, driving-safety control or medically reliable alert. Notification permission can be declined, leaving speed alerts without a foreground popup; current trip speed can be checked manually on the screen.
6. SOS status and optional FCM notifications are not verified as delivered. No SMS, police or ambulance dispatch is provided. Use the device phone dialer/112 for actual emergencies.
7. Device UI/typography/accessibility, consent races under real Firestore transactions, data retention TTL deployment, support for millions of accounts and operational cost require separate validation.

## Windows build and controlled staging QA

1. On the project PC configure local Gradle ZIP, JDK 21 and Android SDK 37; run:
   `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline`
2. After **successful** compilation, run `gradlew.bat :app:connectedDebugAndroidTest` on an emulator, then test physical Android 13–17 devices (including Android 16 API 36).
3. Provision a **distinct** Firebase staging project and only test accounts; review/deploy staging indexes, TTL, Firestore rules, Auth/Phone, Functions, App Check, FCM. Never test on `kutchmuslimcommunity-12f45`.
4. Run the two-account permission sequence: request, accept, start 15-minute session, watch a fresh point, revoke while streaming, verify immediate denied viewer access; test stop, token expiry, session expiry, network loss, logout and disabled account.
5. To simulate places and speed on an Android emulator only, start a precise session with a 200m checkpoint and a 60 km/h warning, then run: `powershell -ExecutionPolicy Bypass -File .\tools\run_safety_emulator_route.ps1 -ExplicitStagingConsent`. Verify stop durations, overspeed events, owner-only timeline, route sketch, clear history and post-revoke privacy.
6. Test GPS quality, approximate vs precise, accurate/poor fixes, background/lock-screen FGS, permissions denied/revoked, Android power management, notification delivered/suppressed and device restart. **Do not** equate simulator source tests with real delivery.

The project is **not certified complete or production ready** until those gates pass. Loan and Donations remain deferred as before.
