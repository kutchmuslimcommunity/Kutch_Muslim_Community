# KMC Enterprise — Community Statistics V2
10 November 2026

## Scope
- Home UI keeps the existing blue/white theme and optional Taluka → City/Village, Samaj, Gender filters.
- Seven original headline categories remain; clearer definitions, visible percentage denominators and optional detailed breakdowns added.
- Breakdown: gender, age brackets, marital status, employment, education, income disclosure, NRI, blood donor volunteers, disability.
- White dropdown menus and original 3D-style emojis retained.
- Out-of-order Firebase responses cannot overwrite a newer filter selection.
- Existing Flutter `getCommunityStatistics` is NOT overwritten. New callable `getCommunityStatisticsV2` is independent.
- Before deployment V2 is available, the app can show original Flutter stats WITH a prominent "legacy / may be inaccurate" warning. Incomplete V2 backfill shows "preparing"; it never fabricates zeros.

## Precise definitions
1. Active registered member: valid 8-digit Member ID and name; account not deleted, suspended, blocked, deactivated, or deceased. Every active member is counted once by UID. Duplicate member IDs need separate administrative repair.
2. Low reported income (previous `poor` field): adult with **monthly personal income ₹2,000–₹10,000**, and no privacy-withhold flag. No-income individuals, children, students and income-withheld respondents are not labelled poor. This is NOT an official poverty measure.
3. Unemployed: age >=18 AND occupation exactly `Unemployed`. A job seeker can also be employed; separately count `lookingForJob = Yes`.
4. Uneducated: age >=6 with explicit `Uneducated` or `No Education`. Missing/inapplicable/unknown responses are not treated as uneducated.
5. Single / widowed / divorced: age >=18 with explicit marital status. Single children and missing status are not counted.
6. Disability: `hasDisability = Yes` (self-reported), NOT a certificate/verification.
7. Islamic education: non-empty recognized education value, excluding No/Not Applicable/Unknown and unresolved Other. Self-reported.
8. Age: calculated from valid DOB in Asia/Kolkata; checked again on each birthday with a scheduled update. Leap-day birthdays transition on March 1 in non-leap years.
9. "Available blood donors": opt-in volunteers age 18–65 with a known valid blood group, **not** a claim of current medical eligibility.
10. Personal monthly income buckets: No income, ₹2–10k reported, >₹10k reported, withheld, unknown. Denominator is adult members. No automatic assignment of undisclosed income to >₹30k.
11. Percentages: age, gender, disability and Islamic education use all active members; employment/income/marital categories use adults; education uses ages >=6. Not-available or privacy-hidden counts show —, not 0.
12. Privacy: groups with under 25 active members show only total; sensitive nonzero cells below 5 are suppressed. Counts from different filters could still theoretically be combined: additional formal privacy evaluation is required before public release.

## Backend architecture and scale
- Firebase Cloud Function V2 with Firebase Auth required; App Check must be configured before public deployment.
- `onCommunityMemberStatisticsChangedV2` updates server-only counter documents on member creation, edit, suspension or deletion.
- Saved per-member contribution and Firestore transaction ensure retries and out-of-order events never double count.
- All 16 combinations of four filter dimensions are materialized as hashed IDs with 32 shards (no client-side scan of `users`).
- `refreshCommunityAgeStatisticsV2` refreshes member age brackets on birthdays (scheduled every 15 minutes in Asia/Kolkata).
- A resumable backfill script processes all existing users before V2 is enabled; **do not deploy as ready until complete**.
- Cost warning: up to 16 counter-document writes per changed member, plus projection. At millions of members, estimate Firestore write/read costs and load-test throughput before production.

## Deployment (STAGING FIRST — no deployment was performed)
1. Review your CURRENT Firestore rules before merging `FIRESTORE_STATISTICS_RULES_MERGE.txt`. Do not replace the existing rules blindly. Backend Admin SDK bypasses rules; clients must not write aggregates or projections.
2. Configure App Check/Cloud Scheduler/Billing and confirm Firebase project.
3. In the project `functions` folder, run `npm ci`, `npm test`, and `npm run check`.
4. Deploy ONLY three new V2 functions with the Firebase CLI, with your project confirmed:

   `firebase deploy --only functions:getCommunityStatisticsV2,functions:onCommunityMemberStatisticsChangedV2,functions:refreshCommunityAgeStatisticsV2 --project kutchmuslimcommunity-12f45`

   If your CLI requires codebase-qualified function names, inspect `firebase functions:list` and follow its prompt. Do NOT delete the original Flutter callable.
5. With the deployed trigger enabled, and only after reviewing write costs, run the Admin SDK backfill using privileged Google ADC credentials:

   `gcloud auth application-default login`
   `$env:GOOGLE_CLOUD_PROJECT="kutchmuslimcommunity-12f45"`
   `cd functions`
   `node backfill_community_statistics_v2.js --confirm-project=kutchmuslimcommunity-12f45 --limit=100`  (staging test; keeps not ready)
   `node backfill_community_statistics_v2.js --confirm-project=kutchmuslimcommunity-12f45`  (unlimited FULL pass; sets ready on completion)

   On an interrupted run you can resume with `--start-after=UID` for processing, but that partial run will **not** set ready. A subsequent uninterrupted full pass (idempotent) is required to mark it ready.
6. Verify filtered totals and categories against consented test accounts (adult / child, income undisclosed, deleted/suspended, birthday changes, village/taluka filters, small groups) and mobile Firebase Auth/App Check.
7. Windows native Android: `./gradlew.bat :app:assembleDebug` and `./gradlew.bat :app:testDebugUnitTest`.

## Verification status of this artifact
- 24 backend unit tests passed, including 12 added Community Statistics policy tests.
- JavaScript syntax checks passed.
- Pure Kotlin `HomeModels.kt` compiled and passed standalone smoke tests.
- ZIP checked for integrity and expected project paths.
- Full Android/Compose compilation, Firestore integration, live deployment, and device testing **cannot be claimed**; no Android SDK/Gradle dependency cache or live Firebase credentials were available here.
- The user must install the source and explicitly authorize staging backend deployment/backfill for real-time statistics to be fully operational.
