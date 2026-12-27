# KMC 2.0 — Continuation Handoff — Feature Completion Pass 9

**As of:** 14 November 2026. **Current baseline:** `KMC_FEATURE_COMPLETION_PASS9_COMPLETE_SOURCE_20261114.zip` (not older Step 37–40 or Pass 1–8 archives).

## Project constraints

Native Android Kotlin + Jetpack Compose `com.kutchmuslim.enterprise` with Firebase `kutchmuslimcommunity-12f45` as a **LIVE backend resource — do not deploy there from experimental builds**. Source is designed around a separate isolated staging Firebase project. UI approved for Home/Login/Registration/Main Profile; preserve screen style, English/Gujarati, non-Home Back/center title/Home actions. Keep UI isolated from controller/repository/business rules. Use complete copy-paste source with paths for every change; avoid project-wide AI scans and needless code churn.

Registration is census-first: no Auth account until first login activation via SMS OTP. Initial password convention is the 10-digit mobile, but authentication must be gated server-side by verified OTP/account activation. Founder Member ID 10527658 has permanent protected role. Do not change live Firebase or bypass step-up verification. Family Tree retains canonical eight-digit Member ID relationships. Do not start Loan/Donations until core modules are complete.

## Completed in this pass

- Extracted reusable Main Profile text/dropdown visual components and pure main-form save validation, preserving current UI layout.
- Improved client structured Career/Matrimonial validation, plus corresponding server-side validation to reject forged age/height/Fresher values.
- Completed additional Career auto-publication safety: only eligible/complete profiles become published; otherwise private/hidden drafts.
- Added 2 source-only files and 1 new source contract suite; updated existing tests and backend validation.
- Added Kotlin-only rule smoke test with test stubs. This is not app compilation.

## Tests from actual run

**399 backend tests, 30 staging offline security tests, 113 Node source/tool contracts passed**. UI separation static checks (6+8) and bilingual legacy checks (15) passed. Android build still cannot download Gradle wrapper (`UnknownHostException services.gradle.org`), so Kotlin/Compose app module, Firebase Emulator, real phone/device tests and AAB are **not** verified. No production change or deployment. See `FEATURE_COMPLETION_PASS9_STATUS.md` and `verification/pass9`.

## Next work in order

1. **Unblock Android compilation on the Windows PC** with verified local Gradle 9.6 ZIP, SDK/JDK and Android dependencies. Log and fix real compiler errors; do not rely solely on static source tests.
2. Continue **Main/Specialized Profile UI separation** and add backend/Emulator tests for private CV/photos, Fresher/Experienced histories, consent and publication privacy; complete bilingual structured entries.
3. Finish **Password Recovery** staging-only OTP-to-password write securely, with same-account identity and owner verification; do not activate without integration QA.
4. Complete **Admin Desk OTP step-up**, **Safety/SOS continuous GPS and delivery**, then original outstanding Home/Registration/Family Tree/Jobs/Publish/Members/Trust/Emergency/Settings/bilingual checklist with real backend verification.
5. Run isolated Firebase Emulator, staging, low-end + flagship Android device UX/performance, secure release signing/AAB and Play policy checks before calling production ready.

**Archive files:** Full source ZIP, patch ZIP, full copy-paste Markdown, status Markdown, manifest JSON. Earlier Pass 8 work is preserved. App remains NOT PRODUCTION READY.
