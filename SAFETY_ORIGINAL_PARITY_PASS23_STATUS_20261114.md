# KMC 2.0 — Safety Original Requirements Parity Pass 23

Date: 14 November 2026. Baseline: Pass 22 complete source. **No production Firebase deployment.**

## Completed at source level

| Original requirement | Implementation | Evidence | Release verification |
|---|---|---|---|
| Four tracking modes and approvals | Existing Pass 22; unchanged | Existing source-contract tests | Real Firebase/phone pending |
| People I Track / People Tracking Me | Unchanged; latter is view-only, controls separate | Source contracts | Device UI pending |
| Live map, session start/stop, speed | Pass 22 retained; visible user-started foreground service | Existing code/tests | Physical GPS pending |
| Transport classification | Optional Play Services activity recognition; WALKING, RUNNING, CYCLING, STILL, IN_VEHICLE; confidence gated; unknown when permission/recognition absent | New activity receiver + contract | Device recognition pending; **no bus/train specificity** |
| Offline location sync | App-private AES-GCM + Android Keystore queue; at most 180 samples / 90 minutes, 10 per upload; server transaction accepts idempotent, ordered samples only for same active consented session | Batch policy + backend tests | Flight-mode / reconnect device test pending |
| History by day, older pages | Owner-only 30-day retention via Firebase TTL; day selection, older-history pagination | Existing backend + screen source checks | Staging indexes/TTL + device pending |
| Timeline playback | Map marker + recorded route, previous/play/pause/next, 1x/5x/20x speed; navigation over all **loaded** points with display downsampling | New Compose source contract | Device Google Maps integration pending |
| Expected route / deviation | User-drawn 2–12 point route, 100–1,000 m corridor; two reliable movement samples, cooldown | New backend route-policy tests | Real GPS false-positive tuning pending |
| Night movement | 23:00–05:00 at recorded device timezone; movement confirmation, cooldown | Alert policy tests | Device time-zone verification pending |
| Low battery | <=15% while not charging, accuracy and cooldown checks | Alert policy tests | Android battery simulation pending |
| Offline interruption | Foreground service local notice after three failed uploads; explicit manual GPS resume; never silently restarts | Source contracts | Device restrictions pending |
| SOS receipts | Distinguishes *approved watchers*, FCM accepted by Google, app callback received, and human SOS acknowledgement; revalidates caller/consent | Backend tests & source contracts | Real FCM delivery / ack still pending |
| Geofences/visited places/speed warnings | Existing Pass 22 retained, includes 10–1,000m radius and owner-only warnings | Previous tests | Android geofence/real-drive test pending |

## Automated checks actually run

- `npm --prefix functions test`: **493/493 passed**.
- `npm --prefix security/staging/tests run test:offline`: **31/31 passed**.
- `node --test tools/*.test.cjs`: **192/192 passed**, including 7 Pass 23 static contracts; two historical source tests were refreshed to reflect stronger SOS functionality without weakening tested controls.
- `npm --prefix functions run check`: JavaScript syntax **passed**.
- Focused batch/route/alert tests: **30/30 passed**.
- `./gradlew :app:compileDebugKotlin --offline`: **BLOCKED before Kotlin compilation** with `UnknownHostException: services.gradle.org` (Gradle distribution absent in this container).

## Important limits — NOT production tested

1. Android debug/release builds, emulator/physical GPS, Android geofence transitions, Play Services activity recognition, battery optimization and offline queue recovery have NOT been demonstrated with a running app.
2. Firebase Emulator integration, separate staging project, App Check, database indexes/TTL, Security Rules deployment, callable deployment and real two-user consent revocation have NOT been completed here.
3. Google Maps requires a private restricted Maps API key, Play Services, network and device validation.
4. FCM success is **not proof of delivery**; app callback proves the app received a push, not that a human read it; only explicit acknowledgement proves the member acted. There is no guaranteed rescue or emergency dispatch.
5. Android activity recognition cannot distinguish a train from a bus/car reliably. In-vehicle is the accurate available label.
6. Expected route deviation is an advisory on an expressly user-drawn path; there is no autonomous unsafe-route AI classifier. Nighttime uses the phone-provided timezone and current sample, and does not infer intent or threat.
7. The owner can page backward through retained points, but retention is **30 days**, and playback includes only points loaded by the member; no life-long archive is claimed.
8. 90-minute offline sync is permitted only within the **same active sharing window** and only while consent is still valid; all pending points are discarded on explicit stop/log-out/session replacement. This deliberately limits stale and covert upload.
9. Loan, Donations and unrelated pages remain untouched. Safety is **NOT certified fully working/production ready**.

## Windows validation (required next, no live deployment)

In Android Studio on Windows with JDK 21, installed SDK and verified Gradle 9.6 ZIP:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\verify_step39_android_windows.ps1 -LocalGradleZip 'C:\Gradle\gradle-9.6.0-bin.zip' -Offline
```

Then, only against an **isolated Firebase staging** project, run Firebase Emulator integration with two activated test members and explicit tracking approval. On a real Android device validate: manual Start/Stop and session expiry; 15-, 30-, 60-, 120-minute flows; denied/revoked watcher; precision; GPS signal loss; moving/speed estimates; route deviation false positives; geofence enter/exit after background restrictions; screen-off tracking; nighttime and timezone changes; low battery; airplane mode for 5, 30 and 90 minutes; reconnect sequence and deduplication; 30-day timeline pagination and playback; FCM accepted vs actual device receipt vs SOS acknowledgement; no receipt from revoked watcher; logout and account switch queue deletion. Record actual device/log/screenshots before sign-off.
