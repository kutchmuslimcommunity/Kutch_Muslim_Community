# Step 28 — Login UI architecture separation

**Base:** Step 27 complete native Kotlin source. **Scope:** approved Login screen and Login Support UI. **Date:** 2026-11-13.

## Implementation
- Moved the existing login card, layout, Kutch map logo, language controls, error display, form fields and visual components into `app/src/main/java/com/kutchmuslim/enterprise/features/auth/LoginUi.kt`.
- Moved the existing support-dialog presentation into `app/src/main/java/com/kutchmuslim/enterprise/features/auth/LoginSupportUi.kt`.
- Retained `KmcLoginScreen.kt` as the event/state coordinator: existing Firebase repository, Member ID validation, remember-me policy, first-login OTP and census activation dialogs, login support intents and clipboard operations remain here.
- Added Android Studio previews for compact English and Gujarati login layouts. No Firebase network call is made by a preview.
- Extended offline UI-boundary guard and connected regression tests to source CI (GitHub Actions).
- Preserved exactly the public `KmcLoginScreen(onSignedIn, onRegister, onForgotPassword, onLanguageChange)` function signature, navigation, and the visual layout. No backend files or deployed Firebase resources were changed.

## Verification recorded in this work session
- `npm --prefix functions test`: **215 passed**.
- `npm --prefix functions run check`: **passed**.
- `npm --prefix security/staging/tests run test:offline`: **30 passed**.
- `node tools/check_callable_contract.cjs`: **26/26 declared callable names matched** (only static contract).
- `python tools/step28_login_ui_test.py`: **8 passed**.
- `python tools/verify_ui_separation.py`: **6 established groups + 7 presentation boundaries passed**.
- `python tools/step27_contract_test.py`: **6 passed**.
- Android Gradle invocation attempted but **distribution download failed** before Kotlin compilation (`services.gradle.org` is unavailable). No APK, AAB or device-verified proof was produced.
- Firebase Emulator Suite, live OTP, staged cloud deployment, Android UI instrumentation, physical-device testing and Google Play verification remain **not performed**.

## Remaining work / Step 29
1. Obtain Android compile results in JDK 21 + Gradle 9.6 + Android SDK 37-equipped Windows/CI environment and fix actual Kotlin errors, if any.
2. Refactor Password Recovery UI (currently large) while preserving verified OTP/recovery rules.
3. Refactor Registration and Main/Specialized Profile UI files using the same stateless UI/callback boundary, with minimal diffs and no changes to finalized UI unless separately approved.
4. Complete actual Firebase Emulator and real-device integration, reviewer/Admin modules, Trust and separate Lawyers/Legal contracts, and all release gates. Loan and Donations remain deferred.

**Security:** Current initial-password design uses the registered mobile number after one-time OTP activation, per product requirement; production hardening, rate limiting and staged activation tests remain mandatory.
**Status:** Source refactor and offline checks completed; app remains NOT production-ready.
