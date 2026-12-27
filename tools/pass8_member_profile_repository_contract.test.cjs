"use strict";
// Source/architecture contracts only, not Android compilation or Firebase Emulator tests.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const profileDir = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const source = (file) => fs.readFileSync(path.join(root, profileDir, file), "utf8");
const repo = source("MemberProfileRepository.kt");
const screen = source("KmcMemberProfileScreen.kt");
const models = source("ProfileModelsAndRules.kt");
const personal = source("MemberProfilePersonalTabUi.kt");

const methods = ["observe", "readPhoto", "savePhoto", "readSpecialized", "saveQuickPreference", "lookupMember", "saveProfile", "changeMatrimonialVisibility"];

test("profile data boundary has eight functions and no Compose or UI dependency", () => {
  for (const method of methods) {
    assert.match(repo, new RegExp(`fun ${method}\\(`), `Missing ${method}`);
    assert.match(screen, new RegExp(`MemberProfileRepository\\.${method}\\(`), `Coordinator bypasses ${method}`);
  }
  assert.doesNotMatch(repo, /androidx\.compose|@Composable|MutableState|LocalContext|Toast|Snackbar/);
});

test("UI coordinator no longer accesses Firestore, Storage, or Firebase Functions directly", () => {
  assert.doesNotMatch(screen, /FirebaseFirestore|FirebaseStorage|FirebaseFunctions|MetadataChanges|SetOptions|\.addSnapshotListener\(|\.getHttpsCallable\(|\.collection\(/);
  assert.match(screen, /MemberProfileIdentity\.matches\(/);
  assert.match(screen, /auth\.currentUser\?\.uid == verifiedUid/);
});

test("profile subscriptions are detached and late responses ignored", () => {
  assert.match(repo, /addSnapshotListener\(MetadataChanges\.INCLUDE\)/);
  assert.match(screen, /var active = true[\s\S]*MemberProfileRepository\.observe\(verifiedUid\)/);
  assert.match(screen, /if \(!active \|\| auth\.currentUser\?\.uid != verifiedUid\) return@observe/);
  assert.match(screen, /onDispose \{ active = false; registration\.remove\(\) \}/);
});

test("specialized response uses captured category and disposal guard", () => {
  assert.match(screen, /val requestedType = selectedSpecial/);
  assert.match(screen, /readSpecialized\(verifiedUid, requestedType\)/);
  assert.match(screen, /if \(!active \|\| auth\.currentUser\?\.uid != verifiedUid\) return@readSpecialized/);
  assert.match(screen, /specialDocuments\[requestedType\] = result/);
  assert.doesNotMatch(screen, /specialDocuments\[selectedSpecial\]\s*=\s*it\.data/);
});

test("all server-authorized profile callables keep their original names", () => {
  for (const name of ["setMyQuickPreferenceV2", "lookupCommunityMemberV2", "saveMyProfileV2", "setMyMatrimonialVisibilityV2"]) {
    assert.match(repo, new RegExp(`getHttpsCallable\\("${name}"\\)`));
  }
});

test("photo visibility remains owner-only and success requires storage plus metadata write", () => {
  assert.match(repo, /auth\.currentUser\?\.uid != uid/);
  assert.match(repo, /getBytes\(6L \* 1024 \* 1024\)/);
  assert.match(repo, /image\.size > 6 \* 1024 \* 1024/);
  assert.match(repo, /"member_profile_photos\/\$uid\/profile\.jpg"/);
  assert.match(repo, /"profilePhotoUrl" to url\.toString\(\)/);
  assert.match(repo, /addOnSuccessListener \{ finished\(PhotoSaveOutcome\.SAVED\) \}/);
  assert.match(screen, /PhotoSaveOutcome\.PROFILE_UPDATE_FAILED/);
});

test("only canonical specialized profile IDs are read", () => {
  const ids = [...models.matchAll(/SpecialCategory\("([a-z]+)",/g)].map(m => m[1]);
  assert.equal(ids.length, 7);
  for (const id of ids) assert.ok(repo.includes(`"${id}"`), `Missing ${id}`);
  assert.match(repo, /type !in specializedTypes/);
});

test("all member-scoped transient profile state resets when UID changes", () => {
  for (const field of ["fromCache", "editing", "saving", "quickSaving", "uploadingPhoto", "message", "photoPicker", "photoEditor", "cameraFile", "pickingDateFor", "loadingDependentId"]) {
    assert.match(screen, new RegExp(`var ${field} by remember\\(verifiedUid\\)`));
  }
  for (const field of ["selectedTab", "selectedSpecial"]) {
    assert.match(screen, new RegExp(`var ${field} by rememberSaveable\\(verifiedUid\\)`));
  }
});

test("member save still enforces verified mobile/DOB separation and offline block", () => {
  assert.match(screen, /field\("mobile"\) != profile\.str\("mobile"\)/);
  assert.match(screen, /field\("dob"\) != profile\.str\("dob"\)/);
  assert.match(screen, /if \(fromCache\)/);
  assert.match(repo, /"main" to mainChanges/);
  assert.match(repo, /"revision" to revision/);
  assert.doesNotMatch(screen, /FieldValue\.serverTimestamp\(\)/);
});

test("screen still uses approved UI and bilingual navigation", () => {
  for (const name of ["MemberProfileTopBarUi", "MemberProfileSpecializedTabsUi", "MemberProfileIdentityUi", "MemberProfileEditActionsUi", "MemberProfileBottomNavigationUi", "MainProfileTextFieldUi", "MainProfileSelectFieldUi"]) {
    assert.ok((screen + personal).includes(`${name}(`), `Missing screen composition: ${name}`);
  }
  assert.match(source("MemberProfileFormUi.kt"), /BilingualProfileInput\(/);
  assert.ok(screen.includes("ફરી લૉગિન કરો"));
  assert.ok(screen.includes("Unable to load specialized details. Tap Retry."));
});
