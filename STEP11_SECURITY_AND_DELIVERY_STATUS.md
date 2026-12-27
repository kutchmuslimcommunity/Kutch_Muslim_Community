# KMC 2.0 — Step 11 Security and Delivery Status

Date: 12 November 2026. Basis: Step 10 complete source snapshot in this conversation.

## Implemented (source only)

1. `setMemberPrivacyConsentV2`: activated, phone-linked member explicitly chooses Yes/No for member discovery, Family Tree sharing, leadership listing, and separate public phone visibility. Server alone updates these fields, with an append-only audit event.
2. `getMyFamilyTreeV2`: authenticated member can retrieve their OWN family tree, not search arbitrary identities. At most 30 projected records, maximum two traversal waves, registry+claim verification and explicit consent for other members. The payload excludes phone, DOB, income, precise location, and private documents.
3. `proposeLeadershipAppointmentV2`, `approveLeadershipAppointmentV2`, `revokeLeadershipAppointmentV2`: scope-checked reviewer permissions from BOTH Firebase Auth custom claims and server-owned reviewer scope docs; reviewer's proposal requires another approver to publish. Only an activated, consenting member's canonical profile may become a listing; revocations are audited.
4. `listCommunityLeadershipV2` now checks current listing and phone consent, suspension and activation status when returning records; rate budget also applies to leadership list queries.
5. Native Profile has a bilingual Privacy & Discovery section; native Family Tree now uses the private callable and searches only the already-authorized, loaded family graph. Neither performs a private users-collection scan.
6. Staging Firestore rules deny all client access to new audit, appointment and reviewer-scope collections.

## Verification performed

- Functions `npm test`: 98/98 passing (mostly policy/unit tests, NOT Firebase integration tests).
- Functions `npm run check`: JavaScript syntax checks passing.
- Staging offline rule guards: 10/10 passing. These are static guards, NOT Firebase rules execution.
- Firebase rules unit-testing source file updated to cover new collections and direct-consent writes; NOT EXECUTED because Firebase emulator dependencies / emulator not installed.
- Standalone `FamilyGraph.kt` compiled with `kotlinc` successfully. This does not compile Android application code.
- Attempted `./gradlew --offline :app:compileDebugKotlin --no-daemon`; FAILED before compilation because Gradle 9.6.0 distribution was not cached and `services.gradle.org` could not be resolved in this environment.
- No staging deployment, production deployment, Android device test, real SMS, or signed AAB build was performed.

## Staging-only flags (all disabled by default)

The prior Step 10 flags remain necessary. Step 11 adds:
- `KMC_ENABLE_MEMBER_PRIVACY_V2=true` and `KMC_PRIVACY_STAGING_PROJECT_ID=<NONPRODUCTION_PROJECT>`
- `KMC_ENABLE_FAMILY_TREE_V2=true` and `KMC_FAMILY_STAGING_PROJECT_ID=<NONPRODUCTION_PROJECT>`
- `KMC_ENABLE_LEADERSHIP_PUBLICATION_V2=true` and `KMC_LEADERSHIP_STAGING_PROJECT_ID=<NONPRODUCTION_PROJECT>`

The server rejects project `kutchmuslimcommunity-12f45` even if these flags are set. Do NOT enable them on the live project or overwrite live rules. Staging requires App Check setup and test tokens; reviewer scope docs and custom claims must be deliberately provisioned through trusted admin operations.

## Known product and security gaps

- Existing native Profile still has other direct-to-Firestore quick-preference and dependent lookup paths which will be denied by staging rules. Those require separate server contracts. This Step 11 fix only covers the NEW discovery/privacy controls.
- Family Tree is currently privacy-limited to two traversal waves and consented active relatives. It is not yet full Flutter graph parity (unregistered-relative editing, unrestricted multi-generation traversal or linked-member mutation).
- No admin UI for the two-person appointment approval flow yet. Trusted staging reviewers must be provisioned; no automatic role grants.
- Backfill/reconciliation of existing users, the one-time OTP activation, consent default migration, end-to-end rules, security abuse controls, mobile password predictability, profiles, broader modules, and Google Play release gates are outstanding.
- No one should describe the updated project as production ready. It is a source-level staging integration milestone.

## Recommended immediate Step 12

1. Build on Windows/Android Studio with the configured SDK, Gradle distribution and JDK/toolchain.
2. Run Firebase Emulator Suite Firestore/Storage tests and callable integration tests using a separate staging Firebase project; check allow and deny cases, reviews, revocations, consent changes and phone-linked Auth state.
3. Implement backend-driven Profile quick preferences and dependent/member links under staging rules.
4. Connect an authorized admin UI to appointments, without granting roles from editable fields.
5. Run physical-device SMS OTP testing, then a signed optimized release build before any release-readiness claim.
