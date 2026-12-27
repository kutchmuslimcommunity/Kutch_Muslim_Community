# Step 23 — First-login OTP retry integrity and executable build evidence

Date: 2026-11-13 (Asia/Kolkata). Base: complete Step 22 native Kotlin source.

## Delivered changes

1. Fixed a real server-side first-login activation retry bug. Once an approved census member activates, Firestore `users.where(memberId == value)` returns their new `users/{uid}` document. Previously `censusClaimDecision` rejected *all* non-empty results as a legacy conflict, so retrying a successful activation was not idempotent. The policy now treats **exactly one** existing document belonging to the same UID as a safe retry, but only if the claim, registry and owner profile all agree and remain active. Different UID, duplicate member documents, disabled/suspended profiles, or inconsistent identity are still rejected.
2. Added regression tests covering actual post-activation query behavior, ownership conflicts, revoked access and password preservation.
3. Added seven dependency-free handler tests that execute the real `activateApprovedCensusMemberV2` callable using an isolated in-memory Firestore/Auth substitute. Covers initial activation, same-UID retry, password preservation, wrong phone, legacy conflict, Auth-update failure recovery, suspension and live-project gating. These tests are NOT Firebase Emulator tests and do not simulate full cloud transaction concurrency or real SMS.
4. Registered callable tests in `functions/package.json` for backend tests and syntax checking.
5. Added `tools/verify_step23_windows.ps1` to help run real Android debug/unit/release tasks using the user's existing `C:\Gradle\gradle-9.6.0-bin.zip` without modifying the project's wrapper permanently. It validates the ZIP SHA-256 and the Android 37 SDK, temporarily uses a local `file:///` distribution, saves a build log and restores the original Gradle wrapper URL in `finally`. Not executed on Windows in this environment.

## Verification actually executed

| Action | Result | Log |
|---|---|---|
| Node backend suite | **202 passed, 0 failed** | `verification/step23/backend_tests.log` |
| Targeted OTP callable tests | **7 passed** | `verification/step23/activation_callable_tests.log` |
| Node JS syntax checks | **Passed** | `verification/step23/backend_syntax.log` |
| Offline staging security checks | **30 passed, 0 failed** | `verification/step23/offline_security.log` |
| Callable names used by Kotlin | **25/25 matched** | `verification/step23/callable_contract.log` |
| Static client database audit | **0 blockers, 10 review entries** | `verification/step23/client_access_audit.log` |
| Windows/CI source-configuration tests | **Passed** | `verification/step23/source_config_tests.log` |
| Release readiness check | **Blocked — six gates** | `verification/step23/release_readiness.log` |
| `./gradlew :app:assembleDebug --offline` | **Blocked before compiler (DNS: services.gradle.org)** | `verification/step23/android_build_attempt.log` |
| Firebase Emulator | **Not executed (Firebase CLI and SDK unavailable)** | `verification/step23/firebase_cli.log` |
| Live Firebase changes | **None** | No deployments performed |

## Windows build — one command

With JDK 21, Android SDK Platform 37 and the official Gradle ZIP already installed at `C:\Gradle\gradle-9.6.0-bin.zip`:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step23_windows.ps1 -GradleZip 'C:\Gradle\gradle-9.6.0-bin.zip'
```

Check `verification\windows\step23\android_build.log`. It compiles debug, executes debug unit tests and attempts `bundleRelease`. **An AAB build is not equivalent to signed Play readiness**, and R8 is not yet enabled. If the ZIP or Android 37 SDK is missing, the script fails without modifying project configuration. If dependency Maven downloads are blocked, the log will show that separately.

## Unresolved release blockers

- Full Android compilation; Firebase Emulator and real staging rules verification.
- Controlled staging Firebase configuration and deployment; realistic census approval -> SMS OTP -> activate -> standard password login.
- Disabled password recovery, legacy callable App Check protections, unreconciled live Security Rules, release minification and signing.
- Real low-end Android phone tests and Play Store policy checks.
- Default password equals mobile number per product requirement; still presents a material account-takeover risk after initial OTP and requires adequate abuse mitigations before public release.

**Status: STEP 23 SOURCE VALIDATED, NOT PRODUCTION READY. DO NOT DEPLOY TO THE LIVE PROJECT `kutchmuslimcommunity-12f45`.**
