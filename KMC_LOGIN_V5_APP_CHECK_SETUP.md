# Login Verification V5 — Kutch Muslim Community 2.0

This source patch keeps Firebase Authentication, phone-ownership activation, and
Cloud Function App Check enforcement **enabled**. It does not override server authorization.

## Confirmed from the uploaded Jobs Photo V4 project

- Android package: `com.kutchmuslim.enterprise`.
- Firebase project: `kutchmuslimcommunity-12f45`.
- Main sign-in uses `FirebaseAuth.getInstance()` and a callable in `asia-south1`.
- `getMemberSignInStatusV2` enforces App Check and requires `request.auth.uid`.
- The previous client collapsed Firebase `UNAUTHENTICATED` into a generic message.

## Changes in V5

1. Check the Firebase Auth ID token and Firebase App Check token separately before calling.
2. Report missing/invalid local credential acquisition as separate login errors.
3. On `UNAUTHENTICATED`, refresh both credentials and retry the callable just once.
4. Log only **error category and exception class**, not tokens/UIDs/mobile/passwords.
5. Do not navigate to Home without server's `active` response.

## One-time Firebase Console action for each debug installation

A new Android debug install may have a debug token that is NOT yet registered.
For a debug build of `com.kutchmuslim.enterprise`:

1. `adb logcat -c`
2. Launch the installed debug app and attempt login.
3. **Locally**, run:

   `adb logcat -d -s "DebugAppCheckProvider:D" "FirebaseAppCheck:W" "KMCLoginVerify:W" "*:S"`

4. Find the `DebugAppCheckProvider` debug secret; do NOT share it or commit it.
5. Firebase Console → project `kutchmuslimcommunity-12f45` → App Check → Apps →
   `com.kutchmuslim.enterprise` → Manage debug tokens → register the secret.
6. Because the app also initializes isolated recovery and admin-OTP Firebase apps,
   they may generate separate debug tokens during those flows.
7. Force stop and retry; do not clear app data unless necessary (doing so can rotate
   the debug secret).

You must register this app's token, not an old Flutter package token.

## Device diagnostics: safe to share after redaction

`adb logcat -d -s "KMCLoginVerify:W" "FirebaseAppCheck:W" "*:S"`

- `APP_CHECK_TOKEN_UNAVAILABLE`: App Check cannot provide a usable local token.
- `AUTH_TOKEN_UNAVAILABLE`: Firebase Auth cannot provide a local ID token.
- `VERIFICATION_REQUEST_REJECTED`: tokens were acquired, but the callable
  returned `UNAUTHENTICATED` after one retry. This does not independently prove
  which token the server rejected. Inspect server logs.

`firebase functions:log --only getMemberSignInStatusV2 --project kutchmuslimcommunity-12f45 -n 30`

Look for `Callable request verification` and the `auth` / `app` verification
statuses; redact any personal information. If `auth` and `app` are valid, check
whether deployed code matches this ZIP. Other errors like `PERMISSION_DENIED`
reflect the member sign-in policy, not App Check.

## Verification limits

The Kotlin login repository compiled with local SDK stubs; 19 targeted Node
regression/policy tests passed. Full Android Gradle compilation, Firebase
console settings, deployed Cloud Function, and physical-device login remain
unverified in this environment. Rebuild locally:

`./gradlew.bat :app:assembleDebug`
`./gradlew.bat :app:installDebug`

No production Firebase deployment is performed by this patch.
