# V46 — Institution direct publication (production only)
Baseline: V45 full + V45.1, V45.2, V45.3 patches, all overlaid. Existing production project `kutchmuslimcommunity-12f45`, region `asia-south1`, codebase `enterprise-recovery`.

## Behavior
- Directory and totals accept otherwise valid canonical Masjid/Madresa/Trust documents with absent/null/empty status, in addition to published/active/approved records. Explicit pending/rejected/hidden or other nonpublic statuses are not exposed. No backfill, deletion, ownership reassignment or rewrite of legacy data. Existing pending submissions and historical reviewer/audit data stay intact.
- New valid saves publish directly through the existing callable when the explicit production switch is enabled. No approval or reviewer. Verified active membership, App Check, rate limits (5 saves per member/day), transactional retry receipts, optimistic revision checks and field validation retained. No client Firestore write path added. Existing owned records can be edited by their owner; ownerless legacy records are read-only, not assigned to the first member who edits them. Private contacts remain masked and an omitted/blank private field is not erased. New contact information is not made public by a direct save. No change to Home nearby-Masjid callable or other features.
- Removed review/submission/history controls from the institution directory UI, changed save labels in both languages, and refreshes totals and current tab on a confirmed Published response. Existing historical review source files are retained, not deleted. Cached first paint retained, but institution page requests revalidate online to obtain current owner-edit permission (not cached). Stats retain the existing maximum 5,000 scanned docs/category bound and filters search loaded records only.

## Apply
Use the small root-relative patch on V45.3. For the complete archive, merge into existing project, retaining your own current Firebase environment and config. Do not create a new project. In `functions/.env.kutchmuslimcommunity-12f45` ensure exactly one entry for each setting:
```
KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION=true
KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID=kutchmuslimcommunity-12f45
KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION=true
```
From existing root:
```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:listCommunityInstitutionsV2,functions:enterprise-recovery:getCommunityInstitutionTotalsV1,functions:enterprise-recovery:submitInstitutionChangeV2" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```
Open and refresh. Compare counts with eligible documents, inspect an old Masjid and its prayer timings, then test adding an actual valid institution with authorization. Verify immediate publication, owner editing, and no pending submission. Do not add dummy live records. To disable direct mode, set the new flag false and redeploy these three functions; already published records remain public, legacy missing-status records stop appearing. Old production writes revert to disabled, not to production reviewer approval.

## Validation
761/761 configured backend tests passed (including 68 institution tests); npm run check passed. Tests use fixture/stub Firebase; no actual Firebase writes/deploy, live rules inspection, Android SDK compilation, or device testing performed. No claim of large-scale performance readiness. Direct-save receipt collection must remain inaccessible to clients under the live rules (not changed by this patch).
