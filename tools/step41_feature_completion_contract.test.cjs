"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname,"..");
const read = p => fs.readFileSync(path.join(root,p),"utf8");
const features="app/src/main/java/com/kutchmuslim/enterprise/features/";

test("trust category is backend-allowlisted and protected by same staging, App Check and review gates",()=>{
  const policy=read("functions/institution_policy.js");
  const api=read("functions/institutions.js");
  assert.match(policy,/trusts:\s*"trusts"/);
  assert.match(policy,/trusts:\s*Object\.freeze\(/);
  assert.match(api,/enforceAppCheck:\s*true/);
  assert.match(policy,/env\.KMC_INSTITUTIONS_STAGING_PROJECT_ID\s*===\s*project/);
  assert.match(policy,/project\s*!==\s*"kutchmuslimcommunity-12f45"/);
  assert.match(api,/institutionReviewer\(uid, authUser, scope\.data\(\), item\)/);
  assert.match(api,/publicContactConsent:\s*false/);
  assert.match(read("security/staging/firestore.rules"),/match \/trusts\/\{id\} \{ allow read, write: if false; \}/);
});
test("Trust page is a real paginated callable directory, not a placeholder",()=>{
  const data=read(features+"religious/ReligiousData.kt");
  const screen=read(features+"religious/KmcReligiousScreen.kt");
  const ui=read(features+"religious/ReligiousUi.kt");
  assert.match(data,/setOf\("masjids", "madresas", "trusts"\)/);
  assert.match(data,/listCommunityInstitutionsV2/);
  assert.match(screen,/2 -> "trusts"/);
  assert.match(ui,/institutionTrustFields/);
  assert.doesNotMatch(ui,/TrustDirectoryUnavailableUi/);
});
test("Trust submission history and reviewer each use the same separate third tab",()=>{
  for(const file of ["KmcInstitutionHistoryScreen.kt","KmcInstitutionReviewScreen.kt"])
    assert.match(read(features+"religious/"+file),/else -> "trusts"/);
  for(const file of ["InstitutionHistoryUi.kt","InstitutionReviewUi.kt"])
    assert.match(read(features+"religious/"+file),/"Trust", "ટ્રસ્ટ"/);
});
test("Lawyers and Legal use separate category requests with restricted professional privacy",()=>{
  const screen=read(features+"help/KmcHelpScreen.kt");
  const policy=read("functions/public_listing_policy.js");
  const models=read(features+"help/HelpModels.kt");
  assert.match(screen,/"category" to "lawyer"/);
  assert.match(screen,/"category" to "legal"/);
  assert.match(models,/LAWYERS\(3/);
  assert.match(models,/LEGAL\(4/);
  assert.match(policy,/"doctor", "lawyer", "legal"/);
  assert.match(policy,/owner\.professionalListingConsent !== "Yes"/);
  assert.match(policy,/raw\.phone === owner\.mobile/);
});
test("Settings uses separate view and controller, Android OS notification route and existing privacy profile",()=>{
  const screen=read(features+"settings/KmcSettingsScreen.kt");
  const ui=read(features+"settings/SettingsUi.kt");
  const home=read(features+"home/KmcHomeScreen.kt");
  const nav=read("app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt");
  assert.match(screen,/ACTION_APP_NOTIFICATION_SETTINGS/);
  assert.match(screen,/FirebaseAuth\.getInstance\(\)\.currentUser\?\.uid == verifiedUid/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFirestore|FirebaseFunctions|android\.provider\.Settings/);
  assert.match(ui,/MemberScreen\("Settings", "સેટિંગ્સ"/);
  assert.match(home,/"settings" -> onFeature\("settings"\)/);
  assert.match(nav,/"settings" -> KmcSettingsScreen\(/);
  assert.match(nav,/navigate\(KmcRoutes\.Profile\)/);
});
