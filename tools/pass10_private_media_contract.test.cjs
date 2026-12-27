"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const native = read(base + "SpecializedPrivateMedia.kt");
const ui = read(base + "SpecializedMediaContent.kt");
const paths = read(base + "SpecializedMediaPaths.kt");
const thumbnailController = read(base + "PrivateProfileThumbnailController.kt");
const thumbnailRepository = read(base + "PrivateThumbnailRepository.kt");
const specializedMediaUi = read(base + "SpecializedMediaUi.kt");
const thumbnailUi = read(base + "PrivateProfileThumbnailUi.kt");
const rules = read("security/staging/storage.rules");
const emulatorTests = read("security/staging/tests/storage.rules.test.cjs");

test("private specialized attachments are create-only in staging Storage rules", () => {
  for (const m of [
    /match \/specialized_photos\/\{uid\}\/\{name\} \{([\s\S]*?)\n    \}/,
    /match \/specialized_profiles\/\{uid\}\/career\/\{name\} \{([\s\S]*?)\n    \}/
  ]) {
    const section = rules.match(m)?.[1];
    assert.ok(section, "private media Storage path missing");
    assert.match(section, /allow create: if activeOwner\(uid\)/);
    assert.match(section, /allow update: if false;/);
    assert.doesNotMatch(section, /allow create, update:/);
  }
});

test("emulator tests explicitly cover overwriting an existing photo and CV", () => {
  assert.match(emulatorTests, /specialized JPEG is immutable/);
  assert.match(emulatorTests, /private CV cannot be replaced in place/);
  assert.match(emulatorTests, /assertFails\(uploadBytes/);
});

test("native private paths are owner-specific file names and not URLs", () => {
  assert.match(paths, /objectPattern = Regex/);
  assert.match(paths, /fun cv\(uid: String, path: String\)/);
  assert.match(paths, /fun photo\(uid: String, path: String\)/);
  assert.match(native, /SpecializedMediaPaths\.cv\(uid, path\)/);
  assert.match(native, /SpecializedMediaPaths\.photo\(uid, path\)/);
});

test("media uploads and saving revalidate current Firebase Auth UID", () => {
  assert.match(native, /private fun isCurrentOwner/);
  assert.match(native, /Account changed before CV upload/);
  assert.match(native, /Account changed before photo upload/);
  assert.match(native, /Account changed while saving attachment/);
});

test("thumbnail fetches are owner-scoped and stale callbacks are discarded", () => {
  assert.match(thumbnailController, /DisposableEffect\(uid, path\)/);
  assert.match(thumbnailRepository, /if \(active && auth\.currentUser\?\.uid == uid\)/);
  assert.match(thumbnailRepository, /addAuthStateListener\(listener\)/);
  assert.match(thumbnailRepository, /removeAuthStateListener\(listener\)/);
  assert.match(thumbnailRepository, /state\.currentUser\?\.uid != uid/);
  assert.doesNotMatch(thumbnailUi, /FirebaseAuth|FirebaseStorage|FirebaseFirestore/);
  assert.match(ui, /remember\(uid, saved\["photoUrls"\]\)/);
});

test("CV cached preview is separated by member UID", () => {
  assert.match(native, /specialized_private\/\$uid/);
  assert.match(native, /Account changed while loading CV/);
});


test("legacy public CV links are not treated as private attachments", () => {
  assert.match(ui, /val hasPrivateCv = SpecializedMediaPaths\.cv\(uid, cvPath\)/);
  assert.match(specializedMediaUi, /Re-upload legacy CV as a private PDF/);
  assert.match(specializedMediaUi, /if \(hasPrivateCv\) \{/);
  assert.doesNotMatch(specializedMediaUi, /FirebaseAuth|FirebaseStorage|FirebaseFirestore/);
});
