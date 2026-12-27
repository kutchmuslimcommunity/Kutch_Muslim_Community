# Kutch Muslim Community 2.0 — Step 36 Masjid/Madresa Security + Bilingual Editor

Date: 13 November 2026  
Baseline: Step 35 complete native source. **No live Firebase deployment or data mutation.**

## Source changes completed

1. Added editable English/Gujarati text pairs in the Masjid/Madresa editor for institution name, village, area, Imam, Mutawalli, Maulana, courses, institution type and facilities as appropriate. The typed original always remains authoritative; suggested text is editable and failures fall back to the original.
2. Preserved Taluka as a fixed catalogue identifier; phone numbers, coordinates, email, website, student counts, capacity, Waqf numbers and Azan/Jamat times are not translated.
3. Replaced direct client Firestore Masjid/Madresa writes with `submitInstitutionChangeV2`. Approved institution records cannot be mutated directly by Android. Submissions are **Pending**, not automatically public.
4. Added `reviewInstitutionChangeV2`: active reviewer with an independent `communityInstitutionReviewer` Firebase custom claim and `enterpriseInstitutionReviewerScopesV2` server record, scoped by district/Taluka/village, cannot approve own submissions. The review transaction verifies revision/authorization again, approves or rejects, and writes a private review audit. The administrator review UI is **not yet connected**.
5. Added `listCommunityInstitutionsV2`: authorized active members see bounded, paginated approved institution projections only. Unconsented phone numbers and server identity/role fields are not included. Old records without explicit public status are excluded pending review/backfill.
6. The Android religious directory now uses that server callable and incremental Load more with a seven-day page cache and explicit Refresh invalidation. Local name and area search and filters apply **only to loaded pages**, not the whole database.
7. Kept the UI in `ReligiousUi.kt` and `InstitutionTimePickerUi.kt`, with the controller in `KmcReligiousScreen.kt`, field rules in `InstitutionBilingualFields.kt`, and Firebase read repository in `ReligiousData.kt`.
8. Added deny-all rules for institution and moderation records under `security/staging/firestore.rules`; never deploy this staging file over your existing production rules.
9. Preserved mosque prayer keys (Fajr/Zuhr/Asr/Maghrib/Isha/Juma, separate Azan and Jamat), partial-update behavior, location details and Maps direction action. A blank masked private contact during edit must not erase the stored contact.

## Source / offline verification executed

- 301 backend Node tests passed, including 27 new institutional policy/callable tests. The new callable-handler tests use a fake Firestore; they are **not Firebase Emulator integration tests**.
- JavaScript syntax check passed.
- Step 36 source security/architecture contract: 15/15 checks passed.
- UI architecture scanner: six primary groups plus eight presentation boundaries passed.
- Kotlin bilingual domain classes compiled standalone. The **full Android/Compose project did not compile**.
- All 29 Kotlin callable names have a matching local backend export; this does not confirm deployed callables.
- Release gate remains blocked (7 blockers, including incomplete UI/translation coverage, absent staging/build/device evidence, disabled recovery and release optimization).
- Gradle wrapper attempt failed *before Kotlin compilation* with DNS error resolving `services.gradle.org`; exact failure logged under `verification/step36/android_compile_attempt.log`.

## Safety and release gates

- All new functions require App Check and a separate explicitly enabled Firebase staging project. The production project `kutchmuslimcommunity-12f45` is explicitly excluded by the feature gate.
- No staging or production Firebase deployment, real user edits, data migrations, rules replacement, Play release, physical phone tests, or real SMS calls occurred.
- Separate Trust functionality remains missing; do not market it as implemented.
- Institution approval needs an authorized reviewer UI and verified staging claims/scope provisioning.
- Unconsented phone details are not exposed through the directory. Consent verification and data retention for institution contact details require further review before production.
- Existing legacy institutions may lack an explicit Approved status and will not be listed until a controlled audit/backfill authorizes them.
- Client-side Taluka/Village/search filtering currently operates over downloaded pages. Server-side indexed filter queries and aggregate counts are needed at community scale.
- Main Profile/Specialized Profiles, Family Tree editors, Feedback replies, Polls author UI, Settings, Admin and Safety still need additional UI separation and/or bilingual integration.
- Mandatory: full Android build, Firebase Emulator rules tests, staging callable integration, OTP activation on physical Android devices, release AAB signing, and Google Play policies.

## Step 37 suggested focus

1. Create the approved reviewer UI for pending Masjid/Madresa changes, with role-scoped queues and audit visibility; test end-to-end against a real Firebase Emulator/staging project.
2. Complete owner change request status/history and privacy consent flow for institution contact details.
3. Continue separating Main Profile/Specialized Profile visual code from validation and Firebase services.
4. Run actual Android compilation on Windows JDK 21 + Android SDK 37 with locally available verified Gradle 9.6.0 ZIP, and fix any compiler errors before further release claims.

## Copy/paste + continuation

Use the archive `KMC_Step36_COMPLETE_NATIVE_SOURCE_20261113.zip` and `KMC_CONTINUATION_HANDOFF_STEP36.md` for a new chat. The full source archive also preserves the prior numbered milestone handoffs and test scripts.
