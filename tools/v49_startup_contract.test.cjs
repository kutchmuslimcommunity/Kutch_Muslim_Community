'use strict';
// Source contracts only; real Android build and device startup must be tested separately.
const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const read=p=>fs.readFileSync(path.join(__dirname,'..',p),'utf8');
const base='app/src/main/java/com/kutchmuslim/enterprise/';
const app=read(base+'KmcApplication.kt');
const nav=read(base+'app/navigation/KmcNavigation.kt');
const login=read('core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/MemberLoginRepository.kt');
test('ordinary startup does not initialize isolated OTP apps; named apps cleaned before first use',()=>{
  const startup=app.slice(0,app.indexOf('companion object'));
  assert.doesNotMatch(startup,/RECOVERY_FIREBASE_APP_NAME\s*\)|ADMIN_OTP_FIREBASE_APP_NAME\s*\)/);
  assert.match(startup,/KmcAppCheckFactory\.install\(FirebaseAppCheck\.getInstance\(\)\)/);
  assert.match(app,/install\(FirebaseAppCheck\.getInstance\(recoveryApp\)\)\s*FirebaseAuth\.getInstance\(recoveryApp\)\.signOut\(\)\s*recoveryApp/);
  assert.match(app,/install\(FirebaseAppCheck\.getInstance\(adminOtpApp\)\)\s*FirebaseAuth\.getInstance\(adminOtpApp\)\.signOut\(\)\s*adminOtpApp/);
  assert.match(read(base+'features/auth/KmcPasswordRecoveryScreen.kt'),/ensureRecoveryApp\(\)\s*PasswordRecoveryRepository\(\)/);
  assert.match(read(base+'features/admin/AdminOtpStepUpRepository.kt'),/FirebaseAuth\.getInstance\(KmcApplication\.ensureAdminOtpApp\(\)\)/);
});
test('restored session must pass the existing callable before protected Home',()=>{
  assert.match(nav,/withTimeoutOrNull\(12_000L\) \{ repository\.restoreVerifiedSession\(\) \}/);
  assert.match(nav,/if \(result is MemberLoginResult\.Success && result\.uid == uid\) \{\s*leaseStore\.issue\(uid\)\s*verifiedUid = uid/);
  assert.ok(nav.indexOf('if (restoreUid != null || restoringSession || restoreFailure != null)') < nav.indexOf('    NavDisplay('));
  assert.match(nav,/restoreAttempt\+\+/);
  assert.match(login,/val authResult = async/);
  assert.match(login,/val checkResult = async/);
  assert.match(login,/val checkError = checkResult\.await\(\)/);
  assert.match(login,/"active" -> MemberLoginResult\.Success\(uid\)/);
  assert.match(login,/getHttpsCallable\("getMemberSignInStatusV2"\)/);
});
