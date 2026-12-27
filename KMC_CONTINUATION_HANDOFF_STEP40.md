# KMC 2.0 — Continuation Handoff (Steps 1–40)

**Date:** 14 November 2026. Start from `KMC_Step40_COMPLETE_NATIVE_SOURCE_20261114.zip` (contains all previous work). Do not overwrite a separately developed Step 40/41 source without comparing changes.

## Preserved product principles

Native Android Kotlin/Jetpack Compose; Firebase, offline-first, high performance. Original Flutter prototype is reference only. Keep approved Home/Login/Registration/Profile visuals and current feature order. All non-Home screens have Back / centered localized title / Home. English/Gujarati bilingual editing, translations and source preservation. Visual `*Ui.kt` separate from controller, domain and network. Census-only registration → first-login SMS OTP activation → regular Member ID+password. Protected founder Member ID `10527658`, enforce role/security gates on backend. Loan and Donations are deferred. No production changes without authorization.

## Previous history

See `KMC_CONTINUATION_HANDOFF_STEP39.md` and earlier handoffs in the project for Step 1–39 history. Through Step 39 there were 325 passing Node tests, 30 offline staging security tests and no completed Android build/device/staging test. Step 38 implemented private owner institution history and verified phone publication consent; Step 39 revoked that consent on institution phone edit approval.

## Step 40 deliverable

A narrow privacy hardening in `functions/institutions.js`: public directory consults the **owner's current Firebase Admin Auth phone** by a single batched lookup after stripping contact from all projections; public phone restored only with consent and active, matching Auth identity. Missing, disabled, changed, mismatched or inaccessible identities cannot disclose the phone. `InstitutionHistoryUi.kt` now explains suspended contact visibility and allows withdrawal. Seven new integration-style callable tests in `institutions_callable.test.js`. No Firebase production deployments or data changes.

## Executed evidence

- 332 backend Node tests passed; 30 offline security passed; 15 institution UI/source contract checks passed; 9 toolchain consistency source checks passed.
- JS syntax passed and Kotlin callable names match local Node declarations 32/32 (static checks only).
- Android `:app:assembleDebug` attempted; Gradle wrapper fetch failed before Kotlin compilation. No SDK, Firebase Emulator or physical device testing in this environment. See `STEP40_CONTACT_IDENTITY_STATUS.md` and `verification/step40/`.
- **NOT PRODUCTION READY.**

## Remaining features and release gates

1. **Release gate first**: Windows/CI Android build, unit tests, real debug APK on budget/flagship devices; staged backend + Firestore/Storage rules + App Check + OTP; release signing, policy/compliance/accessibility and Play testing.
2. **Privacy**: trusted account-phone-change revocation (not just read-time redaction), legacy institution consent migration and staging race/scale tests.
3. **Required feature gaps**: Admin Desk permissions/founder hierarchy; consent-based Safety/SOS; Trust directory; independent Lawyers/Legal; disabled Password Recovery backend; Settings/Notifications; Main and Specialized Profile controller/UI separation and forms/media; registration dependent bilingual coverage, advanced Family Tree workflows; Jobs/Publish/Members/Feedback/Polls moderation and security integration.
4. **End-to-end UX**: Home actual statistics, nearby Masjid, prayer and updates caching; instant bilingual switching, all responsive layouts, data/consent sync, live network/offline performance and privacy.
5. **Deferred**: Loan and Donations by product decision; label as unavailable until intentionally implemented.

The source `tools/ui_bilingual_coverage.json` lists **18 required screens plus two deferred modules** with specific remaining work. Do not treat source-level presence or automatic tests as proof of deployed/user-ready functionality. Avoid massive unspecific scans and minimize unnecessary AI credit use; return full changed files with exact paths.

## Windows verification from source root

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

This only works if the local file is a real SHA256-matching Gradle distribution and Android dependencies are cached. Inspect `verification\windows-step39\STEP39_ANDROID_RESULTS.json` and task logs; share failures for targeted remediation.
