"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const profilePath = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const authPath = "app/src/main/java/com/kutchmuslim/enterprise/features/auth/";
const dirPath = "app/src/main/java/com/kutchmuslim/enterprise/features/directory/";
const screen = read(profilePath + "KmcMemberProfileScreen.kt");
const personal = read(profilePath + "MemberProfilePersonalTabUi.kt");
const family = read(profilePath + "MemberProfileFamilyTabUi.kt");
const education = read(profilePath + "MemberProfileEducationTabUi.kt");
const quick = read(profilePath + "MemberProfileQuickPreferencesUi.kt");
const contactUi = read(dirPath + "SpecializedContactUi.kt");
const contactController = read(dirPath + "SpecializedContactRequestsController.kt");
const photo = read(dirPath + "ApprovedContactPhotoController.kt");
const recovery = read(authPath + "KmcPasswordRecoveryScreen.kt");
const input = read(authPath + "RecoveryInputRules.kt");
const otp = read(authPath + "RecoveryOtpCoordinator.kt");
const recoveryUi = read(authPath + "RecoveryUi.kt");

test("Family, education and quick-preference presentation have no Firebase or mutation state", () => {
  for (const ui of [personal, family, education, quick]) {
    assert.match(ui, /@Composable/);
    assert.doesNotMatch(ui, /import com\.google\.firebase|\.getHttpsCallable\(|\.collection\(|MemberProfileRepository\.|mutableStateOf\(|rememberCoroutineScope\(/);
  }
  assert.match(family, /onDependentFetch\(index, item\.memberId\)/);
  assert.match(family, /onDependentChange\(index, item\.copy\(/);
  assert.match(family, /onDependentRemove\(index\)/);
  assert.match(quick, /onQuickSet\("contactForBloodDonation", it\)/);
  assert.match(quick, /onPickDonationDate\(\)/);
});
test("Main Profile remains the owner-scoped coordinator and composes extracted original tabs", () => {
  for (const name of ["MemberProfilePersonalTabUi", "MemberProfileFamilyTabUi", "MemberProfileEducationTabUi", "MemberProfileQuickPreferencesUi"]) {
    assert.ok(screen.includes(name + "("));
  }
  assert.match(screen, /onDependentChange = \{ index, value -> dependentDraft\[index\] = value \}/);
  assert.match(screen, /MemberPrivacyConsentCard\(/);
  assert.match(screen, /MemberProfileRepository\.saveProfile\(/);
  assert.doesNotMatch(screen, /Section\(label\("Father", "પિતા"\)\)/);
});
test("Contact Requests visual UI is immutable and cannot call Firebase or modify state", () => {
  assert.match(contactUi, /data class ContactRequestsUiState\(/);
  for (const forbidden of [/Firebase/, /repository\./, /mutableStateOf\(/, /LaunchedEffect\(/, /URL\(/, /HttpURLConnection/]) {
    assert.doesNotMatch(contactUi, forbidden);
  }
  for (const symbol of ["onDirection(key)", "onMore", "onChange(record.id", "onRequestApproval(record)", "onRequestPhotos(record.id)"]) {
    assert.ok(contactUi.includes(symbol), symbol);
  }
});
test("Contact coordinator isolates accounts and drops stale responses", () => {
  assert.match(contactController, /remember\(type, uid\)/);
  assert.match(contactController, /DisposableEffect\(type, uid\)/);
  assert.match(contactController, /disposed = true; loadSerial\+\+/);
  assert.match(contactController, /SpecializedDirectoryRepository\.signedInUid\(\) == uid/);
  assert.match(contactController, /results = results \+ page\.requests\.filter \{ seen\.add\(it\.id\) \}/);
  assert.match(contactController, /"approve", "decline", "revoke", "withdraw"/);
  assert.match(photo, /6 \* 1024 \* 1024/);
  assert.match(photo, /withContext\(Dispatchers\.IO\)/);
});
test("Recovery UI stays pure, platform OTP callbacks and validation have separate owners", () => {
  assert.doesNotMatch(recoveryUi, /import com\.google\.firebase|PasswordRecoveryRepository\.|FirebaseAuth\.getInstance\(/);
  assert.match(input, /object RecoveryInputRules/);
  assert.match(input, /MemberPasswordPolicy\.validate/);
  assert.doesNotMatch(input, /@Composable|import com\.google\.firebase|android\.content/);
  assert.match(otp, /repository\.sendOtp/);
  assert.match(recovery, /otpTransport\.send\(/);
  assert.match(recovery, /capturedFlowVersion != flowVersion/);
  assert.match(recovery, /RecoveryInputRules\.details\(/);
  assert.match(recovery, /RecoveryInputRules\.password\(/);
  assert.match(recovery, /onCompleted\(\)/);
});
