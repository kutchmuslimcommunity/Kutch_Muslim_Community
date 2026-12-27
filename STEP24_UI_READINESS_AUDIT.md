# Step 24 — UI readiness and separation audit

Date: 2026-11-13
Baseline: Step 23 complete native Kotlin ZIP. Scope: source inspection and four targeted, non-destructive UI separations. No live Firebase changes.

## Clear answer: Are all pages and functions ready?

**No.** Main screen source exists for many modules, but source presence is not runtime completion, deployed-backend verification or Google Play readiness. The application has never passed a full native Gradle build or the Firebase Emulator + SMS/device release gates in this environment. Do not claim the pages are final or complete.

## Approved UI standards to preserve

- Home screen's finalized layout and screenshot remain untouched.
- Login, Registration, Recovery and Main/Specialized Profile designs remain untouched in this step.
- Other member pages retain the shared `MemberScreen` blue gradient header, left Back arrow, centered localized title and right Home button.
- English and Gujarati labels; bounded lists, accessibility, compact phone layouts, no fake production records. Only design-time previews use sample text.
- Do not change business logic while improving visual styles. Data/auth operations must never be placed in `*Ui.kt`.

## Source-level screen and feature matrix

| Feature | Native screen | UI/backend separated? | Functional status / missing evidence |
|---|---|---|---|
| Login + first activation | Yes | No — large mixed controller/composables | First-OTP workflow implemented in staging source; unverified on Android and with real SMS; activated sign-in also unverified |
| Census Registration | Yes | Partially — several UI components extracted | 2,639-line main screen; intake/approval staging functions not deployed or verified; more extraction needed |
| Password Recovery | Yes | No — 1,101-line mixed screen | Backend write path and end-to-end real-phone testing remain release blockers |
| Home + community statistics | Yes | Partially — `HomeComponents` and repository | Approved visual reference is preserved; statistics deployment/real data and nearby prayer behavior not verified |
| Main + Specialized Profile | Yes | Partially — UI components/schemas split, main screen still 2,447 lines | Server Save/media policies exist; not fully integrated or device verified; editing flows still coupled |
| Jobs | Yes | **Yes — Step 24** | New `JobsUi.kt` / `JobsModels.kt` presentation contract; callable staging and real use unverified |
| Updates | Yes | **Yes — Step 24** | `UpdatesUi.kt`; currently reads approved `news` via Firestore; staging rules/index/query verification pending |
| Polls | Yes | **Yes — Step 24** | `PollsUi.kt` + `PollsRepository.kt`; backend poll flow staged, admin management UI not finished |
| Members/Leadership | Yes | **Yes — Step 24** | `LeadershipUi.kt` + models; published records/consent and role authorization require staging verification |
| Help/Emergency | Yes | No — UI and ambulance callable mixed | Server directories staged; complete workflows and device checks pending |
| Publish + moderator review | Yes | No — UI/backend mixed | Moderation and publication flow staged; actual submit→approve→Home/Jobs requires integration tests |
| Family Tree | Yes | No — graph load and visuals mixed | Read/navigation present; full add/edit/link workflow parity and privacy verified testing absent |
| Masjid/Madresa | Yes | No — forms and direct Firestore writes mixed | Permission/rules integration, edit/save consistency, cache and physical-device geo test pending |
| Feedback | Yes | No — Firestore reads/writes embedded in composable | Requires server-authorized feedback workflow and staging permission tests |
| Specialized Directories | Yes | Partially — repository/contact UI split | Filters/contact permissions and staging backend/device flow not validated |
| Safety Tracking / Admin Desk | No completed native screen in this snapshot | Not applicable | Intentionally outside current agreed migration scope; must not be presented as functional |
| Loan / Donation | Deferred | Not applicable | Home shortcuts still show unavailable states; must be handled before a truthful public release |

**The statuses above are inspection findings, not a claim of successful Android compilation or verification.**

## Step 24 source changes

Preserved all `Kmc...Screen` public entry functions and navigation contracts. Created the following independent presentation files:

- `features/jobs/JobsUi.kt`, `JobsModels.kt` — new themed vacancies UI; `KmcJobsScreen.kt` orchestrates the paginated callable.
- `features/polls/PollsUi.kt`, `PollModels.kt`, `PollsRepository.kt` — voting UI receives callbacks; all callable invocations moved from UI to the repository/coordinator.
- `features/content/UpdatesUi.kt`, `UpdatesModels.kt` — news layout separate from the existing Firestore query.
- `features/members/LeadershipUi.kt`, `LeadershipModels.kt` — groups and card designs independent of server fetching and pagination.
- `src/debug/.../KmcFeatureUiPreviews.kt` — four self-contained design-time previews, never included in production build.
- `tools/verify_ui_separation.py` — fast offline CI/static guard for these four features.

Step 24 is **partial** progress toward the user mandate that *every* page separate UI and functionality. Other screens remain due for extraction and must not be described as complete.

## Recommended next UI isolation order

1. Help/Emergency + Feedback (security-sensitive actions currently embedded in composables).
2. Publish + Moderator Review (submission/approval state and photo selection).
3. Masjid/Madresa + Family Tree (complex dialogs, state, direct writes and privacy requirements).
4. Specialized Directories, Profile, Registration, Recovery and Login (larger files, preserve approved UI 1:1).
5. Home state coordinator extraction last, preserving the screenshot exactly.

Each feature should end with `XxxUi.kt` (Compose visual-only), `XxxScreen.kt` or ViewModel (state/events), `XxxRepository.kt` (Firebase/DB/network), `XxxModels.kt` (presentation-safe immutable contracts), bilingual strings, preview variants and automated tests.

## Actual checks completed

- `python tools/verify_ui_separation.py`: PASS — four isolated screen contracts; no Firebase/Intent/HTTP calls in new UI files.
- `kotlinc` compile of the four pure model files: PASS.
- `cd functions && npm test`: PASS — 202 backend tests, unchanged from Step 23.
- Full Android Gradle assemble, Firebase Emulator permission suite, real-device screenshot and Google Play AAB: **NOT EXECUTED / NOT VERIFIED** (Android SDK and Gradle distribution unavailable in this runtime).

## What to do next

- Continue extracting UI from remaining screen files; never replace approved screens with generic templates.
- Run actual `:app:assembleDebug`, `:app:assembleRelease` and Firebase emulator rules/security tests on the Windows development workstation or an authenticated build service with dependencies.
- Use Android Studio `@Preview` for Jobs/Polls/Updates/Members to adjust styles without Firebase and inspect both English and Gujarati on narrow devices. Real rendering/screenshots still need runtime execution.
- Deploy to **isolated staging only**, test OTP, census, directory, media and publishing end-to-end, then decide production cutover.

### Commands

```powershell
python .\tools\verify_ui_separation.py
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step23_windows.ps1 -GradleZip "C:\Gradle\gradle-9.6.0-bin.zip"
```

This audit does **not** imply release readiness.
