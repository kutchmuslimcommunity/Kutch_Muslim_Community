# KMC 2.0 — Continuation Handoff: Feature Completion Pass 8

**Source of truth:** `KMC_FEATURE_COMPLETION_PASS8_COMPLETE_SOURCE_20261114.zip`. This complete source archive builds on Pass 7 and preserves all earlier work. Use this archive for the next increment, not an older patch.

## Implemented in Pass 8

- Added `MemberProfileRepository.kt` (Firebase-only data boundary; eight operations).
- Updated `KmcMemberProfileScreen.kt` to use it, retain the existing UI, capture requested specialized-profile types to prevent tab-switch response races, guard late callbacks, and key transient state by member UID.
- Updated `security/staging/tests/offline.guard.test.cjs` to validate callables via the repository and assert no direct Profile Firestore writes.
- Added `tools/pass8_member_profile_repository_contract.test.cjs` (10 source tests).
- Added verification logs and completion report; no production changes.

## Verified locally

395 backend, 30 offline security, 17 combined Pass 7/8 source, and 19 previous regression tests passed. The build could not download Gradle 9.6, so **no Android compilation** occurred. No emulator, Firebase staging, OTP, real-device, AAB or release verification.

## Recommended next actions

1. Obtain a working Android SDK/JDK 21/local Gradle 9.6 environment and run the Windows verification script; resolve compiler errors against the actual SDK rather than relying on static checks.
2. Continue narrow extraction of Main Profile form UI and its validation, then Career/Matrimonial specialized forms without changing approved Home/Profile appearance or access rules.
3. Run isolated Firebase Emulator/staging tests for login, recovery, profiles, media, privacy, roles, Family and Safety. Never test risky rules on the live Firebase project.
4. Finish existing checklist and end-to-end device tests before Loan and Donations; no premature production-readiness claim.

**User workflow:** short change descriptions, complete changed files with exact paths, minimal broad scans, protect live data, and retain previous implementation. The accompanying `KMC_FEATURE_COMPLETION_PASS8_CHANGED_FILES_COPY_PASTE_20261114.md` has the full replacement content for each changed source/config/test file.
