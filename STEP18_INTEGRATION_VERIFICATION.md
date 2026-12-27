# Step 18 — Android Toolchain Alignment and Integration Verification

## Scope and result

Step 18 is a configuration and verification milestone, **not a successful Android or Firebase release test**.

I checked the exact Step 17 project source. The Gradle daemon criteria forced JDK 25 even though the GitHub Actions Java setup selected JDK 21. Gradle Daemon JVM criteria override JAVA_HOME and can attempt a toolchain download, making the existing workflow unreliable. Aligned the Gradle daemon with JDK 21, and removed the JDK 25 auto-provisioning URLs. The project retains Gradle 9.6.0 and AGP 9.4.1. The Android CI now explicitly installs Build Tools 36.0.0, the documented default for AGP 9.4, alongside API 37. Both source and Android CI jobs execute new offline consistency tests, and the Windows verification PowerShell script runs them too.

## Exactly changed source files

- `gradle/gradle-daemon-jvm.properties`: specify JDK 21, no stale Java 25 download URLs.
- `.github/workflows/kmc-verification.yml`: use JDK 21 consistently, Node 22 preflight, Android Build Tools 36.0.0 and real SDK/Gradle/Firebase test jobs.
- `tools/verify_step15_windows.ps1`: add an early toolchain consistency check.
- `tools/toolchain_consistency.test.cjs`: seven executable offline checks for Java, Gradle/AGP, SDK, CI build targets, staging emulator isolation, security and callable contracts.

## Verification observed **in this execution runtime**

| Check | Result |
|---|---|
| `npm --prefix functions test` | 154 pass, 0 fail |
| `npm --prefix functions run check` | pass |
| `npm --prefix security/staging/tests run test:offline` | 24 pass, 0 fail |
| `npm --prefix security/staging/tests run test:syntax` | pass |
| `node tools/check_callable_contract.cjs` | 19 native callable names / 19 local exports; 0 missing |
| `node --test tools/toolchain_consistency.test.cjs` | 7 pass, 0 fail |
| `kotlinc` (FamilyGraph, HomeModels, MemberPasswordPolicy) | standalone compilation pass; this is not full Android compilation |
| XML parser for project XML | 30 parsed |
| JSON parser for staging config/indices/manifest | 3 parsed |
| `bash ./gradlew :app:assembleDebug --no-daemon` | blocked before compilation by `UnknownHostException: services.gradle.org` |
| Firebase Emulator | not run: Firebase CLI and test dependencies unavailable |
| Android SDK, ADB, actual device OTP | unavailable/not tested |
| Release build / signed AAB / Play Console | not verified |

Verification logs live in `verification/step18/`. `standalone_models.jar` is a diagnostic compiler artifact and is deliberately excluded from the project release ZIP.

## Release-critical remaining problems

1. Need a real Gradle 9.6.0 + AGP 9.4.1 Android build with JDK 21, SDK 37 and build tools 36.0.0, then fix compiler errors and rerun on a release configuration.
2. Need genuine Firebase Firestore + Storage Emulator tests and server integration tests, not just static rules checks.
3. Need isolated staging Firebase, backfilled member ID census checks, verified SMS OTP activation on a physical device, repeat password login, and recovery tests.
4. Need integration tests for all feature modules, media uploads, private queries, Firestore projection and consent changes.
5. Must secure predictable initial mobile-number passwords and verify all sensitive-write and account-recovery workflows. User has opted to retain this initial password after first OTP. Protect against credential guessing.
6. Need to enable release optimization after proper R8/ProGuard tests; app currently contains `optimization.enable = false`.
7. Need signed release AAB, Google Play compliance, policies, data deletion flows, rollout and monitoring.

Do not deploy production Firebase resources or claim real release readiness based on this source milestone.

## Windows verification

From the root project folder, with Java 21, Android SDK 37 and Gradle 9.6.0 distribution available:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

The script runs the check, Node backend/security tests, Firebase Emulators, Android debug/unit/release bundle builds and writes logs into `verification/windows/`. It returns failure if a check is blocked.

**If using the user's prior local Gradle ZIP** (`C:\Gradle\gradle-9.6.0-bin.zip`), only the local Windows environment should override the Gradle distribution URL; keep the ZIP in this package using the portable official URL. Verify the ZIP digest matches `distributionSha256Sum` before use.

For CI: push this source to a separate Git branch and run the included `.github/workflows/kmc-verification.yml`. No cloud deployment is part of that workflow.
