# Kutch Muslim Community 2.0 — Feature Completion Pass 4 (Safety & SOS)

Date: 14 November 2026. Baseline: Feature Completion Pass 3 complete source.

## Implemented in source (isolated Firebase staging beta only)

- Replaced the inactive Home Safety shortcut with navigation to a new bilingual native Safety screen; the approved Home layout and other pages remain visually unchanged.
- Consent-based tracking invitations using eight-digit Member ID and authoritative UID mapping; only activated, verified members may participate. Recipients alone can accept or reject requests. Both participants may revoke; consent never auto-approves.
- Server-only, private Firestore collections for relationships, latest safety signals, signal audit and request rate limits. Client rules deny **all** direct read/write; only App Check-enforced callables operate on these datasets.
- Bounded private request lists; generic invitation rejection for unavailable members; request replay protection, 10/day invitation and 10/hour signal limits, finite inbox capacity, seven-day pending invitation expiry.
- Manual SAFE and HELP status check-ins, limited to consented watchers who refresh; signals expire after 12 hours and are hidden for disabled members, revoked relationships, and watchers approved after the original check-in.
- Explicit staging warning that **no push/SMS, emergency dispatch, continuous GPS, geofence or background tracking** exists. The emergency call action uses the Android ACTION_DIAL dialer with 112, and does not silently place calls.
- Visual UI, screen state, Firebase repository, backend policy/callables and tests remain separate.
- Safety functions remain hard-disabled for the production Firebase project `kutchmuslimcommunity-12f45`, regardless of toggle. No production deployment, claims, Firestore rules, or user data changed.

## Verified this pass

| Verification | Result |
|---|---|
| Node backend tests | **386/386 passed** (369 baseline, 17 new Safety tests) |
| Offline security rules tests | **30/30 passed** |
| New Safety source architecture contracts | **5/5 passed** |
| Previous Feature Completion Pass 1–3 contract regressions | **13/13 passed** |
| Toolchain source checks | **9/9 passed** |
| Android-client Firestore static access checks | **8/8 passed** |
| Kotlin callable names vs local Firebase exports | **41/41 locally matched** |
| Node syntax; existing UI separation checks | **Passed** |
| Full Android compilation | **NOT RUN**: Gradle wrapper attempts download from `services.gradle.org` and receives `UnknownHostException`; Kotlin compilation not reached |
| Real Firebase Emulator/staging integration and real-device Safety tests | **NOT RUN** |
| Release-readiness preflight | **7/10 blocked**; 3 source checks passed; **NOT READY** |

## Important limitations / release blockers

This is **not** a production-ready safety service and must not be used for real emergency response. The HELP button records an internal staging status only and does not contact anyone or confirm delivery. A watcher must manually refresh to see it. In emergency, users should call 112 directly. Staging approval, independent account identity verification, end-to-end Firebase transaction contention and data deletion/retention QA, live notification delivery, OS permission/foreground services, location consent, geofencing and privacy/safety penetration testing are still outstanding. Current list reads are capped at 30 records per direction and lack pagination. Concurrent invite/inbox saturation races still require Firestore emulator validation before adoption.

Other pending user-requested features: Password Recovery SMS ownership and account recovery; Main/Specialized Profile separation and media/consent; Registration/catalog/dependents/OTP real-world QA; Home/stats/masjid updates and offline cache verification; Family Tree, Jobs, Publish, Members, Trust, Masjid/Madresa staging verification; admin identity/step-up/reconciliation; verified Lawyers/Legal data; Settings push subscriptions; remaining bilingual fields. Loans and Donations remain deferred.

## Required Windows Android build gate

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

This uses the existing SHA256-verified Gradle archive and requires JDK 21 + Android SDK 37. Do not claim release readiness without a real Android build, Firebase Emulator + staging integration, device testing, app signing and Play review.

## Suggested Pass 5

Complete strong OTP verification for password recovery (keep existing disabled safety lock until tested), or add **permission-explicit and session-expiring** foreground location check-in to Safety with strict consent revocation, while prioritizing build verification on Windows and real Firebase staging. No automatic GPS, background tracking or SOS notification claims until tested end-to-end.
