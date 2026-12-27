# KMC 2.0 V34.0 — Matrimonial Profile redesign

Baseline: V33.9 complete archive, same native app and Firebase project `kutchmuslimcommunity-12f45`, `asia-south1`, functions codebase `enterprise-recovery`.

## Changes
- Read-only main profile identity header and expandable Height and Employment, About Me, Partner Preferences, Family Details, Contact and Photos, Previous Private Notes sections. Dark text, bilingual labels, searchable fixed single-select choices, optional clear, compatible partner ages, conditional region, earnings and family fields. Old private text remains private. New explicit public About/Expectations fields, 400 chars, with English/Gujarati counterparts when available. Public text rejects obvious contact/ID/email/link patterns; no automated check can prevent all sensitive prose. Do not enter family identifiers or contact information in public text.
- Ordinary eligible owner Save is the publication action, no review, photo or contact approval gate, minimum profile completeness gate or extra publication button. New owner Save marker; legacy clients preserve old draft behavior. Save stays in Matrimonial; pending server acknowledgement distinguished from success. Existing eligible census-only listings do not require activation. Verified adult/identity ownership and life/access checks still apply. Ineligible or opted-out records do not receive fresh directory projections. Directory is cache-first and paginated, not global realtime; previously cached public data may persist until a refresh. Prior private text, income, family/children data, raw media paths and phone numbers excluded from the new directory response. Actual contact/photo grants remain separately authorized. New specialized fields exposed in directory detail via bounded per-page overlay; no full collection scan.
- Scoped changes to shared profile save/controller/bilingual helpers for matrimonial; no Career source, Family Tree, Registration or Auth file edits. No live deployment or data mutation. Do not deploy rules wholesale. Existing matrimonial photo write gate remains staging-only; photo upload/live authorization is not verified. Custom education/location free-text notes remain private; fixed dropdown choices are reusable and localized; no new shared matrimonial catalog added.

## Verification
- `npm test`: 699 passed (690 existing + 9 new Matrimonial tests).
- `npm run check`: passed, includes new files.
- `node --test career_default_sharing_v338.test.js job_candidate_photo_policy.test.js`: 9 passed separately.
- Android SDK/device/live Firestore not available in this environment; Android compilation, installation, actual save, media operation, and end-to-end directory freshness require verification. No production readiness or 100M scale claim.

## Install/verify
Back up current Windows project and compare local changes. Merge changed source only; preserve `functions/.env.kutchmuslimcommunity-12f45`, local.properties, keystores and existing configuration. Do not overwrite working local credentials. Existing V33.9 main profile production environment flags must remain enabled; do not change Career flags or deploy unrelated functions. Review live Firestore/Storage owner-only access first.

From `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`:

```powershell
cd functions
npm test
npm run check
cd ..
.\gradlew.bat :app:assembleDebug
```

After successful Android build, source/data backups and verification of live security rules, deploy only the updated callables:

```powershell
firebase deploy --only "functions:enterprise-recovery:saveMyProfileV2,functions:enterprise-recovery:listCommunityCensusDiscoveriesV3" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```

Device checklist: owner load missing/existing document; both languages; clear/select heights, age and region; conditional family fields; save with optional fields blank; server acknowledgement remains on profile; second authorized account refresh sees only permitted public fields; phone/photo/child/private text excluded; opt out suppresses fresh results; offline pending saves retry; wrong-owner read/write denied; Career, Family Tree, Registration/Auth smoke test. Do not erase app data to install. Existing device and Firebase behavior unverified.

## Changed source paths
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/matrimonial/MatrimonialFirebase.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/matrimonial/matrimonialUI.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/bilingual/ProfileBilingualFields.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/data/ProfileSaveWorker.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/controller/MemberProfileController.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/controller/MemberProfileEffects.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/logic/MemberProfileSaveLogic.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/state/MemberProfileState.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileUi.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/data/SpecializedProfileFirebaseDataSource.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/logic/SpecializedFieldVisibility.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/media/SpecializedMediaContent.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/media/SpecializedMediaUi.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/validation/SpecializedProfileValidation.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialChildrenUi.kt`
- added: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialChoiceUi.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialProfileLogic.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialProfileUi.kt`
- modified: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialRecordsValidation.kt`
- added: `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialValidationV34.kt`
- modified: `functions/census_directory.js`
- added: `functions/matrimonial_directory_overlay.js`
- added: `functions/matrimonial_listing_fields.js`
- added: `functions/matrimonial_owner_save_policy.js`
- added: `functions/matrimonial_v34.test.js`
- modified: `functions/package.json`
- modified: `functions/profile_save.js`
- modified: `functions/profile_save_policy.js`
- modified: `functions/specialized_projection.js`
