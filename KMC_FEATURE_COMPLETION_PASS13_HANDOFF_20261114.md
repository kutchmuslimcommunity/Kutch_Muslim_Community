# KMC 2.0 — Feature Completion Pass 13 Handoff

**Latest complete baseline:** `KMC_FEATURE_COMPLETION_PASS13_COMPLETE_SOURCE_20261114.zip` (Pass 12 complete source retained).

## Existing requirements

Native Kotlin + Jetpack Compose Android. Keep approved Home/Login/Registration/Profile screens; English and Gujarati; secure OTP activation and owner verified Member ID; non-Home Back/centered title/Home AppBar; server-side authorization and privacy, modular UI separated from Firebase operations. Protect Founder ID 10527658. No live Firebase deployments. Defer Loan and Donations.

## Pass 13

Hardened Career/Matrimonial contact request/approve/revoke/list and private-photo access with enforced App Check, staging feature gate, live verified account + phone checks, current consent and publication gates, and automatic revocation triggers on identity or profile-consent changes. Corrected the server-only contact collection Firestore rules and added composite indexes. Short-lived photo access expires after 60 seconds. English/Gujarati dialog reflects hidden contact status.

## Verification

414 backend tests; 30 offline security tests; 133 tool/source contracts; syntax and UI boundaries passed. 6 source release-gate blockers still remain. **Android build, Firebase Emulator/staging integration and real-device QA remain unverified.** No production changes.

## Pass 14 priorities

1. Establish working Android compilation on the user's Windows machine. In project root: `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline`. Fix actual Kotlin errors shown by the resulting logs; do not claim compilation from standalone Kotlin smoke tests.
2. Use separate Firebase staging + Emulator to test request/approval/revocation race, disabled owner/requester, consent flips, rules and indexes, signed URLs, and rollback behavior.
3. Continue unfinished password recovery OTP-to-update operation, Safety/SOS, remaining Home/Registration/Family Tree/Jobs/Publish/Members/Trust/Admin/Profile bilingual integration and device QA. Keep Loan/Donations deferred.

**No release readiness claim.**
