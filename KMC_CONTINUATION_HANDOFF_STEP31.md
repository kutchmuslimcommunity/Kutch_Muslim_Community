# Kutch Muslim Community 2.0 — Continuation Handoff Through Step 31

**Date:** 13 November 2026
**Latest source archive:** `KMC_Step31_COMPLETE_NATIVE_SOURCE_20261113.zip`
**Latest detailed milestone report:** `STEP31_BILINGUAL_TEXT_STATUS.md`
**Prior full development records:** `KMC_CONTINUATION_HANDOFF_STEP30.md` and all previous handoffs Steps 9–29 remain in the project archive.

## Critical product context

Android-native Kotlin/Jetpack Compose package `com.kutchmuslim.enterprise`, Firebase `kutchmuslimcommunity-12f45` (region `asia-south1`). Flutter is only a functional/design reference and NOT a finished architecture. User wants secure, fast, scalable community app with UI separate from functions and completely bilingual English/Gujarati support. Preserve finalized Home/Login/Registration/Profile design; user explicitly authorized broad local source changes but protect live data and avoid production deployments.

Census-first Registration creates records for members who may never open the app. Members who activate first verify their registered mobile by SMS OTP once; future Member ID/password logins require no repeated OTP. Mobile-number initial password convention remains requested, but account access is blocked before OTP activation and requires security review. Specialized profiles are optional. Home Feature grid includes Job, Matrimony, Emergency (Blood/Ambulance), Assistance (Doctors/Lawyers/Legal), Family Tree, Publish (Death/Job/Event), Masjid/Madresa/Trust, Members, Loan, Donations; Loan/Donations deferred.

## Prior development summary

Steps 1–23: staged authentication/census, first-login OTP, Firebase security and consent policies, member and public directories, polls, updates/publications, profile save, privacy and release verification infrastructure. Steps 24–30: separate UI components for Jobs, Polls, Updates, Members, Help, Feedback, Publish, Religious, Family Tree, Login, Recovery, Registration; blue theme and Home feature grid preserved. Most services are disabled outside staged environments; do not assume production deployment or runtime correctness.

## Step 31: new approved bilingual data requirement

User approved: "write once → detect English/Gujarati automatically → suggest opposite-language text → edit/correct it → save both languages → show selected-language representation in view mode", regardless of current app language; exclude identifiers/OTP/password/phone and treat names as transliteration instead of dictionary translation. Implementation:

- Generic data contract/script detector and display fallback under `core/common/.../bilingual/BilingualText.kt`.
- Kotlin translation/repository boundary and previewable UI under `app/.../features/bilingual/`.
- Eight Registration personal and family name fields connected to debounced, manually editable two-script suggestions.
- Private census intake validation/storage and preservation through account activation; Home greeting localized from saved data.
- Cloud Functions `suggestCommunityBilingualTextV2`, staged/AppCheck/rate limited, Google Cloud Translation service fallback, no production rollout.
- New tests and source contract checks.

**Do not claim application-wide migration complete**: remaining specialized/profile/publish/jobs etc. text fields are next steps. Full implementation detail in `STEP31_BILINGUAL_TEXT_STATUS.md`.

## Step 31 performed checks

236 backend tests passed; 7 new static integration contracts; 10 existing Registration UI tests; 18 standalone Kotlin assertions; JS syntax pass; 27/27 callable names; 6+8 UI boundaries pass; release checker still six blockers. Actual Android compilation, Firebase Emulator and physical devices NOT verified. No live Firebase data/functions/rules or Google Cloud billing settings were modified.

## Hard release blockers

(1) Full Android Gradle build and release bundle unverified. (2) Missing isolated Firebase staging project. (3) Firebase rules/AppCheck real integration unverified. (4) Password recovery backend intentionally disabled. (5) Phone OTP activation on physical phone unverified. (6) R8 release optimization disabled. (7) Full functionality/UI and privacy review for all modules incomplete. No actual Google Play submission.

## Immediate next task

**Step 32: Main/Specialized Profile bilingual fields and UI isolation.** Audit actual existing Profile save contracts; reuse `BilingualText` and backend conversion service without copying Firebase into UI files. Correctly merge bilingual variants via server-side allowlists and partial writes; leave original canonical strings intact. Extend to additional eligible forms one at a time, with tests. Prepare an updated complete source ZIP, changed-source copy-paste markdown and new handoff. Do not blindly backfill historical records or touch live Firebase.

## Development environment

Windows project root: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. User wants short instructions, complete file contents with exact paths, minimal tool credits, and proactive chat-length warnings. The existing `tools/verify_step23_windows.ps1` can use a local Gradle ZIP; full testing also needs JDK 21, Android SDK 37, Firebase CLI and dedicated staging.
