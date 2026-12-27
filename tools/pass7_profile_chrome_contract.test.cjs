"use strict";
// Static source contracts only; NOT a Kotlin compiler, Firebase Emulator, or device test.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const source = (file) => fs.readFileSync(path.join(root, file), "utf8");
const ui = source("app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfileChromeUi.kt");
const screen = source("app/src/main/java/com/kutchmuslim/enterprise/features/profile/KmcMemberProfileScreen.kt");
const personal = source("app/src/main/java/com/kutchmuslim/enterprise/features/profile/MemberProfilePersonalTabUi.kt");

const chromeNames = [
  "MemberProfileTopBarUi",
  "MemberProfileSpecializedTabsUi",
  "MemberProfileIdentityUi",
  "MemberProfileEditActionsUi",
  "MemberProfileBottomNavigationUi"
];

test("all five pure UI components are defined and composed by the coordinator", () => {
  for (const name of chromeNames) {
    assert.match(ui, new RegExp(`internal fun ${name}\\(`));
    assert.match(screen + personal, new RegExp(`${name}\\(`));
    assert.equal((ui.match(new RegExp(`internal fun ${name}\\(`, "g")) || []).length, 1);
  }
});

test("chrome UI never accesses account state, Firebase, Firestore, Storage or network", () => {
  assert.doesNotMatch(ui, /import com\.google\.firebase|FirebaseAuth|FirebaseFirestore|FirebaseStorage|FirebaseFunctions|\.collection\(|\.document\(|getHttpsCallable|https?:\/\//);
  assert.doesNotMatch(ui, /onCreate|LaunchedEffect|DisposableEffect|mutableStateOf/);
});

test("approved profile top bar still has Back, centered title, edit toggle and Home", () => {
  assert.match(ui, /ic_kmc_back/);
  assert.match(ui, /ic_kmc_home/);
  assert.match(ui, /Modifier\.weight\(1f\)/);
  assert.match(ui, /55\.dp/);
  assert.match(ui, /if \(!loading && !hasError\)/);
  assert.match(ui, /enabled = canEdit/);
  assert.match(screen, /canEdit = !saving && !quickSaving/);
  assert.match(screen, /onToggleEdit = \{ if \(editing\) cancelEdit\(\) else beginEdit\(\) \}/);
});

test("specialized categories are selected by canonical id; eligibility remains in coordinator", () => {
  assert.match(ui, /selectedId == category\.id/);
  assert.match(ui, /onSelect\(category\.id\)/);
  assert.match(screen, /if \(selectedTab == 3 && !loading && error == null\)/);
  assert.match(screen, /categories = categories/);
  assert.match(screen, /onSelect = \{ selectedSpecial = it \}/);
  assert.match(screen, /val categories = buildList/);
});

test("identity continues to use a localized canonical name and same member ID", () => {
  assert.match(screen, /BilingualText\.fromDocument\(profile, it\)\.display\(language\)/);
  assert.match(screen, /memberId = profile\.str\("memberId"\)/);
  assert.match(personal, /cached = fromCache/);
  assert.match(ui, /clickable\(enabled = !uploadingPhoto, onClick = onPhotoClick\)/);
  assert.match(ui, /if \(uploadingPhoto\)/);
  assert.match(ui, /if \(cached\)/);
});

test("save and bottom tab handlers remain controlled by the coordinator", () => {
  assert.match(screen, /if \(editing && !loading && error == null\)/);
  assert.match(screen, /onCancel = ::cancelEdit/);
  assert.match(screen, /onSave = ::saveAll/);
  assert.match(screen, /onSelect = \{ selectedTab = it \}/);
  assert.match(ui, /enabled = !saving/g);
  assert.match(ui, /onClick = \{ onSelect\(index\) \}/);
  for (const s of ['"Personal"', '"Family"', '"Professional"', '"Specialized"']) assert.ok(ui.includes(s));
});

test("English and Gujarati previews and localized navigation titles are present", () => {
  assert.match(ui, /MemberProfileEnglishPreview/);
  assert.match(ui, /MemberProfileGujaratiPreview/);
  for (const phrase of ["મારી પ્રોફાઇલ", "સભ્ય ID", "પરિવાર", "વ્યવસાયિક", "વિશિષ્ટ", "Saved Changes"]) {
    if (phrase === "Saved Changes") continue;
    assert.ok(ui.includes(phrase), `Missing: ${phrase}`);
  }
  assert.match(ui, /✓ Save Changes/);
  assert.match(ui, /✓ ફેરફારો સાચવો/);
});
