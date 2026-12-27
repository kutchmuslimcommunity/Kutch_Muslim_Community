# Specialized profiles — Career, Matrimonial, Member, Political, Other

Updated: 2026-11-10

## Install

Use only these changed files when your locally working project has newer edits:

1. `app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt` — existing Profile entry point, now delegates specialized UI to a new composable; includes load retry and validation before save.
2. `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchema.kt` — NEW: bilingual stable dropdown IDs, conditional fields, validation and sanitization.
3. `app/src/main/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileContent.kt` — NEW: polished categorized form cards and localized controls.
4. `app/src/test/java/com/kutchmuslim/enterprise/features/profile/SpecializedProfileSchemaTest.kt` — NEW: JUnit unit tests for form rules.

All other source files and the current Firebase document paths were left unchanged.

## Experience

- Fixed Profile bottom navigation remains Personal / Family / Professional / Specialized.
- Specialized top categories remain Career, Matrimonial, Member (Samajik), Doctor, Lawyer, Political and Other based on applicability.
- Professional dropdowns use stable IDs and localized English/ગુજરાતી labels.
- Career: status, industry with conditional Other, employment type, work mode, experience, geographic work scope, salary, availability, skills, preferences, resume URL and privacy.
- Matrimonial: age/gender/marital status from registration, height units, children questions, age-range validation, partner education/location scope preferences and contact privacy. Previous free-text height / partner-age values remain visible until migrated manually.
- Member: nature of community involvement, organization, responsible area, optional formal designation, contribution and verification request.
- Political: role, organization, area, election-year conditional on being elected, and verification request. Self-reported fields do not confer admin privileges.
- Other: service category (including conditional Other name), title, description, skills, geographic coverage, availability, optional contact and privacy.
- Doctor and Lawyer retain their registration and area-of-practice fields and are also rendered with the new reusable form.
- Save Changes uses existing `users/{uid}/specializedProfiles/{type}` documents, merges new data and records only a review request; it does NOT grant verification or publication rights.

## Tests

An isolated Kotlin test of the pure specialized schema was compiled and executed locally: 11 assertion checks passed.
The Android build, Gradle JUnit suite, Firebase integration and device tests were NOT run here because this environment lacks the configured Android SDK and Gradle dependencies. Run these on Windows:

```
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

## Privacy / backend limitations

UI form preferences **are not access-control rules**. Protect subcollections using Firebase Security Rules, implement server-side verification/moderation and avoid public exposure of political affiliation, matrimonial preferences, and contact details without proper consent.

Community listing and verification are REQUESTS ONLY. No backend moderation workflow, public directory, approval logic or automatic contact release is implemented by these changes. Optional extra matrimonial photo uploads are not part of this increment.
