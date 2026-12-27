# Step 30 — Registration presentation separation

**Date:** 13 November 2026  
**Baseline:** Step 29 complete Kotlin source archive (465 files)  
**Scope:** Registration UI only; no live Firebase changes.

## Implementation

- Split the original 2,639-line `KmcRegistrationScreen.kt` into a 752-line registration coordinator and a 2,000+-line `RegistrationUi.kt` presentation file.
- Added `RegistrationUiState.kt`, which holds shared Compose state and the `RegistrationUiActions` event contract.
- Added independent English/Gujarati registration previews in `RegistrationUiPreview.kt`.
- Kept all existing field descriptions, five steps, approval/census registration, validation, relative Member ID lookup, dependent logic, custom catalogs, photo processing and success handling.
- Routed gallery launch through a UI callback. UI code has no Firebase repository or direct network calls.
- Reused existing Blue and rounded-card theme, instead of inventing a new style.
- Confirmed the extracted Compose visual-body text matches Step 29 exactly, except the gallery-launch callback substitution.
- All other Step 29 project files remain byte-for-byte unchanged.

## Actual verification

| Check | Outcome |
|---|---|
| Backend unit tests | 215 PASS |
| Offline security checks | 30 PASS |
| New registration UI architecture checks | 10 PASS |
| Backend syntax | PASS |
| Kotlin/Functions static callable matching | 26/26 PASS |
| Client Firestore strict scanner | 0 known blockers, 7 review items |
| Original Registration visual-body equivalence | PASS |
| Unchanged original project files | PASS; only KmcRegistrationScreen.kt changed |
| Full Android compilation | BLOCKED: Gradle wrapper cannot resolve services.gradle.org |
| Firebase Emulator | NOT EXECUTED |
| Real-device OTP & UI test | NOT EXECUTED |
| Production Firebase deployment | NOT PERFORMED |

Tests are source-level and policy-level, not evidence of device functionality or production security.

### Reproduce tests on Windows

```powershell
node --test tools/step30_registration_ui.test.cjs
npm --prefix functions test
npm --prefix functions run check
npm --prefix security/staging/tests run test:offline
.\gradlew.bat :app:assembleDebug
```

If Gradle cannot be downloaded, use the locally available Gradle distribution and the Step 23 Windows verification script, while keeping the Android SDK installed.

## Next — Step 31

1. Separate Main Profile UI and specialized-profile visual components carefully without disrupting existing data contracts.
2. Run a real Android compile and resolve compile failures once an Android SDK and Gradle distribution are available.
3. Execute Firebase Emulator access-control tests; verify census-first registration, OTP activation, subsequent login, restricted directories, publication workflows and private media end to end.
4. Test release build on physical Android devices; prepare signed AAB and Google Play compliance.

**Production readiness: NOT VERIFIED.** This step is UI architecture work only.
