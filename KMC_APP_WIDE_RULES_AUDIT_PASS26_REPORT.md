# KMC 2.0 — App-Wide Conditions, State Transitions & Access Audit — Pass 26

**Date:** 15 November 2026  
**Baseline:** KMC Community Population Pass 25 complete source (not a patch on older projects)  
**Scope:** 19 feature areas; Kotlin UI, backend callable/policy, Firestore/Storage staging rules, automated tests. No production deployment or data writes.

## Result and evidence

This is a **source-wide audit and targeted high-risk repair**, **not** a claim that every form/button works on a physical device. Audited 136 feature Kotlin files, 198 project Kotlin files, and 116 backend JS files (including tests). Scanned approximately 286 button-syntax occurrences, 52 input-field syntax occurrences and 297 click-handler syntax occurrences. Two `onClick = {}` instances were found in Home **Compose previews only**, not runtime feature screens; there were no `TODO(` invocations in those feature Kotlin files. These counts are static patterns, not user-interaction tests.

### Confirmed issues corrected

1. **Deceased cross-feature mismatch:** Death approval wrote `isAlive=false` in linked census/profile records, but several policies still granted login, activation, recovery, directory discovery and professional/role access on an `accountStatus=active` check alone. Added one shared `member_lifecycle_policy.js` with living + deleted/blocked/disabled logic, and reused it in 14 business policies.
2. **Census reactivation:** Deceased members cannot activate, retry or finalize an account if an old registry/claim remains nominally active.
3. **Stale public listings:** Member lookup, public leadership, blood/doctor/lawyer/legal and Career/Matrimonial directory reads now check live Firebase Auth ownership/disabled state, not only cached Firestore profiles. Failure to read Auth fails closed for that identity.
4. **Leadership reviewer eligibility:** Propose, approve and revoke now recheck the reviewer's own linked active membership, including inside write transactions.
5. **Inactive administrator revocation:** Disabled/deceased administrators cannot be granted roles, but authorized two-person revocation can still target a **matching, existing** stale assignment for cleanup. Founder ID `10527658` remains protected.
6. **Direct client access loophole:** Staging Firestore and Storage owner rules now reject deceased/deleted/disabled lifecycle markers even while old Firebase Auth tokens remain valid. These changes **must be compiled/tested in a separate Firebase Emulator/staging project** prior to deployment.
7. **History retention:** No historical member, Family Tree relationship or death record is erased by these changes; removal from population and active privileges is separate from archival identity.

### Checks executed

| Check | Outcome |
|---|---|
| Backend automated suite | **506 passed / 0 failed** |
| Offline security source checks | **31 passed / 0 failed** |
| Source/tool regression contracts | **204 passed / 0 failed** |
| Kotlin Firebase callable declarations vs local exports | **48/48 matched** |
| UI presentation static checks | **6 original + 8 boundaries passed** |
| JS syntax | **Passed** |
| Bilingual-source scan | **10 of 18 required areas marked unfinished** |
| Gradle `:app:assembleDebug --offline` | **Did not compile**; wrapper could not resolve `services.gradle.org` |
| Firebase Emulator rules compilation | **Not run**; tools/dependencies unavailable |
| Real device and staging end-to-end | **Not run** |

## All feature areas: source rules versus remaining verification

| Area | Source rule / improvement | Pending before claiming complete |
|---|---|---|
| Home / Community Statistics | Population excludes confirmed deceased; live account gates synchronized | Device statistics refresh, historical death reconciliation, indexed aggregate QA |
| Login / Account Activation | Deceased/deleted/suspended identities rejected; canonical OTP remains | Real SMS OTP/first-login integration and device account-state tests |
| Registration | Verified deceased census members blocked from first activation | Dependent forms, dropdown sync, validation and bilingual field tests |
| Main Profile | Private/profile writes require usable verified account | All inputs/save/error/rollback paths and Android UI testing |
| Career / Matrimonial | Owner life status + live Firebase Auth rechecked before listing/contact | Staging private-media/visibility/approval and performance tests |
| Member Directory | Both current census/profile and live Firebase Auth must be eligible | Lookup rate-limit, pagination, field-level privacy Emulator tests |
| Family Tree | Historical identities and relationships preserved after death | Complex family graphs, consent and historical data reconciliation |
| Jobs / Publish | Server approval gates retained; deceased actors no longer pass active-owner checks | End-to-end submission/review, job expiry and moderation QA |
| Masjid / Madresa / Trust | Verified member eligibility shared through owner authorization | Staging institution consent, indexes and review integration |
| Admin Desk | Deceased staff cannot exercise authority; stale role can be revoked | Approval race, claim cleanup, OTP and physical-device QA |
| Safety Live Map | Revoked/deceased membership blocked by active-owner policy | Real GPS, OS geofencing, route/history playback and offline sync tests |
| SOS / Notifications | Existing consent gates preserved | FCM delivery receipts, human acknowledgements and retries on devices |
| Emergency / Assistance | Deceased or disabled professional listings excluded and Auth checked | Real provider onboarding, ambulance requests and legal access |
| Password Recovery | Deceased/disabled member reset eligibility denied | Actual password write still disabled; isolated real-phone staging testing |
| Polls | Audience requires usable living account | Publisher UI, vote transactions and retention QA |
| Feedback | Active member-only server operations retained | Reviewer replies workflow and end-to-end delivery |
| Settings / Privacy | Member privacy gates cover all eligible account states | Notifications/subscriptions and account update flows |
| English / Gujarati | Existing bilingual UI and source tests preserved | 10 required areas still marked incomplete by automated coverage ledger |
| Loan / Donations | Not changed in this pass | Explicitly deferred |

## Rules that must be verified on every user action

- **Eligibility:** Screen/action requires a currently activated, verified and authorized member; confirmed death, account deletion, suspension and disabled Firebase Auth must prevent privileged access. Family Tree history is not automatically deleted.
- **Consent/privacy:** Discovery, contacts, family sharing, institution contact and live location each require explicit, scoped consent; publishing or caching an old projection must not bypass revocation.
- **Form correctness:** Input shape, mandatory fields, relationships, ages, conditional sections, duplicate submissions, idempotency, timezones, owner identity, and bilingual preservation must be enforced by server rules where security-sensitive.
- **State transitions:** Requests, reviews, approvals, rejections, revocations, expiry, retries and historical records must be consistent across source and derived results.
- **UI/button/result correctness:** Every displayed action requires actual navigation/write/read semantics and loading, empty, error and permission-denied states. A static source scan cannot prove all callbacks and user paths work; device integration tests remain mandatory.
- **Derived data:** Population, eligibility filters, directory visibility and risk warnings must depend on current canonical records, not stale local data or self-reported client flags.

## Remaining release blockers

1. Fix full Android build and test all screens, buttons and form flows on Android emulator and budget/flagship devices.
2. Run Firestore/Storage **Rules Emulator** compilation and authorization tests for old-token access after death/disable/revocation. The staging rule edits are not runtime-verified.
3. Verify all functions, indexes, App Check and consent flows in an **isolated** Firebase staging project. Do not deploy to the live project.
4. Password reset remains intentionally disabled: complete secure reset and real OTP tests separately.
5. Safety/SOS requires actual GPS, geofence, airplane-mode/offline, human acknowledgement, FCM and power-management tests; FCM acceptance does not prove emergency delivery.
6. Complete the 10 pending bilingual areas and runtime UI visual review.
7. Reconcile **previously approved** death notices into canonical census records using a separately authorized, evidence-based migration. Do not silently alter historical data.
8. Load/performance testing and Play release checks remain outstanding. Loan and Donations remain deferred.

## Data integrity decisions deliberately *not* automated

A spouse's marital status, a family member's employment record, official leadership succession, personal contacts, fundraising records and legal authority are **not** silently rewritten because someone is marked deceased. Such changes require domain-specific evidence, permissions and review. This prevents a mistaken death notice or an indirect relation update from corrupting unrelated records.

## Release safety

All new code is a local source change. **No production Firebase rules, functions, accounts, records or files were modified.** No changes were made to the approved Home/Login/Registration/Profile visual layout. Complete source and an exact changed-file patch are packaged with this report.
