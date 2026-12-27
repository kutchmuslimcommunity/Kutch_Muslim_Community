# KMC 2.0 — Feature Completion Pass 17

**Date:** 14 November 2026  
**Baseline:** `KMC_FEATURE_COMPLETION_PASS16_COMPLETE_SOURCE_20261114.zip`

## Scope / completed source

- Closed a privacy-lifecycle gap in `functions/specialized_contact.js`: member deletion or Career/Matrimonial profile deletion now revokes outstanding requests, including **pending invitations and approved contact grants**. Previously the triggers returned early when `after` was absent.
- Member marked `deleted` / `isDeleted`, phone-ownership changes, account eligibility changes, and profile publication/consent changes now trigger the same revocation logic.
- Kept revocation scoped to the owner and (for specialized-profile events) to the type. Firestore query uses existing staged `ownerUid,status` and `ownerUid,type,status` composite indexes, with bounded batches of 100 and retry enabled.
- Added nine transaction/trigger-mock regression tests covering deletion, scope, repeated triggers, 205-record batch draining, staging lockout in production, error propagation, and other sensitive updates.
- Updated the existing contact privacy source contract and registered the tests in Node test and syntax scripts. All unrelated app UI and functionality remains unchanged.

## Executed verification

| Check | Result |
|---|---|
| Backend `npm --prefix functions test` | **438/438 passed** |
| Security `npm --prefix security/staging/tests run test:offline` | **31/31 passed** |
| Source `node --test tools/*.test.cjs` | **140/140 passed** |
| Backend `npm --prefix functions run check` | **Passed** |
| Kotlin callable declaration audit | **42/42 matched locally** |
| Full Android `./gradlew :app:assembleDebug --offline` | **Blocked**: `UnknownHostException: services.gradle.org` before Kotlin/Compose compilation |
| Firebase Emulator, dedicated staging, physical Android phone, signed AAB | **Not performed** |

The new trigger tests use a local Firestore mock, **not** the Firestore Emulator. Even though relevant index specifications are present, indexes were not deployed or verified in live staging. No Firebase functions, rules, indexes or data were deployed or changed.

## Remaining original feature-checklist blockers

- **Build/release:** Android Kotlin/Compose build, SDK/dependency alignment, signed artifact, Play readiness, real-device QA.
- **Security/integration:** Emulator transaction/rules/index tests, dedicated Firebase staging, real OTP account activation and password update (currently disabled), Admin appointment OTP step-up, actual Safety GPS/SOS delivery.
- **Product workflows:** Home/Registration/Family Tree/Jobs/Publish/Members/Masjid/Madresa/Trust/Assistance/Profile verification, media privacy and bilingual completeness.
- Loan/Donations stay deferred until the core functionality is completed.

## Required Windows build check

From the project root, with JDK 21, Android SDK 37 and the legitimate local Gradle ZIP:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Retain `verification/windows-step39/STEP39_ANDROID_RESULTS.json` and the compiler logs. Do not declare production readiness until all release gates pass.
