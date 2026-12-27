# Kutch Muslim Community 2.0 — Continue from Step 34

**Date:** 13 November 2026. **Authoritative source:** `KMC_Step33_COMPLETE_NATIVE_SOURCE_20261113.zip` (cumulative); preserve every prior file and use it as the next baseline.

## Product, vision and developer contract
Native Kotlin + Jetpack Compose, Android first, `com.kutchmuslim.enterprise`, Firebase `kutchmuslimcommunity-12f45`, functions region `asia-south1`. Original Flutter is a UI/function reference, *not* a release-ready implementation. Target robust, private, bilingual, offline-capable product designed for eventual 100M users without making unsupported current-scale claims. Preserve finalized Login, Registration, Home and Profile UI and brand theme; use a separate `*Ui.kt` file whenever possible, leaving controller/repository/permission logic outside UI. User prefers exact full replacement code with every modified path, no repeated ZIP requests, concise instructions, and milestone handoffs.

## Finalized product rules
- Census-first basic Registration records community member demographics without requiring that member to activate a Firebase account. Approved members count in community statistics without app login.
- Registered members first activate ownership with one-time SMS OTP on their registered mobile number; subsequent logins use Member ID + password (initially the mobile-number convention; optional password/mobile changes with verification). Must protect against predictable credentials and unauthorized access.
- Member ID eight digits; one UID identity; permissions server-controlled; specialized Career/Matrimonial/Medical/Legal/Official Position Profiles optional and private where appropriate.
- English/Gujarati entire app. New permanent data feature: type original once in either language; show optional editable other-language suggestion; persist both; selected app language controls view with original fallback. Transliterate names/places; translate prose. Do not convert passwords, OTPs, Member IDs, phones, URLs or protected roles. Do not overwrite existing records when backfilling.
- Ten Home Feature cards: Job; Matrimony; Emergency (Blood/Ambulance); Assistance (Doctors/Lawyers/Legal); Family Tree; Publish (Death/Job/Event); Masjid/Madresa/Trust; Members; Loan; Donations. Loan & Donations deferred.
- Protect live Firebase data and do not deploy unverified changes. Release gates require actual Android release builds, Firebase staging and Emulator tests, low-end/mid/high device tests, OTP end-to-end, App Check, signing/AAB and Play policies.

## Cumulative work through Step 32
- Steps 1–23: staging-oriented member census, OTP activation, claims, security, directory access and consent, public listings, Family Tree, profiles, statistics, polls, moderated publications and verification tooling.
- Steps 24–30: UI/source separation for Jobs, Polls, Updates, Members, Help, Feedback, Publish, Family Tree, Religious, Login, Recovery and Registration. Full Main/Specialized Profile UI separation still unfinished.
- Steps 31–32: shared `BilingualText`, device/server suggestion service, census name bilingual entry, Home welcome name, Main and Specialized Profile bilingual fields and server validation. Server translation remains staging-gated.
- Previous detailed milestone handoffs, status documents and tests remain in the cumulative ZIP.

## Step 33 changes actually implemented
See `STEP33_BILINGUAL_PUBLICATION_STATUS.md` and `STEP33_CHANGE_MANIFEST.json`. Implemented:
- Editable, reviewed bilingual counterparts for eligible Publish Death/Job/Event fields (`PublicationBilingualInputUi.kt`, `PublicationBilingualFields.kt`, controller wiring).
- Strict server-side publication bilingual validators, same moderation/review flow, sanitized public News/Jobs fields (including Gujarati digit phone redaction), private owner/history edit restoration.
- Jobs public list selected-language rendering without changing pure visual `JobsUi.kt`.
- Family name/surname projection and diagram/card selected-language rendering under existing family consent permissions; no extra member search.
- 264 Node backend tests, 11 static source contract tests, and 9 standalone Kotlin model assertions passed. Node syntax passed. Android build attempted but blocked by Gradle download; Firebase Emulator and physical devices not tested. No live Firebase deployment.

## What is not completed
The application remains NOT production-ready. Server functions are staging-gated and not deployed to a verified Firebase environment. Entire Android compilation, Android Studio Compose previews, release AAB, device SMS, Firebase Emulator Security Rules, real server translation, full module integration, performance, privacy and Google Play audit remain outstanding. Loan and Donation deferred. Trust and separate Lawyer/Legal services not validated. All other remaining free-text screens need bilingual adoption; some Home news field view localization is still pending.

## Next step (Step 34)
1. Prioritize **actual full Android build** in environment with JDK 21, Gradle 9.6, Android SDK 37; resolve compile errors without altering finalized UI.
2. Integrate server-side bilingual data and selected-language display into Home/Updates, remaining relevant directories and data entry forms without duplicating security logic.
3. Stage full Firebase Functions+Security Rules; run permission and publication transaction tests, then physical Android OTP tests.
4. Complete main/specialized UI separation and release acceptance matrix. Provide full code for every changed file and a new complete ZIP/handoff if near conversation limit.

Windows root: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. Existing helper: `powershell -ExecutionPolicy Bypass -File .\tools\verify_step23_windows.ps1 -GradleZip "C:\Gradle\gradle-9.6.0-bin.zip"` (requires actual local SDK/JDK). Step 33 source-level checker: `python .\tools\verify_step33_bilingual.py`; backend tests: `cd functions; npm test; npm run check`.

**Conversation caution:** This conversation is exceptionally long. Starting a new chat with this handoff and the Step 33 ZIP is recommended. No need to repeat earlier user requirements.
