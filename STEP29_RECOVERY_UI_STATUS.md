# Step 29 — Password Recovery UI Separation and Verification

**Baseline:** `KMC_Step28_COMPLETE_NATIVE_SOURCE_20261113.zip` (452 archive entries). This release is an incremental source update, NOT a production deployment.

## Changes

- `KmcPasswordRecoveryScreen.kt` is now the flow/controller: retains member ID, DOB and phone input sanitization, Firebase OTP callbacks, session lifetime, resend throttling, cancellation, password policy, error handling, secure clear, and the existing `KmcPasswordRecoveryScreen(onBack,onCompleted)` route contract.
- `RecoveryUi.kt` owns the existing blue/purple UI presentation, 3 stages (Details, OTP, New Password), text fields, localized English/Gujarati copy, busy/error states and a separate reusable recovery text input; no Firebase operations or Android intents in this file. Added **3 static Compose Previews**: English Details, Gujarati OTP, English New Password.
- `RecoveryUiState.kt` is a framework-free immutable view contract; no authentication objects are passed to the visual component.
- `tools/step29_recovery_ui_test.py` adds 8 UI/controller boundary tests.
- No change to backend Cloud Functions or to live Firebase resources. The existing Recovery backend password-update lock remains in place.

## Verification run here

| Check | Result |
|---|---|
| Backend automated Node tests | 215 passed |
| Existing tools/source tests (`tools/*.test.cjs`) | 33 passed |
| New recovery UI boundary checks | 8 passed |
| Standalone `RecoveryUiState` Kotlin checks | 10 passed |
| Existing UI separation scanner | 6 original groups + 8 new presentation boundaries passed (Recovery included) |
| JavaScript syntax check (`npm --prefix functions run check`) | Passed |
| Callable name contract | 26 declared, 26 exported, 0 missing |
| Android `:app:compileDebugKotlin --offline` | **Not executed to completion**: Gradle wrapper cannot download Gradle 9.6 distribution here |
| Firebase Emulator | Not run; Firebase CLI absent |
| Real Android testing / AAB / Google Play | Not run |

Logs: `verification/step29/`. Pure Kotlin state checks are represented in the Step29 run; no Android/Compose binary was compiled.

## Release readiness (unchanged; still blocked)

Current source gate reports six blockers: first-OTP activation not validated end-to-end, recovery backend updates intentionally disabled, App Check disabled for callable functions, staging rules not verified as deployed security rules, staging Firebase environment absent, release code optimization disabled. No live data, production rules or functions were changed.

## Architecture rule for all future pages

`*Ui.kt`: visual Compose, user-facing strings, UI previews, callbacks only. `*Screen.kt` (or ViewModel): state, event handlers, permissions, navigation. `*Repository.kt`: Firebase/database/storage. Immutable `*UiState.kt` or `*Models.kt`: view contract. UI-only redesigns must not touch business rules or Firebase.

## Next Step 30

Carefully separate Registration UI and controller with the same approach. Preserve census-first no-OTP registration and the finalized registration form; do not add password creation to census registration. Compile and validate with Gradle when the actual SDK/Gradle environment is available. Continue toward independent isolated staging and end-to-end OTP recovery tests.
