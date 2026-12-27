# KMC 2.0 — Continuation through Feature Completion Pass 3

**14 November 2026.** Use `KMC_FEATURE_COMPLETION_PASS3_COMPLETE_SOURCE_20261114.zip` as the most recent complete source baseline. This preserves all project source and prior Steps 1–40, Feature Completion Passes 1–2.

## Standing requirements
Native Kotlin + Jetpack Compose, offline-first Firebase app, preserve approved UI (Home unchanged). Visual `*Ui.kt` separate from coordinator, repository and security. English and Gujarati across the app. Census registration does not activate account; first login requires SMS OTP, later password sign-in. Founder ID `10527658` protected. Do not touch live Firebase; experimental code only in isolated staging. Loan and Donations deferred. Return entire changed files with exact paths and provide complete project ZIP for continuation.

## Current implemented milestone
Pass 3 created staging-only, two-person Admin appointment/revocation proposal and approval backend, Firebase Auth claim activation/cleanup, private transactional audit and proposed/review UI. Backend tests 369/369; offline rules tests 30/30; toolchain/static contract checks passed. Read `FEATURE_COMPLETION_PASS3_STATUS.md` for verification and caveats.

## Important unresolved issues
Android build NOT compiled (prior Gradle bootstrap unavailable); no Firebase Emulator/staging integration; no Android real-device or end-to-end OTP tests; no immutable human-identity second-approver evidence and no OTP step-up for admin changes; claims reconciliation and user-visible proposal history incomplete. App NOT production-ready. Other unfinished areas include Safety/SOS, Password Recovery, main/specialized profiles, backend QA of Home/Family Tree/Jobs/Publish/Members, Trust/Assistance, remaining bilingual fields, signed release and Play checks.

## Next development pass
Run Android compile on Windows with local Gradle 9.6 JDK 21 SDK 37, repair failures. Add admin sensitive-action OTP step-up / reconciliation staging tests, or progress to Safety/SOS where suitable. Never assert Android build success without actual logs. Preserve project changes and append exact changed files and updated complete ZIP.
