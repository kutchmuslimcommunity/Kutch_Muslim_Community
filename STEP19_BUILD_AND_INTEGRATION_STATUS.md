# Step 19 — Reproducible build and staging-access integration audit

**Baseline**: `KMC_Step18_COMPLETE_NATIVE_SOURCE_20261112.zip` plus the original Step 18 workspace's trusted `gradle/wrapper/gradle-wrapper.jar` (omitted by the previous complete ZIP). Changes are staged in a new copy; existing live Firebase project `kutchmuslimcommunity-12f45` is untouched.

## Implemented, not merely proposed

1. **Fixed incomplete project packaging.** The complete Step 18 archive omitted `gradle/wrapper/gradle-wrapper.jar`. Restored this 45,457-byte original binary into the Step 19 source and added an executable check so future packages cannot silently omit it. This was a real, reproducible failure: before restoration, `./gradlew` printed `Unable to access jarfile ... gradle-wrapper.jar`. After restoration, the wrapper launched and attempted its pinned Gradle distribution download.
2. **Fixed first-OTP Profile identity rejection.** `KmcMemberProfileScreen.kt` previously required `auth.currentUser.email` to carry the Member ID, even on an OTP-authenticated phone session. Added `MemberProfileIdentity.kt` to accept **either** the exact synthetic member email **or** the registered verified Firebase phone number for the exact UID. This is an extra client UX check, not a substitute for backend authorization. No approved UI layout changes.
3. **Added 8 standalone Kotlin checks** to reproduce the phone-only first-login and later email/password login scenarios, plus eight JUnit test methods for future Android unit-test execution. Standalone Kotlin checks compiled and passed; JUnit Android tests have not run because Gradle cannot download.
4. **Discovered 9 rule/client collection-access conflicts** via `tools/audit_client_firestore_access.cjs`. They affect Help, Jobs, Publish and registration catalogs. The new scanner has seven passing tests. The report is `verification/step19/client-firestore-audit.json`. It correctly treats nested `users/{uid}/specializedProfiles` owner reads as REVIEW rather than erroneously marking them blocked. It cannot see dynamically chosen collection names and does not replace Rules Emulator tests. Dynamic Publish/Masjid writes are additional outstanding concerns.
5. **Added strict release gates.** The Windows verification script and CI source job now fail while the nine confirmed blocked access paths remain; CI also uploads the JSON report. Do not weaken Firestore rules to make the audit pass. Existing release compilation and Emulator jobs are still configured, but have not run successfully.
6. **Improved Gradle slow-network behavior** by increasing wrapper `networkTimeout` from 10 to 120 seconds, preserving the pinned Gradle URL and SHA-256.

## Actual verification in this environment

| Verification | Result | Evidence |
|---|---|---|
| Node backend unit tests | 154 PASS | `verification/step19/backend-tests.log` |
| Backend JavaScript syntax | PASS | `verification/step19/backend-syntax.log` |
| Offline security tests | 24 PASS | `verification/step19/offline-security.log` |
| Toolchain consistency tests | 9 PASS | `verification/step19/toolchain-tests.log` |
| Kotlin callable-name coverage | 19/19 matched | `verification/step19/callable-check.log` |
| Standalone Kotlin OTP/Profile identity | 8 PASS | `verification/step19/profile-identity-smoke.log` |
| New static Firestore audit tests | 7 PASS | `verification/step19/firestore-audit-tests.log` |
| Strict client-rule gate | FAIL AS DESIGNED (9 blockers) | `verification/step19/firestore-strict-gate.log` |
| Android `:app:assembleDebug` | BLOCKED before compilation (`UnknownHostException: services.gradle.org`) | `verification/step19/android-build-attempt.log` |
| Actual Firebase Rules Emulator tests | NOT RUN (Firebase CLI/dependencies unavailable) | `verification/step19/firebase-emulator-status.log` |
| Physical-device SMS/OTP and Google Play | NOT RUN | no access to physical devices or console |

**Do not treat an offline source test as a real Firebase permission test, or a wrapper download failure as a Kotlin compiler failure. No APK, signed AAB, production rollout or deployment was produced.**

## Next engineering implementation (Step 20)

Resolve rules/Android integration **without granting direct client read access to private `users`**:

- Convert Help's blood/doctor directories to allowlisted consent-aware backend projections; separate ambulance and legal public directory services with scoped validation; server-authorize ambulance bookings.
- Replace Jobs' direct `job_postings` query with reviewed indexed and paginated backend contract.
- Replace Publish's direct Member ID query and unauthorized client writes with an approval-first Cloud Function; handle deaths without exposing private identities.
- Make public dropdown catalog reads safe for signed-out registration without exposing private data, or provide a read-only approved server endpoint.
- Audit dynamic collections and profile-photo Storage access in actual Rules Emulator tests.
- Re-run CI / Windows with JDK 21, Gradle 9.6, Android SDK API 37, Node 22 and Firebase CLI, then fix actual compilation, SDK and rules failures as reported. Test first-login OTP and future password login on a physical Android phone.

## Exact Windows verification command

In `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

**Source status**: Step 19 source changes and offline tests completed. **Production status: NOT READY.**
