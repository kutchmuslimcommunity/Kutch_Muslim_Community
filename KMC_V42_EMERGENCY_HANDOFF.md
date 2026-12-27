# KMC V42 — Emergency dynamic filters and photo transport
Baseline: V41 Emergency project. Keep Firebase project kutchmuslimcommunity-12f45, region asia-south1, codebase enterprise-recovery. No live deployment, database or Storage data edits.

## Changes
- Three compact, same-row Blood Group / Taluka / City-Village dropdowns. No Apply or Reset; each choice reloads the filtered directory immediately. All remains available in each menu to clear that field. The other two choices restrict each menu. Blank data does not become a selectable value. V41 donor cards, stats, header and ambulance UI unchanged.
- Availability tuples use a separate authenticated/App Check protected, cursor-paginated mode of listCommunityCensusDiscoveriesV3. Each page revalidates current canonical eligibility using the existing directory checks and returns distinct blood group/taluka/city combinations only, without names, identifiers or phones. The Android state aggregates the entire directory before enabling filters, not merely the currently loaded 20 donors. If a selection disappears on a successful refresh, clear the stale combination. Filtered empty scan pages advance automatically to the first match or end; existing normal pagination remains.
- Trade-off: availability collection performs a bounded 75-projection scan per request, sequential pages on entry or explicit refresh. This keeps exact source-validation semantics but can add time/Firestore reads on very large directories. A maintained, eligibility-consistent facet index should replace this before very large scale. The donor list loads independently; filter choices are disabled until available. No fixed catalog fallback on failure.
- Donor photos: previously authorized exact-path JPEG objects with generic/missing metadata now have a bounded generation-pinned inline fallback (max 256 KiB; JPEG markers checked; never sign unknown metadata). Standard JPEG signed transport and versioned thumbnails retained. Failed photo requests are logged with safe fixed codes, partial failures are retried, and cached valid prior references are preserved on transient non-authorization failures. Current photo sharing policy remains intact. No extra manual approval. A historical private photo without informed blood-directory sharing is not made public: the donor can use the existing Contact for Blood Donation Yes choice with its disclosure or ordinary informed photo save; an absent photo needs uploading. Explicit opt-outs are respected. Actual cause of the reported missing photo is unconfirmed without live logs.

## Apply
Back up and merge the full archive into the existing project (do not create another project), or extract the patch at the project root if already on V41. From existing root in PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
firebase deploy --only "functions:enterprise-recovery:listCommunityCensusDiscoveriesV3,functions:enterprise-recovery:getBloodDirectoryPhotosV1" --project kutchmuslimcommunity-12f45
.\gradlew.bat :app:installDebug
```

If V39's registration/preference/photo-save functions were never deployed, deploy those per V39 handoff too. Maintain existing .env flags. Test both languages, all three menus, All selection, a rare group beyond page 1, a city within one taluka, no-match behavior and refresh after opt-out. Check both tabs and Call. Test an already authorized donor photo, an older private photo, missing object, app restart and account switch. If photos are still absent:

```powershell
firebase functions:log --only getBloodDirectoryPhotosV1 --project kutchmuslimcommunity-12f45
adb logcat -d -s KMCBloodPhoto
```

Look for revision V42 and aggregate noAuthorizedPath, missingObject, invalidMetadata, signingFailed, legacyInline, ownerMismatch, returned, and failed counts. Do not share signed URLs or member identifiers. A result with noAuthorizedPath is not a transport failure. No live validation or device performance verification here.

## Verification
Configured backend suite: 757/757 passed. npm run check passed. Seven isolated Kotlin facet checks passed using kotlinc (not a full Android compilation). Android SDK unavailable; full Gradle build, actual device UI, live authorization, photo rendering and timing remain unverified. Jobs/Matrimonial/Family Tree source unchanged. Shared directory callable changes are blood-only; all other request behavior is retained.

## Changed and added source files
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodModels.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodPhotoRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodUi.kt`
- `functions/blood_directory_photos.js`
- `functions/census_directory.js`
- `functions/census_directory_policy.js`
- `functions/package.json`
- `app/src/main/java/com/kutchmuslim/enterprise/features/emergency/Blood/BloodFacetOptions.kt`
- `functions/blood_directory_v42.test.js`
- `functions/blood_photo_transport.js`

1448 unchanged file entries; 9 modified; 3 added; no removed source files.
