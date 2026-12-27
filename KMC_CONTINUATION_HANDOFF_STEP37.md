# Kutch Muslim Community 2.0 — Continuation Handoff, Steps 1–37

**As of 13 November 2026. Current source snapshot is Step 37.**

## User's non-negotiable product goals

Develop a native Android application in Kotlin + Jetpack Compose from the original Flutter prototype and uploaded Word working formula. The Flutter code is an incomplete *reference only*, not an automatically reliable implementation. Aim for high-performance offline-first, privacy-respecting software designed to scale toward 100 million users with appropriate backend infrastructure. Keep approved Home/Login/Registration/Profile appearance. English and Gujarati throughout the application with write-once bidirectional transliteration/translation, editable second-language suggestions, two-language Firebase storage where applicable, display by selected language, original text preserved, no conversion of phone/IDs/OTP/time.

**Architecture rule:** Each screen's visual `*Ui.kt` must remain separate from screen state/controller, repositories, domain rules, and Firebase operations. Reuse shared theme (blue, light backgrounds), standard non-Home AppBar (Back arrow, centered localized title, Home icon). Return complete changed files with exact project-relative path whenever modifying source. Prefer incremental, targeted tests, avoid unnecessary AI credit use. Provide project ZIP and a comprehensive handoff when context is long.

## Registration and authentication

Basic Registration collects census/statistics details for members who might never use the app. Do not create a Firebase Auth account during initial census submission. Account activation on first actual login requires one SMS OTP to verify ownership of the registered phone. Initial password convention remains registered 10-digit mobile number; later ordinary sign-ins use Member ID + unchanged/changed password without repeated OTP. Password and mobile changes are optional but sensitive changes and recovery require OTP/ownership verification. Members' canonical eight-digit Member IDs and family relationships are preserved. Specialized Profiles are optional for active app users. Never bypass backend account-activation gate even though default password is predictable. Founder ID 10527658 protected; administrator hierarchy and claims are server authorized.

## Home Feature Cards (approved order)

Job; Matrimony; Emergency (Blood, Ambulance); Assistance (Doctors, Lawyers, Legal); Family Tree; Publish (Death, Job, Event); Masjid/Madresa/Trust; Members; Loan; Donations. Loan and Donations are deferred. Trust backend and independent Lawyers/Legal implementation are incomplete. Preserve approved Home screenshot design, colored progress statistics, nearby Masjid and Latest Updates.

## Work history

- Steps 1–9: baseline architecture/security work, registration verification policy, census-first registration, first OTP activation, staging rules and tests.
- Steps 10–17: consent-aware directories, Family Tree sharing/leadership, Profile preferences and save, private specialized media, Polls backend, and source/security tests.
- Steps 18–23: Gradle/JDK configuration fixes, source-level Firebase contract audits, Help/Jobs/Publish secure directories and submission/review flows, permission tests, retry-safe activation.
- Steps 24–30: extracted visual UI for Jobs, Polls, Updates, Members, Help, Feedback, Publish, Family Tree, Masjid/Madresa, Login, Recovery, Registration. Continued separation still needed for Main/Specialized Profile and more.
- Steps 31–36: bilingual input and display system for Registration, Profile, Specialized, Publish, Jobs, Family Tree, Home, directories, Feedback, Ambulance requests, Polls and Masjid/Madresa. Step 36 added server-authorized institution submissions/review callable and paginated directory.
- **Step 37:** Reviewer-only server-filtered institution queue (`listPendingInstitutionChangesV2`), separate bilingual reviewer UI/controller/repository, reviewer action linked from Masjid/Madresa directory, indexed scoped queries, private contact redaction, English/Gujarati Compose previews and tests. See `STEP37_INSTITUTION_REVIEW_STATUS.md` for exact details.

Each earlier detailed report and handoff is preserved inside the full source ZIP. Do not take historic claims of 'implemented' as verified on an Android device.

## Latest verification status

- **309** Node backend automated tests passed.
- **30** staging offline security tests passed.
- **9** Step 37 UI/security architecture contract checks passed.
- **30/30** Kotlin Firebase callable names found in local Node exports (not deployment verification).
- Syntax checks passed; existing six + eight UI static checks passed.
- **Android build did not compile**: Gradle distribution fetch failed. Android SDK/Firebase CLI unavailable in this environment.
- Firebase Emulator tests, real phone OTP tests, real device performance, signed AAB, Play Console policies and Google Play release **not verified**.
- App **NOT PRODUCTION READY**. All new institution functions are staging-disabled for production; no production Firebase deployment, data mutation or rules replacement performed.

## Next work (Step 38)

1. Safely implement **owner-only institution submission history/status** and contact-consent workflow with separate UI, state and Firebase repository; tests for unauthorized access, pagination and privacy.
2. Continue **Main Profile and Specialized Profiles UI separation** and bilingual field coverage across remaining screens. Keep finalized UI and existing business rules.
3. Set up real build/staging environment and fix Android compiler errors. Do not claim successful release build from standalone Kotlin compiles.
4. Audit staging security before authorized deployment, run Firebase Emulator tests and physical Android device tests; complete mandatory release gates.

## Archive and continuation

Use `KMC_Step37_COMPLETE_NATIVE_SOURCE_20261113.zip` as baseline in a new chat (not an older patch). `KMC_Step37_INSTITUTION_REVIEW_PATCH_20261113.zip` contains changed/new files only. `KMC_Step37_ALL_CHANGED_FILES_COPY_PASTE_20261113.md` contains full changed text files with exact paths. This document and all prior stage handoffs are packaged with the source.
