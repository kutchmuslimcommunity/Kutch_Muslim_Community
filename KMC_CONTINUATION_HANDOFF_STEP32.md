# Kutch Muslim Community 2.0 — Continuation handoff through Step 32

**Date:** 13 November 2026. **Source archive:** `KMC_Step32_COMPLETE_NATIVE_SOURCE_20261113.zip`.

## Product baseline and preserved decisions
Kotlin + Jetpack Compose native Android, package `com.kutchmuslim.enterprise`, Firebase project `kutchmuslimcommunity-12f45`, region `asia-south1`. Original Flutter project is a UI/feature specification only, not verified production code. User wants a performant, safe, bilingual, offline-first community app designed for future 100M scale. Keep finalized Home, Login, Registration and Profile layouts. Every page's UI should be separately editable from repository/auth/business logic. Full copy-paste source with exact file paths for changes. Preserve live Firebase data.

Basic Registration collects member census/statistics even if users never log in. Member ID is eight digits. First real account activation verifies the registered mobile with one SMS OTP; subsequent Member ID/password logins do not require OTP. Initial password convention is the registered mobile number, with optional verified password change; do not allow unverified first access. Specialized Profiles optional.

Home feature grid: Job, Matrimony, Emergency (Blood/Ambulance), Assistance (Doctors/Lawyers/Legal), Family Tree, Publish (Death/Job/Event), Masjid/Madresa/Trust, Members, Loan, Donations. Loan and Donations deferred.

## Cumulative work
Steps 1–23: staging-oriented census, OTP activation, backend security, public directories, member consent, profiles, polls, publications, statistics and automated tooling. Steps 24–30: separate view layers for several main screens, Login, Recovery, Registration. Step 31: reusable English/Gujarati name/description contract, translation service, Registration bilingual entry and bilingual Home greeting. All prior step handoffs and audit files are preserved in ZIP.

## Step 32
New presentation-only `BilingualProfileInput.kt`, `ProfileBilingualFields.kt` allowlist, Android Studio previews. Main/Specialized Profile display reads saved bilingual text using selected language. Text entry can suggest other language, manual corrections are preserved. Secure `saveMyProfileV2` accepts optional validated nested bilingual patches without allowing phone, Member ID, admin role changes, or overwriting unrelated fields. Specialized descriptions and main Bio/name fields supported. Existing UI and business rules preserved.

Tests: 253 backend Node tests passed; 13 Kotlin model assertions, 12 static separation/security checks and syntax checks passed. Full Android build, Firebase Emulator and device tests not run. Cloud conversion services still staging-gated, not production deployed. No live Firebase modifications.

## Next
Step 33: extend to Jobs, Publish and Family Tree appropriate text fields using same model, enforce safe server-authorized bilingual writes; continue UI extraction where needed. Also prioritize actual Gradle/Android SDK/CI build, Firebase staging and Emulator permission tests, physical-device OTP, security/privacy audit, optimized signed release AAB, Play readiness. App is NOT production-ready.

Windows project root: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. Run `powershell -ExecutionPolicy Bypass -File .\tools\verify_step23_windows.ps1 -GradleZip "C:\Gradle\gradle-9.6.0-bin.zip"` for local environment-specific build checks. Do not claim tests passed if not executed.

Conversation is exceptionally long; use this file plus full Step 32 source ZIP to continue in a fresh chat. Earlier handoff documents in source preserve timeline and previous decisions.
