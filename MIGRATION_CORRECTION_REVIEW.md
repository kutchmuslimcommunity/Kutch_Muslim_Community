# Native migration correction pass — 10 November 2026

## Result and verification limits
This is a source correction pass, NOT a certified complete one-to-one migration or a release-ready build. The supplied Flutter ZIP and Word report describe different revisions. Several newer files and server modules cited in the Word report are absent from the Flutter ZIP. Live Firebase access, rules, indexes, function deployment and device behavior were not verified.

Preserved byte-for-byte: Login, Forgot Password, Registration, Profile, all core modules, navigation, all existing backend files, Gradle configuration, and Firebase configuration. Admin, Loan, Donation and Safety/Security feature implementations were not added or changed. Foreground location permission was added for Nearby Masjid only; no background tracking or location storage was added.

## Confirmed causes of the reported failures
- Flutter CommunityService computes statistics from users. The previous native fallback called getCommunityStatistics, whose implementation is absent from both supplied projects.
- Native Members called listLeadership/getOrganizationDetail. The supplied Flutter Members page uses samaj_members with legacy field aliases.
- The original Flutter news and job writers do not create a status field. Native Approved-only queries excluded those existing records.
- Nearby Masjid was only a navigation shortcut. There was no location permission, nearest-institution calculation or Jamat schedule integration.
- Native religious creation omitted prayer times and many institution fields; there was no edit flow.
- Native family view only displayed a few saved fields, and relied on a missing member projection callable.
- Polls had an actual Kotlin error: getResults was referenced without invocation.

## Implemented changes
| Area | Changes | Remaining limits |
|---|---|---|
| Home statistics | Retains V2 aggregates; replaces nonexistent legacy callable with the supplied Flutter Firestore calculation; complete-result guard; missing Islamic qualification no longer counted | Compatibility fallback is server-only, capped at 1000 matching members, and uses legacy definitions. Larger populations require the existing V2 backend/backfill. No full-population count is fabricated from a truncated result. |
| Nearby Masjid | Permission request, recent location, nearest saved coordinates, distance, next Jamat, Friday Juma, directions, retry/settings, lifecycle cleanup | Requires device location and saved valid coordinates. Location-denial and GPS behavior need real-device testing. |
| Masjid/Madresa | Full field editing, six Azan/Jamat rows, explicit clearing, update only changed fields, institution filters/counts, contact/directions, seven-day in-memory cache/manual refresh | Existing Firestore permissions apply; no approval permissions changed. Uses the original 1000-institution ceiling and reports overflow. Persistent Firestore cache remains SDK-controlled. |
| Members | Restores samaj_members, field aliases, live updates, search, Samaj→Taluka→Village grouping, office priority, contacts | Original 3000-record ceiling is explicitly reported. Newer organization hierarchy/tenure flows need missing source/backend. |
| Family | Targeted connected-family traversal, registered/unknown distinction, reverse child/spouse links, shared-parent siblings, grandparents/in-laws/cousins, detail groups, tap navigation, pan/zoom diagram | Four traversal waves, max 240 fetched members; large branches have a warning. No full users scan. Manual family editing, verified deceased state and exact newer visual parity are not implemented. Does not copy unsafe Flutter assumptions that all stepchildren share both parents. |
| Publish | Restores histories, owner-checked edit/delete, optional photos, date pickers, job location/age/gender fields, death member lookup and duplicate checks, immutable submission snapshot | New/edited submissions remain Pending. Existing moderation/backend rules must be verified. No automatic deceased-member mutation. Legacy cross-client duplicate races require server enforcement. Photo upload can leave an unused object if the document save fails. |
| Jobs/updates | Legacy statusless records supported; explicit Pending/Rejected hidden; full announcement text, image link, location/salary filters, loaded-count label | Firestore rules must permit the legacy queries. Search/filter totals are not global population statistics. Composite indexes may be needed. |
| Matrimonial/Career discovery | Excludes own profile, case-insensitive gender matching, Samaj/education/age/marital filters, server-allowlisted detail dialog, keeps consent-controlled contact flow | Filters cover loaded pages, clearly labeled. Existing specialized functions/projections must be deployed. No public exposure of private photos/CVs or registration records was added here. Exact legacy discovery/detail parity remains incomplete. |
| Emergency | Restores donor opt-in query and Doctor/legal source collections, taluka/blood filtering, safe visible dial numbers, avoids hiding unnamed ambulance records, prevents repeated booking success submissions | Flutter ambulance source contains sample phone numbers and simulated booking. No sample data copied. Real provider records and booking fulfillment are required. Professional credentials are not verified by this listing. |
| Feedback | Captures submission values before async work; checks member exists; supports reply message/text aliases | Attachment UI and newer operational routing backend are not available in the supplied Flutter source; end-to-end response routing not proven. |
| Polls | Fixes the getResults() compile error | listPolls, votePoll and getPollResults implementations and rules are missing. Voting/result privacy cannot be validated or truthfully called working from these files. |

## Validation performed
- 15 Kotlin/JVM logic tests PASS: new family inference, prayer parsing/Friday rollover/coordinates, legacy-public visibility and statistics checks, plus original HomeModels tests.
- Kotlin logic was compiled with Kotlin compiler 2.2.10 in an isolated harness. Pure functions were extracted unchanged from ReligiousData and PublicRecord to avoid requiring Android/Firebase runtime. This is NOT an Android compilation.
- 24 existing Node backend policy tests PASS. Backend code itself was unchanged.
- Every Kotlin source file parsed with the Kotlin tree-sitter grammar; this checks syntax, not Android/Compose types.
- Protected source directories and backend files compared byte-for-byte with the uploaded native ZIP.
- Full Gradle compilation attempted; wrapper download failed with Network is unreachable. No Android SDK/device is available in this environment. A separate compiler download used for the isolated tests does not establish APK build success.

## Install and test on your existing Windows project
Project: C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community

The changed-files ZIP contains project-relative paths. Merge these files into that existing project. The full-project ZIP is also provided. Keep your locally working SDK configuration and Gradle wrapper distribution setting if you use C:\Gradle\gradle-9.6.0-bin.zip. The complete contents of each changed/new code file are in KMC_Complete_Changed_Code.md.

Run in PowerShell from the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Then test with an ordinary signed-in account:
1. Home: total vs known fixture population; each filter/reset; error/offline state; V2 availability.
2. Nearby: allow approximate/precise, deny permission, disable location, resume from Settings, check known nearest coordinates and Friday/tomorrow prayer selection.
3. Religious: add/edit a test institution; change exactly one time; leave others unchanged; explicitly clear one; refresh and reopen; verify on a second client.
4. Publish: test your own pending record, image upload, edit/delete, self-death rejection, duplicate notice rejection, and moderator approval visibility. Do not use real deceased-status changes as a test.
5. Family: known parent/child/sibling links, unregistered parents, stepfamilies, large branches, permission errors, pan/zoom and member navigation.
6. Members: compare actual samaj_members records and aliases; search and hierarchy groups.
7. Jobs and Matrimony: both tabs, loaded-page filters, contact request/approval, no self candidate, private media remains protected.
8. Emergency: compare real service/donor records; opening a dialer is not dispatch; submitted booking is not confirmed service.
9. Polls/Feedback: verify the deployed functions and rules before claiming these flows pass.

## Missing source needed for full parity
The report cites a different lib/presentation/features layout plus functions/src/poll_privacy.ts, leadership.ts, operational_workflows.ts, specialized_profiles.ts and firestore.rules/storage.rules. Those are not in the supplied Flutter ZIP. Do not deploy the older native functions/index.js wholesale to try to fix these missing modules: it also contains the preserved password-recovery configuration. Merge/deploy only independently reviewed backend changes using the actual current production source.

No live backend writes, deployment, role changes, schema migration or production record cleanup were performed by this pass.
