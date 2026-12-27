# Step 17 — Native / Firebase integration verification (2026-11-12)

## Goal and boundary
Test the complete Step 16 Kotlin + Firebase source before claiming Android or Firebase release readiness. No production deployment, member-data mutation, external credential use, SMS send, signing, or Play action was performed.

## Real execution in this sandbox

| Command / check | Observed result | What it does NOT prove |
|---|---|---|
| `npm --prefix functions test` | **154 passed, 0 failed** (150 existing + 4 new in-process callable tests) | No real Cloud Functions deployment, App Check, or emulator evaluation |
| `npm --prefix functions run check` | **PASS**, including new test syntax | Syntax is not runtime deploy compatibility |
| `npm --prefix security/staging/tests run test:offline` | **24 passed, 0 failed** | Static inspections do not compile or evaluate Firebase rules |
| `node tools/check_callable_contract.cjs` | **19 native callable declarations / 19 local exports, 0 missing** | Names do not prove callable contracts, IAM or deployed versions |
| `kotlinc .../FamilyGraph.kt .../MemberPasswordPolicy.kt` | **PASS**, standalone JVM model compilation | Does NOT compile Compose, Android, Gradle or Firebase SDK integration |
| `npm --prefix security/staging/tests run test:emulator` | **BLOCKED**: Firebase CLI not installed | No Storage/Firestore Emulator suite run here |
| `./gradlew :app:assembleDebug --no-daemon` | **BLOCKED**: `UnknownHostException: services.gradle.org`; Gradle 9.6.0 not present in this runtime | No full Android build, debug APK or release bundle produced |
| ADB / physical handset | **NOT AVAILABLE** | No OTP, location, offline, SMS, installation or actual device tests |

Raw logs: `verification/step17/` (source ZIP). No Gradle-generated APK or AAB exists from this step.

## Meaningful security correction
The previous staging Firestore and Cloud Storage rules accessed optional JWT claims directly (`request.auth.token.email` or `.phone_number`). A later email/password token can lack a phone claim; a Phone Auth token may lack email. Missing map key access can trigger rule evaluation errors and deny otherwise authorized requests.

* `security/staging/firestore.rules`: use Firestore Rules supported `request.auth.token.get('email', '')` and `get('phone_number', '')`.
* `security/staging/storage.rules`: use Cloud Storage Rules supported `'email' in request.auth.token && ...` and `'phone_number' in ... && ...`. **Do not use `.get()` in Storage rules:** the documented Cloud Storage Rules map API specifies membership checks, while Firestore documents `Map.get`.
* `security/staging/tests/offline.guard.test.cjs`: updated and added a regression asserting appropriate handling per rules language.
* Existing Firestore and Storage emulator suites already include cases for linked email/password tokens, incorrect tokens, and phone-only authentication. **They still require execution against the real Firebase Emulator Suite**.

Official Firebase references: https://firebase.google.com/docs/firestore/security/rules-fields and https://firebase.google.com/docs/reference/security/storage

## Runtime callable tests (offline only)
Added `functions/polls_callable.test.js`. It imports the actual `polls.js` callable factories, intercepts Firebase SDK imports, and executes each handler against a minimal in-memory transaction/query fake.
Tests cover authenticated listing, accepted vote, duplicate-vote denial, anonymous ballot secrecy, authorized results after closure, input filtering, audience restrictions and hard-off production environment behavior. These run under the existing backend `npm test` and must not be represented as Firestore Emulator or actual Firebase integration tests.

## Source modifications
- `functions/polls_callable.test.js` — added
- `functions/package.json` — run four additional callable tests and syntax check
- `security/staging/firestore.rules` — missing optional JWT claims safely handled
- `security/staging/storage.rules` — guard optional auth claims with map membership
- `security/staging/tests/offline.guard.test.cjs` — regression assertions
- `STEP17_BUILD_AND_RULES_REPORT.md` — this report
- `KMC_CONTINUATION_HANDOFF_STEP17.md` — all-step continuation report
- `STEP17_CHANGE_MANIFEST.json` — change and evidence index

All modifications are isolated to source and test files. No Firebase project was contacted and no production resources were modified.

## How to complete the blocked checks on the user's Windows machine
Run at `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community` with Node 22, JDK 21, Android Studio / SDK API 37, internet access and the Firebase Emulator testing dependencies:

```powershell
npm --prefix functions test
npm --prefix security/staging/tests install --no-audit --no-fund
npm --prefix security/staging/tests run test:emulator
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:bundleRelease --no-daemon --stacktrace
```

Or run the existing aggregated verification tool:

```powershell
powershell -ExecutionPolicy Bypass -File .\tools\verify_step15_windows.ps1
```

Read `verification\windows\STEP15_RESULTS.json` and the logs; the tool's name reflects its original introduction, not the latest tests. Do not commit local signing keys or deploy staging rules to the live Firebase project.

## Next release gates
1. **Run the real Gradle build + Kotlin compilation** on Windows or GitHub Actions, fix compiler errors and version clashes from actual logs.
2. **Run genuine Firestore and Storage Emulator tests**; fix syntax/rules/permissions, especially missing auth-claim cases.
3. Test the approved census -> first phone OTP -> account activation -> later Member ID + password path against a disposable staging Firebase project without double UID, then verify password recovery and rate limiting.
4. Verify Profile Save, private CV/photo access, directory, Family Tree, Polls, Home statistics and Prayer Time through real device and staging backend.
5. Remove or explicitly resolve staging feature gates, incomplete administrative tools, predictable initial password risks, release optimization and Google Play requirements before launch.

**Status: source verification strengthened; NOT production-ready.**
