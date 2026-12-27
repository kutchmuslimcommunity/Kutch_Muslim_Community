# Step 27 — UI separation for Publish, Religious Directory and Family Tree

**Baseline:** Step 26 complete Kotlin project, 13 November 2026. **Scope:** Refactoring of Compose presentation only, with existing Firebase behavior and screen navigation preserved. No production Firebase changes.

## Code changes

| Feature | Presentation (new file) | Coordinator (updated) | Existing behavior deliberately preserved |
|---|---|---|---|
| Publish | `features/publish/PublishUi.kt` | `KmcPublishScreen.kt` | Death/Job/Event tab fields, draft retention, owner submissions, member lookup, optional photo, approval workflow, edit and deletion; backend callable names unchanged |
| Moderator Review | `features/publish/PublicationReviewUi.kt` | `KmcPublicationReviewScreen.kt` | Reviewer-only access, death identity confirmation, rejection reasons, backend review callable |
| Religious Directory | `features/religious/ReligiousUi.kt` | `KmcReligiousScreen.kt` | Masjid/Madresa listing, filters, prayer time details, add/edit and explicit-clear controls, GPS directions; seven-day cache source unchanged |
| Family Tree | `features/family/FamilyTreeUi.kt` | `KmcFamilyTreeScreen.kt` | Consent-aware, bounded server family data, loaded-member search, relationship grouping and expandable diagram |

New debug-only `KmcStep27UiPreviews.kt` includes three sample design previews (Publish Gujarati, Family English, Masjid English). All are debug-only and **not real data**.

`tools/verify_ui_separation.py` expanded to cover five additional rendering boundaries (four features, two Religious components). `tools/step27_contract_test.py` adds six tests checking private callables, editor behavior, Home feature order, and UI/Firebase separation. An **outdated offline security test** now inspects `PollsRepository.kt` rather than incorrectly expecting Firebase methods to be embedded in `KmcPollsScreen.kt`. It changes only the test, not polling behavior.

## Architecture boundaries

- `*Ui.kt` files own Compose controls, fields, dialogs and screen presentation; none imports Firebase, `Intent` or `Uri`.
- `*Screen.kt` files coordinate screen state, Firebase requests, native picker/directions actions, error handling, and calls into the UI components.
- Existing `FamilyRepository.kt`, `ReligiousData.kt`, backend Functions, Firestore/Storage rules, navigation and approved Home feature-grid layout remain **unchanged**.
- **Future improvement:** Move remaining Firebase calls out of `KmcPublishScreen.kt` and `KmcReligiousScreen.kt` into dedicated repositories/ViewModels; the present refactor isolates visuals but does not yet make every screen conform to full MVVM separation.

## Actual verification run in this environment

- Backend `npm test`: **215 passed / 0 failed**.
- Backend `npm run check`: **passed**.
- Staging offline security/contract checks: **30 passed / 0 failed** (after correcting the stale Polls test).
- Staging JS syntax test: **passed**.
- UI separation guard: **6 previously isolated groups + 5 additional presentation boundaries pass**.
- Step 27 contract tests: **6 passed**.
- Kotlin CLI domain-only compilation (`FamilyGraph.kt`, `HomeFeatureCatalog.kt`, `HelpModels.kt`): **passed**.
- Kotlin declared Cloud Function names vs local exports: **26/26 matched** (static only).
- `./gradlew :app:assembleDebug --offline --no-daemon`: **blocked before compilation**: `UnknownHostException: services.gradle.org` while downloading Gradle 9.6 distribution. Java 21 is available; Android SDK/Gradle distribution unavailable here. Compose/Kotlin source has **not** been compiled by the Android Gradle Plugin.
- Firebase Rules Emulator, real OTP on device, actual Compose previews, release AAB, Google Play: **not executed**.

## User-approved 10 Home features (unchanged)

1. Job; 2. Matrimony; 3. Emergency (Blood, Ambulance); 4. Assistance (Doctors, Lawyers, Legal); 5. Family Tree; 6. Publish (Death, Job, Event); 7. Masjid / Madresa / Trust; 8. Members; 9. Loan; 10. Donations.

**Known limitations:** Trust has an unavailable-state tab and no approved backend; Lawyers and Legal use the same controlled directory; Loan and Donation are deferred. Admin/Safety modules and other major native screens need completion/verification. Religious institutions still write to Firestore directly and may be blocked by staging rules; do not claim those saves work until tested. Basic census registration, first-use OTP linking and restricted release backend require real staging/physical-device verification. Initial mobile-number password is user-selected but predictable and requires additional abuse protections.

## Next (Step 28)

1. Run Android Gradle 9.6 with JDK 21 and Android SDK 37 on user's Windows PC / accessible CI; fix the actual compiler errors from the full build.
2. Run Firebase Emulator allow/deny tests on a separate demo/staging project; reconcile and deploy staging services safely; verify end-to-end member registration, OTP activation, Profile and Publish workflow.
3. Continue separating remaining visual screens, especially Specialized Profiles, Login, Registration, Recovery and Home UI; retain approved designs.
4. Finish distinct Trust and Legal service definitions and the remaining functional modules per the Word specification before release.
5. Release acceptance requires successful APK/AAB builds, actual Firebase behavior, real low-end physical-device testing, security review and Google Play compliance; **application is NOT production-ready**.

**Privacy:** No production Firebase deployment, rule update or member-data mutation.
