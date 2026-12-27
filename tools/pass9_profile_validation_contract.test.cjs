"use strict";
// Source architecture checks; Android compilation and Firebase integration are separate gates.
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const dir = "app/src/main/java/com/kutchmuslim/enterprise/features/profile/";
const read = file => fs.readFileSync(path.join(root, dir + file), "utf8");
const screen = read("KmcMemberProfileScreen.kt");
const form = read("MemberProfileFormUi.kt");
const validation = read("MainProfileSaveValidation.kt");
const structured = read("SpecializedStructuredRules.kt");
const schema = read("SpecializedProfileSchema.kt");
const server = fs.readFileSync(path.join(root, "functions/profile_save_policy.js"), "utf8");

test("Profile text/select presentation is Compose-only and separate from Firebase coordinator", () => {
  for (const symbol of ["MainProfileTextFieldUi(", "MainProfileSelectFieldUi(", "BilingualProfileInput(", "SelectField("]) {
    assert.ok(form.includes(symbol), symbol);
  }
  for (const forbidden of ["FirebaseAuth", "FirebaseFirestore", "FirebaseFunctions", "FirebaseStorage", "getHttpsCallable", "addSnapshotListener"]) {
    assert.ok(!form.includes(forbidden), `Presentation imports ${forbidden}`);
  }
  assert.match(screen, /MainProfileTextFieldUi\(/);
  assert.match(screen, /MainProfileSelectFieldUi\(/);
});

test("Main Profile validation is pure and called before write payload", () => {
  assert.match(screen, /validateMainProfileDraft\(entered, dependentDraft\.toList\(\)\)/);
  assert.match(validation, /fun validateMainProfileDraft\(/);
  assert.match(validation, /dependentIds\.distinct\(\)/);
  assert.match(validation, /familyIds\.distinct\(\)/);
  assert.doesNotMatch(validation, /@Composable|Firebase|android\.content|LocalContext/);
  assert.match(screen, /MemberProfileRepository\.saveProfile\(/);
});

test("Career uses explicitly chosen fresher state and retains structured record checks", () => {
  assert.match(structured, /values\["isFresher"\] !in listOf\("Yes", "No"\)/);
  assert.match(structured, /currentlyWorkingHere"\] !in listOf\("Yes", "No"\)/);
  assert.match(server, /cleaned\.isFresher !== undefined && !yesNo\(cleaned\.isFresher\)/);
  assert.match(server, /workExperienceMonths\(cleaned\.employmentRecords\)/);
  assert.match(server, /function careerPublicationEligible\(/);
});

test("Matrimonial range and height checks exist both in UI and backend", () => {
  assert.match(schema, /partnerAgeMin"\]\.orEmpty\(\)\.isNotBlank\(\)/);
  assert.match(server, /boundedInteger\(cleaned\.partnerAgeMin, 18, 85\)/);
  assert.match(server, /boundedInteger\(cleaned\.heightCm, 90, 250\)/);
  assert.match(structured, /child\["gender"\] !in listOf\("Male", "Female", "Other"\)/);
});
