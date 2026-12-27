# Kutch Muslim Community 2.0 — Continuation Handoff, Steps 1–38

**As of 13 November 2026. Current provided-source snapshot is Step 38.**

## Baseline and standing constraints

The exact starting point was `KMC_Step37_COMPLETE_NATIVE_SOURCE_20261113.zip` from this conversation. This ZIP contains the complete native Android Kotlin + Compose implementation, backend functions, staging rules and historic reports. The original Flutter app is a visual/feature **reference**, not a reliable working implementation. Do not overwrite approved Home/Login/Registration/Profile styling. Home not changed by Step 38. All non-Home pages use Back arrow, centered localized title, Home icon. English and Gujarati across the app; no conversion of IDs, mobile numbers, OTP or time. Keep state and Firebase operations separate from visual `*Ui.kt` files. Never modify or deploy live Firebase rules/data/functions without explicit permission.

## Requirements still in force

- Basic community census registration does **not** create a Firebase Auth account. First activation/login uses one SMS OTP for registered mobile ownership; subsequent Member ID + password login does not require repeated OTP. Default password is registered mobile but server activation must guard against abuse. Founder Member ID `10527658` is permanent Master Admin with server-enforced protection.
- Home feature order: Job; Matrimony; Emergency (Blood/Ambulance); Assistance (Doctors/Lawyers/Legal); Family Tree; Publish (Death/Job/Event); Masjid/Madresa/Trust; Members; Loan; Donations. Loan/Donations deferred. Preserve blue theme, statistics bars and nearby Masjid/updates design.
- Target budget and flagship Android devices, offline-first cached reads, fast/controlled realtime refresh and secure scalable backend. Do not claim performance/100M scale without load tests and capacity architecture review.
- Return complete changed source with relative paths, avoid expensive full scans, and provide a full source ZIP/continuation package near chat context exhaustion.

## Historical work

Steps 1–37 include census-first OTP activation and privacy rules, specialized profiles, directories/polls/publication/review workflows, bilingual inputs, UI separation and institution reviewer queue (details in historic files). Read `KMC_CONTINUATION_HANDOFF_STEP37.md` and `STEP37_INSTITUTION_REVIEW_STATUS.md` for earlier history. Historic source-level completion claims are **not** runtime or release evidence.

## Step 38 changes

New member owner-only submission history (`listMyInstitutionChangesV2`), bilingual Compose history/status UI, strict UID-scoped pagination and new staging index. Private contact controls (`getMyInstitutionContactConsentV2`, `setMyInstitutionContactConsentV2`) check authenticated owner UID and active verified account. Only an institution phone exactly matching the account's Firebase-verified mobile may be opted in; revocation and revision guards prevent unauthorized or stale updates. Institution email is now fully omitted from public projections. All new UI, state and network classes are separate. Older reviewer route remains.

Changed files and validation evidence are in `STEP38_CHANGE_MANIFEST.json`, `STEP38_INSTITUTION_HISTORY_STATUS.md`, `verification/step38/`. The full changed file contents are in `KMC_Step38_ALL_CHANGED_FILES_COPY_PASTE_20261113.md` outside the ZIP as well.

## Verified locally

- Backend Node suite **323 passed**; offline security **30 passed**; Step 37/38 UI contracts **15 passed**; Step 36 check **15 passed**; selected other static checks **20 passed**; callable declaration coverage **32/32**. JavaScript syntax check passed.
- **Full Android compilation not reached**: Gradle distribution download blocked by `UnknownHostException: services.gradle.org`. Firebase Emulator/staging integration, real-phone SMS and UI, signed AAB, Play Console policies, privacy review, release performance, load/scalability, operational monitoring remain unverified.
- Source-level coverage ledger: **13 of 18** required screens still have pending scope items. **NOT PRODUCTION READY**.
- No live Firebase data/rules/indexes/functions were deployed or edited. Institution staging gate still excludes `kutchmuslimcommunity-12f45`.

## Next step (Step 39 / release gates)

1. PRIORITY: obtain actual Windows Android build results (JDK 21 + Gradle 9.6 + Android SDK) and fix compile errors with full changed Kotlin files.
2. Isolated Firebase staging with controlled dummy accounts: deploy new callable code/indexes only with authorization, test owner status privacy/revocation, App Check, reviewer permissions, verified phone identity and latency in Emulator + device. No production deployments.
3. Finish Main Profile/Specialized Profile UI separation, Trust directory and incomplete required modules/language/UI coverage. Validate entire flows end-to-end on lower-end Android device and emulator.
4. Complete release security/privacy review, CI, signed release AAB, Play policies and staged rollout before any 'production-ready' claim.

## Archive files for this continuation

Start from `KMC_Step38_COMPLETE_NATIVE_SOURCE_20261113.zip`, not a patch or earlier archive. `KMC_Step38_PATCH_20261113.zip` contains Step 38 changed/new files only. The full text of every changed file and its path is in `KMC_Step38_ALL_CHANGED_FILES_COPY_PASTE_20261113.md`. The Step 38 handoff and verification evidence are included in the full source ZIP.
