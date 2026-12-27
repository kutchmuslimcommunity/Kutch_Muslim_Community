# Kutch Muslim Community 2.0 — Feature Completion Pass 7

**Date:** 14 November 2026  
**Baseline:** Pass 6 complete-source ZIP (`KMC_FEATURE_COMPLETION_PASS6_COMPLETE_SOURCE_20261114.zip`)  
**Scope:** Main Profile presentation extraction + source regression modernization + Android build preflight. **No production deployment.**

## Changes implemented

1. Created `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileChromeUi.kt`, a Firebase-free presentation module with five composables:
   - `MemberProfileTopBarUi` (Back, localized centered title, Edit/Cancel, Home)
   - `MemberProfileSpecializedTabsUi` (eligibility-filtered category list supplied by coordinator)
   - `MemberProfileIdentityUi` (member avatar, localized name, stable ID, cached indicator, photo-progress state)
   - `MemberProfileEditActionsUi` (Cancel/Save, busy state)
   - `MemberProfileBottomNavigationUi` (Personal, Family, Professional, Specialized)
2. Updated `KmcMemberProfileScreen.kt` to call the above composables with explicit state/callback parameters. Approved layout dimensions, colors, navigation, category filtering, save business logic, data source, and photo flow remain the same. The screen still owns significant form/content UI and Firebase operations; this is an **incremental**, not complete, separation.
3. Added English/Gujarati Compose preview functions for the extracted visual components.
4. Added seven new static source contracts in `tools/pass7_profile_chrome_contract.test.cjs`, including proof that the new component file does not reference Firebase/network access and remains callback-driven.
5. Modernized one obsolete check in `tools/step27_contract_test.py`: direct Firestore update and an unavailable Trust tab were **old behavior**. Current source uses `submitInstitutionChangeV2` plus a reviewed Trust category. The updated contract checks the current authorized route, input validation, prayer reset and Trust field mapping.

## Local verification (source-oriented, not end-to-end)

| Verification | Result |
|---|---|
| Backend Node suite (`npm --prefix functions test`) | **395 passed** |
| Staging offline rules suite | **30 passed** |
| New Pass 7 profile source contracts | **7 passed** |
| Existing Pass 5+6 recovery source contracts | **9 passed** |
| Other source/toolchain regressions (Pass 4, Step 41, consistency) | **19 passed** |
| Updated Step 27 UI source regression suite | **6 passed** |
| Android assembleDebug attempt | **BLOCKED BEFORE COMPILATION**: `UnknownHostException: services.gradle.org` |
| Android SDK / local Gradle distribution | **Not available here** |
| Firebase Emulator, staging OTP, real device, release AAB | **Not run** |

Check logs in `verification/feature-completion-pass7/`. All test counts describe different suites; do **not** interpret them as Android/runtime validation.

## Still pending

- Main Profile: extract the long Personal/Family/Professional form presentation, separate Firebase/state into repository and controller, verify field-level privacy and server save semantics.
- Specialized Profiles: extract Career/Matrimonial/Medical/Legal forms, validate conditional and structured records, private media/consent and device behavior.
- Password Recovery: final OTP-to-password change is **disabled** pending an isolated staging design, account migration collision protection and integration tests.
- Admin role step-up; Safety/SOS GPS, live location, geofencing, notification delivery; Trust/Assistance staging verification; Registration, Home, Family Tree, Job/Publish/Members integration; complete English/Gujarati coverage.
- Build compilation with Android SDK and compatible Gradle/dependencies, staging Firebase integration and permissions, device tests, signed AAB, Play policy/release checks.
- Loan/Donations remain intentionally deferred.

## Windows verification command (from the project root)

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
node --test tools\pass7_profile_chrome_contract.test.cjs
npm --prefix functions test
npm --prefix security\staging\tests run test:offline
```

The local Gradle distribution and dependency cache must actually exist; `-Offline` cannot fetch missing dependencies. **No live Firebase changes were made. Production release remains blocked.**
