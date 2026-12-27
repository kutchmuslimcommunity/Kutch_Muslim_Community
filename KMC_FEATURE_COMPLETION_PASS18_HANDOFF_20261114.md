# KMC 2.0 — Continuation Handoff, Pass 18

**Use only** `KMC_FEATURE_COMPLETION_PASS18_COMPLETE_SOURCE_20261114.zip` as the next baseline. This archive preserves all previous source through Pass 17 and includes Pass 18 staging-only Admin OTP and Safety FCM source.

**What was implemented:** action-bound server-owned Admin OTP proof (same UID/phone, 5-minute freshness, one-use transactional consumption) plus Kotlin isolated PhoneAuth dialog; generic opt-in Safety FCM for verified approved watchers, seven-day private device registration, Android notification permission and Firebase Messaging service. No changes to approved Home/Registration/Profile appearance, loan/donation deferral or live Firebase.

**Verification:** 450 backend tests, 31 offline security tests, 144 source contracts, 44/44 local callable names, JS syntax and UI separation checks passed. Real Android compilation failed to start because Gradle download could not resolve `services.gradle.org`. Firebase Emulator, staging PhoneAuth, notification delivery, signed AAB and real-device tests remain **unverified**. Full report is `FEATURE_COMPLETION_PASS18_STATUS.md`.

**High-priority unresolved:** Android build and compiler fixes; isolated Firebase staging/Emulator; Password Recovery *real* password update remains disabled; continuous Safety GPS/geofence/background and dependable SOS alerts still not implemented; end-to-end Admin OTP, Home, Registration, Family Tree, directory, publication, institution, emergency, media/consent, bilingual and security integration; release signing and Play checks. Loan/Donations deferred.

**On Windows:**

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Share `verification/windows-step39/STEP39_ANDROID_RESULTS.json` plus failing task log for targeted compiler fixes. Avoid live Firebase deployments or production toggles. `KMC_FEATURE_COMPLETION_PASS18_CHANGED_FILES_COPY_PASTE_20261114.md` contains the complete contents of every modified/new code/config file with exact paths.
