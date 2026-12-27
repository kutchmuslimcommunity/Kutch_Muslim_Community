# KMC V31 — Profile architecture cleanup

Base: V30 Profile restructuring. Existing Kotlin package and navigation entry signature preserved. All original root Profile Kotlin files relocated or split; there are no loose Kotlin files at the Profile root. Do not overlay this ZIP onto old source, as obsolete paths would survive. Extract separately and compare newer local edits, or back up and replace only the Profile directory and relevant tests. Preserve private configuration, Firebase project, and live data.

## Architecture
- main: screen, ui, state, controller, logic, model, validation, data.
- specialized: career, matrimonial, doctor, lawyer, political, samajik, other, common. Individual screen/UI/schema; career and matrimonial structured records have separate UI and validation.
- common: bilingual, UI, logic, model, media, privacy, data. Firebase access split into main profile, photo, specialized read, matrimonial visibility, and shared atomic save. Existing shared controller/state/repository facade and backend atomic save retained deliberately; no duplicate per-type Firebase implementations or redundant ViewModels. Physical folders use the original package for compatibility.
- Existing specialized eligibility, fields, UI, Firebase paths and callables unchanged. Family Tree, Registration, Authentication, and production backend unchanged. No deploy or data mutation.

## Verification
- Source files: 65 to 90, root Kotlin files 32 to 0.
- 38 obsolete paths removed, 66 added, 3 modified before adding this report, 789 unchanged file entries. File counts include test and verification files.
- 58 Node profile policy/callable tests passed, using local test harnesses, no Firebase deploy.
- 29 standalone JVM checks passed using actual production Kotlin logic (kotlinc 1.9.0); not Android build or JUnit runner. See tools/profile-verification/run.sh.
- Corrected existing illegal expression-bodied parseDate explicit-return syntax without changing date rules. Updated one stale career private-draft test to match existing backend policy (incomplete history may save privately); added four JUnit date tests, Android JUnit execution pending. Existing V30 identity logic retained, not a security certification.
- Full Android compilation, device verification and Firebase end-to-end testing pending (no Android SDK configured here).

## Removed old paths
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/BilingualProfileInput.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/BilingualProfilePreview.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MainProfileSaveValidation.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberPrivacyConsentCard.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberPrivacyConsentRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberPrivacyConsentUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileChromeUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileEducationTabUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileFamilyTabUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileFormUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileIdentity.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfilePersonalTabUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileQuickPreferencesUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/PrivateProfileThumbnailController.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/PrivateProfileThumbnailUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/PrivateThumbnailRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfileBilingualFields.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfileDatePicker.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfileFields.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfileModelsAndRules.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfilePhotoEditor.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/ProfileRapidPreference.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedMediaContent.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedMediaPaths.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedMediaUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedPrivateMedia.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileContent.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchema.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredContent.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredRules.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/data/MemberProfileFirebaseDataSource.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/MemberProfileController.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/MemberProfileEffects.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/MemberProfileSaveLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/MemberProfileState.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/MemberProfileUi.kt`

## Added paths
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/bilingual/BilingualProfileInput.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/bilingual/BilingualProfilePreview.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/bilingual/ProfileBilingualFields.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/data/MemberProfileRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/data/ProfileSaveFirebaseDataSource.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/logic/ProfileDateLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/media/PrivateProfileThumbnailController.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/media/PrivateProfileThumbnailUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/media/PrivateThumbnailRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/media/ProfileImageLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/media/ProfilePhotoCropUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/media/ProfilePhotoFirebaseDataSource.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/model/ProfileDocumentValues.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/privacy/MemberPrivacyConsentCard.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/privacy/MemberPrivacyConsentRepository.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/privacy/MemberPrivacyConsentUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/ui/ProfileColors.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/ui/ProfileDateMask.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/ui/ProfileDatePicker.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/common/ui/ProfileFields.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/controller/MemberProfileController.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/controller/MemberProfileEffects.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/data/MemberProfileFirebaseDataSource.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/logic/MemberProfileSaveLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/logic/ProfileEligibilityLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/logic/ProfileFieldOptions.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/model/Dependent.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/model/DependentDocumentMapper.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/screen/KmcMemberProfileScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/state/MemberProfileState.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileChromeUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileEducationTabUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileFamilyTabUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileFormUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfilePersonalTabUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileQuickPreferencesUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/MemberProfileUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/ui/ProfileRapidPreference.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/validation/MainProfileSaveValidation.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/main/validation/MemberProfileIdentity.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/career/CareerExperienceLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/career/CareerRecordsUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/career/CareerRecordsValidation.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/data/SpecializedProfileFirebaseDataSource.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/logic/SpecializedFieldVisibility.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/media/SpecializedMediaContent.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/media/SpecializedMediaPaths.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/media/SpecializedMediaUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/media/SpecializedPrivateMedia.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/model/LegacySpecialFields.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/model/SpecializedFieldModels.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/model/SpecializedProfileModels.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/model/SpecializedProfileSchema.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/model/SpecializedRecords.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/ui/SpecializedFieldLabels.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/ui/SpecializedProfileContent.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/ui/StructuredRecordInputsUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/validation/SpecializedProfileValidation.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/common/validation/SpecializedStructuredRules.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialChildrenLogic.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialChildrenUi.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialFirebaseDataSource.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/MatrimonialRecordsValidation.kt`
- `app/src/test/java/com/kutchmuslim/enterprise/features/profile/ProfileDateLogicTest.kt`
- `tools/profile-verification/ProfileArchitectureChecks.kt`
- `tools/profile-verification/run.sh`

## Modified paths
- `app/src/test/java/com/kutchmuslim/enterprise/features/profile/SpecializedStructuredRulesTest.kt`
- `functions/profile_bilingual_save.test.js`
- `functions/profile_save_policy.test.js`
