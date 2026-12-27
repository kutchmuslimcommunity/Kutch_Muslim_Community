# V32.1 — Main Profile controlled production save (source update)

Baseline: V32 Main Profile Step 1. Existing project only: kutchmuslimcommunity-12f45, asia-south1, enterprise-recovery. No live writes, deploys, rules changes, or Firebase projects created.

## Scope
- Keep the existing saveMyProfileV2 callable and staging behavior; production remains disabled by default. The new production path refuses specialized-profile payloads.
- App Check remains enforced; server authenticates the UID, validates the member email and shared-phone claims or linked phone, requires active census claim and matching active V2/V4 records. No records are created or repaired. Legacy/non-census profiles or V2-only records are not enabled by this first rollout.
- Field allowlist for this increment: bio, self-reported samajikPosition and politicalPosition (users only, never role grants); name, surname, monthlyIncome (users + V2 + field-wise V4). Bilingual spelling changes for supported fields use validated structured payloads. Name changes require the existing census discovery gate configuration, and actual trigger deployment must still be verified. Existing independent translations and corrected values are preserved or a conflicting save is rejected.
- All supported updates and audit entries use one Firestore transaction, with a bounded number of document reads and writes. No scans, collection-wide migrations or new directory publication logic.
- Existing UI and the callable payload are preserved; Android checks the explicit saved:true result. All other fields and features are deliberately held back until their validation, catalog mapping, privacy, lifecycle, and dependent projections are verified. A combined save containing an unsupported changed field fails atomically rather than silently discarding changes. Existing quick preferences, media, family fields, gender, marital status, catalog fields, blood donation, identity and consent workflows have not been completed by this patch.

## Production activation is NOT authorized by this archive alone
The source checkout includes staging rules, but firebase.json does not configure live Firestore/Storage rules. Actual deployed rules, App Check configuration, census ownership and existing triggers have not been inspected. Enabling a callable does not protect direct writes if rules permit them. Before enabling: review deployed rules to deny unauthorized direct profile, V2/V4, claim, audit and storage writes; backup target records securely; verify legitimate test member and App Check; confirm actual deployed discovery/statistics trigger behavior (including no stale projections), billing/limits, and rollback plan. Do not deploy staging rules wholesale. Do not overwrite existing env file or print its contents.

Once these prerequisites are verified, the two new non-secret flags for the existing project are:
```
KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION=true
KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID=kutchmuslimcommunity-12f45
```
Leave disabled until approved. Existing discovery gate (required only for canonical name edits) is `KMC_ENABLE_CENSUS_DISCOVERY_V3=true` and `KMC_CENSUS_STAGING_PROJECT_ID=kutchmuslimcommunity-12f45` in the current source. Do not change these flags merely to pass the new name gate without checking the current deployment. No new flags have been written into a live or local private env file.

Scoped deploy command ONLY after verification and approval:
`firebase deploy --only functions:enterprise-recovery:saveMyProfileV2 --project kutchmuslimcommunity-12f45`

## Tests
Node v22.16.0: focused existing + added callable tests 71/71 PASS; checked-in `npm test` suite 567/567 PASS. Mock Firestore/Auth tests are not emulator, live data, Android compilation or production authorization evidence. No Android SDK/Gradle build was run. Verify on Windows with `./gradlew.bat :app:assembleDebug` (PowerShell uses `.\gradlew.bat`). After approval, test supported edits on one verified account, reopen/reload, verify field-wise values read-only, test shared-mobile independent account and stale edits, reject identity/role/family changes, and verify projections. Restore test values through supported workflow. Do not touch Family Tree.
