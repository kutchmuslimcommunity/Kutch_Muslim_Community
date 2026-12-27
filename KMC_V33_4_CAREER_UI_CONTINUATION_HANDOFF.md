# KMC 2.0 — V33.4 Career UI simplification

Baseline V33.3. Existing native Android project only; previous V33.2/V33.3 handoffs remain in the archive and retain all permanent rules, deployment flags, security safeguards and pending work. This is a UI development increment, not production certification.

## Changes
- Career header with original member photo/name, designation/employer and short summary. Ten compact expandable sections; one open at a time. View starts collapsed; Edit starts at Basic Details. Existing controller-owned draft remains the source of truth as sections switch. Existing Save Changes / Cancel flow unchanged; no per-section server save introduced.
- Basic details, Job Preferences, Current Work & About Me, Key Skills, Employment History, Education & Certifications, Languages, Projects, Computer & IT Skills, Additional Details. CV stays separately mounted to preserve in-flight media operations when changing sections. Female job photo preference unchanged.
- Direct custom text plus integrated searchable bilingual suggestion dropdowns for desired roles, work location, skills, current designation/role, department, languages, education course, project roles/skills and IT skills. Multi-select where appropriate; explicit Apply/Cancel; stable existing IDs; custom text still allowed. Other fields keep appropriate text, numeric, year/month or fixed-option controls. Translation controls collapsed by default and editable; invalid counterpart script remains visible.
- Experience years/months grouped. Pay amount displayed when a period is selected or a nonblank amount must be corrected; legacy monthly ranges preserved when populated or no new basis chosen. Fresher status remains consistent with existing callback. Numbered record cards and explicit Add buttons. No schema, backend, validation, data, rules, authentication, registration, Main Profile, Family Tree, Jobs or other specialized-profile changes. No extra publication approval or completeness requirement.

## Verification
- Configured backend regression 678/678 (Node 22.16.0); npm run check passed. Standalone production Kotlin suggestion logic smoke test 17/17 passed (English/Gujarati matching, custom values, single/multi-select, deduplication, catalogs). Static source check: 33 prior field references retained; ten sections; CV outside accordion; original edit callbacks retained. These are not Android Compose compilation or device acceptance tests. Android SDK and connected device unavailable; actual layout, TalkBack, rotation, long forms, CV and online/offline saving still require device verification. No live deployment.

## Apply
Back up and merge only the changed/new files into the existing Windows root `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`. Preserve local environment and Firebase config. No additional Firebase deployment for this increment (existing V33.2 deployments must already be in place). Run `.\gradlew.bat :app:assembleDebug` and, if successful, `.\gradlew.bat :app:installDebug`.

Device checks: open/close all sections, edit one field in several sections and save once; search Driver/ડ્રાઇવર, choose multiple roles, custom entry, cancel dialog without changing field, choose Gujarati/English translation, current/fresher and pay transitions, add/remove structured records, inspect years/months, check CV and existing Jobs listing, verify both languages and long text. Use authorized test records.

## Next
Fix actual build/device/UI feedback first. Continue remaining Career tasks from V33.3 (structured bilingual directory rendering, informative optional completeness, section-wise saving, server-side search and CV durability) only after acceptance of this UI. Then follow the existing specialized profile sequence.
