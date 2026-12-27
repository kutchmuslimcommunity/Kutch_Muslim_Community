# V49 — Project FLASH: startup only

Base: KMC V48 institutions complete project. No Firebase deployment or backend, rules, data model, Family Tree, approved feature screens, permission or approval changes.

- Returning signed-in member: do not render the login form while restoring the persisted Firebase session. Temporary loading state only, followed by existing Home after the unchanged server authorization. Transient network/token failures offer Retry (no password required) or the existing sign-in screen. No offline authorization bypass.
- Both existing token preflight checks execute concurrently; both must succeed, with existing Auth/App Check and server callable still mandatory. First-time login, OTP and recovery requirements are unchanged.
- Recovery and admin OTP named Firebase apps initialize on first use, with App Check installed and stale isolated credentials cleared before use. The primary app setup, Firestore indexing and profile save work remain intact.
- Startup logs: `KMCStartup` application_init_ms and session_restore_ms (verification outcome only; no identifiers or secrets). These are internal timing intervals, not measured first frame/Home fully loaded timings.

## Local verification
22 existing targeted source checks: 20 passed, 2 failed identically on V48 and V49 (older tests expect literal false token arguments and strings in strings.xml instead of existing diagnostics resource). 2 additional startup source checks passed. Android build and real-device tests not run: Android SDK and Gradle dependencies unavailable here. No measured speed improvement yet.

## Windows build and testing
Back up V48, extract over/replace the working project with V49 (same project path), build from PowerShell: `./gradlew.bat :app:assembleDebug`. Install with `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Do not uninstall or clear app data; use same signing key. Test first login, force-stop/reopen repeatedly, weak network and airplane mode (no unauthorized Home; Retry after reconnect), explicit sign-out, recovery, admin OTP, two members sharing phone, both languages. No deployment required. To measure: `adb logcat -c`, `adb shell am force-stop com.kutchmuslim.enterprise`, `adb shell am start -W -n com.kutchmuslim.enterprise/.MainActivity`, `adb logcat -d -s KMCStartup:I`. Repeat 5 times on both V48 and V49 under comparable network/build conditions. V48 lacks the new internal timing logs; compare `am start -W` and stopwatch/video to visible usable Home. `am start -W` is not time to fully usable Home.
