# Step 21 — Moderated Community Publications

Snapshot: 2026-11-13. Source milestone; NOT a verified production release.

## Implemented source
- New scoped, active-member + custom-claim publication reviewer authorization (`communityPublicationReviewer` AND server-owned `enterprisePublicationReviewerScopesV2/{uid}`). Scopes: district, taluka, and village, with per-kind allowlist.
- Staging-only, App Check-enforced `listPendingCommunityPublicationsV2` and `reviewCommunityPublicationV2` callables. Both require a separate isolated staging project and `KMC_ENABLE_PUBLICATION_REVIEW_V2=true` and `KMC_PUBLICATION_REVIEW_STAGING_PROJECT_ID=<that project>`.
- Bounded review queue with server-side privacy/scope filtering. Reviewers cannot approve their own posts.
- Reviewer decision transaction with fresh auth/scope/member checks, pending+revision compare, audited approve/reject and idempotent projection document IDs.
- Approved Death News, Events and Jobs are written to the existing `news` public projection read by Home (approved-only). Approved Jobs additionally publish an allowlisted `enterprisePublicListingsV2` projection consumed by Jobs.
- Deceased-member notices require an approved census record plus reviewer's explicit identity/evidence confirmation. No automated deceased-status update is attempted; that needs a separate verified workflow.
- `contactConsent` defaults to false; the author's job contact number is published only when explicitly enabled. Numbers in free text are redacted before publication. Additional human review remains mandatory.
- Kotlin Publication Review UI is visible through Publish to users with the appropriate authenticated custom claim; the callable rechecks all server permissions. The UI supports review reasons in English/Gujarati. Basic Publish UI remains otherwise unchanged.
- Owner cannot edit/delete Approved/Rejected submissions via the pending-only UI.
- Updates directory now filters `status=Approved` on the Firestore query itself, matching staging rules. Added Firestore composite indexes for queue and news.
- Staging Firestore reviewer scope and audit collections are explicitly deny-all to direct clients.

## Verification actually executed
- `npm --prefix functions test` — **193 passed, 0 failed**. Includes reviewer policy tests and in-memory callable transaction tests. This does not prove production Firebase behavior.
- `npm --prefix functions run check` — **passed** JavaScript syntax tests.
- `node --test security/staging/tests/offline.guard.test.cjs tools/staging_contract.test.cjs` — **29 passed, 0 failed**, static checks only.
- `node tools/check_callable_contract.cjs` — **25 Kotlin callable references, 25 source exports, zero missing**. No deployment verified.
- `./gradlew :app:compileDebugKotlin --offline --no-daemon` — **FAILED before compilation**: `UnknownHostException: services.gradle.org` downloading Gradle 9.6.
- `node tools/check_release_readiness.js` — **FAILED (6 existing release blockers)**. See verification/step21/release_readiness.log. Important: some gate messages are generic and predate the latest architecture; review against source and staging outcomes rather than assuming the text describes all current behavior.
- Firebase Emulator Suite, real SMS OTP, real-device validation, signed APK/AAB, production deployment/Play submission — **NOT executed**.

## Staging prerequisites (no production operations have been executed)
1. Provision dedicated Firebase staging project and register Android app (appropriate signing certificates and App Check debug token); install dependencies/CLI/Gradle locally or in CI.
2. Stage and test the complete `security/staging/firestore.rules`, `storage.rules`, and indexes together in Firebase Emulator Suite; do not merge blindly into live rules.
3. Create a staging reviewer manually through trusted admin operations: custom claim `communityPublicationReviewer=true` on an activated account AND a matching `enterprisePublicationReviewerScopesV2/{uid}` doc `{status:'active',canReview:true,kinds:['death','job','event'],level:'district'|'taluka'|'village',taluka:...,cityVillage:...}`. Never expose a client UI for claiming this role.
4. Enable only the isolated project-specific publication submission, review, and public listing environment gates. Seed test census, reviewers, and consent records; run true Firebase end-to-end tests.
5. Verify Android debug build, staging OTP, publish/update/reject in-app, queues, Home and Jobs, consent withdrawal, and realtime/sync/caching on actual Android devices. Confirm no private information leaks.
6. Review moderation requirements: evidence handling, anti-harassment, death notices, contact verification, audit retention and appeals before any public launch.

## Remaining known feature gaps
- Submission author cannot yet see a localized rejection reason in the history card (status only).
- Published photo attachments are not projected publicly (deliberately blocked pending an approved storage/image-delivery design).
- Moderation reviewer provisioning is admin-only; no full Admin Desk is implemented or verified.
- Calls are staging-disabled until configured; legacy Home/Jobs/Firebase deployments must not be assumed compatible.
- Registration, password recovery, App Check, Firebase rules, release optimizer, Firebase staging, Android compilation, device testing and Google Play acceptance remain separate release gates.
