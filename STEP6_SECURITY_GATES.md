# Step 6: Existing-UID first-login activation — staging patch

## What this source adds
- Registration retains the registered 10-digit mobile as its initial Firebase password. Census registration requires no OTP and no new password entry. Firebase credentials are **transitional**; a genuine census-only registry (without creating Auth users) remains separate future work.
- New profiles carry `accountActivated:false`, `phoneOwnershipVerified:false`, `accountStatus:pendingActivation` and an atomic `enterpriseMemberIdClaimsV2/{memberId}` reservation.
- Existing email/password Firebase user signs in with Member ID + password. The client asks a narrow backend callable for `active`/`pending` without reading private profile data. When unactivated, the app shows a bilingual OTP dialog instead of Home. The member supplies the registered mobile, prefilled only when it was their login password.
- Phone OTP is **linked with `currentUser.linkWithCredential`** to retain the existing UID, not signed in to a second UID.
- Server activation callable `activateExistingMemberV2` reads the Firebase-authenticated phone number, verifies UID, email, mobile, canonical profile, claim ownership, and duplicate legacy IDs, then atomically activates the record.
- Two server callables (`getMemberSignInStatusV2`, `activateExistingMemberV2`) are exported but **OFF BY DEFAULT** until staging environment sets `KMC_ENABLE_MEMBER_ACTIVATION_V2=true`. Both require App Check. Because the revised client uses these callables, the client and staging backend must be deployed together; do not install this patch against the current live Firebase project.
- Read-only `functions/audit_member_id_claims_v2.js` detects legacy duplicates and claim conflicts in an explicit NON-PRODUCTION project.

## Security and release blockers — do NOT deploy this patch to live Firebase yet
1. **Backend rules must gate pre-activation access.** The email/password session exists before OTP linking. Without deployed restrictive rules, a malicious SDK client could read sensitive resources before OTP even though the app refuses Home navigation. Client-side navigation denial is NOT a security boundary. An initial mobile-number password is also guessable even *after* activation; one-time OTP alone does not make future mobile-password sign-ins resistant to account takeover.
2. Update Firestore and Storage authorization for the **actual deployed rules**, not the unverified old Flutter source. The rule design must deny private reads/writes to `users/{uid}` and subcollections, Storage profile photos, admin resources and other protected documents unless `accountActivated==true && phoneOwnershipVerified==true` **and** the caller matches `request.auth.uid`. Expose only narrowly scoped pre-activation reads needed to show the OTP challenge. No generic `allow read: if request.auth!=null` bypass. Deny client-side updates to `accountActivated`, `phoneOwnershipVerified`, `accountStatus`, `enterpriseMemberIdClaimsV2` ownership/status; these must be server-owned.
3. Current registration still creates Firebase Auth accounts to store census data and seeds their password with the registered mobile number. This MUST NOT be exposed to production until rules protect pre-activation identities. The full census-only architecture should use moderated, server-owned census intake with no Firebase Auth user until activation; that change must preserve existing `users` data and statistics pipelines.
4. Stage/backfill legacy Member ID claims, reconcile duplicated UIDs/member IDs and phone collisions **before activation**; never auto-merge or delete Auth users. In staging, run the read-only audit (`KMC_AUDIT_PROJECT_ID=your-staging-id node functions/audit_member_id_claims_v2.js --dry-run`) with authenticated ADC.
5. Change the existing client registration to an authenticated/callable server workflow with abuse/rate limiting. A simple client transaction is not sufficient if legacy clients or rules can create records without claims.
6. Enforce App Check, Firebase Auth credential-stuffing protection, OTP request limits, and structured account recovery. Mobile numbers are weak predictable passwords; normal future logins without OTP require additional server-side protections.
7. Password recovery Cloud Function still has `ENABLE_PASSWORD_UPDATES=false`; it is NOT fixed here. Profile mobile/password change flows also need server-side identity verification.
8. Validate exact Firebase SDK/Gradle versions, compile Android and test real SMS on physical phones. Test App Check debug and production providers separately. **Neither an Android release build nor live OTP was available here.**

## Staging acceptance scenarios
- New census member: registration succeeds without OTP; account cannot access protected data before OTP; eligible census count accurate.
- First sign-in: Member ID + mobile → SMS OTP → link phone to **same UID** → server activation → Home.
- Future sign-in: Member ID + same/mobile password → Home, no OTP.
- Wrong/mobile-mismatch/other-UID/provider-collision: reject without logging in to Home or merging profiles.
- Disabled/suspended Founder and ordinary members: cannot bypass server ownership rules.
- Duplicate member IDs and conflicting claims: activation rejected and surfaced for manual reconciliation.
- Network failure after link: retry safely without creating a second UID.
- Rules tests: before activation, deny private profile, CV, family and Storage reads (including direct SDK/API requests, not only UI navigation).
- Real device: resend, auto verification, SMS, screen rotation, no-network, app restart, cancellation, old account login, language switching.

## Observed verification in this workspace
- `npm --prefix functions test`: 46 tests passed.
- `npm --prefix functions run check`: JavaScript syntax passed.
- `./gradlew :app:compileDebugKotlin --offline`: **not run to compilation**; Gradle 9.6 distribution download failed because `services.gradle.org` was unreachable, and no Android SDK is installed here.
- No staging Firebase access, deployed rules audit, real SMS/OTP, physical-device test or signed release build was performed. **This patch is NOT production ready.**
