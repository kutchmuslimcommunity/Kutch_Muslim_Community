# KMC 2.0 — Step 39: Public-contact privacy regression and Windows build gate

Date: **14 November 2026**. Baseline: complete **Step 38 native source ZIP**.

## Implemented in source

1. **Withdraw public institution contact consent on approved phone change.** Before this correction, reviewing an institution update could replace `contactNo` while leaving `publicContactConsent=true`, exposing a new unverified number in `listInstitutionsV2` immediately. `functions/institutions.js` now atomically sets `publicContactConsent=false` and advances `contactConsentRevision` whenever an approved update changes the stored phone. A blank phone in the masked editor remains a no-op and does not erase the original phone or alter consent. Approval of an unchanged phone also leaves consent intact.
2. Two regression cases now verify both **changed-phone revocation** and **unchanged/masked-phone preservation**.
3. Added `tools/verify_step39_android_windows.ps1`: checks JDK 21 / Android SDK presence, runs `assembleDebug`, `testDebugUnitTest`, and `bundleRelease`, generates log files and JSON results. Optional `-LocalGradleZip` validates SHA256 against `gradle-wrapper.properties`, temporarily points the wrapper to the local file and restores original wrapper bytes in a `finally` block. It never deploys Firebase or modifies signing material. It is intended for the user's Windows machine and **has not been executed in this Linux environment**.

## Executed verification

| Check | Result |
| --- | --- |
| Backend automated tests | **325 passed**, 0 failed (323 prior + 2 new) |
| Staging offline security tests | **30 passed**, 0 failed |
| Existing institution UI/source contracts | **15 passed**, 0 failed |
| Kotlin-to-local-JS callable declaration check | **32/32 matched** (static declaration comparison only) |
| Backend JavaScript syntax checks | **Passed** |
| Android build attempt | **Blocked** before compilation: wrapper cannot resolve `services.gradle.org` |
| Actual Windows build, Firebase Emulator, Android device / OTP, signed release / Play | **Not performed** |

Supporting logs: `verification/step39/`. No new Firebase deployments, live data changes, or rules/index modifications were made.

## Windows execution (from the project root)

If you have Gradle 9.6 ZIP available locally at `C:\Gradle\gradle-9.6.0-bin.zip`:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

If Gradle and Android dependencies are download-accessible:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1
```

Review `verification\windows-step39\STEP39_ANDROID_RESULTS.json` and attach the corresponding failing task `.log` when requesting a compile fix. The script requires installed Android SDK and JDK 21; Gradle Android dependencies also need to be downloaded/cached when `-Offline` is selected. If release bundle fails due to signing/configuration, do **not** confuse it with a successful signed production AAB.

## Remaining important privacy limitation

An owner who changes their **Firebase Auth verified phone** after previously opting in can leave an old number public until consent is revoked or administrators remediate it. Step 39 protects the *approved institution phone edit* path, not all future Auth phone-number changes. A secure lifecycle revocation hook or server-side re-verification policy is still needed, plus staging integration tests. Legacy approved institutions with owner/contact metadata inconsistencies also need carefully controlled cleanup. Do not make production changes without authorization.

## Release status and following work

**NOT PRODUCTION READY.** Complete Windows build and resolve real Kotlin/Compose errors; run isolated Firebase staging/App Check/permission and device tests, improve the phone-change consent lifecycle, and continue Main/Specialized Profile UI separation, Trust, Admin, Safety, Settings, Recovery, legal directory and bilingual coverage. No 100M-scale performance certification or release readiness is claimed.
