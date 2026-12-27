# KMC 2.0 — Continuation handoff, Feature Completion Pass 7

**Source of truth:** This Pass 7 complete ZIP, based on Pass 6, includes all earlier native Kotlin project work.

## New in Pass 7

- Extracted five Compose-only Main Profile chrome components into `MemberProfileChromeUi.kt`; the coordinator supplies all state/events.
- Preserved the existing Home, registration, login, Profile photo and save logic, category eligibility, navigation and original UI visual design.
- English/Gujarati previews added.
- Fixed a stale Step 27 source contract to reflect current callable-based institution submissions and Trust directory.
- Added seven source tests, plus verification logs under `verification/feature-completion-pass7`.

## Last local test counts

- 395 backend tests; 30 offline security tests; 7 new Pass 7 contracts; 9 earlier recovery contracts; 19 additional Node regressions; 6 Step 27 Python UI regression tests.
- Android compilation **not reached**: `services.gradle.org` unavailable to this runtime. No local Android SDK, Gradle wrapper distribution or emulator.
- No Firebase Emulator, production deployment, OTP device tests or signed release bundle.

## Important unchanged limitations

- Main Profile remains a large mixed coordinator/form file; extraction is only a partial step.
- Real password updating remains disabled; the secondary Auth Firebase app is isolated for recovery preflight only.
- Admin staging-only rights require verified step-up/identity/race tests; Safety/SOS needs live GPS, alerts, consent and device testing.
- Other Home/Registration/Specialized/Family/Jobs/Publish/Members/Trust/Emergency/bilingual/staging/release requirements are still pending.
- Loan/Donations deferred until core app validated.

## Recommended Pass 8

1. Using a working **Windows Android SDK + local Gradle 9.6 + JDK 21**, run `tools/verify_step39_android_windows.ps1`, collect errors, fix one compiler error at a time, rerun build and tests.
2. Continue Main and Specialized Profile UI/state/repository separation in narrow batches; update regression checks without weakening authorization checks.
3. Run isolated Firebase Emulator + staging integration and physical Redmi device tests; never deploy staging security experiments into the live project.

## Files to continue

- Use `KMC_FEATURE_COMPLETION_PASS7_COMPLETE_SOURCE_20261114.zip` as baseline.
- `KMC_FEATURE_COMPLETION_PASS7_PATCH_20261114.zip` contains changed/new source, tests and reports, not all code.
- `KMC_FEATURE_COMPLETION_PASS7_CHANGED_FILES_COPY_PASTE_20261114.md` contains full replacement content with exact project-relative paths.
- `FEATURE_COMPLETION_PASS7_STATUS.md` contains verification details and blockers.

**Do not claim production readiness until Android compilation, Firebase staging and physical-device tests actually pass.**
