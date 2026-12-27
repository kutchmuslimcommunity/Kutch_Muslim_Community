# KMC 2.0 — UI Completion Pass 19 Handoff

- Current baseline: `KMC_FEATURE_UI_PASS19_COMPLETE_SOURCE_20261114.zip` (supersedes Pass 18 source for new UI development).
- See `FEATURE_UI_COMPLETION_PASS19_STATUS.md` for actual change scope and all remaining release blockers.
- Changed source files remain complete under `app/src/main/java/...`; source full replacements are also in `KMC_FEATURE_UI_PASS19_CHANGED_FILES_COPY_PASTE_20261114.md`.
- Keep approved Home, Login, Registration and Main Profile visually unchanged. Keep standard bilingual Back, centered title and Home toolbar on other screens.
- App: native Kotlin + Jetpack Compose; Firebase project `kutchmuslimcommunity-12f45` is live, so **no production mutation/deployment** until separate staging validation.
- 450 backend, 31 security and 157 source/tool checks passed. Android compilation, Firebase Emulator, physical devices and signed AAB not verified.
- Next execution gate on user's Windows PC: `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline` (requires existing cached dependencies/SDK). Collect compiler errors and fix precise files rather than scanning unnecessarily.
- After successful Android build, test UI screenshots in English and Gujarati on a small budget phone and emulator, verify all action handlers, TalkBack, system font scaling, rotation, keyboard, dark/light contrast; use isolated Firebase for OTP/contact/Safety/admin and Storage rules.
- Follow the user's standing preference: minimum edits, exact full changed source files with paths, do not ask for project ZIP again when this archive is available, keep Loan/Donations deferred.
