# KMC 2.0 — member login targeted repair (16 November 2026)

## Verified root cause

The installed Android application's `MemberLoginRepository` requires the callable `getMemberSignInStatusV2` after Firebase password authentication. The supplied Firebase `functions:list` output shows that callable and `activateExistingMemberV2` are absent from the deployed live backend. The source sign-in callable also rejected all requests when `KMC_ENABLE_MEMBER_ACTIVATION_V2` was unset. The Android app mapped every callable failure to an inaccurate profile-verification error.

The Firebase CLI recognizes this repository's **enterprise-recovery** codebase; the earlier deployment command without its codebase prefix failed. Previous `--dry-run` completed successfully with the correct prefix. No Firebase deployment was executed during this repair.

## Repair implemented

- `functions/member_sign_in_status.js`: permits a **read-only** authenticated status check even when first-time activation is disabled. Still enforces App Check, Firebase Auth, UID/Member ID matching, and account eligibility. Returns `active` or `pending` and an `activationAvailable` boolean; never returns the private profile or registered phone number. Does not grant access to pending members.
- `core/authentication/.../MemberLoginRepository.kt`: handles the new response, allows only `active` to enter Home, opens first-login OTP only when the backend says activation is available, and maps missing callable, disabled activation, network failure and rejected session to distinguishable errors. Unknown failures no longer masquerade as profile mismatch.
- Login Compose UI: maps new errors to localized resources without changing layout or normal navigation.
- English/Gujarati localization: three clear error messages.
- New handler contract tests and backend test script registration.

This **does not** turn on `activateExistingMemberV2`, weaken phone ownership checks, bypass OTP, change Firestore/Storage rules, alter user documents, or deploy to Firebase.

## Verified

- Backend `npm --prefix functions test`: **521 passed, 0 failed**.
- Backend `npm --prefix functions run check`: **passed**.
- Two Android localization XML documents: **parsed successfully**.
- Android Gradle build: **not performed** here (Android SDK and Gradle 9.6 wrapper distribution are unavailable in this environment).
- Firebase deployed login and real-device verification: **not performed** here.

## Minimal next action: deploy verified read-only status callable

Deploy ONLY the read-only status callable in the intended Firebase project, after verifying App Check token registration, and test an account that has already completed phone ownership verification:

```powershell
firebase deploy --only "functions:enterprise-recovery:getMemberSignInStatusV2" --project kutchmuslimcommunity-12f45
firebase functions:list --project kutchmuslimcommunity-12f45
```

Rebuild/reinstall the patched debug Android app and retry login. Already-activated members with matching Firebase linked phone + profile can then log in. Pending members will see an explicit `First-time account activation is not enabled` error until the activation backend is safely enabled. The *entire* problem cannot be declared fixed for pending members without OTP activation deployment, a successful OTP roundtrip, and verifying migrated accounts.

## Before enabling OTP activation

**The reported live Firestore rules currently contain `allow read, write: if true` for every document. These rules let anonymous users change identities, mobile numbers and activation flags; this fundamentally undermines first-login verification.** The user requested no change to live rules during development, so they were left untouched. Do NOT enable production OTP activation with those live rules or real member data. Use an isolated Firebase staging project with fake accounts, rules that deny pre-activation access to users/claims and sensitive collections, and pass the Rules Emulator + actual Android App Check/SMS tests first. Preserve the UID by `linkWithCredential` (already implemented); do not call `signInWithCredential` for existing email/password members.

The debug App Check tokens previously pasted into chat are exposed: revoke any registered tokens and generate/register fresh tokens privately for each relevant Firebase app instance. Do not paste tokens into chats or commits.
