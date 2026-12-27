# Kutch Muslim Community 2.0 — Native Registration Page

## Apply these files

Extract the ZIP into the root of your existing native Android project:

`C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`

**Overwrite only matching paths.** Do not delete your existing project. The archive contains complete changed/new files (not snippets). It contains no Login screen changes and no Firebase keys.

### Modified existing files

- `app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt`
- `core/authentication/build.gradle.kts`

### New files

- `app/src/main/java/com/kutchmuslim/enterprise/features/registration/KmcRegistrationScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/registration/RegistrationCatalog.kt`
- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/RegistrationRepository.kt`
- `core/localization/src/main/res/values/strings_registration.xml`
- `core/localization/src/main/res/values-gu/strings_registration.xml`

## Build

From project root, in Windows PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

## Design and behavior

- Five responsive steps: personal, family, location/Samaj, education/work/dependents, and review.
- English/ગુજરાતી toggle directly in Registration; changes labels without resetting form input.
- Bundled original Flutter catalog: ten Talukas and 948 village entries (including Other entries), Samaj, education, Islamic education, occupation, disability and income options.
- Searchable bilingual dropdown menus. Some village Gujarati phonetics are **unverified suggestions**, not authoritative translations.
- Other fields accept English or Gujarati input, offer editable phonetic counterpart, save labels in both languages, and mark unverified translations for later review.
- Client reads legacy `catalogs` and native `registration_catalogs`; custom entries mirror into an existing expandable legacy catalog when its document is present.
- Optional gallery image/camera preview, photo upload to Firebase Storage if configured.
- Parents/spouse member lookups and dependent ID lookups depend on Firestore access. Dependent relationships remain **pending**, not verified or assigned without member confirmation.
- Firebase Auth account creation uses `memberId@kutchmuslim.com` and the registered mobile as the initial password, matching the existing Login flow. Records are stored in `users/{uid}`.

## Important development-only limitations

1. This is an Android **development implementation**, not production-ready onboarding. A secure, server-authorized registration function, verified phone ownership, App Check, abuse protection, restricted Firestore/Storage rules and catalog moderation are required before public release.
2. Firebase Storage must be configured for photo upload. Registration can succeed if only the optional photo upload fails.
3. Local gallery and camera selection is implemented, but `TakePicturePreview` produces a preview bitmap, not a high-resolution camera photo.
4. New catalog values use a best-effort compatibility mirror into existing Flutter catalogs; an authoritative shared catalog service should replace client-side writes before release.
5. The archive has been reviewed for XML parsing and catalog Kotlin syntax. A **full Android Gradle build could not be performed in this environment** because Android SDK/Gradle build dependencies are unavailable here. Build/install on your existing Windows workstation and share the first exact error if there is one.
