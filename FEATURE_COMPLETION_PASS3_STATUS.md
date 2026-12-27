# Kutch Muslim Community 2.0 — Feature Completion Pass 3

Date: 14 November 2026. Baseline: **Feature Completion Pass 2 complete source**, not Step 37/38 archives.

## Implemented in source (staging only)

- A bilingual Admin Role Management UI under the existing Admin Desk. Supports proposed appointments, pending approvals with a reviewer acknowledgment, and proposed revocations of scoped visible assignments. Approved Home/Login/Registration/Profile design remains unchanged.
- Three new App Check-enforced HTTPS callables in `asia-south1`: `proposeAdminRoleChangeV2`, `listPendingAdminRoleChangesV2`, `decideAdminRoleChangeV2`.
- Appointments: proposer must be active, phone-verified, hold a current privileged Firebase claim and server authority; target must be a uniquely found activated member. The server resolves the target's UID from the verified Member ID. No raw UID, email, phone or claims are returned to reviewers. Masters can propose role assignment within their geographic scope; admins may only propose subadmin roles inside theirs; subadmins may not propose/approve.
- A different authorized account must independently approve the request; the target cannot self-approve. Second approver rechecks proposer/approver active authority, scope and target eligibility. Role activation has a fail-closed `provisioning` step followed by Firebase Auth claim setup and a transaction-backed `active` state. If Auth fails, the role stays unusable and the same approver can retry.
- Revocation is two-person approved, immediately sets server authority status to `revoked`, then removes Firebase Admin claim. An Auth cleanup failure leaves the role revoked and marks claim cleanup pending for authorized retry. Clients cannot restore roles.
- Founder Member ID `10527658` may not be targeted, and any authority marked `protectedFounder` cannot be revoked. No live production project writes are allowed: same exact staging gate as Pass 2.
- Immutable-by-client proposals and append-only-by-server audit documents, including approval, denial, activation and claim cleanup. 10 new proposals per administrator per UTC day (in private Firestore rate-limit docs); UUIDv4 proposal IDs provide replay protection. Stage-only Firestore composite index for pending queue.
- Existing Admin Desk architecture remains split into UI, screen state, and Firebase transport. New Admin role UI also follows separation and includes English/Gujarati previews.

## Verification actually executed

| Check | Result |
|---|---|
| Node backend tests, including 16 new Admin role cases | **369 passed**, 0 failed |
| Offline staging security | **30 passed**, 0 failed |
| New Admin role source contracts | **4 passed**, 0 failed |
| Existing Pass 2 Admin contracts | **4 passed**, 0 failed |
| Android toolchain static checks | **9 passed**, 0 failed |
| Kotlin/client Firestore access static contracts | **8 passed**, 0 failed; strict audit: 0 blockers, 7 review items |
| Kotlin-to-Firebase callable names | **36/36 matched locally**, not live deployment |
| Kotlin UI separation and bilingual source coverage | **passed static checks** |
| Node JavaScript syntax | **passed** |
| Full Android Kotlin/Compose compile | **NOT VERIFIED**: prior environment unable to download Gradle distribution |
| Emulator, transaction contention, staging account provisioning, real-phone OTP and physical-device UX | **NOT PERFORMED** |

### Limitations and release blockers

- **NOT PRODUCTION READY.** All new features are disabled in the live Firebase project `kutchmuslimcommunity-12f45` by a hard-coded staging restriction; no Firebase functions, claims, indexes, rules or data were deployed/changed.
- Strong human identity matching, OTP step-up before privileged admin writes, sensitive-workflow rate-limit/load testing, transaction race tests against real Firestore, out-of-band claim reconciliation, administrator/auditor alerting and privacy-approved scope catalogs remain to be implemented and tested.
- The staging reviewer identity rule enforces *distinct Firebase UIDs*, not proof that the two accounts belong to different real people. Before release, enforce reviewed independent administrator identities.
- Proposer's own request history/status is not shown on this new screen. Rejection reasons and advanced audit browsing/appeals remain unimplemented. Staging-only, service-account-managed admin identity provisioning and index deployment are prerequisites.
- Existing compile and release gate remains unresolved. No claim of Android build readiness is made on the basis of Node/static checks.
- Remaining required checklist: Home real-backend QA, Registration/dependents/catalogs/OTP, Main/Specialized Profiles, Family Tree, Jobs/Publish/Members, Trust/Masjid/Madresa staging QA, Safety/SOS, Lawyers/Legal real source verification, Password Recovery, Settings notifications, bilingual field completion, and Android release verification. Loan and Donations remain deferred.

## Next steps

1. Install/verify local Gradle and Android SDK/JDK 21 on Windows and compile the complete Android app; fix actual Kotlin/Compose errors. Command from project root: `powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline`.
2. In a **separate approved staging project only**, provision authenticated, verified administrator roles, deploy indexes/rules/functions and run real Firestore transactions with simultaneous approvals, rollback/retry and claim cleanup tests. Add OTP step-up to admin approval.
3. Complete Safety/SOS and Password Recovery next, and then remaining existing project features. Never deploy these experimental claims or rules onto the live backend without a staged approval and verification process.
