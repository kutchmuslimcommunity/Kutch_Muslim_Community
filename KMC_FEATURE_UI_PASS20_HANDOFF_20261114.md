# KMC 2.0 — Continuation Handoff after Feature UI Pass 20

**Latest source:** `KMC_FEATURE_UI_PASS20_COMPLETE_SOURCE_20261114.zip` containing all previous Steps and Passes through Pass 19, plus Pass 20 updates. Do not revert to older ZIPs or patch onto another snapshot.

## Pass 20 targeted scope

Feedback page localizes status/categories, safely presents validated bilingual reply text, improves loaded-count/empty/error UI and prevents in-memory draft reuse on UID switch. Backend `ownerTicket` now includes validated bilingual metadata only and removes private admin fields. Five new source checks, two new backend privacy checks, plus Kotlin model smoke tests. See `FEATURE_UI_COMPLETION_PASS20_STATUS.md` and `FEATURE_UI_COMPLETION_PASS20_MANIFEST.json`.

## Verified totals

452 backend tests, 31 offline security tests, 162 source contracts; 6 pure Kotlin smoke checks. Android Gradle bootstrap still fails before Kotlin compilation, so no complete Android build, emulator QA or Play Store readiness can be asserted. No production Firebase deployment or data change.

## Critical continuation priorities

1. Resolve Android Gradle 9.6 bootstrap using verified local Windows distribution and run app debug/unit/release builds; fix every reported Kotlin/Compose failure.
2. Run Firebase Emulator/staging tests, especially Feedback privacy, Admin OTP, Career/Matrimonial media and contact revocation, institution workflows, Registration/activation and real OTP recovery.
3. Finish recovery's real password update safely, with staging Firebase Auth account-link verification. Never simply remove its server safety gate.
4. Finish Safety opt-in GPS/geofencing/foreground service and clear SOS delivery, permissions and battery/device testing without implying emergency dispatch.
5. Resolve all remaining bilingual/form completion items, real-world features and accessibility; run device QA with small/large Android screens. Preserve approved Home/Login/Registration/Profile appearance and separate `*Ui` from Firebase/repository logic.
6. Loan and Donations remain deferred until active core workflows are validated. Never change live Firestore rules/functions or existing user data without explicit authorized deployment.

## Developer usage preferences

Use native Kotlin + Compose, offline-first selective refresh and high contrast. Give complete changed-file content with exact project-relative paths, contained in `KMC_FEATURE_UI_PASS20_CHANGED_FILES_COPY_PASTE_20261114.md`. Work incrementally, avoid repeated full scans and unnecessary AI credits. Do not claim production readiness without Android, staging and device testing.
