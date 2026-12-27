# KMC 2.0 — UI Architecture Pass 28 | Audit & Source Refactoring

**Baseline:** App-Wide Logic Pass 27 complete project ZIP. **Date:** 15 November 2026.

## Direct answer
The previous complete ZIP already contained the existing app screens and visual assets. It was **not fully architecturally separated**, nor fully device-tested. This pass preserves the prior Home/Login/Registration/Profile/Safety layout and extracts several mixed UI, state and Firebase concerns. **Not all pages are certified complete.**

## Confirmed improvements delivered in the source

- **Career and Matrimonial directory:** 226 lines of screen layout moved to `SpecializedDirectoryUi.kt`, retaining search, filters, cards, profile dialog, contact request and pagination controls. `KmcSpecializedDirectoryScreen.kt` now manages state and callbacks, with a generation/account guard against late directory results.
- **Profile privacy:** `MemberPrivacyConsentUi.kt` is pure UI, while `MemberPrivacyConsentRepository.kt` owns UID checks and callable writes; the existing card coordinates state.
- **Private specialized media:** CV and optional-photo layout moved to `SpecializedMediaUi.kt`; thumbnail rendering separated into `PrivateProfileThumbnailUi.kt`, loader/revocation in `PrivateThumbnailRepository.kt`, and state in `PrivateProfileThumbnailController.kt`.
- **Publish and reviewer:** `PublicationRepository.kt` now owns Firebase Functions/Storage/Auth for submissions, photo attachments, lookup, deletion and reviewer claims. `PublicationReviewRepository.kt` handles reviewer decisions. The coordinator keeps form validations and visual callbacks. `PublicationDatePickerUi.kt` contains the Android date picker. Publish form state is now scoped to the verified UID.
- **Leadership:** `LeadershipRepository.kt` owns server pagination and response parsing. `KmcLeadershipScreen.kt` is a state coordinator.
- **Updates:** `UpdatesRepository.kt` builds Firestore queries; the screen delegates paging and rendering to existing `UpdatesUi.kt`.
- **Masjid/Madresa/Trust:** `InstitutionSubmissionRepository.kt` owns Auth/reviewer claim/submission, removing direct Firebase calls from the screen coordinator.
- **Safety:** Three confirmation dialogs moved into `SafetyConfirmationsUi.kt`; permission checks, delete batches, GPS location lookup and SOS dispatch remain outside the dialog UI.
- **Architecture guard:** `tools/pass28_ui_architecture_contract.test.cjs` audits every dedicated `*Ui.kt` for direct Firebase access and checks seven repository boundaries. Historical source tests were updated to check their new legitimate locations without dropping permissions/consent expectations.

## Architecture inventory

- 150 Kotlin feature files across 19 directories; 22 `*Screen.kt` files; 40 dedicated `*Ui.kt` files.
- **0** dedicated `*Ui.kt` files import or invoke Firebase directly under the new automated guard. This does not imply every UI fragment has been extracted from the large legacy screen files.

| Feature area | Kotlin files | Screen files | Visual UI files | Composables with direct Firebase usage |
|---|---:|---:|---:|---:|
| admin | 7 | 2 | 2 | 1 |
| auth | 9 | 2 | 3 | 3 |
| bilingual | 4 | 0 | 1 | 0 |
| content | 4 | 1 | 1 | 0 |
| directory | 5 | 1 | 2 | 0 |
| family | 5 | 1 | 1 | 1 |
| feedback | 5 | 1 | 1 | 0 |
| help | 4 | 1 | 1 | 0 |
| home | 9 | 1 | 1 | 1 |
| jobs | 3 | 1 | 1 | 0 |
| members | 4 | 1 | 1 | 0 |
| polls | 4 | 1 | 1 | 0 |
| profile | 28 | 1 | 8 | 1 |
| publish | 9 | 2 | 3 | 0 |
| registration | 11 | 1 | 1 | 0 |
| religious | 12 | 3 | 4 | 0 |
| safety | 19 | 1 | 8 | 1 |
| settings | 2 | 1 | 1 | 1 |
| shared | 6 | 0 | 1 | 0 |

## Verification results

- Backend tests: **516 passed**.
- Offline security source tests: **32 passed**.
- Existing + new UI/source-contract tests: **215 passed**.
- Debug build attempted with `./gradlew :app:assembleDebug --offline --no-daemon`, failed **before Kotlin compilation**: `UnknownHostException: services.gradle.org`.
- Firebase Emulator staging and physical-device UI/OTP/GPS/SOS tests: **not run**.
- The presence of a page, control or callback is not evidence it has been functionally verified.

## Outstanding and deliberately unchanged

1. The large `KmcMemberProfileScreen.kt` still owns substantial inline Compose layout, field coordination, permission interactions and state; more extraction is needed to fully meet the proposed architecture.
2. Auth recovery screen/state, some navigation and platform dialogs need further separation; actual password-write is intentionally disabled pending isolated OTP verification.
3. Existing `SpecializedContactRequestsDialog` still accepts a repository rather than an immutable UI state model.
4. Screen-by-screen functional checks, bilingual completion (previous audit reported 10 unfinished areas), and complete Firebase Rules Emulator validation are still required.
5. Real Android compilation and physical-device verification are release blockers. No Android build success is claimed.
6. No production Firebase deployment, data mutation, security-rule replacement or feature activation was performed. Loan/Donations remain deferred.

## Full-file delivery

The accompanying **complete ZIP** contains the full Pass 27 project plus Pass 28 changes. The **patch ZIP** contains only new/modified files. The **copy-paste Markdown** provides each changed text file in full with its exact project-relative path. Source layout conventions are preserved.
