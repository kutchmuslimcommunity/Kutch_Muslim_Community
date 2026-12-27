"use strict";
// Source-only UI integration contracts. NOT Android Compose compilation or device QA.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const source = file => fs.readFileSync(path.join(root, file), "utf8");
const feature = (dir, name) => source(`app/src/main/java/com/kutchmuslim/enterprise/features/${dir}/${name}`);

test("Safety has two consent directions and separate explicit revocation confirmation", () => {
    const ui = feature("safety", "SafetyUi.kt");
    assert.match(ui, /People I track/);
    assert.match(ui, /People tracking me/);
    assert.match(ui, /toRevoke\?\.let/);
    assert.match(ui, /AlertDialog\(/);
    assert.match(ui, /onRevoke\(relationship\)/);
    assert.match(ui, /tel:112/);
    assert.match(ui, /not guaranteed/);
});

test("Safety UI preserves no dispatch or Firebase claims", () => {
    const ui = feature("safety", "SafetyUi.kt");
    assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFirestore|FirebaseFunctions|getHttpsCallable|FusedLocationProviderClient/);
    assert.match(ui, /Tracking requires consent/);
    assert.match(ui, /SafetyLocationControls\(/);
    assert.match(ui, /onViewLocation\(relationship\)/);
});

test("Settings connects profile, safety, notification permissions, admin and sign-out", () => {
    const ui = feature("settings", "SettingsUi.kt");
    const state = feature("settings", "KmcSettingsScreen.kt");
    const navigation = source("app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt");
    for (const name of ["onProfile", "onSafety", "onNotifications", "onAdminDesk", "onRequestLogout"]) {
        assert.match(ui, new RegExp(name));
    }
    assert.match(state, /onSafety = onSafety/);
    assert.match(navigation, /onSafety = \{ navigate\(KmcRoutes\.MemberFeature\("safety"\)\) \}/);
    assert.match(ui, /SettingsEnglishPreview/);
    assert.match(ui, /SettingsGujaratiPreview/);
});

test("Admin Desk uses scoped filtering only, with a real approval action", () => {
    const ui = feature("admin", "AdminDeskUi.kt");
    assert.match(ui, /Assignments within my scope/);
    assert.match(ui, /onManage/);
    assert.match(ui, /OTP and an independent approver/);
    assert.match(ui, /Load more assignments/);
    assert.doesNotMatch(ui, /FirebaseAuth|FirebaseFunctions|getHttpsCallable/);
});

test("Help has direct emergency dialer and separate medical/legal guidance", () => {
    const ui = feature("help", "HelpUi.kt");
    assert.match(ui, /PhoneDial\("112"/);
    assert.match(ui, /section == KmcHelpSection\.ASSISTANCE/);
    assert.match(ui, /Credentials not verified/);
    assert.match(ui, /onOpenBooking/);
});

test("Family graph UI preserves permission boundaries and interactive selection", () => {
    const ui = feature("family", "FamilyTreeUi.kt");
    assert.match(ui, /shared family connections/);
    assert.match(ui, /onSelectRelative\(person\.id\)/);
    assert.match(ui, /Visible relatives in this family/);
    assert.match(ui, /FamilyTreeDiagram/);
});

test("Institution UI retains all three tabs, reviewer/history, refresh, and approved-only notice", () => {
    const ui = feature("religious", "ReligiousUi.kt");
    assert.match(ui, /Masjid \/ Madresa \/ Trust/);
    assert.match(ui, /My institution submissions/);
    assert.match(ui, /Review pending institution changes/);
    assert.match(ui, /Only reviewed, approved institution details/);
    assert.match(ui, /onRefresh/);
});

test("Career and Matrimonial directories offer real filters, clear and contact request history", () => {
    const ui = feature("directory", "SpecializedDirectoryUi.kt");
    const controller = feature("directory", "KmcSpecializedDirectoryScreen.kt");
    assert.match(controller, /contactsOpen = true/);
    assert.match(controller, /contacts\.request\(type, person\.uid\)/);
    assert.match(ui, /FilterChip/);
    assert.match(ui, /View profile/);
    assert.match(ui, /Request contact/);
    assert.match(ui, /Contact details require a separate member-approved request/);
    assert.match(ui, /Clear/);
    assert.doesNotMatch(ui, /getHttpsCallable|FirebaseAuth|FirebaseFirestore|FirebaseStorage/);
});

test("Jobs page has working empty-state actions", () => {
    const ui = feature("jobs", "JobsUi.kt");
    assert.match(ui, /Clear all filters/);
    assert.match(ui, /onFiltersChange\(JobsFilters\(\)\)/);
    assert.match(ui, /Submit a job opening/);
    assert.match(ui, /onPublish/);
});

test("Members, Updates, Polls have localized states and pagination or refresh", () => {
    for (const [dir,file] of [["members","LeadershipUi.kt"], ["content","UpdatesUi.kt"], ["polls","PollsUi.kt"]]) {
        const ui = feature(dir, file);
        assert.match(ui, /MemberScreen\(/);
        assert.match(ui, /bilingual\(/);
        assert.match(ui, /loading/);
    }
});

test("Home and approved auth/profile/registration still have their original source files", () => {
    for (const [dir, file] of [["home","KmcHomeScreen.kt"], ["auth","LoginUi.kt"],
            ["registration","RegistrationUi.kt"], ["profile","MemberProfileChromeUi.kt"]]) {
        assert.ok(feature(dir, file).length > 500);
    }
});

test("Publish UI preserves approval-gated submission and history", () => {
    const ui = feature("publish", "PublishUi.kt");
    assert.match(ui, /Submissions remain private while pending/);
    assert.match(ui, /My submissions/);
    assert.match(ui, /Submit for approval/);
    assert.match(ui, /PublishDeleteDialogUi/);
});

test("Role management UI describes OTP step-up and independent approval", () => {
    const ui = feature("admin", "AdminRoleUi.kt");
    assert.match(ui, /fresh verified phone OTP/);
    assert.match(ui, /My jurisdiction/);
    assert.match(ui, /Request appointment/);
    assert.match(ui, /Request revocation/);
});
