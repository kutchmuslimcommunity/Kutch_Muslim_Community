"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const features = path.join(root, "app/src/main/java/com/kutchmuslim/enterprise/features");
function read(feature, file) { return fs.readFileSync(path.join(features, feature, file), "utf8"); }
function walk(dir) {
  return fs.readdirSync(dir, {withFileTypes:true}).flatMap(e => e.isDirectory() ? walk(path.join(dir,e.name)) : [path.join(dir,e.name)]);
}
test("all dedicated UI files remain free from direct Firebase imports and queries", () => {
  const files = walk(features).filter(p => p.endsWith("Ui.kt"));
  assert.ok(files.length >= 40, "expected approved and newly extracted UI components");
  for(const file of files) {
    const source = fs.readFileSync(file, "utf8");
    assert.doesNotMatch(source, /^import\s+com\.google\.firebase\./m, path.relative(root,file));
    assert.doesNotMatch(source, /(?:FirebaseFirestore|FirebaseStorage|FirebaseAuth|FirebaseFunctions)\.getInstance\(|getHttpsCallable\(|\.collection\("(?:users|members|news)"\)/, path.relative(root,file));
  }
});
test("directory layout and private thumbnail rendering delegate network operations", () => {
  assert.match(read("directory", "KmcSpecializedDirectoryScreen.kt"), /SpecializedDirectoryUi\(/);
  assert.match(read("directory", "SpecializedDirectoryUi.kt"), /onRequestContact\(person\)/);
  assert.match(read("profile", "PrivateProfileThumbnailController.kt"), /PrivateThumbnailRepository\.observe\(/);
  assert.match(read("profile", "PrivateProfileThumbnailController.kt"), /PrivateProfileThumbnailUi\(/);
  assert.match(read("profile", "SpecializedMediaContent.kt"), /SpecializedMediaUi\(/);
  assert.match(read("profile", "SpecializedMediaUi.kt"), /onConfirmRemove/);
  assert.match(read("profile", "MemberPrivacyConsentCard.kt"), /MemberPrivacyConsentRepository\.update\(/);
  assert.match(read("profile", "MemberPrivacyConsentCard.kt"), /MemberPrivacyConsentUi\(/);
});
test("updated screen coordinators no longer call Firebase directly", () => {
  for(const [feature,file,repository] of [
    ["content","KmcUpdatesScreen.kt","UpdatesRepository"],
    ["directory","KmcSpecializedDirectoryScreen.kt","SpecializedDirectoryRepository"],
    ["members","KmcLeadershipScreen.kt","LeadershipRepository"],
    ["publish","KmcPublishScreen.kt","PublicationRepository"],
    ["publish","KmcPublicationReviewScreen.kt","PublicationReviewRepository"],
    ["religious","KmcReligiousScreen.kt","InstitutionSubmissionRepository"]
  ]) {
    const s = read(feature,file);
    assert.doesNotMatch(s, /import com\.google\.firebase\.|\.getHttpsCallable\(|FirebaseStorage\.getInstance\(|FirebaseFirestore\.getInstance\(/, file);
    assert.match(s, new RegExp(repository), file);
  }
});
test("Safety confirmation UI cannot initiate location tracking or emergency writes", () => {
  const screen = read("safety", "KmcSafetyScreen.kt");
  const ui = read("safety", "SafetyConfirmationsUi.kt");
  for(const name of ["SafetyLocationSharingConsentUi","SafetyDeleteHistoryUi","SafetySignalConfirmationUi"]) {
    assert.match(ui, new RegExp(`internal fun ${name}\\(`));
    assert.match(screen, new RegExp(`${name}\\(`));
  }
  assert.doesNotMatch(ui, /LocationManager|SafetyRepository\.signal|FirebaseFirestore\.getInstance\(|FirebaseFunctions\.getInstance\(|FirebaseAuth\.getInstance\(|ContextCompat|SafetyLocationRepository/);
});
test("all converted repositories remain free of composable visual widgets", () => {
  for(const [feature,file] of [
    ["profile","MemberPrivacyConsentRepository.kt"],
    ["profile","PrivateThumbnailRepository.kt"],
    ["content","UpdatesRepository.kt"],
    ["members","LeadershipRepository.kt"],
    ["religious","InstitutionSubmissionRepository.kt"],
    ["publish","PublicationRepository.kt"],
    ["publish","PublicationReviewRepository.kt"]
  ]) {
    assert.doesNotMatch(read(feature,file), /@Composable|AlertDialog\(|OutlinedButton\(|TextField\(/, file);
  }
});
