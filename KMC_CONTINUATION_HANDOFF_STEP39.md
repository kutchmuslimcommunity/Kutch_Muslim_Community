# KMC 2.0 — Continuation Handoff (Steps 1–39)

**Date: 14 November 2026.** Start from `KMC_Step39_COMPLETE_NATIVE_SOURCE_20261114.zip`, not the Step 38 ZIP or the incremental patch.

## Essential app requirements (preserved)

Kutch Muslim Community native Android app (Kotlin/Jetpack Compose, Firebase) migrating from unfinished Flutter reference. Preserve approved Home, Login, Registration and Profile appearance; Home feature order and prayer/statistics presentation. Standard non-Home Back/centered localized title/Home AppBar. Two languages, English/Gujarati, with original text preserved and appropriate bilingual counterparts; do not transliterate ID, mobile, OTP, time. Keep visual UI, screen state and Firebase/domain classes separate. Offline-first fast and secure architecture, but do not claim scale/performance without load and operational testing. No production Firebase mutation/deployment without explicit authorization.

Census-first registration does not create Auth users. First account activation requires SMS OTP verified against registered phone, then Member ID + password without recurring OTP. Default initial password remains registered mobile with server-side anti-abuse. Permanent Founder Master Admin ID `10527658`. Specialized Profiles optional. Loan/Donations deferred. Preserve user selections, existing UX and privacy/role hierarchy.

## Historic state through Step 38

See `KMC_CONTINUATION_HANDOFF_STEP38.md` for Steps 1–38, exact work history and limitations. Step 38 added owner-only private institution submission history, status/reasons and verified-contact opt-in/revocation. Staging-only institutional callables, no live deployment. By Step 38: 323 Node/backend tests, 30 offline security tests; blocked Android build. UI/source verification is not equivalent to device testing.

## Step 39 work

- Fixed a contact privacy bug in institution review approval: if a submitted, approved edit changes an institution's phone, the transaction now **revokes** previously granted publication consent and increments its optimistic consent revision. Blank/masked or unchanged phone retains existing state.
- Added two test cases proving revocation and preservation (325 backend tests now pass).
- Added `tools/verify_step39_android_windows.ps1` to run and record Android debug compilation, unit tests and release bundle, optionally using SHA256-verified local Gradle 9.6 ZIP and always restoring wrapper configuration.
- Node backend syntax and 325 tests passed; staging security 30 passed; institution UI contracts 15 passed; Kotlin callable declarations 32/32 statically matched. Android compilation still **blocked by unavailable Gradle download** in this environment; no Android SDK installed here. Windows script itself was not run here.
- See `STEP39_CONSENT_BUILD_STATUS.md` and `verification/step39` for details. Full source and all changed source text are packaged.

## Next priorities

1. Run the Windows build script using JDK 21, Android SDK and a correct Gradle 9.6 distribution; fix any real compile errors from `STEP39_ANDROID_RESULTS.json`, returning complete changed files and paths.
2. Strengthen contact-consent lifecycle so verified Auth phone changes trigger revocation/re-verification, without exposing private data or depending on untrusted client events. Test thoroughly with isolated Firebase staging; do not deploy to shared production.
3. Perform Firebase Emulator/App Check ownership/staging tests with dummy identities and real-device OTP/phone permission tests.
4. Finish Main/Specialized Profile UI separation, bilingual coverage and unfinished modules (Trust, Admin/Safety, Recovery, Settings, Legal); then run full Android acceptance/security/privacy/performance/release certification.

**Current status: source work ongoing; app NOT PRODUCTION READY.** Step 39 is based on Step 38 only; it does not incorporate any separate Step 40/41 packages from other chats.
