# Kutch Muslim Community 2.0 — Step 37 Review Integration

Date: 13 November 2026. Baseline: Step 36 complete source.

## Development completed in source

- Added reviewer-only `listPendingInstitutionChangesV2` callable, requiring active UID, verified account, Firebase custom claim `communityInstitutionReviewer`, active server-side scope and App Check.
- List filters pending Masjid/Madresa submissions by category and geographic reviewer scope using indexed Firestore queries, with a maximum page request of 20 and a maximum backend page scan of 40.
- The reviewer queue never includes author UID, phone number or email. Client receives public metadata and masked-contact indicators only.
- Self-review is excluded from the queue and independently rejected by the existing transaction-backed approval callable.
- Added a bounded, bilingual Compose reviewer screen with approval/rejection confirmation, four allowlisted rejection reasons, source details and proposed prayer schedules.
- UI (`InstitutionReviewUi.kt`), state (`KmcInstitutionReviewScreen.kt`), and Firebase operations (`InstitutionReviewRepository.kt`) are independent files. Added both English and Gujarati previews.
- Reviewer entry appears within the existing Masjid/Madresa directory only when the current Firebase token includes the reviewer claim; the backend checks authoritative permissions regardless of UI visibility.
- Added three Firestore composite indexes for pending queue query variants, integrated verification into Windows script and updated UI/bilingual coverage ledger.
- The existing religious editor, Home UI, account activation and live Firebase setup were not modified.

## Verification executed

- Backend Node automated tests: **309 passed** (Step 36 baseline 301; 8 new reviewer queue cases).
- Offline security checks: **30 passed**.
- Step 37 UI/source contract checks: **9 passed**.
- Firebase callable-name audit: **30/30 matched locally**; not a deployment verification.
- JS syntax: **passed**.
- Existing UI architecture static checks: **6 base groups + 8 presentation boundaries passed**.
- Full Android build attempted with `./gradlew :app:assembleDebug --offline`; Gradle distribution unavailable and bootstrap could not reach services.gradle.org; Kotlin/Compose compilation **not reached**.
- **Not performed:** Firebase Emulator or staging deployment; phone OTP verification; real-device UI test; release AAB; Google Play checks.

## Release restrictions and limitations

- This code is staging-only. The underlying `institutionStagingAllowed` gate prevents activation in the existing production Firebase project `kutchmuslimcommunity-12f45`, even if the feature toggle is set.
- No Firebase functions, indexes, rules or data were deployed or changed in production.
- Reviewer custom claim and server scope need to be provisioned safely in a distinct staging environment before any access can succeed.
- The contact number and email are hidden from the reviewer queue; full confidential contact verification requires a separate authorized workflow. Reviewer confirmation does not by itself validate identity, title or Waqf details.
- The existing review transaction still rechecks ownership, reviewer scope and institution revision before publishing.
- The Trust directory is still not implemented. No claim is made that all screens meet bilingual/architecture coverage. Password Recovery, Main/Specialized Profile extraction, Safety, Admin and Settings remain unfinished.
- Firestore indexes must be deployed and real permissions/emulator tests passed before integration QA. This step has no production approval.

## Step 38 recommendation

1. Add owner-only institution request history (submitted/pending/approved/rejected), with private status and rejection reason accessible only to the submitter, plus secure contact-consent update workflow.
2. Continue extracting Main Profile and Specialized Profile views from Firebase/state logic with English/Gujarati entry and display coverage.
3. Run the entire Android debug/release build on Windows JDK 21 + local Gradle 9.6 + Android SDK 37, followed by Firebase Emulator and test-device tests.

### Windows commands

```
node --test tools/step37_institution_review_contract.test.cjs
npm --prefix functions test
npm --prefix security/staging/tests run test:offline
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

All changed files are available in the patch ZIP and full copy-paste Markdown.
