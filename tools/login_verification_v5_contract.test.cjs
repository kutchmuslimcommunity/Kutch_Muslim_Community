"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.join(__dirname, "..");
const file = name => fs.readFileSync(path.join(root, name), "utf8");
const repo = file("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberLoginRepository.kt");

test("login preflights Auth and App Check without allowing an offline bypass", () => {
  assert.match(repo, /user\.getIdToken\(refresh\)\.await\(\)\.token/);
  assert.match(repo, /appCheck\.getAppCheckToken\(refresh\)\.await\(\)\.token/);
  assert.match(repo, /MemberLoginError\.APP_CHECK_TOKEN_UNAVAILABLE/);
  assert.match(repo, /MemberLoginError\.AUTH_TOKEN_UNAVAILABLE/);
  assert.match(repo, /"active"\s*->\s*MemberLoginResult\.Success/);
  assert.match(repo, /"getMemberSignInStatusV2"/);
});
test("server rejection retries once with freshly obtained credentials", () => {
  assert.match(repo, /error\.code != FirebaseFunctionsException\.Code\.UNAUTHENTICATED/);
  assert.match(repo, /credentialPreflight\(uid, refresh = true\)/);
  assert.match(repo, /callable\.call\(args\)\.await\(\)/);
});
test("server still requires authenticated user and App Check", () => {
  const server = file("functions/member_sign_in_status.js");
  assert.match(server, /enforceAppCheck:\s*true/);
  assert.match(server, /if \(!uid\) throw new HttpsError\("unauthenticated"/);
  assert.match(server, /signInState\(/);
});
test("login UI distinguishes local token failure categories", () => {
  const ui = file("app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcLoginScreen.kt");
  assert.match(ui, /MemberLoginError\.APP_CHECK_TOKEN_UNAVAILABLE\s*->\s*LocalizedR\.string\.kmc_login_app_check_unavailable/);
  assert.match(ui, /MemberLoginError\.AUTH_TOKEN_UNAVAILABLE\s*->\s*LocalizedR\.string\.kmc_login_auth_token_unavailable/);
});
test("new strings and core dependency exist", () => {
  const gradle = file("core/authentication/build.gradle.kts");
  assert.match(gradle, /com\.google\.firebase:firebase-appcheck/);
  for (const locale of ["values", "values-gu"]) {
    const xml = file(`core/localization/src/main/res/${locale}/strings_login_diagnostics.xml`);
    assert.match(xml, /kmc_login_app_check_unavailable/);
    assert.match(xml, /kmc_login_auth_token_unavailable/);
  }
});
