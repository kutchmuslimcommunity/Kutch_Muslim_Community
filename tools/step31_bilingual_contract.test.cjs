"use strict";
// Static integration contracts. These are NOT Android compilation/instrumentation.
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const ROOT = path.resolve(__dirname,"..");
const read = file => fs.readFileSync(path.join(ROOT,file),"utf8");
const reg="app/src/main/java/com/kutchmuslim/enterprise/features/registration/";
const ui=read(reg+"RegistrationUi.kt");
const controller=read(reg+"KmcRegistrationScreen.kt");
const repo=read("app/src/main/java/com/kutchmuslim/enterprise/features/bilingual/BilingualConversionRepository.kt");
const widget=read("app/src/main/java/com/kutchmuslim/enterprise/features/bilingual/BilingualNameInput.kt");
const backend=read("functions/census_registration_policy.js");

test("eight personal and family-name inputs reuse the isolated bilingual widget",()=>{
  assert.equal((ui.match(/BilingualNameInput\(/g)||[]).length,8);
  for(const key of ["name","surname","fatherName","fatherSurname","motherName",
    "husbandName","husbandSurname","brotherName"]){
    assert.ok(ui.includes(`draft = form.bilingualFields["${key}"]`),key);
    assert.ok(controller.includes(`"${key}"`),key);
  }
});
test("registration visual code never invokes Firebase or translation network APIs",()=>{
  assert.doesNotMatch(ui,/FirebaseFunctions|FirebaseFirestore|getHttpsCallable|android\.icu\.text\.Transliterator/);
  assert.doesNotMatch(widget,/FirebaseFunctions|FirebaseFirestore|getHttpsCallable|android\.icu\.text\.Transliterator/);
  assert.doesNotMatch(widget,/features\.registration|InvalidLabels/);
});
test("pending text cannot be overwritten by late cloud replies",()=>{
  assert.match(controller,/translationJobs\.remove\(key\)\?\.cancel\(\)/);
  assert.match(controller,/if \(current == draft\)/);
  assert.match(controller,/delay\(650\)/);
});
test("member data keeps the original and saves bilingual data privately",()=>{
  const intake=read("core/authentication/src/main/java/com/kutchmuslim/enterprise/core/authentication/CensusIntakeClient.kt");
  assert.match(intake,/"bilingualFields" to data\.bilingualFields/);
  assert.match(backend,/validateBilingualFields\(raw\.bilingualFields, result\)/);
  assert.match(backend,/"bilingualFields"/);
});
test("home greeting displays stored bilingual value or legacy fallback",()=>{
  const home=read("app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt");
  const service=read("app/src/main/java/com/kutchmuslim/enterprise/features/home/HomeRepository.kt");
  assert.match(home,/firstNameRecord\.display\(if \(gu\)/);
  assert.match(service,/BilingualText\.fromDocument\(data, "name"\)/);
});
test("server conversion is staging-only, bounded and App-Check enforced",()=>{
  const endpoint=read("functions/bilingual_translation.js");
  assert.match(endpoint,/enforceAppCheck: true/);
  assert.match(endpoint,/translationStagingEnabled/);
  assert.match(endpoint,/count >= 35/);
  assert.match(endpoint,/KMC_TRANSLATION_RATE_SALT/);
  assert.doesNotMatch(endpoint,/console\.(log|error)\(.*input/);
});
test("Android minSDK and reusable conversion fallback remain compatible",()=>{
  assert.match(repo,/Build\.VERSION\.SDK_INT >= 29/);
  assert.match(repo,/suggestCommunityBilingualTextV2/);
  assert.match(read("core/authentication/build.gradle.kts"),/implementation\(project\(":core:common"\)\)/);
});
