# KMC 2.0 — Feature Completion Pass 1 Handoff

Date 14 November 2026. Source baseline: `KMC_Step40_COMPLETE_NATIVE_SOURCE_20261114.zip`, latest source after this pass in `KMC_FEATURE_COMPLETION_PASS1_COMPLETE_SOURCE_20261114.zip`.

**Goal:** Finish outstanding required modules before resuming numbered roadmap expansion. The source changes in this pass cover Trust submission/review/list/history, separate Lawyer and Legal directories, and basic Settings navigation. Do not interpret this as entire feature checklist done.

**Source structure:** Native Kotlin+Jetpack Compose, Firebase via staging-only Cloud Functions, bilingual English/ગુજરાતી, approved home appearance preserved aside from a Settings menu entry. Existing Login, Registration, Profile, Home and previous 40 steps otherwise intact. Existing founder protections and first-login OTP rules unchanged. Loan/Donations deferred.

**Verification:** 340 Node tests, 30 offline security tests, 37 combined source contract checks, 15 institution static checks, Kotlin/UI static boundaries passed. Android Gradle bootstrap blocked; build/device/emulator/deployment tests not run. Firebase callable contract 32/32 local. No live Firebase data/rules changed.

**New/changed scope:** `functions/institution_policy.js`, `functions/public_listing_policy.js`, existing backend test suites, `security/staging/firestore.rules`; religious UI/controller/history/review/data/field policies; Help models/screens/tests; new Settings UI/controller, Home settings menu navigation, feature coverage ledger, CI source contract. Old `TrustDirectoryUi.kt` placeholder removed.

**Priority next:** (1) run Windows Gradle build and fix real compiler errors; (2) isolated Firebase Emulator/staging verification for Trust/Lawyers and all old workflows; (3) implement fully server-authorized Admin Desk and safety/SOS, completing privacy/security before device trials; (4) finish Recovery, Main/Specialized Profile, Registration bilingual/dependents, then Family/Jobs/Publish/Members; (5) exercise every required feature and publish only after release checks. Full matrix in `FEATURE_COMPLETION_PASS1_STATUS.md`.

**Windows check:**

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Windows and device work cannot be confirmed by static tests in this environment. Do not deploy to `kutchmuslimcommunity-12f45`.
