# KMC Step 26 — Feature Cards and Tab Navigation

**Baseline:** Step 25 complete native Kotlin source (13 November 2026)
**Scope:** UI and navigation grouping only. Existing Firebase Functions and core repositories are unchanged.

## Approved Home Feature Cards (exact order)

| # | Card label | Function / Tabs | Status |
|--:|---|---|---|
| 1 | Job | Existing Jobs directory | Existing route retained |
| 2 | Matrimony | Existing Matrimonial specialized directory | Existing route retained |
| 3 | Emergency | Blood, Ambulance | Existing Help functions, new grouped tabs |
| 4 | Assistance | Doctors, Lawyers, Legal | Existing public doctor/legal listings, new grouped tabs |
| 5 | Family Tree | Existing family tree | Existing route retained |
| 6 | Publish | Death, Job, Event | Original Publish tabs and moderation retained |
| 7 | Masjid / Madresa / Trust | Masjid, Madresa, Trust | Masjid/Madresa retained; Trust tab is intentionally not connected |
| 8 | Members | Existing member/leadership directory | Existing route retained |
| 9 | Loan | Deferred | Visible card, previous no-functionality notice |
| 10 | Donations | Deferred | Visible card, previous no-functionality notice |

## UI / Logic Separation

- `HomeFeatureCatalog.kt`: pure feature definitions; no Compose, Firebase or repositories
- `HomeFeatureGrid.kt`: two-column blue-theme-compatible 10-card UI with pastel icon backgrounds, bilingual text, accessibility labels, English/Gujarati previews
- `KmcHomeScreen.kt`: only feature click delegation updated; Welcome, latest updates, community statistics and layout otherwise unchanged
- `KmcNavigation.kt`: explicit Emergency/Assistance routes while preserving all older routes
- `HelpModels.kt`: pure tab mapping definitions; Lawyers and Legal are deliberately mapped to existing approved legal category
- `KmcHelpScreen.kt`: retains repository/booking state, exposes grouped tabs without modifying existing services
- `HelpUi.kt`: still presentation-only; renders context-specific header and labels
- `KmcReligiousScreen.kt`: adds Trust tab while preserving Masjid/Madresa lists and their edit/detail logic
- `TrustDirectoryUi.kt`: isolated Trust empty-state UI; **no fictitious data or unsecured collection reads**

**Important limitations:** The Lawyers and Legal tabs currently show the same consent-controlled legal directory until a dedicated, verified distinction is implemented. The Trust tab has no approved database/repository workflow yet. Loan and Donations remain deferred. Therefore the ten-card navigation layout is complete, but these three domain separations are not production-complete.

## Verification evidence

- Standalone Kotlin compiler executed on pure HomeFeatureCatalog + HelpModels: PASS
- Eight Kotlin contract assertions executed: PASS
- Thirteen independent source/route/security-preservation checks executed: PASS
- All 71 backend files in baseline archive are byte-identical: PASS
- Full Gradle Android build: NOT EXECUTED (Gradle/Android SDK unavailable in current environment)
- Firebase staging Emulator / real-device tests: NOT EXECUTED
- Firebase production deployment: NONE

## Remaining work and release gates

1. Build and test on your Windows machine using local Gradle, Android SDK and JDK 21; fix any compile issues identified.
2. Finish separating remaining mixed UI/repository screens, particularly Publish, Religious, Registration, Profile and Home coordinator.
3. Establish distinct secure Lawyers/Legal publication definitions, if required, without exposing private profile data.
4. Implement authorized Trust data model, create/edit/approval and directory before enabling Trust data.
5. Complete financial modules only when the deferred-release scope is approved.
6. Run Firebase Emulator allow/deny security tests, one-time OTP real-device testing and release AAB checks.

**Release status: NOT PRODUCTION READY.**
