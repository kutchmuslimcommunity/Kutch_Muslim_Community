'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '..');
const read = path => fs.readFileSync(require('node:path').join(root, path), 'utf8');

test('Android package matches the Firebase client in google-services.json', () => {
  const config = JSON.parse(read('app/google-services.json'));
  const packages = config.client.map(c => c.client_info.android_client_info.package_name);
  assert.equal(config.project_info.project_id, 'kutchmuslimcommunity-12f45');
  assert.ok(packages.includes('com.kutchmuslim.enterprise'));
});

test('debug App Check provider is used only in debug builds', () => {
  assert.match(read('app/src/debug/java/com/kutchmuslim/enterprise/KmcAppCheckFactory.kt'), /DebugAppCheckProviderFactory/);
  assert.match(read('app/src/release/java/com/kutchmuslim/enterprise/KmcAppCheckFactory.kt'), /PlayIntegrityAppCheckProviderFactory/);
});

test('App Check is registered before login clients are used', () => {
  const src = read('app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt');
  assert.ok(src.indexOf('KmcAppCheckFactory.install') > 0);
  assert.ok(src.indexOf('KmcAppCheckFactory.install') < src.indexOf('FirebaseAuth.getInstance(recoveryApp)'));
});

test('sign-in backend retains enforced attestation and authenticated request', () => {
  const src = read('functions/member_sign_in_status.js');
  assert.match(src, /enforceAppCheck:\s*true/);
  assert.match(src, /if \(!uid\) throw new HttpsError\("unauthenticated"/);
});

test('client distinguishes Auth and App Check token failures without logging secrets', () => {
  const src = read('core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberLoginRepository.kt');
  // V49.1 parameterized both mandatory token requests so the same checks
  // run on the initial attempt and on the one authorized refresh.
  assert.match(src, /user\.getIdToken\(refresh\)\.await\(\)\.token/);
  assert.match(src, /appCheck\.getAppCheckToken\(refresh\)\.await\(\)\.token/);
  assert.match(src, /credentialPreflight\(uid, refresh = false\)/);
  assert.match(src, /credentialPreflight\(uid, refresh = true\)/);
  assert.match(src, /val authError = authResult\.await\(\)/);
  assert.match(src, /val checkError = checkResult\.await\(\)/);
  assert.match(src, /AUTH_TOKEN_UNAVAILABLE/);
  assert.match(src, /APP_CHECK_TOKEN_UNAVAILABLE/);
  assert.doesNotMatch(src, /Log\.[a-z]+\([^\n]*\.(?:token|password|memberId)\b/);
});

test('bilingual login errors have matching labels', () => {
  for (const lang of ['values','values-gu']) {
    const src = read(`core/localization/src/main/res/${lang}/strings_login_diagnostics.xml`);
    assert.match(src, /name="kmc_login_app_check_unavailable"/);
    assert.match(src, /name="kmc_login_auth_token_unavailable"/);
  }
});
