# Kutch Muslim Community 2.0 — V33.9 consolidated handoff

**Date:** 29 November 2026. **Next development version:** V34.0 — Matrimonial Profile only.

## 1. Authoritative baseline
Use `KMC_V33_9_COMPLETE_PROJECT.zip`. It contains the complete V33.6 source archive plus V33.7 loading fix, V33.8 saving/sharing fix and V33.9 dropdown/navigation fix, applied in that order. No application code has been changed during this consolidation. Earlier handoffs inside the archive are historical; this handoff supersedes their priorities. Compare against any locally edited files before replacing them. Do not roll back the working Windows project.

- Windows root: `C:\Users\Javed\Documents\Projects\Enterprise\Kutch_Muslim_Community`
- Android native Kotlin + Jetpack Compose; package `com.kutchmuslim.enterprise`.
- Existing Firebase project only: `kutchmuslimcommunity-12f45`; region `asia-south1`; functions codebase `enterprise-recovery`.
- The ZIP contains the original Firebase Android client configuration (`app/google-services.json`), but no local `.env` file, signing keystore, local.properties, build cache or node_modules. Preserve the user's own current configuration and secrets; do not upload private credentials.
- No new project, no blind rules deployment, no live database edits. Back up relevant source and data first.

## 2. Permanent product and development rules
- Continue the existing project only. Work in small, verified increments. Provide brief instructions, full changed files with exact paths, and full project ZIP/handoff at milestones. Do not claim release readiness or capacity without actual verification.
- Registration and authentication: unique 8-digit Member ID and independent Firebase UID; several family members can share one 10-digit mobile. First activation uses SMS OTP; subsequent login uses Member ID/password. Default password is the registered 10-digit mobile (standing product rule; do not change it silently; document security risk). Field-wise registration storage. Preserve existing identity and authorization checks.
- Family Tree is frozen at the completed V29 milestone; do not change or redeploy its logic. ID-only matching, never names/surnames; preserve the tested spouse correction and self-service family reference updates. Do not overwrite another member's own record or use illustrative personal examples as fixtures.
- Main Profile Personal, Family, Professional, Specialized and Quick Preferences stay intact. Yes enables the corresponding specialized profile and discovery; No suppresses discovery without deleting existing profile data. Census-only members may appear in eligible basic directories before activation. Ordinary valid owner saves should publish applicable listing details without extra manual review or mandatory completeness; do not falsely label credentials or appointments as verified. Keep automatic eligibility, privacy, duplicate and ownership validations.
- English/Gujarati in UI, catalogs, search, validation, user-visible errors and appropriate server storage/projections. Language switch stays on Login/Home menu. Use dark, legible fonts, clear grouping, conditional fields; immediate single selection, Apply/Cancel for multi-selection; no unnecessary fields or repetitive confirmation. User additions to suitable shared catalogs should be bilingual, normalized, deduplicated, validated and reusable; keep fixed business-logic choices controlled. Date years/months should be selectable rather than typed where relevant.
- Keep member on the same specialized profile after saving. Confirmed success green #16A34A; errors red #DC2626; pending/offline amber #D97706; processing blue #2563EB, with text and icons. Provide actual actionable diagnostic codes, no raw sensitive backend details, no generic errors masking known causes. Never show server-confirmed success for a queued local save.
- Cache-first smooth rendering, bounded pagination, scoped listeners, durable offline save queue, retry/idempotency/revision protection, no unnecessary reads or full scans. Preserve edits during conflict or retry. 100M is a design target only, not verified capacity. No promises of guaranteed background timing or instant offline delivery.

## 3. Career Profile status — frozen at V33.9 for the next module
Do not reopen Career development unless requested or a genuinely blocking shared regression is identified and clearly scoped. The latest requested UI has three sections: Personal Details (separate Career photo, identity sourced from Main Profile, email, qualification, short About Me, CV), Employer Details (status, designation, employer, industry, department, role, location, joining/leaving month/year, calculated duration, current annual CTC), Career Preferences (preferred locations/roles multi-select, annual CTC, employment type, job type, work category). Fresher/student hides employer inputs; previous data retained. Existing advanced Career records are retained, not all exposed in the simplified UI.

V33.7: fixes initial listener loading, cached existing records, server-confirmed missing docs, timeout/retry/error handling. V33.8: no additional Jobs sharing checkbox, ordinary informed Career owner save applies sharing, eligibility/opt-out and media authorization retained; previously private media must not silently be exposed before the informed save. Mobile visible under existing eligible job opt-in; dedicated Career email/photo/CV shared under applicable saved policy; full DOB, current CTC and raw media paths remain private. A separate Career photo must not change Main Profile photo. The implementation retains an internal sharing field for compatibility; do not reintroduce the UI tick. Previously issued signed links may last until expiry. Jobs is cache-first with fresh bounded server reads, not a continuous global real-time feed.

V33.9: darker text, instant single-selection, Apply/Cancel for multi-select; shared bilingual additions for supported fields via `manageCareerCatalogV1`, using `enterpriseCareerCatalogV1` and `enterpriseCareerCatalogQuotaV1`. Catalog writes need connectivity; fixed choices available offline. Career preferred locations exactly Abdasa, Anjar, Bhachau, Bhuj, Gandhidham, Lakhpat, Mandvi, Mundra, Nakhatrana, Rapar, Anywhere in Gujarat, Anywhere in India, Abroad, Any; no new custom preferred location, preserve historical values until changed. Stay in Career view after save. Full directory-wide filtering, durable offline media uploads/orphan cleanup, performance benchmarks and production security testing remain pending.

## 4. Deployment and verification status
The user confirmed V33.4 Android build successful. Later Android compilation, actual device operation, deployed function versions and live rules are not independently confirmed. During this consolidation, `npm test` passed 690/690, `npm run check` passed, and separate `node --test career_default_sharing_v338.test.js job_candidate_photo_policy.test.js` passed 9/9. These are local tests, not live service or Android tests. Original archives passed ZIP CRC validation; merged 959 source/project files matched the existing V33.9 extracted tree byte-for-byte. No live deployment or database change in this handoff.

If already running V33.9 locally, do not redeploy just because this ZIP was generated. Otherwise compare and merge, back up first, and check existing `functions/.env.kutchmuslimcommunity-12f45` (preserve all other settings):

```properties
KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION=true
KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID=kutchmuslimcommunity-12f45
KMC_ENABLE_CAREER_PROFILE_PRODUCTION=true
KMC_CENSUS_STAGING_PROJECT_ID=kutchmuslimcommunity-12f45
KMC_ENABLE_CENSUS_DISCOVERY_V3=true
```

`KMC_ENABLE_CAREER_CV_PRODUCTION=true` only after owner-only Firestore and Storage rules verified. Do not replace working environment settings. Prior reported `CAREER_PROFILE_DISABLED` means the server gate rejected saving; preserve the local pending edit and retry after correcting actual deployed configuration. Do not discard pending data unnecessarily.

Build from existing project root:
```powershell
.\gradlew.bat :app:assembleDebug
```

If missing latest Career functions, after confirming backups, actual live rules and permissions (including blocking direct writes to both new shared catalog collections), targeted cumulative deployment for V33.6–V33.9 is:
```powershell
firebase deploy --only "functions:enterprise-recovery:saveMyProfileV2,functions:enterprise-recovery:updateMyPrivateSpecializedMediaV2,functions:enterprise-recovery:listCommunityCensusDiscoveriesV3,functions:enterprise-recovery:getJobCandidatePhotosV2,functions:enterprise-recovery:manageCareerCatalogV1" --project kutchmuslimcommunity-12f45
```
Do not deploy unrestricted or staging rules wholesale; permissive live rules can expose real personal data. No assumption that deployed gates/permissions are effective until tested. Install without uninstalling/clearing data:
```powershell
.\gradlew.bat :app:installDebug
```

Outstanding device acceptance: loading for missing/existing Career document, both languages, save stays on page, pending offline save and retry, sharing and No opt-out, independent Career photo and CV ownership, custom shared catalog from two accounts, fixed preferred locations, actual Jobs refresh, permissions and conflicts. Preserve existing app behavior while testing the next module.

## 5. V34.0 — Matrimonial Profile development (next task)
Inspect actual source before redesign. The present UI still uses `SpecializedProfilePageUi("matrimonial")` with Browse, Publish and Hide controls. The current backend `profile_save.js` explicitly avoids automatic publication on edited matrimonial records; legacy review and visibility policies exist. Do not assume Career publication rules already apply to Matrimonial. Review and reconcile these flows with the user's standing no-extra-approval requirement for eligible ordinary discovery, without exposing private contact details or photos by default or changing third-party consent safeguards. Public listing does not equal contact/photo access. Children and family details must be age-appropriate and privacy-protected; do not publish children's private identifiers. Preserve existing data and valid prior relationships.

Start with these paths (relative to project root):
- `app/src/main/java/com/kutchmuslim/enterprise/features/profile/specialized/matrimonial/` — MatrimonialProfileUi.kt, MatrimonialProfileLogic.kt, MatrimonialProfileScreen.kt, MatrimonialFirebaseDataSource.kt, MatrimonialProfileVisibilityLogic.kt, MatrimonialChildrenUi.kt, MatrimonialChildrenLogic.kt, MatrimonialRecordsValidation.kt.
- `app/src/main/java/com/kutchmuslim/enterprise/features/matrimonial/` — MatrimonialScreen.kt, MatrimonialFirebase.kt, MatrimonialModels.kt, matrimonialUI.kt.
- Shared specialized profile page, validation, member profile save/controller, bilingual support, private media and offline directory logic.
- `functions/profile_save.js`, `profile_save_policy.js`, `specialized_writes.js`, `specialized_write_policy.js`, `census_directory.js`, `specialized_directory.js`, `specialized_projection.js`, `specialized_contact.js` and their policy/tests. Inspect actual exports and feature gates before modifying them.

First audit current view/edit layout, registration Yes discovery, Groom/Bride tabs, eligibility, partner preferences, children/family details, contact/photo visibility, owner save and offline/realtime flows. Then propose and implement a clear, modern, conditional Matrimonial edit/view UI using confirmed user requirements; don't blindly copy Career fields or sharing policy. Maintain English/Gujarati parity and safe server-side storage, local cache, useful feedback and performance. Keep Career and other modules untouched unless an explicitly identified shared fix is necessary. Test actual backend policy and Android compilation/device where available; disclose blockers. Later modules Doctor, Lawyer/Advocate, Political Leader, Samajik Leader and Other remain pending.

## 6. Paste into the new chat
Continue Kutch Muslim Community 2.0 from the attached consolidated V33.9 complete project and handoff. Start V34.0 and work exclusively on Matrimonial Profile. Inspect existing code and functionality first, follow every permanent rule in the handoff, preserve completed features and current Firebase project, and do not reopen Career or Family Tree. Implement the next requested Matrimonial improvements with complete changed files, tests and deployment instructions. Do not create a new project or make unauthorized live changes. Report actual verification and blockers.
