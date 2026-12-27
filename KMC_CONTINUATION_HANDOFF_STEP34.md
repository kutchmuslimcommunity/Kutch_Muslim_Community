# Kutch Muslim Community 2.0 — Continuation handoff through Step 34

**Date:** 13 November 2026  
**Last complete snapshot:** `KMC_Step34_COMPLETE_NATIVE_SOURCE_20261113.zip`

## Mission and confirmed requirements

Build a production-grade Android Kotlin + Jetpack Compose/Firebase app with the original Flutter project as *functional and UI reference only*. Target long-term scale up to 100M members with efficient, secure backend design. Complete English/Gujarati localization and one-entry/two-language editable data; maintain one canonical member identity and privacy, consent and administrative controls. Preserve finalized Home, Login, Registration and Profile visual designs. Every eligible page must use a **separate visual UI file** from business rules, validation, Firebase/network data access and device permission management.

Basic registration is census-first; non-active members contribute to approved community statistics without signing in. On first app activation require ownership-verifying SMS OTP; initial password remains registered mobile number at user request (predictable-secret security risk must be mitigated). Later Member ID+password login needs no repeat OTP. Members can optionally change mobile/password via verified recovery. Loans and Donations deferred. Feature grid includes Jobs, Matrimony, Emergency, Assistance, Family Tree, Publish, Masjid/Madresa/Trust, Members, Loan and Donations. Do not claim deferred Trust or Lawyers/Legal independent backends are complete.

## Work before Step 34 (Steps 1–33)

Prior handoffs `KMC_CONTINUATION_HANDOFF_STEP9.md` through `KMC_CONTINUATION_HANDOFF_STEP33.md` remain in the full ZIP, along with source and tests. Source progress includes census/OTP activation foundations, member ID claims, staging security rules, privacy-controlled directories, family search, Profile save, private specialized media, publication approval, Polls, unit/contract tests, toolchain checks, separated UIs for a number of features, and bilingual input infrastructure across Registration, Profile and Publish. Importantly, most backend features remain disabled in production/staging-only and unverified end-to-end.

## Step 34 — actual changes

- Introduced `features/shared/LocalizedPublicFields.kt` using the existing `BilingualText.fromDocument` contract; fallback to original if no valid reviewed paired data; two-language search, preserving numeric fields.
- Localized Home Latest Updates text, category labels and dialog; preserved its finalized appearance and raw legacy fallback.
- Localized All Updates, Leadership, Help/Emergency directories, Religious directory/details, nearby Masjid name and Publication Review. Search accepts English or Gujarati for local member and institution results.
- Extracted `NearbyMasjidUi.kt` from device/location/data coordinator `NearbyMasjid.kt`.
- Added Kotlin tests and source UI-contract checks; a page-by-page `tools/ui_bilingual_coverage.json` ledger and fail-closed `UI-001` release readiness gate.
- Added full `STEP34_UI_BILINGUAL_COVERAGE.md` audit. All original 520 Step 33 ZIP members are retained by path unless explicitly modified; no Firebase backend source was changed this step.

## Step 34 test evidence

- `functions/npm test`: 264 passed.
- `tools/verify_step34_kotlin.py`: 17 Kotlin model checks passed.
- `tools/verify_step34_bilingual_ui.py`: 23 UI/display source checks passed.
- `tools/verify_ui_separation.py`: 6 prior groups + 8 presentation boundaries passed.
- Callable matching: 27/27; client Firestore static audit: 0 blockers / 7 review calls.
- Gradle Android build: not performed successfully; DNS failure when fetching Gradle 9.6 (`services.gradle.org`). No Firebase Emulator or physical-device test.
- Seven release blockers, including UI-001, are still active.

## Next milestone — Step 35

1. Migrate *write* flows that are still monolingual (Feedback text, Poll questions/options, institution add/edit, ambulance requests) using the existing reusable bilingual input and server allowlists; do not add client-only fake translations.
2. Finish extraction for Main Profile and Specialized Profiles and the Home Scaffold. Keep every visual element in a dedicated UI file, with ViewModels/controllers and repositories separate.
3. Add robust tests for drafts, offline retry, language-switch state preservation, sensitive field exclusions, and role-based saves.
4. Obtain actual Android compile, Firebase Emulator tests and physical-device OTP verification in a properly configured SDK/CLI environment.
5. Do not deploy unverified staging services or production Firebase rules, and never claim release-ready without a signed AAB and real tests.

## Chat continuity

The full project ZIP includes the prior handoffs and complete source. If moving to a fresh chat, attach the complete Step 34 ZIP and point the new assistant to this handoff. No need to re-upload the old Flutter ZIP if the goal remains implementation on this source.
