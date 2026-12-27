# KMC 2.0 — Community Population / Deceased Members Update

Date: 15 November 2026. Baseline: KMC Safety Pass 24 complete source.

## Required definition
Community Population = currently living, approved/registered members included in Community Statistics V2. Deceased members are excluded from the total and from every demographic rollup. Their canonical records are retained for Family Tree, audit and history. This does not reinterpret the app account status as an official population census.

## Source changes
- Home statistics total label changed to Community Population / સમુદાયની વસ્તી. Original Home card layout, colored rows, filters and other Home elements unchanged.
- Approved death notices, following authorized reviewer identity/evidence confirmation, now record isAlive=false, deathDate, verification metadata on canonical census registry, and linked activated profile when its UID binding is validated. All updates share the existing Firestore transaction with the review decision and public death notice.
- The existing onCensusMemberStatisticsChangedV2 trigger compares saved per-member projections and subtracts the deceased person's contribution once per affected rollup, without deleting their record. Idempotent review checks remain enforced.
- Statistics eligibility recognizes existing deceased flags, death dates and statuses. Family-member isFatherAlive/isMotherAlive values do NOT mark the registrant deceased.
- Rejected death notices do not change census status. An inconsistent linked identity blocks approval for manual reconciliation. Already-recorded canonical death dates are preserved.

## Verification completed
- Full functions Node test suite: 499 passed (as run on updated code).
- Staging offline Firestore security tests: 31 passed.
- JavaScript syntax suite: passed.
- Focused tests cover population decrement across rollups, linked profile, duplicate history, invalid link, rejected notice, and relative status not being confused with registrant death.

## Release restrictions
- No production Firebase deployment, data mutation or rules change was performed.
- The existing publication review callable is staging-gated. These changes are NOT active on the user's live Firebase project until separately tested and authorized for deployment.
- The Home currently refreshes statistics on entry, filter changes or manual Refresh/Retry; it does not have a real-time aggregate listener. The updated server rollup is reflected on the next successful refresh.
- Already-approved historical death notices do not automatically backfill old census records. An authorized, independently verified reconciliation and the existing V2 stats backfill are required for historical accuracy.
- Firebase Emulator/staging integration, Android compilation and on-device UI verification were not performed; production readiness is NOT established.
