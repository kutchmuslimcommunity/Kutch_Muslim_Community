# KMC 2.0 — Security/Safety focused completion pass

Date: 14 November 2026. Baseline: complete Feature UI Pass 20 source. No production Firebase changes were made. This is an **unverified staging implementation**, not a certified release.

## Implemented in source

1. Maintained existing owner-approved tracking invitations, decline, withdraw, private SAFE/HELP signals, emergency 112 dialer, optional generic FCM. Added explicit approval confirmation explaining location is not automatically shared.
2. Added separate server-authorized V3 location endpoints in `asia-south1`: start/stop a timed session, publish a sampled GPS location, read an approved member's latest position, view/paginate/delete one's own 24-hour timeline, and manage up to three personally named safe places.
3. Explicit sessions last 15/30/60/120 minutes; approximate mode rounds GPS to three decimals and at least 150m accuracy. Location updates require active/verified owner and current consent; 20-second minimum between server writes; samples over two minutes old rejected. The viewer reads only fresh positions (two minutes maximum), and consent + session are reread in a Firestore transaction.
4. New Android location foreground service only starts through visible user action after an English/Gujarati disclosure and runtime coarse/fine permission. A persistent notification allows Stop; no BOOT_COMPLETED, covert service, ACCESS_BACKGROUND_LOCATION, or automatic startup. Sampling targets ~30 seconds and 30m movement while OS location providers are available. If Android stops the service, sharing does not silently restart.
5. New Safety UI for duration, precision, active session, GPS freshness, opening a map link, watcher latest location, a one-minute visible-screen live-view refresh, owner-only timeline with paginated older samples, 200m location checkpoint detection with conservative GPS uncertainty, and history deletion.
6. The staging Firestore rules deny all direct client access to location sessions, saved places and timeline samples. Server callables enforce App Check, activated identity and approved consent. TTL policies prepared for location samples and sessions. TTL physical deletion is asynchronous; server read APIs hide history past 24 hours and viewer positions past two minutes.

## Verification executed

- Node backend tests: **464 passed, 0 failed** (includes 12 new location callable/policy tests).
- Staging offline security tests: **31 passed, 0 failed**.
- Source/tool contract tests: **169 passed, 0 failed** (includes 7 new location integration/security tests).
- JavaScript syntax: passed.
- Android `assembleDebug --offline`: **blocked before compilation** by Gradle wrapper download `UnknownHostException: services.gradle.org`.
- Firebase Auth/Firestore/Functions emulators, real-phone location/FCM, Android OS lifecycle and a signed AAB: **NOT RUN**.

## Not finished or not verified

- This is not a Snapchat-equivalent embedded interactive social map or a full Google Timeline routing/classification service. Coordinates open a map through the device's available app/browser; the in-app timeline is point and checkpoint based.
- Safe places are evaluated on received GPS samples only, not Android OS geofences. No arrival/departure delivery guarantee, continuous background restart or SMS emergency dispatch.
- No guarantee of SOS alert receipt; FCM accepted sends are not confirmed delivery. The 112 action opens the dialer only.
- The one-minute watcher refresh runs only while the Safety page is resumed; updates can pause with network or battery limits. No offline location buffering or reliable long-duration routes.
- Real Android compilation, device permission flows, battery optimization behavior, API 36/37, accessibility, Firebase Emulator transactional race checks, App Check/FCM delivery, Firebase TTL deployment, staging indexes/rules, performance/cost, and Google Play foreground-service declarations need verification.
- Device positions can be spoofed; App Check is not proof of physical GPS authenticity.
- Full account-deletion/data subject rights, monitoring, operational support and Play Store privacy policy/declaration work remain release gates.

## Windows build gate

From project root, with a verified local Gradle ZIP and Android SDK/JDK installed:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

### Mandatory before any production use

Use a separate Firebase staging project (never `kutchmuslimcommunity-12f45`). Enable the existing `KMC_ENABLE_SAFETY_V2` gate only for that project, with `KMC_SAFETY_STAGING_PROJECT_ID` equal to its project ID. Review/deploy staging rules, TTL field overrides and callable functions in that project, then test two genuine activated test accounts: invite → accept → start → GPS read → revoke → access denied; expiry; stop; Android background/lock-screen lifecycle; actual real-phone FCM; log out; history deletion. Test no-consent and disabled-account scenarios. Do not claim release readiness until actual Android compilation, runtime security tests, device QA and policy review pass.

References for Android requirements: https://developer.android.com/about/versions/14/changes/fgs-types-required ; https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start ; https://support.google.com/googleplay/android-developer/answer/9799150
