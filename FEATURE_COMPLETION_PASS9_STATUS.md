# KMC 2.0 — Feature Completion Pass 9 Status

**Date:** 14 November 2026. **Baseline:** Pass 8 complete 754-file source ZIP.

## Implemented in source

1. **Main Profile presentation:** moved reusable main text/bilingual and dropdown/Other-field controls into `MemberProfileFormUi.kt`, no Firebase dependencies, retaining callback-driven state in `KmcMemberProfileScreen.kt` and the existing approved layout.
2. **Main Profile validation:** extracted personal, mobile, DOB, family Member ID and dependent input checks into the pure `MainProfileSaveValidation.kt`. Errors still select the existing Personal or Family tab and present the same English/Gujarati messages. Server-authorized Save and mobile/DOB step-up restrictions are unchanged.
3. **Career:** aligned explicit Fresher choice and current-employment validation; the server now publishes a Career profile automatically **only when eligibility, minimum education, job preferences and work-history rules are satisfied**. Incomplete owner drafts can still be saved but stay hidden. No verified credentials or private CV contents are exposed to the directory.
4. **Matrimonial:** added backend validation of partner age bounds/order, height units/dimensions and boolean values, with stricter client handling for malformed age values. Existing explicit Publish/Hide and consent rules remain in force.
5. **Regression tests:** added direct callable integration coverage for Career published/hidden status, backend policy tests for invalid age/height/fresher inputs, source contract tests, and a standalone Kotlin rule-compilation smoke test.

## Verification executed

- Backend Node automated tests: **399 passed, 0 failed**.
- Staging offline security tests: **30 passed, 0 failed**.
- Node source/tool contract checks: **113 passed, 0 failed** (includes new Pass 9 checks).
- Python visual UI separation check: **passed (6 older + 8 UI boundaries)**.
- Python bilingual coverage checker: executed, returns 0; **it still explicitly reports incomplete bilingual coverage for Profile/Specialized and other features**.
- Prior bilingual form contracts: **15/15 passed**.
- New pure Kotlin validator compilation with `kotlinc`, using temporary test-specific platform stubs: **compiled; six smoke checks passed**. This is not an Android module build.
- `./gradlew :app:assembleDebug --offline --no-daemon` attempted: **failed before Kotlin/Compose compilation**, `java.net.UnknownHostException: services.gradle.org` when the wrapper requested the Gradle 9.6.0 distribution. Real app compilation is unverified.
- No Firebase Emulator deployment or cloud staging tests, real phone OTP, Android emulator/device UI tests, signed AAB, or Play Store validation were performed.
- **No production Firebase deploy, Firebase security rules overwrite, or live-data mutation** was done.

## Outstanding limitations and release blockers

Main Profile is **still a large coordinator and further visual/logic extraction is needed**. Specialized Profile details including media upload, private visibility, translation of structured records and complete device testing remain unfinished. Backend additions are not authorized to run in production until staging and security checks pass. **Password Recovery cannot actually update the password yet.** Admin step-up OTP, SOS location/push delivery, Home real-backend QA, Registration dependencies/activation, Family Tree, Jobs, Publish, Members, Trust and Emergency full flows and English/Gujarati completeness remain. Loan and Donations are deferred.

## Windows Android build gate

In the project root with Android SDK/JDK and a verified local Gradle ZIP:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

If the path or dependency cache is missing, first make them available in the authorized Windows environment. Fix actual compiler errors before claiming Android build/test success.

**Production ready: NO.**
