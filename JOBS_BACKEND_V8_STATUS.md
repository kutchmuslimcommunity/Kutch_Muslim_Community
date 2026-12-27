# KMC Jobs Back-End V8 — targeted correction (2026-11-22)

Source baseline: KMC_Jobs_Contact_Photo_V7_FULL_PROJECT_20261122.zip. No Firebase live project writes were made.

## Confirmed from 2026-11-22 user logs
- `getJobCandidatePhotosV2` exists and is callable: `auth: VALID`, `app: VALID`.
- Photo endpoint returned `eligiblePhotos: 0`, `ineligible: 4`, `backendError: 1` for five candidates. That does NOT prove any of those candidates have a publishable member-owned profile photo.
- `listCommunityCensusDiscoveriesV3` returned five candidate rows, none with a phone number.

## Exact code modifications
- `functions/legacy_candidate_phone_policy.js` (new): validates/normalizes old +91 and formatted Indian mobile numbers without truncation; phone publication requires established verified job opt-in or existing authorized category permission, with opt-out precedence.
- `functions/legacy_directory_bridge.js`: uses normalized authorized phone helper. Do not automatically publish legacy unverified numbers.
- `functions/census_directory.js`: when a career page has zero phone fields, writes one aggregate-only `KMC_CAREER_PHONE_VISIBILITY` log with census vs legacy counts and invalid/withheld phone counts.
- `functions/job_candidate_photo_policy.js`: keeps the existing permission decisions, exposes aggregate-safe reason categories (owner not eligible, census/legacy link mismatch, female photo-sharing off).
- `functions/job_candidate_photos.js`: logs aggregate-only `KMC_JOB_PHOTO_ELIGIBILITY` counters, distinguishes missing Auth owner, database-read stages, Storage lookup, and signed URL failures; keeps private census uploads private.
- `functions/legacy_candidate_phone_policy.test.js` (new): nine phone/ownership and photo-eligibility regression tests.

## Verified
- 16/16 focused Node policy tests pass.
- All changed JavaScript passes `node --check`.
- Broad `node --test *.test.js`: current baseline 515/531 passes, patch 523/539 passes. Both have the same 16 pre-existing failures; full suite is not green.
- No Android UI files, login files or Firebase environment variables changed.
- No real-device test, staging deploy, production deploy, or live Firestore backfill performed.

## Deployment after staging verification
Use changed files only in your CURRENT project, preserving any newer local work. Do not deploy all functions blindly. To update the existing callable behavior, deploy these two functions through the named codebase:

`firebase deploy --only "functions:enterprise-recovery:listCommunityCensusDiscoveriesV3,functions:enterprise-recovery:getJobCandidatePhotosV2" --project kutchmuslimcommunity-12f45`

This updates diagnostic and reading logic only; no backfill is performed. It does not guarantee any candidate photo becomes visible. You must verify photo authorization/linked account first. Production deployment should be performed only after staging tests and authorization.

After a permitted deployment, online-open Jobs, refresh Candidates once, then check:

`firebase functions:log --only listCommunityCensusDiscoveriesV3 --project kutchmuslimcommunity-12f45 -n 30`

`firebase functions:log --only getJobCandidatePhotosV2 --project kutchmuslimcommunity-12f45 -n 30`

Search for `KMC_CAREER_PHONE_VISIBILITY` and `KMC_JOB_PHOTO_ELIGIBILITY`. These show aggregate counts, not private records.

If returned candidates are legacy with unverified mobile ownership, keep their phone withheld; do not edit consent flags. If a candidate is census-only with a private intake photo, the current photo policy correctly withholds that photo until the person activates an account and uploads/approves their own profile photo. A source-data migration would require per-record ownership/consent validation and a separate dry-run review.
