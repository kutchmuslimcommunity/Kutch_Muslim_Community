# Kutch Muslim Community 2.0 Enterprise — member-side migration pass
10 November 2026

## Inputs reviewed
- User-supplied `Entire_App_Explained_Source_Audited_Nov_2026 (1)(1).docx` (69 pages)
- User-supplied `Kutch_Muslim_Community_Specialized_Profiles_V2(3).zip` Flutter specialized work
- User-supplied `Kutch_Muslim_Community(20261110-162845).zip` Flutter project
- Latest previously prepared **native Statistics V2** project as the migration base

## STRICT preservation
Login, registration, password recovery and Profile implementation files, including subcomponents, are unchanged. Firebase project, Member ID, current profile documents, Navigation3 approach, blue/white style and bilingual toggling are retained. Home is only changed to route to member features, show the statistics error, and display a full updates link. No live Firebase deployment, edits to existing user data or production security rules were performed.

## Feature status: native Kotlin + Compose
| Area | Implemented in this package | Still not equivalent to Flutter V2 |
|---|---|---|
| Home / Navigation | Existing UI retained; Jobs, Help, Publish, Family, Masjid, Members, Polls, Feedback, Updates routed | Nearby-Masjid ETA, detailed news actions, fully automated notification feed |
| Community Statistics | App Check bootstrap added; V2-ready failure falls back to legacy with outdated-definition warning; shows sanitized errors | Requires Firebase App Check registration; V2 deployment/backfill; production aggregation validation |
| Jobs | Approved vacancy cards, server-filtered job type (`type` matches Flutter `JobModel`), paginated records, candidate directory link, phone dialer | Full vacancy/candidate filters, multi-filter indexed search, employer management |
| Matrimonial | PREVIOUS native V2 specialized profile/directory/contact-consent code preserved | Legacy Flutter data reconciliation, end-to-end consent/privacy production test |
| News/Events/Death | Approved listings, type tabs, paginated loads, Home navigation | Images, richer details, notifications, historical status reconciliation |
| Publish | Death/Job/Event forms, Member ID lookup, basic validation, user scope, pending review state | Existing history/edit/remove, death duplicate prevention in backend, image uploads, full date picker parity |
| Help/Blood | Consent-filtered backend member projection, gender/age/blood fields, location & blood filter, dialer | Backend/App Check deployment; advanced eligibility, global search indexes, donor status consistency |
| Help/Ambulance | Bounded listings, provider phone, booking request form | Location-based nearest, picker for booking date/time, provider dispatch confirmation |
| Help/Doctors/Legal | Legacy professional_services lists with category filters, verified vs self-declared labelling | New verified medical/legal projection and unified deduplication, richer filters |
| Masjid/Madresa | Existing Firestore collection names and religious model keys, bounded directories, Taluka filtering, detail/prayer rows, directions, add-request forms | Nearest location/next Jamat, 7-day specialist cache, full prayer wheel editing, approval/visibility reconciliation |
| Family Tree | Owner's linked family data, dependent names/IDs, bounded backend member lookup; no global users scan | Full pan/zoom graph, consent-based multi-hop inference, edit/link/unlink unregistered relatives |
| Members/Leadership | Existing listLeadership/getOrganizationDetail server functions, paginated public organizations, role/position detail | Full dual-reporting tree visualizations, broad legacy directory reconciliation |
| Polls | Server-authorized list, one-vote callable, conditional result fetch | Admin poll creation deliberately deferred; richer result displays |
| Help & Feedback | Member submission and owner-only ticket history | Optional photo attachment, reply push notifications, richer case updates |
| FCM notifications / general settings | Not migrated | Requires dedicated opt-in/privacy and device testing |

## Explicitly deferred by user
**Loan, Donation, Admin, and Security/Safety Tracking** (including SOS, live location/geofences, and administrative verification actions). Existing source is preserved; no new routes or permissions were added for these four areas. Sensitive actions in all modules still need reviewed backend authorization/rules.

## Cloud data compatibility
- `users/{uid}` remains the canonical member record, with 8-digit `memberId` as display ID.
- `job_postings` status `Approved`, timestamp ordering; owner job publishing uses `Pending`.
- `news` status `Approved` for public updates; event/death publication uses `Pending`.
- `masjids`, `madresas`, `ambulances`, `ambulance_bookings`, `professional_services`, `feedback_tickets` match Flutter source collection names.
- Server callables inherited from Flutter: `getCommunityStatistics`, `listMemberProjections`, `getPublicMemberProfile`, `listLeadership`, `getOrganizationDetail`, `listPolls`, `votePoll`, `getPollResults`.
- Previous native enterprise callables/collections for specialized profiles and statistics V2 remain untouched.

## Community Statistics: why numbers may still be absent
The Flutter `member_projection.ts` code defines `getCommunityStatistics` with `enforceAppCheck: true`. The earlier native project did not initialize Firebase App Check. This package adds `KmcApplication`, with debug and release App Check factories. **You must register the generated debug token under the NEW native Android Firebase app** (not the Flutter app). The debug token is obtained on your own PC from logcat; never commit it or send it in a ZIP. For release, register the app signing SHA-256, Play Integrity API, and production App Check configuration. App Check alone is not a guarantee: the old callable also must be deployed and the user must have a valid Firebase Auth session.

- The separate V2 callable and counter trigger/scheduler must be deployed and the one-time backfill completed before V2 can return verified counts.
- If V2 is absent or returns failed-precondition, the native UI attempts the *existing* original Flutter callable; the result is clearly marked LEGACY and not represented as verified.
- An authentication/permission failure never produces estimated statistics.

## Scalability intent versus production proof
Current directory reads request **20 documents per page**; public members come through allowlisted server projection callables. No new full-collection scan of `users` was introduced. Firebase Firestore disk cache is retained for public queries under the existing SDK defaults. Collections are designed for cursor pagination and index-backed filters; review `FIRESTORE_MIGRATION_INDEXES_MERGE.json` before deploying indexes. The previously developed V2 community statistics use materialized, sharded counters instead of a live scan.

This design is *not* verified to sustain 100 million active members: real capacity requires load tests, regional strategy, shard/cost tuning, collection access rules, search indexing, rate limits, retry/idempotency and FCM/device telemetry. A 100-million-user target is a design requirement, not a tested achievement.

## Test status
- Source archive inspected and packed without corruption.
- Standalone Kotlin `MigrationRules` assertions executed.
- Previously existing enterprise Firebase backend tests: 24/24 PASS; JS syntax PASS.
- Android compile attempt: BLOCKED before compilation by Gradle distribution download network/DNS (no Android SDK/dependency cache).
- Android simulator/physical device end-to-end: NOT RUN.
- No live Firebase deploy, App Check registration, rules updates or database writes performed.

## Windows integration instructions
1. Extract full ZIP into a new folder or copy changed files into your existing project (preserving paths). Do not overwrite the live Firebase project with the Flutter ZIP.
2. In Firebase Console -> App Check, register your **native Android** app `com.kutchmuslim.enterprise` for Debug (debug build) and Play Integrity (release). Run once, retrieve debug secret from the *local* Android Studio Logcat, register the secret privately, then restart.
3. `./gradlew.bat :app:assembleDebug`
4. `./gradlew.bat :app:testDebugUnitTest`
5. Test: Login -> Home statistics -> Jobs -> Help -> Publish -> Family -> Masjid -> Members -> Polls -> Feedback on emulator and Redmi; check all bilingual values.
6. Review and merge indexes/rules for these collections (do not copy an example file over live security rules).
7. Deploy only explicitly approved/staged Cloud Functions. The full V2 aggregation backfill requires privileged credentials and cost review.

## Known security/runtime limits
- No photo/private CV is requested from the directory. Contact numbers are used only if provided by the existing backend's public projection or professional service record.
- Firestore write permission, server moderation and untrusted form input verification are **not guaranteed** by UI validation. Test on a staging Firebase project and restrict rules before public release.
- Existing Home/Registration/Profile/Authentication source is preserved; all new UI is separate.
