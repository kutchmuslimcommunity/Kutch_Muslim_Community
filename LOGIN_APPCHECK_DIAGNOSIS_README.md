# KMC Login / App Check diagnosis — 18 November 2026

## Confirmed from this source

- Android package: `com.kutchmuslim.enterprise`; project: `kutchmuslimcommunity-12f45`.
- `app/google-services.json` contains the matching Android client.
- `KmcApplication` installs Firebase App Check before other Firebase calls on startup.
- Debug builds use `DebugAppCheckProviderFactory`; release builds use `PlayIntegrityAppCheckProviderFactory`.
- The `getMemberSignInStatusV2` callable in `asia-south1` has `enforceAppCheck: true` and checks Firebase Auth. The user's on-screen error maps to `UNAUTHENTICATED` from this callable, not a wrong password.
- Login signs out after a failed verification attempt. The Firebase Console cannot be inspected from project source alone.

## Required Firebase Console action for `:app:assembleDebug`

1. Install/run the debug APK on the SAME phone or emulator and attempt login.
2. Run `adb logcat -d -s DebugAppCheckProvider:D FirebaseAppCheck:W "*:S"` and find `Enter this debug secret into the allow list...`.
3. Keep the debug token private; do not commit it, send it in chat or include in a public log.
4. In Firebase Console > Security > App Check > Apps, select the `com.kutchmuslim.enterprise` app and choose **Manage debug tokens**. Register the token from this device.
5. Stop/reopen the app and retry. Each new installation/device may require a different token.

**Do not disable App Check enforcement** just to make the error disappear.

## If login still fails

Run `adb logcat -d -s KMCLoginVerify:W FirebaseAppCheck:W "*:S"` after one failed login.

- `APP_CHECK_TOKEN_UNAVAILABLE`: debug token wasn't accepted locally. Check Firebase registration / project and App Check app entry.
- `AUTH_TOKEN_UNAVAILABLE`: Firebase Authentication ID token could not be obtained. Check network, session and Firebase Auth config.
- `VERIFICATION_REQUEST_REJECTED` with both client tokens present: inspect server callable verification logs, which can distinguish accepted vs rejected App Check and Auth tokens.

With Firebase CLI access, run:

`firebase functions:log --project kutchmuslimcommunity-12f45 --only getMemberSignInStatusV2`

Look for callable verification `app` and `auth` statuses; do not share JWTs or debug secrets. The function's deployed status and the console settings were NOT verified as part of this source-only diagnosis.

## Release builds

Release builds use Play Integrity; they do NOT use the debug token. Register the Android app and its signing SHA-256 in Firebase App Check and configure Play Integrity and distribution requirements before a real release.

## Changes (diagnostics only, no security bypass)

- `core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberLoginRepository.kt`
- `core/authentication/build.gradle.kts`
- `app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcLoginScreen.kt`
- `core/localization/src/main/res/values/strings.xml`
- `core/localization/src/main/res/values-gu/strings.xml`
- `tools/login_appcheck_contract.test.cjs`

## Verification in the tool environment

- Kotlin repository file compiles with lightweight Android/Firebase stubs (NOT a full Android build).
- Relevant original backend policy tests: 9/9 passed.
- Added source contract tests: run `node --test tools/login_appcheck_contract.test.cjs`.
- Full Android Gradle compile unavailable here because wrapper download cannot reach `services.gradle.org`.
- Live Firebase Console and physical device not accessible here.
