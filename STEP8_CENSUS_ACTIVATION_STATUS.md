# Step 8 — Approved census member first-login activation (STAGING ONLY)

## Source of truth

Built on the supplied `KMC_Step7_Census_First_STAGING_SOURCE_20261112.zip`. This is not a production Firebase deployment or Android release.

## Implemented in this source

- Approved census member selects **Login Help > First time? Activate your account**. The approved login layout and ordinary password login remain unchanged.
- Member enters eight-digit Member ID and their registered ten-digit mobile number, verifies one SMS OTP. Firebase Phone Auth signs in to its phone UID.
- `activateApprovedCensusMemberV2` verifies the **Firebase-authenticated** phone and recent phone-provider sign-in using server data, matches the member's *approved* private census registry, verifies no legacy user/claim conflicts, and atomically reserves the Member ID for the phone UID.
- Firebase Admin **updates that same phone UID** with its hidden synthetic email and initial password equal to the registered mobile number. It never calls `createUser()` in the activation function. Users who never activate retain only their approved census record, without an Auth account.
- A second Firestore transaction creates `users/{uid}` with an allowlisted member profile, updates claim and census activation states, and writes private audit metadata. The `censusMemberId` marker makes the original census registry remain the sole statistics source, avoiding double-counting.
- Registry-submitted donor, matrimonial and job discovery choices are reset to **No** until the actual account owner opts in; no default public sharing of a registration photo.
- Repeated successful requests by the *same* activated UID are idempotent and do **not reset an optional changed password**.
- The client refreshes Firebase user info and checks the existing sign-in-status callable returns `active` before navigating to Home.
- Server and client both explicitly refuse to run this new census activation against the known live Firebase project `kutchmuslimcommunity-12f45`.

## Staging setup (no live deploy)

To run, provision an **isolated staging Firebase project**; configure the Android app to use the staging `google-services.json` (never copy production credentials into staging); enable Firebase Phone Auth, register SMS test numbers in staging, configure App Check debug provider for development, and deploy the new callables with their staging environment variables. Do not do this on the live project.

Required server environment:

- `GCLOUD_PROJECT` (or `GOOGLE_CLOUD_PROJECT`) must equal the isolated staging project ID.
- `KMC_CENSUS_STAGING_PROJECT_ID` must equal that same staging project ID (the known production ID is explicitly refused).
- `KMC_ENABLE_CENSUS_ACTIVATION_V2=true` enables the *new* first-phone activation callable.
- `KMC_ENABLE_MEMBER_ACTIVATION_V2=true` enables the sign-in-state callable used to verify the account afterwards.
- Census intake and reviewer approval have separate staging gates: `KMC_ENABLE_CENSUS_INTAKE_V2=true`, `KMC_CENSUS_RATE_SALT=<secret 32+ characters>`.

These environment values are operational requirements, not a deployment script. Use supported secret management and release processes; do not check secret values into Git.

## Mandatory security gates before staging activation

1. Review the actual staging Firestore and Storage Rules; create an exact Rules package with **deny-by-default** for `enterpriseCensusMembersV2`, `enterpriseCensusSubmissionsV2`, `enterpriseMemberIdClaimsV2`, review audits and activation audits. No unverified phone-only Auth UID may read `users/{uid}` or protected profiles. Overlapping permissive rule matches can invalidate simple `allow false` snippets.
2. Run Firebase Emulator Suite **Rules allow/deny tests**. Attempt pre-activation private reads, cross-member reads, client writes to role/claim/registry, suspended-member access, and unauthenticated access. A phone-only account is still a Firebase-authenticated account: `request.auth != null` by itself is NOT sufficient to authorize private member data.
3. Run an approved census registration through reviewer approval, first OTP sign-in, one UID creation/linking, return login (no new OTP), password change, recovery and logout on real Android hardware.
4. Test duplicates, suspended records, replay/retry, incorrect Member ID, wrong mobile, concurrent activations, and failure between Auth provisioning and Firestore finalization. Provisioning failure may leave a reserved UID/claim requiring an audited administrative reconciliation process.
5. **Shared family phone numbers:** Firebase Phone Auth owns a phone number on one UID. Attempting to activate multiple distinct member accounts using one registered mobile may be rejected. A guardian/dependent consent and account-access policy is required before broader rollout.
6. **Default mobile-number password is guessable.** User requested it remain optional to change. First OTP does not defend later password sign-ins by someone who knows both Member ID and mobile number. Password credential-attack protections, login throttling/monitoring and account-risk controls are mandatory before public release. Do not describe one-time OTP as a substitute for strong permanent credentials.
7. The existing recovery callable has a safety lock (`ENABLE_PASSWORD_UPDATES=false`), and this feature does not enable it.
8. Reconcile preexisting `users/{uid}` records and any Member ID claims before enabling intake/activation at scale.

## Verified in this environment

- `npm --prefix functions test`: 69/69 backend Node tests pass (pure policy tests).
- `npm --prefix functions run check`: all JavaScript syntax checks pass.
- English/Gujarati string resource XML parses successfully.
- `./gradlew :app:assembleDebug --offline --no-daemon`: **BLOCKED** because Gradle wrapper tries to download Gradle 9.6.0 from `services.gradle.org`, which is unavailable in this environment (`UnknownHostException`). Android compilation is NOT verified.
- No Firebase deployment, Emulator Suite rules run, SMS send, App Check integration run, physical-device session test or release signing was performed.

## Next task

Create/deploy staging Firestore and Storage Rules from the real current rules, run Emulator Suite integration tests against temporary staging data, and validate the two-phase Auth provisioning workflow on a physical device. Keep live Firebase unchanged.
