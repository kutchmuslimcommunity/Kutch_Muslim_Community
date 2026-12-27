# Kutch Muslim Community 2.0 — Required Feature Completion Pass 2

Date: 14 November 2026. Baseline: the complete `KMC_FEATURE_COMPLETION_PASS1_COMPLETE_SOURCE_20261114.zip` supplied in this conversation. **This is a partial milestone, NOT a finished Admin Desk and NOT production-ready.**

## Source implemented

- Added **read-only** bilingual English/Gujarati Admin Desk under Settings, preserving existing Home cards and style. Entry is visible only when refreshed Firebase custom claims include `communityAdminDeskV2`; this is a UX hint, not permission enforcement.
- Added staging-only `listMyScopedAdminsV2` Firebase callable: active and phone-verified member, active server-side authority record and Firebase Admin Auth custom claim must agree. App Check required. App receives only Member ID, role, scope and founder-protection indication—no UID, email, phone, password or privilege/claim data in ordinary records.
- Enforced view hierarchy: master may view active roles within scope; admin may view own assignment and sub-admins within scope; sub-admin sees own assignment only. Supports community/Samaj/Taluka/Village jurisdiction. Removed or disabled target accounts are excluded from listings.
- Fail-closed Founder rule: Member ID **10527658** is valid as Admin Desk founder only when the authoritative record declares `master`, `community` scope and `protectedFounder=true`. This read-only service has **no appointment, removal, demotion or suspension methods**.
- Added 4 staged Firestore composite indexes and an explicit Firestore client-deny rule for `enterpriseAdminAuthorityV2`. Android does not query this sensitive collection directly.
- Added isolated Node security tests, UI/backend source contracts and CI coverage. Updated the bilingual UI ledger to distinguish partial Admin support from finished workflows.

## Verification (actually run)

| Check | Result |
|---|---|
| Backend Node tests | **353 passed**, 0 failed (Pass 1 baseline: 340) |
| Offline staging security | **30 passed**, 0 failed |
| Existing source/toolchain contracts | **22 passed**, 0 failed |
| New Admin Desk contracts | **4 passed**, 0 failed |
| UI separation checker | Passed existing 6 groups + 8 new presentation groups; does not compile new Compose UI |
| Kotlin to Firebase callable declaration check | **33/33 locally matched**, no runtime/deployment assertion |
| Client direct Firestore access audit | **0 blockers**, 7 review items, dynamic access not certified |
| JavaScript syntax | Passed |
| Android full build | **BLOCKED** before Kotlin compile; Gradle wrapper fetch produced `UnknownHostException: services.gradle.org` |
| Emulator, staging, real OTP/device, AAB | **Not performed** |

Logs: `verification/feature_completion_pass2/`.

## Critical limitations and staging setup

This admin service is deliberately disabled on the live Firebase project `kutchmuslimcommunity-12f45` regardless of feature flags. It activates **only** on a different Firebase project when `KMC_ENABLE_ADMIN_DESK_V2=true` and `KMC_ADMIN_STAGING_PROJECT_ID=<exact project id>` match. No deployment or live data updates were performed. The staging project must provision a `communityAdminDeskV2` custom claim and server-managed `enterpriseAdminAuthorityV2/{firebaseAuthUid}` documents for approved, independently verified administrators. The user's client cannot create these records or its own claims. Never blindly seed founder authority from a submitted Member ID; independently establish and audit the protected identity before provisioning. Deploy/test the staged indexes in authorized staging only.

**Privacy limitation:** paginated responses currently use an internal Firebase Auth document ID as the cursor, returned only to already-authorized administrators. The ordinary records exclude account UIDs and contact information. Before production, use an opaque signed cursor and add enumeration rate budgets/audit logs and larger-scale load testing.

**Admin management remains incomplete:** no appointment proposal/approval/revocation, two-person oversight, immutable founder enforcement across all admin mutation endpoints, role-history audit or rollback, actual staging permission tests, or device QA. Read-only protections in this pass do not prove future write-endpoint safety.

## Remaining product checklist

Home/statistics and nearby Masjid staging QA; Registration fields/dependents/catalogs/OTP; Main and Specialized Profiles; Family Tree; Jobs/Publish/Members; Masjid/Madresa/Trust staging approval and consent; Admin management; consent-based Safety/SOS; Emergency/Assistance identity/source review; Password Recovery; notification subscriptions; incomplete bilingual input and visual parity; release gates. Loan and Donations stay deferred. Production readiness remains blocked by Android compilation, staging integration, real-device tests, signed release and Play policies.

## Next focused pass

Implement **server-authorized, audited Admin appointment proposals with an independent second approver and protected-Founder rejection**, then member-scoped role revocation, using staging emulator transaction/replay/race tests. Avoid deploying against live Firebase. In parallel, fix the Android build on Windows using the existing local Gradle 9.6 ZIP and SDK so all UI compile errors can be corrected before expanding screens further.
