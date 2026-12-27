# Specialized profiles — native Android update (10 November 2026)

Source baseline: Kutch Muslim Community Specialized Simple UI project, 10 November 2026.
This version preserves existing navigation, Profile theme, bilingual labels and Firebase document locations.

## Completed in client source

- Career: fresher/experienced conditional fields, editable multiple education and employment records, date-wheel inputs, overlapping-month experience calculation, private PDF CV choose/replace/view/remove (5 MB maximum), current salary private field, certifications, languages and work preferences. Saving an eligible changed Career profile writes `status=published` to its owner document. Public Jobs discovery still requires server integration and `lookingForJob=Yes` enforcement.
- Matrimonial: canonical member summary, main profile photo preview, up to three additional privately stored portrait photos, immediate upload/remove, explicit photo-consent dropdown, conditional current-income, children age/gender records, partner preference dropdowns (including applicable Other), and deliberate Publish/Hide actions. Editing and saving resets status to draft so changes are not automatically published.
- Member/Political: previous dropdown and role fields retained without giving self-reported designations administrator, verified, or appointed authority.
- Doctor, Lawyer, Other: existing specialized forms and conditional dropdown behavior retained.
- Shared white dropdown UI and existing fixed Profile bottom tabs preserved.

## Data and storage

- Firestore: `users/{uid}/specializedProfiles/{type}`.
- CV: `specialized_profiles/{uid}/career/resume_<uuid>.pdf`; stored as an owner-only Storage path `cvUrl`, NOT as a public download URL.
- Extra images: `specialized_photos/{uid}/photo_<uuid>.jpg`; `photoUrls` contains protected paths, not token URLs. Maximum 3 additional images.
- `educationRecords`, `employmentRecords`, `childrenDetails` are lists of maps in the corresponding specialized profile document.
- Attachments are persisted immediately when their upload succeeds, independently from the Profile's Save Changes button. Cancel does not undo an attachment already uploaded. Other fields follow Save Changes.

## Verification

- Kotlin pure-rule logic compiled with local `kotlinc` and 18 smoke assertions passed (eligibility, conditional fields, experience overlap, education and employment requirements, children information).
- Android Gradle build **blocked**: Gradle 9.6.0 cannot be downloaded from services.gradle.org in this environment. No APK or device tests were completed.
- The included JUnit source must still be run on the user's Windows setup.

## Production backend requirements — NOT completed by UI source alone

1. Storage rules must authorize only the signed-in owner for private CV/photo paths. Never allow unauthenticated or directory users to fetch private files directly.
2. Firestore rules must enforce owner writes, reserved verification/appointment fields and access restrictions; users must never approve their own position/credentials.
3. Server-side public projections must enforce matrimonial status, consent, Interested in Marriage, and contact privacy. Never expose private children, salaries or CV paths. Ensure Career discovery checks `lookingForJob=Yes`, age, and publication status; dedupe legacy and native records.
4. The native `users/{uid}/specializedProfiles` document paths differ from the older Flutter specialized collections; directory adapters/Cloud Functions must be implemented or verified before claiming cross-app publication.
5. Server-side validation/step-up OTP remains required for changes to protected canonical identity and family data.

## Windows checks

`./gradlew.bat :app:assembleDebug`
`./gradlew.bat :app:testDebugUnitTest`

Then test: existing signed-in member, Career fresher/experienced + save/refresh, PDF upload/view/replace/remove, Matrimonial draft/Publish/Hide + consent + 3 extra photos, offline/reconnect, and Firestore/Storage permission failures.
