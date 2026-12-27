# Step 7 — Census-first registration (staging source, NOT release-ready)

## What's implemented in source

1. Native Registration submits all allowed member fields to a protected callable. It **no longer creates a Firebase Auth account**, seeds a password, writes `users/{uid}` or signs users out when collecting census data. The existing form UI is retained.
2. `submitCensusIntakeV2` accepts unverified private submissions into `enterpriseCensusSubmissionsV2/{randomId}`. App Check, server field allowlists, JPEG size checks and a staging-only project/flag gate are required. A salted per-network-address hourly limiter accepts up to three submissions. A submission is **not** an approved member and **does not reserve** an ID or create login credentials. Public/anonymous intake needs additional anti-bot safeguards before production.
3. `approveCensusIntakeV2` requires Firebase Auth custom claim `censusReviewer===true` on the reviewer's server-side user record. It atomically checks legacy UID/member duplicates, claims the ID, creates `enterpriseCensusMembersV2/{memberId}`, and records approval/audit. No public UI for reviewer is included in this patch.
4. Approved census members contribute to statistics without a login via `onCensusMemberStatisticsChangedV2`; `users/{uid}` records flagged `censusMemberId` are excluded to avoid future double-counting. Opt-in counts for donors, marriage and job discovery require actual activation. The backfill covers both sources and only marks ready after an uninterrupted full pass. An approved census record must NOT be exposed directly to public clients.
5. Registration success text in English and Gujarati accurately says **submitted for review**, not account created. Optional photos are resampled/re-encoded to remove EXIF, capped at 256 KiB and stored using the server Admin SDK in a non-public Storage path; failed photo upload is explicitly reported.

## Existing code this patch DOES NOT yet finish

- **No first-login activation for newly approved census-only members.** The previous first-OTP implementation handles existing email/password UIDs only. The next milestone must verify phone ownership, safely attach/create the original member's Auth UID and initial mobile-as-password credentials, keep legacy logins working, and finalize the census registry link. Without that new login workflow, a newly approved census-only record cannot sign in.
- Native Registration's Member-ID relative lookup still uses the legacy `users` collection, not the approved census registry. A privacy-preserving backend lookup is needed.
- The new collections have **no verified deployed Firestore/Storage rules** in this source snapshot. Security Rules must be read from the actual staging project, updated and tested, including explicit private-only access to census intake, reviewer audit and registry documents. Note that an `allow false` matching rule does not override a permissive overlapping rule.
- Custom dropdown additions in untrusted registration remain **pending review** instead of being published into global catalogs. The approval workflow must handle moderation of those options.
- The reviewer has a restricted callable but no production review dashboard yet.
- Backend calls remain **OFF** until staged project config is present; Android Registration will intentionally fail against an unconfigured/live backend. Never switch this code into the live app without deploying and validating the full staging workflow.
- Existing registration records in `users/{uid}` and claim conflicts must be audited and reconciled; the original Firebase live project and its users are untouched.
- Initial default mobile-number passwords remain vulnerable to guessing after activation. First-login OTP by itself does not prevent credential stuffing on a new device. Add a hardened session/device policy before public launch.

## Environment gate (staging only)

`submitCensusIntakeV2` and `approveCensusIntakeV2` require all of the following in the *staging functions process*, not in Android or Git:

- `KMC_ENABLE_CENSUS_INTAKE_V2=true`
- `KMC_CENSUS_STAGING_PROJECT_ID=<exact isolated staging Firebase project ID>`
- `KMC_CENSUS_RATE_SALT=<unique random secret, at least 32 characters>`
- The actual `GCLOUD_PROJECT` or `GOOGLE_CLOUD_PROJECT` must equal that staging ID.

App Check enforcement is **true** for both callables. A test client must be configured with the staging Firebase project, App Check debug provider, and staging SMS identities before deployment. Do not put the salt in committed source.

## Testing performed here

- `npm --prefix functions test` — **59/59 tests passed** (includes census intake validation, protected Founder, forged privilege flags, duplicate family IDs, future DOB, approval conflict policies and stats-source deduplication).
- `npm --prefix functions run check` — JavaScript syntax passed.
- English/Gujarati registration resource XML parsed successfully.
- Static inspection confirms `RegistrationRepository.kt` and `CensusIntakeClient.kt` no longer call `createUserWithEmailAndPassword` or write authoritative profiles directly.
- **Android Gradle compilation, deployed function integration, Firebase Emulator/Rules tests, actual phone OTP and physical-device testing remain unverified** here; this environment lacks the required Android SDK/Gradle distribution and staging Firebase access.

## Next priority

Implement the **approved census member's first phone-OTP activation** into a single Firebase UID, server-side Auth email/password setup (initial password = registered mobile), verified claim transition, private profile creation, same-account future password login, and rigorous collision/rules tests. Then reconcile legacy records and verify real-device end-to-end staging.
