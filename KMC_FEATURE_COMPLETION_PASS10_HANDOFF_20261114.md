# KMC 2.0 — Continuation Handoff — Feature Completion Pass 10

**As of:** 14 November 2026. **Latest baseline:** `KMC_FEATURE_COMPLETION_PASS10_COMPLETE_SOURCE_20261114.zip`.

## Standing constraints

Native Android Kotlin + Jetpack Compose `com.kutchmuslim.enterprise` with privacy-first, offline-first UI; original Flutter project is design/functionality reference only. Preserve approved Home/Login/Registration/Main Profile appearance and consistent blue theme with English/Gujarati. Keep Compose visual `*Ui.kt` separate from Firebase repositories and business rules. Return complete file contents and precise paths for changed files. Protect Founder Member ID 10527658; registration remains census-only before OTP activation; initial password convention remains member mobile and cannot bypass activation checks. Live Firebase project `kutchmuslimcommunity-12f45` must not be mutated from exploratory development. Loan and Donations are deferred.

## Pass 10 implementation

- Strict owner-only private Career PDF and Matrimonial JPEG Storage paths; create-only immutable staging objects.
- Additional owner/session rechecks before/after uploads, download and sensitive private metadata edits; native thumbnails clear on signout.
- Older public URL CV values are not treated as secure CV objects; re-upload message shown.
- Existing owner-only callable, immutable create-only Storage rules, related emulator test cases, native path validation and bilingual UI updates are included.
- Current source and all Passes 1–9 remain in full ZIP. This pass changes **no production data or backend deployment**.

## Tests and limitations

399 backend Node tests, 30 offline security checks, 7 new private media source checks, 4 Profile regression checks, 9 toolchain checks and 10 pure Kotlin media-path checks passed. No Storage Emulator rules integration was executed. **Android module has never been proven to compile in this environment**: Gradle wrapper distribution download is blocked by DNS/network (`UnknownHostException services.gradle.org`). None of these checks proves real-device UX, OTP correctness, data scaling or release readiness.

## Next work

1. **Build gate first:** on Windows ensure JDK, Android SDK and `C:\Gradle\gradle-9.6.0-bin.zip` exist; run `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline` and collect compiler output. Resolve actual compile errors.
2. Run Firebase Emulator staging-only Storage read/write/overwrite tests, callable permissions and media metadata; manually verify phone-auth ID, image privacy, CV PDF preview, and signout/account switch.
3. Continue Main/Specialized Profile bilingual structured records, confidential media cleanup, career eligibility, matrimonial consent and image publication rules.
4. Complete Password Recovery secure OTP-to-write, Admin OTP step-up, Safety/SOS push/location, Home/Registration/Family/Jobs/Publish/Members/Trust/Emergency/Settings and original feature QA checklist.
5. Complete release AAB, signing, Play policies and real Android device performance/security verification.

**Archive:** full source ZIP, patch ZIP, complete changed-code Markdown, this handoff, Pass 10 status and manifest. **Not production ready.**
