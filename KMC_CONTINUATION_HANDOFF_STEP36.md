# KMC Enterprise 2.0 — Full continuation through Step 36

**CURRENT WORKING ARCHIVE:** `KMC_Step36_COMPLETE_NATIVE_SOURCE_20261113.zip`.

## Mission and user instructions

Develop a Kotlin/Jetpack Compose Android community app referencing the incomplete Flutter app only for UI and feature requirements. Preserve finalized Home/Login/Registration/Profile appearances and user workflows. Target a scalable, offline-first, secure implementation with end-to-end Firebase and Google Play release verification. Keep **every visual screen in separate UI code** and English↔Gujarati user data entry/view for every applicable field. One typed version and editable converted counterpart, stored together with the original preserved. Do not create fake translations, publicize sensitive member information or replace actual testing with static claims.

Registration is census-first, with records contributing to approved community statistics even when a member never activates app login. First login uses mobile OTP; subsequent member ID/password login uses the mobile number initial password unless voluntarily changed. Protected admin workflows, consent/location controls, family tree, jobs, matrimonial, publication, religious institutions and directories must eventually work. Loan/Donation are deferred and Trust/Lawyers/Legal do not yet have complete separate backends.

Project path on user's Windows PC: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. Native package `com.kutchmuslim.enterprise`. Production Firebase project `kutchmuslimcommunity-12f45`; staging data/claims are not provisioned here. Do not deploy test code or rules to the production project or delete live data.

## Step 36 (current)

See `STEP36_RELIGIOUS_BILINGUAL_SECURITY_STATUS.md` for what was changed, test results, known limitations and next steps. **301 backend tests passed**, 15 Step36 architecture checks passed, 29/29 locally referenced Firebase callables matched exports, and standalone Kotlin bilingual field code compiled. Full Android build still blocked before Kotlin compile by an unreachable Gradle download. Firebase Emulator, device OTP and Play submission remain unverified. **Not production-ready.**

## Cumulative context

This complete archive contains every available prior milestone `KMC_CONTINUATION_HANDOFF_STEP9.md` through `STEP35.md`, source, baseline Firebase tests and Android/UI verification scripts. Do not assume that a source-level test establishes runtime readiness or that a backend exported in index.js is deployed. Continue from Step 37 and avoid needlessly re-implementing existing native screens.

---

## Prior implementation history and requirements from Step 35

# KMC 2.0 — Continuation Handoff Through Step 35

**Primary source of truth:** `KMC_Step35_COMPLETE_NATIVE_SOURCE_20261113.zip` (generated with this document). Read `STEP35_BILINGUAL_FORMS_STATUS.md`, `STEP34_UI_BILINGUAL_COVERAGE.md`, `tools/ui_bilingual_coverage.json` and the earlier `KMC_CONTINUATION_HANDOFF_STEP34.md` before editing.

# Kutch Muslim Community 2.0 — Step 35 bilingual form integration

Date: 13 November 2026
Baseline: Complete Step 34 Kotlin/Firebase source. No live Firebase deployment.

## Implemented in source

1. Shared `BilingualEntryUi.kt`: reusable Compose-only English/Gujarati input and editable counterpart, using established blue app controls. Network translation and Firebase stay outside presentation files.
2. Feedback: description conversion state in `KmcFeedbackScreen`, optional validated `bilingualFields.message` in the private feedback callable, ticket-history display based on the selected app language, original-text fallback. Existing reviewer replies are *not* automatically bilingual.
3. Emergency Ambulance booking: the screen coordinator owns original and suggested inputs, cancellation/debounce and request identity; the visual dialog only renders input. Patient name, pickup, drop and notes may carry private validated bilingual pairs; mobile, timestamps, request IDs and service IDs remain unchanged. Server rejects forged or mismatched language metadata and still applies existing authentication, rate limit and idempotency protections.
4. Polls: optional reviewed question/option text metadata is accepted by authorized poll creation, validated by backend policy, projected only with correct original values and displayed in either language. Voting, tally keys and original option identifiers remain *unchanged*. The administrator poll authoring screen still needs bilingual editors.
5. Bilingual model reads allow the contract's 2,000-character upper bound for private descriptions/poll questions. Legacy records retain fallback display.

## Verified in THIS environment

- `npm --prefix functions test`: **274 passed, 0 failed**.
- `npm --prefix functions run check`: JavaScript syntax passed.
- `python tools/verify_step35_bilingual_forms.py`: 15/15 fast structural checks passed.
- `python tools/verify_ui_separation.py`: six primary UI groups and eight additional presentation boundaries passed.
- Existing Step 34 UI regression: 23/23 passed.
- `kotlinc` pure domain smoke (BilingualText, Feedback, Help, Polls): passed.
- `kotlinc` Kotlin repository smoke using isolated compile-only Firebase stubs: passed; these stubs are **not** production dependencies or a Firebase runtime test.
- Local callable-name check: 27/27 Kotlin names matched local backend exports (does not test deployment).
- Static Firestore scanner: zero known blockers, seven manual review items.
- `check_release_readiness.js`: **FAILED as intended**, seven release blockers remain.

## Explicitly NOT verified

- Full Android/Compose compilation, APK or release AAB (Gradle distribution/Android SDK unavailable here).
- Firebase staging deployment, Emulator Rules tests, real translation service or account integration.
- Real phone SMS/OTP flow, device UI and release performance, Google Play validation.

## Important unresolved work

- **Religious Masjid/Madresa editing**: still a direct client Firestore writer. Migrate to a server-authorized, audited update path and only then introduce validated bilingual edit metadata; do not weaken rules to make it work. Trust backend remains missing.
- Feedback ticket *replies*, Poll administrator editor, Family Tree relative editor, Profile legacy fields and other features still require bilingual coverage.
- Main Profile and Specialized Profiles need further UI/Firebase separation.
- User-defined default initial password = mobile number, first ownership-verified OTP activation, and future ID/password login remain the product workflow. This step did not change authentication.
- 20 tracked screen groups, 18 required, **13 required groups still incomplete at source level**. See `tools/ui_bilingual_coverage.json` and `tools/check_ui_bilingual_coverage.py`.

## Safety

All new or expanded callables continue to be staging gated, and no production Firebase rules, data or functions were modified. The application is NOT production ready.

## Suggested Step 36

Secure Masjid/Madresa editor via authenticated Cloud Functions with authorized approval/edit rights and verified Firestore Rules, then attach reviewed bilingual metadata to institution fields. Continue UI extraction for remaining Profile/Specialized/Profile screens and obtain real Android/Emulator build results.

## Project history through Step 34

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
