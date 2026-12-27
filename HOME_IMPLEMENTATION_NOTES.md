# Native Home — Kutch Muslim Community 2.0

Created November 10, 2026. Based on the latest native Contact & Consent build and the original Flutter home_screen.dart, main_wrapper_screen.dart, and home widgets.

## Changes

- Replaced the placeholder Home demo with `KmcHomeScreen` in the existing Navigation3 router.
- Preserved Login, Registration, Profile, specialized directory, session restore, English/Gujarati language setting, and logout cache clearance.
- Original Flutter layout sections: member welcome card; approved news/events; community statistics and filters; nine service buttons in the same order; Home menu; prominent Safety shortcut.
- Colored system emoji icons give an illustrated appearance without external image dependencies. The exact 3D look depends on the Android device's emoji font.
- Read-only Firestore listeners retrieve `users/{uid}` and approved `news` with local Firestore caching.
- Statistics use the existing `getCommunityStatistics` callable in `asia-south1`; no client scan of members and no fabricated counts.
- Implemented Profile, Matrimonial specialized directory, Career specialized directory as explicit alternative to unbuilt Jobs page, Language and Logout navigation.
- News cards open a readable detail dialog, and filtered statistics can be refreshed.

## Still to implement (these native screens do not yet exist)

- Jobs vacancy listings (only Career profiles directory is currently present)
- Help, Loans, Publish, Donation, Family Tree, Masjid directory/timings/distance, Members, Safety Tracking, Guarantor, Polls
- Role/claims-gated Admin Desk page (not exposed until verified server permission workflow exists)
- Firebase directory/rules/function staging validation, full offline Home data sync beyond Firestore built-in news cache

The Home buttons for unimplemented modules display an honest feature-status dialog rather than navigating to the wrong page. The nearest-masjid welcome panel displays an unavailable state; it does not invent a location, distance, or prayer time.

## Source changes

- `app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeComponents.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeModels.kt`
- `app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeRepository.kt`
- `app/src/test/java/com/kutchmuslim/enterprise/features/home/HomeModelsTest.kt`

## Local verification

`./gradlew.bat :app:assembleDebug`

`./gradlew.bat :app:testDebugUnitTest`

These Gradle tasks, emulator tests, and live Firebase calls were NOT run here. They require the user's Android SDK, configured Gradle and Firebase environment.
