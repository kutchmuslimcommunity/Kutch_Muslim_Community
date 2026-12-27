# KMC Enterprise 2.0 — source hardening pass (2026-11-12)

## Scope and evidence
This is an updated copy of the uploaded `KMC_Native_Parity_Corrections_20261110(2).zip`, with the later user-finalized Home screenshot parity files merged. The Flutter app is a FEATURE/UI REFERENCE ONLY; it is not a trusted production backend.

## Changes applied in this copy
1. `features/home/{HomeComponents.kt,KmcHomeScreen.kt,NearbyMasjid.kt}` merged from the previously delivered exact screenshot-parity Home patch: removed tagline, compact Nearby Masjid without logo, Feature heading, family emoji, screenshot-like statistics card.
2. `features/home/HomeRepository.kt` uses only the native V2 aggregated statistics callable, with a safe unavailable state; no silent fallback to legacy counts.
3. `features/polls/KmcPollsScreen.kt` makes the View Results click handler explicit, avoiding ambiguous lambda invocation syntax.
4. `AndroidManifest.xml`: disables Android Auto Backup for sensitive member data.
5. Both backup XML files now exclude the complete app data root for cloud backup and device-to-device transfer; Android 11- and 12+ covered.
6. `tools/check_release_readiness.js`: source-level fail-closed release readiness inspection, intentionally non-mutating and offline. It reports **6 existing blockers** in this snapshot.

## Checks actually performed
- `npm test` in `functions/`: 24 of 24 unit tests passed.
- `npm run check`: JavaScript syntax checks passed.
- Standalone Kotlin `HomeModels.kt` model/filters: 6 assertions passed with installed kotlinc.
- AndroidManifest.xml, backup_rules.xml, data_extraction_rules.xml: XML parser checks passed.
- Full Android `:app:assembleDebug`: **not run successfully** here because an Android SDK/dependency cache is unavailable. A device/Emulator and actual Firebase integration were not available.

## Production-release blockers (confirmed from uploaded source)
- Registration uses the member's mobile number as the initial password; first-owner identity is not verified securely.
- Password recovery server has `ENABLE_PASSWORD_UPDATES = false`, so end-to-end reset fails.
- Some callable Cloud Functions explicitly set `enforceAppCheck: false`.
- Actual deployed Firestore and Storage rules are not version-controlled in this native snapshot; do not deploy old Flutter rules blindly.
- No independently configured staging Firebase project in `.firebaserc`.
- Release R8 optimization is disabled; must test optimized build before launch.
- Device, Firebase Emulator and real Firebase staging tests still outstanding.

## Safe next engineering steps
1. Preserve the existing Login/Registration/Recovery/Profile UI and agree on a secure OTP-based registration/onboarding and account-recovery backend contract (no predictable initial passwords).
2. Create isolated staging Firebase project, export current production rules/indexes/functions, map native read/write scopes, write emulator allow/deny tests; never deploy unreviewed rules.
3. Enable and test App Check for debug and Play Integrity release, then enforce in callables in staging.
4. Complete and test the recovery protocol; only then remove its safety lock.
5. Build/verify actual APK on Android Studio and at least one budget phone; fix build issues before merging further features.
6. Complete offline cache, module UI/features and end-to-end workflows one by one; release as a staged rollout.

## Local Windows commands
From the root of the native project:
```powershell
node .\tools\check_release_readiness.js  # returns exit code 1 until all checked blockers resolved
cd functions
npm test
npm run check
cd ..
.\gradlew.bat :app:assembleDebug
```

**Safety:** The script is an inspection tool, not a deployment tool. This ZIP does not alter your local PC or production Firebase resources. Do not overwrite unuploaded newer source edits without comparing first. Never submit this project to Google Play until backend, security and device test gates pass.
