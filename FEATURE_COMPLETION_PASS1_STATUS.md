# Kutch Muslim Community 2.0 — Required Feature Completion Pass 1

**Date:** 14 November 2026. **Starting source:** the complete Step 40 ZIP supplied in this chat. This pass does not claim all 15 remaining feature areas are complete. **NOT PRODUCTION READY.**

## Source changes completed in this pass

1. **Trust directory source:** separate `trusts` category with bounded allowlisted fields, bilingual trust name/type/chairperson/secretary/address/services, paginated approved-only directory, signed-in owner submission/history/phone-consent, separate reviewer queue and scoped two-person approval using existing staging-only Firebase callables. Trust source collection is explicitly denied to Android client in staging Firestore rules. Old unavailable placeholder removed. Records will be empty until independently reviewed data are onboarded and staging backend/functions/indexes deployed.
2. **Lawyer / Legal directory separation:** `lawyer` and `legal` categories no longer point to the same results. Main Help and Assistance include separate five/tab or three/tab views as appropriate. Backend enforces activated-owner, professional listing consent, approval and bounded requests. For all personal professional listings a displayed phone must match the consenting owner's registered verified phone in the profile. Existing professional listings require source mapping and staged onboarding; no directory is asserted populated.
3. **Settings navigation:** standalone bilingual Settings UI and controller, Home hamburger entry (no changes to Home content or approved card layout), navigation into existing Profile for consent management, Android app notification-settings deep link (API-version guarded), sign-out confirmation. No fake in-app push notifications. Secure password recovery and phone updates are still disabled.
4. **Tests/contracts:** new and expanded Node tests for Trust submission approval/rejection, private history/consent, lawyer category and phone protection; new UI/backend source contract; CI source job runs it. Coverage ledger updated.

## Verification actually executed

| Check | Result |
|---|---|
| Backend Node test suite | **340 passed, 0 failed** |
| Offline staging security tests | **30 passed, 0 failed** |
| Combined source/toolchain/security access contracts | **37 passed, 0 failed** (includes 5 new feature contracts) |
| Kotlin/UI source separation check | **Passed** (6 existing + 8 presentation groups) |
| Staging institution static checks | **15 passed** |
| Node syntax | **Passed** |
| Android callable declaration match | **32/32 locally matched** (no deployment test) |
| Android full compilation | **Not verified**: Gradle wrapper distribution unavailable in this container; no Android SDK here |
| Firebase Emulator, staging calls, real OTP/device | **Not performed** |
| Release signing / Play Console | **Not performed** |

Logs in `verification/feature_completion_20261114/`. Static test counts overlap different suites; do not add them up as independent system-level coverage.

## Remaining required feature areas and blockers

| Feature area | Source status after this pass | Remaining to finish and verify |
|---|---|---|
| Home, statistics, nearby Masjid, latest updates | Implemented source, unverified runtime | Real backend stats/updates, cache, refresh, device visual parity |
| Registration, dependents, activation | Implemented/partial | Full fields and dependent bilingual save, catalog sync, OTP on real phone |
| Main Profile | Partial | Visual/state/Firebase separation, save and device testing |
| Specialized Career/Matrimonial | Partial | Multiple education/job entries, photo/CV privacy, form mapping, media & discovery tests |
| Family Tree | Partial | Relative edit/bilingual, complex family privacy, graph performance |
| Jobs / Publish / Members | Partial | Staging moderation and data lifecycle, offline UX, sync, authorized review |
| Masjid / Madresa | Implemented staging source | Real review/history/contact consent, data verification and revocation lifecycle |
| Trust | **New implementation, staging source only** | Verified Trust records, emulator/staging indexes, reviewer authorization and devices |
| Admin Desk | **Missing critical native workflows** | Roles, scoping, appointments, founder immutable protection, audit and rollback |
| Security / Safety / SOS | **Missing critical native workflows** | Consent permissions, live location foreground service, SOS, boundaries, retention, revocation, device QA |
| Emergency / Assistance | Partial; **Lawyers and Legal split added in source** | Curated lawyer/legal sources, credential verification, emergency workflow QA |
| Password Recovery | **Disabled server-side** | Safe OTP recovery, rate limits, founder rules, server-side security and real phone tests |
| Settings / Notifications | **Basic Settings UI source added** | Community push subscription preferences, FCM/device permissions and protected account management |
| English / Gujarati | Partial | Full input/display/transliteration across all screen states, devices |
| Loan / Donations | Deferred | Keep unavailable until explicitly resumed after core release gates |

## Release gate — mandatory before public use

Build debug APK and release AAB using JDK 21, compatible Gradle, Android SDK; fix any compiler warnings/errors; complete instrumentation and unit tests. Use a **separate staging Firebase project**, verified indexes/Firestore+Storage rules/App Check, and run emulator tests with real OTP/staging identities. Test budget and flagship Android phones, offline-first behavior, app links, consent, role escalation, SOS latency, accessibility, background location, and legal/compliance requirements. Protect live Firebase project `kutchmuslimcommunity-12f45`; do not deploy these changes to production by copying staging rules.

**Security restriction:** Trust and lawyer features are not operational in the live Firebase project; underlying callables deliberately fail outside approved staging. Password recovery remains safety-locked. No production writes or deployments occurred.
