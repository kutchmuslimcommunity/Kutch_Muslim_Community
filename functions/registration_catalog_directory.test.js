"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {publicOption, stagingAllowed} = require("./registration_catalog_directory_policy");

test("only moderated active categories are exposed", () => {
  const input = {active: true, approved: true, nameEn: "Sample", nameGu: "નમૂનો", scope: "Bhuj", privateOwner: "secret"};
  assert.deepEqual(publicOption("samaj", input, "sample_1"), {id: "sample_1", category: "samaj", en: "Sample", gu: "નમૂનો", scope: "Bhuj", verified: false});
  assert.equal(publicOption("randomCollection", input, "sample_1"), null);
  assert.equal(publicOption("samaj", {...input, approved: false}, "sample_1"), null);
  assert.equal(publicOption("samaj", {...input, active: false}, "sample_1"), null);
});
test("legacy options exclude Other and never copy metadata wholesale", () => {
  assert.equal(publicOption("education", {labelEn: "Other", isOther: true}, "other", true), null);
  const option = publicOption("cityVillage", {labelEn: "Town", metadata: {talukaId: "Bhuj", internal: "secret"}}, "town", true);
  assert.equal(option.scope, "Bhuj");
  assert.equal(option.internal, undefined);
});
test("catalog endpoint cannot be enabled in live project", () => {
  assert.equal(stagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_CATALOGS_V2:"true",KMC_CATALOG_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}), false);
  assert.equal(stagingAllowed({GCLOUD_PROJECT:"kmc-stage",KMC_ENABLE_CATALOGS_V2:"true",KMC_CATALOG_STAGING_PROJECT_ID:"kmc-stage"}), true);
});
