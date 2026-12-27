# KMC 2.0 — continuation through Feature Completion Pass 2

**Date:** 14 November 2026. Use this Pass 2 COMPLETE ZIP as the baseline for the next turn. It includes all earlier steps through Step 40 and the Feature Completion Pass 1 archive content.

## Product rules

- Native Kotlin + Jetpack Compose, offline-first, backed by Firebase. Approved Home/Login/Registration/Profile design unchanged. English/Gujarati, separated visual `*Ui.kt` vs controllers/repositories.
- Basic census registration does **not** create an Auth account; first activation uses registered mobile SMS OTP; later login Member ID/password. Founder ID `10527658` is permanent Master Admin and cannot be demoted/removed/suspended.
- Preserve data and never deploy tests, indexes or staging changes to live project `kutchmuslimcommunity-12f45`. Only use isolated, authorized staging. Loan and Donations deferred. Exact paths and entire replacement file content available in the companion Markdown and patch ZIP.

## Latest completed slice

**Read-only scoped Admin Desk foundation**. Native Compose view added under Settings gated by refreshed `communityAdminDeskV2` token flag, with independent Firebase repository and controller; secure callable `listMyScopedAdminsV2` checks active server assignment plus Admin Auth claim and verified membership on each request. Founder identity and geographic role hierarchy are enforced in pure policy helpers. Staging rules explicitly deny direct client reads/writes, four indexes added. No appointment mutation functionality yet.

## Verification

- Node backend **353/353**; offline staging security **30/30**; existing source/toolchain contracts **22/22**; new admin contracts **4/4**. UI separation passed; callable audit **33/33** source matches; backend syntax passed; direct Firestore audit 0 blocker/7 review.
- Android `:app:assembleDebug` **did not compile** because Gradle 9.6.0 distribution cannot resolve `services.gradle.org` in this environment. Firebase Emulators, real phone OTP, actual Android UI, signed AAB and Play release are unverified.
- No live Firebase deployment, rules change, data mutation or claim provisioning. All new admin behavior is unavailable outside exact isolated staging configuration.

## Remaining work and release blockers

Prior checklist in `FEATURE_COMPLETION_PASS2_STATUS.md`. Main unfinished areas Admin write workflows, Safety/SOS, secure Password Recovery, specialized profile mapping, localized fields, real Home/data integration, and end-to-end review/consent. The app is **NOT production ready**.

## Next action

1. Finish transactional, audit-logged Admin role proposal and second-approver flow with independent authorization, exact scope, replay protection, founder non-mutation, and cancellation/revocation workflow.
2. On Windows project root, run `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline` (ensure ZIP file is present). Fix compile errors based on real logs.
3. Configure isolated staging only, provision verified admin identities and deployed indexes, exercise emulator/real device, then continue remaining features.

## New files or changes

See `FEATURE_COMPLETION_PASS2_MANIFEST.json` and the companion `KMC_FEATURE_COMPLETION_PASS2_CHANGED_FILES_COPY_PASTE_20261114.md` for exact content. Preserve previous work; do not replace later progress with earlier ZIPs.
