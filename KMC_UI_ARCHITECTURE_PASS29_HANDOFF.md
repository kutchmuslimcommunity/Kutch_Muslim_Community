# KMC 2.0 — Continuation Handoff, UI Architecture Pass 29

**Baseline:** `KMC_UI_ARCHITECTURE_PASS28_COMPLETE_SOURCE_20261115.zip`; **latest full archive** `KMC_UI_ARCHITECTURE_PASS29_COMPLETE_SOURCE_20261115.zip`. Do NOT apply this patch to an older pass or overwrite later work.

User requested remaining Main Profile, Password Recovery and specialized contact-request UI/state/Firebase separation while preserving all approved designs and functionality. Full changes and exact paths are in `KMC_UI_ARCHITECTURE_PASS29_ALL_CHANGED_FILES_COPY_PASTE_20261115.md` and manifest. Refer to `KMC_UI_ARCHITECTURE_PASS29_REPORT.md` for component ownership and verification.

**Verified:** backend 516, offline security 32, node source/tool 220, isolated Kotlin recovery checks 12; Gradle 9.6 download blocked full Android build before compilation; no Firebase Emulator, live device, staging or OTP reset integration run. Password writes still disabled. No live Firebase changes. Keep previous Safety vision, registration, Home UI and all role rules unchanged. Loan/Donations deferred.

**Next gates:** Windows Gradle/Android debug build + compiler error fixing; isolated Firebase security emulator and real OTP/staging; device layouts/rotation/account changes; further platform editing/recovery coordinator cleanup only after compiler feedback. Do not claim production readiness.
