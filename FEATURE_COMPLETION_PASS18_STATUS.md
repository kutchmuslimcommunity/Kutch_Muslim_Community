# Kutch Muslim Community 2.0 — Feature Completion Pass 18

Date: 14 November 2026. **Base:** Pass 17 complete native source, not earlier archives.

## Changed source (staging-only, no deployment)

### 1. Admin OTP step-up for sensitive administrator writes
- New `beginAdminOtpStepUpV2` issues server-owned, short-lived, action-bound challenges for eligible, active and phone-linked Admin/Master accounts.
- A separate named Firebase Auth client performs SMS PhoneAuth without replacing the main signed-in account. Both must map to the same Firebase UID and linked phone number.
- Role-change proposals, grant and revocation approvals/rejections now require a fresh Firebase Admin-verified PhoneAuth ID token and a matching issued challenge. The challenge is atomically consumed inside the same Firestore transaction as the role mutation; retry provisioning also consumes a fresh challenge.
- Verified phone, account, current role, geographic authority, independent second approver and Founder Member ID `10527658` protections remain server-enforced.
- Admin OTP challenges and rate limits are closed to direct client Firestore access. All admin writes remain disabled in the original production Firebase project.

### 2. Opt-in generic Safety push alerts (HELP status only)
- Added staging-only `setSafetyPushOptInV2` with a server-checked account, explicit opt-in, seven-day token expiry, revocation and per-account rate limits.
- A private HELP signal can now *attempt* an FCM notification to independently verified, currently approved and opted-in watchers. The FCM payload contains no member ID, phone, precise location, coordinates or HELP status. An accepted FCM send does **not** prove delivery.
- Android 13+ notification permission request is opt-in; no background location, tracking, geofencing, SMS or emergency-service dispatch was added. Existing 112 phone dialer remains.
- Firebase Messaging service, notification channel and bilingual Safety UI controls were added. Direct client access to the private token collection is forbidden.

## Verification actually run in this environment

| Gate | Result |
| --- | --- |
| Backend Node tests | **450/450 passed** |
| Offline staging security checks | **31/31 passed** |
| Source/architecture contracts | **144/144 passed** |
| Kotlin callable-name declaration check | **44/44 matched locally** (not deployed) |
| JavaScript syntax check | **Passed** |
| UI separation check | **Passed** |
| Release source gate | **BLOCKED**: 6 independently tracked source/evidence blockers |
| Android assembleDebug | **FAILED BEFORE COMPILATION**: `UnknownHostException: services.gradle.org`, no local Gradle distribution |
| Firebase Emulator and isolated staging | **Not run** |
| Real Firebase PhoneAuth and FCM delivery | **Not run** |
| Signed release AAB, production deploy, physical-device QA | **Not run** |

Evidence lives under `verification/feature-completion-pass18/`. This environment lacks a working Android SDK/Gradle toolchain and a configured isolated Firebase Emulator/staging project. Do not describe the new Kotlin code as compiler-verified.

## Original pending-feature checklist — remaining acceptance gates

| Feature | Current evidence / still required |
| --- | --- |
| Home | Statistics V2, approved updates and nearby Masjid source exist; real backend, location permission, cache and refresh QA outstanding |
| Registration | Census-first, dependents/catalog and OTP activation source exists; complete field validation, member uniqueness and real-phone staging QA outstanding |
| Main Profile | Split UI/data layers; full device editing, photo, privacy and field validation QA outstanding |
| Career and Matrimonial | Strict publication, consent, media paths and contacts source exists; Firebase Storage rules/links, publication lifecycle and device QA outstanding |
| Family Tree | Relationship graph and scoped access source exists; complex kinship, UID collision, boundary, scale and privacy QA outstanding |
| Jobs / Publish / Members | Approval/directories source exists; end-to-end moderation, permission, cache and large dataset QA outstanding |
| Masjid / Madresa / Trust | Directory and review/history source exists; index deployment and staging flows incomplete |
| Admin Desk | Two-person requests, Founder safeguards and **new OTP source** exist; Android compiler, real OTP, transaction race, token claim cleanup and staging audits pending |
| Safety / SOS | Manual consent, status and **generic opt-in FCM source** exist; live GPS, geofencing, background lifecycle, guaranteed delivery and emergency dispatch remain **NOT IMPLEMENTED** |
| Emergency / Assistance | Doctors, lawyers/legal and ambulance source exists; current directory data, consent, caller permissions and emergency accessibility QA outstanding |
| Password Recovery | OTP/session preflight exists, but **password update intentionally disabled**; real staging ownership/UID, recoverability and race tests mandatory |
| Settings | Preferences/notification OS settings/logout source exists; app settings persistence and push subscriptions QA outstanding |
| English / Gujarati | Broad bilingual source, but translation ledger still marks incomplete groups; comprehensive device text and dynamic-field QA outstanding |
| Loan / Donations | Explicitly deferred, not implemented/release-ready |

## Next responsible integration gates

1. On Windows, run `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline`. Use only a ZIP whose SHA-256 matches the wrapper properties, and supply missing offline dependencies as needed.
2. In a **separate Firebase staging project**, provision eligible test users and App Check, then test OTP linked UID, wrong UID, expired/replayed challenges, concurrent Admin role transactions, new Safety opt-in/revocation, FCM token rotation and notification permission.
3. Run Firestore/Storage Emulator rules tests; deploy indexes/rules **to staging only** after review. Do not deploy this pass to live project `kutchmuslimcommunity-12f45`.
4. Implement and verify remaining GPS/geofence/SOS delivery, secure final password update, end-to-end modules, bilingual completeness, minified signed AAB and Play policy checklist.

**Release verdict: NOT PRODUCTION READY.** A source pass or archive integrity check is not equivalent to functional completion or production release approval.
