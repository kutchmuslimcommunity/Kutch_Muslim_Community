# KMC 2.0 — Feature Completion Pass 10 Status

**Date:** 14 November 2026. **Baseline:** Pass 9 complete native Kotlin source (771 archived files).

## Implemented in source

1. **Private Career CV and Matrimonial photo paths:** added `SpecializedMediaPaths.kt` to accept only owner-bound Firebase Storage object paths, never public HTTPS download URLs. Career PDFs and up to three optional Matrimonial JPEGs stay attached to the correct Firebase UID.
2. **Immutable private attachments:** updated staging Firebase Storage rules so Specialized CV/JPEG uploads are `create`-only; clients cannot replace an already verified object under the same path. Existing files are replaced using new UUID names. The staging Storage test suite now includes negative cases for overwriting existing media. These cases are **written but not emulator-executed**.
3. **Account isolation:** strengthened owner checks before upload, when saving private metadata, when downloading thumbnails/CVs, and before returning asynchronous upload results. On sign-out or switching Firebase UID, the thumbnail UI clears cached images and closes the enlarged photo preview. Cached CV preview filenames are separated by owner UID. This prevents *in-app* cached thumbnail disclosure; external PDF-viewer URI grants require real-device review.
4. **Legacy URL handling:** a legacy `cvUrl` value is not called a valid private upload unless it matches the strict owner-specific path. UI asks for private PDF re-upload instead of assuming a public URL is protected.
5. **Private metadata saving:** retained the server-only `updateMyPrivateSpecializedMediaV2` callable that checks current active owner and expected profile revision. Changes to Matrimonial photos return its publication status to draft. Avoided changing existing Home/Registration/Profile visual design.
6. **Bilingual preview:** localized the private additional-photo preview close action and new CV re-upload guidance for English/Gujarati.

## Verification performed

- **399** Node backend tests passed.
- **30** offline staging security/source tests passed.
- **7** Pass 10 private-media source-contract tests passed.
- **4** Pass 9 profile regression contract tests passed.
- **9** toolchain source-contract tests passed.
- **10** native path-validation assertions passed after standalone Kotlin compilation. This is **not an Android build**.
- Static UI separation checker passed 6 older groups + 8 boundaries; bilingual coverage audit ran but still reports some incomplete areas.
- `storage.rules.test.cjs` JS syntax checked. Full Firebase Emulator security rules were **not** executed (Firebase CLI/SDK dependencies unavailable).
- Android `:app:assembleDebug --offline --no-daemon` attempted and failed **before Kotlin compilation** with `UnknownHostException: services.gradle.org` while resolving the Gradle 9.6.0 wrapper distribution.
- No live Firebase deployment, rules replacement, cloud data mutation, OTP/device tests, signed AAB or Play Store checks.

## Remaining release blockers

- Install/reuse correct local Gradle 9.6.0 ZIP, JDK/Android SDK/dependencies and run actual Android compilation on Windows. Resolve compiler errors before claiming build success.
- Run Firebase Emulator tests for private Storage read/write/overwrite authorization, App Check, callable consistency, and stale/revoked accounts. Approve staging Firebase project only; never deploy experimental code to the live `kutchmuslimcommunity-12f45` project.
- Verify external PDF-viewer URI grants, account switching, image memory use and direct Storage access on real low-end and modern Android devices.
- Finish production-grade malware/content screening, orphaned media cleanup, old public CV migration and any legacy public URL removal. No claim that existing historic public URLs have been revoked.
- Complete originally requested feature checklist: Admin step-up OTP and verification, Safety continuous tracking/SOS delivery, actual Password Recovery writing (disabled), Profile/Specialized bilingual structured inputs, Home/Registration/Family/Jobs/Publish/Members/Trust/Emergency/Settings and end-to-end tests. Loan and Donations remain deferred.

**Production ready: NO.**
