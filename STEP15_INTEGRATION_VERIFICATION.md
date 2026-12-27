# KMC Step 15 — Integration verification and release-gate status

## Scope and source
Base: Step 14 source snapshot. This step intentionally DOES NOT turn on any callable,
change production Firebase resources, or assert that a release build works.

## Tests actually executed in this environment
- `npm --prefix functions test`: **138 passed, 0 failed**.
- `npm --prefix functions run check`: **passed**.
- `npm --prefix security/staging/tests run test:offline`: **20 passed, 0 failed**
  (16 original offline guards + 4 additional emulator harness consistency guards).
- `node tools/check_callable_contract.cjs --report-only`: **20 Kotlin-referenced named callables,
  16 names declared by this project, 4 absent locally**.
- `./gradlew --version`: **failed** because Gradle 9.6.0 could not download
  (`services.gradle.org` DNS resolution unavailable). There is no Android SDK or Gradle cache here.
- Firebase Emulator tests: **NOT EXECUTED** (firebase-tools and downloaded
  Node packages unavailable, no network).
- Standalone Kotlin CLI compile of `FamilyGraph.kt` and `MemberPasswordPolicy.kt`: **passed** (not an Android build).
- Physical Android tests / SMS OTP: **NOT EXECUTED**.
- App Bundle / release signing / Play Console: **NOT VERIFIED**.

## The four callable release blockers
- `listPolls` from `app/.../features/polls/KmcPollsScreen.kt`
- `getPollResults` from `app/.../features/polls/KmcPollsScreen.kt`
- `votePoll` from `app/.../features/polls/KmcPollsScreen.kt`
- `listMemberProjections` from `app/.../features/shared/PagedData.kt`

They may exist in the older deployed Flutter project's Functions, but are **not exported by
this checked-in native backend**, so staging integration cannot be certified.
This is a static symbol check, not a proof of end-to-end function compatibility.
Dynamic-name call sites require manual review. Do not skip this gate for a release.

## Emulator reliability fix
Before this step, the Storage test suite used a different Firebase project ID
(`demo-kmc-step9-storage`) than the Firestore suite and emulator runner (`demo-kmc-step9`).
Both suites called `clearFirestore()` during setup, and Node's test runner could
execute them in parallel. They now use one explicit shared project/bucket
and run sequentially to avoid inter-suite data races. This source fix was
verified with static consistency tests, NOT by executing the Emulator Suite.

## How to run on the Windows development PC
From the project root in PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

Prerequisites: JDK 21; Android SDK/API 37; Node 22; working network for Gradle/npm
where dependencies are not cached. The script runs backend and offline tests,
checks callable coverage, installs Firebase Emulator test dependencies,
runs the **demo-project-only** Firestore+Storage Emulator Suite, and attempts
Android debug build, unit tests, and release bundle. The script produces logs
and a machine-readable result file under `verification/windows/`.

To run only local source checks:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1 -SkipAndroid -SkipEmulators
```

Alternative: put the source in a Git repository and run the included
`.github/workflows/kmc-verification.yml` in GitHub Actions. No actual CI run
has been performed by this step.

## Still required before production
1. Implement or replace all four missing callable references with a documented,
   privacy-reviewed native backend contract; repeat the contract gate.
2. Obtain passing Firebase Emulator allow/deny tests; audit rule get/list behavior,
   owner token verification and data migrations against a staged snapshot.
3. Obtain successful Android build, unit tests and runtime smoke tests.
4. Run registration -> census approval -> first OTP -> account link -> future password
   login on physical devices with a **separate staging project**.
5. Test Account Recovery, Profile Save, Matrimonial media access, directories,
   Family Tree, Home statistics, and network retries end-to-end.
6. Configure optimized, signed release AAB (current release optimization is disabled).
7. Validate Play policies, privacy disclosures, account deletion, low-memory devices,
   performance profiling and App Check enforcement.

## Conversation handoff
The complete source is included in the Step 15 ZIP. Earlier steps' handoff notes
are retained; `KMC_CONTINUATION_HANDOFF_STEP15.md` has the latest continuation plan.
