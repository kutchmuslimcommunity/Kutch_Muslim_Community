"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {detectLanguage, validateBilingualFields, translationRequest, translationStagingEnabled} = require("./bilingual_translation_policy");

const pair = {originalText:"Javed", nameEn:"Javed", nameGu:"જાવેદ",
  sourceLanguage:"en", counterpartStatus:"manual"};
const canonical = {name:"Javed", fatherName:"અહમદ"};

test("detects Gujarati, Latin, mixed and non-text fields", () => {
  assert.equal(detectLanguage("જાવેદ"),"gu");
  assert.equal(detectLanguage("Javed"),"en");
  assert.equal(detectLanguage("જાવેદ Javed"),"mixed");
  assert.equal(detectLanguage("12345678"),"undetermined");
});
test("preserves human-corrected name pair", () => {
  assert.deepEqual(validateBilingualFields({name:pair}, canonical).name, pair);
});
test("Gujarati originals are kept unchanged", () => {
  const item = {originalText:"અહમદ", nameEn:"Ahmad", nameGu:"અહમદ",
    sourceLanguage:"gu",counterpartStatus:"suggested"};
  assert.equal(validateBilingualFields({fatherName:item},canonical).fatherName.nameGu,"અહમદ");
});
test("rejects injected admin fields and unknown member fields", () => {
  assert.throws(() => validateBilingualFields({adminRole:pair},canonical),/Invalid bilingual/);
  assert.throws(() => validateBilingualFields({name:{...pair,role:"admin"}},canonical),/Invalid bilingual/);
});
test("rejects replacing canonical original", () => {
  assert.throws(() => validateBilingualFields({name:{...pair,originalText:"Other"}},canonical),/Mismatched/);
  assert.throws(() => validateBilingualFields({name:{...pair,nameEn:"Other"}},canonical),/Mismatched/);
});
test("rejects alternate text in the wrong script", () => {
  assert.throws(() => validateBilingualFields({name:{...pair,nameGu:"English"}},canonical),/script/);
});
test("allows pending translation without fake alternate", () => {
  const item={...pair,nameGu:"",counterpartStatus:"pending"};
  assert.equal(validateBilingualFields({name:item},canonical).name.nameGu,"");
  assert.throws(()=>validateBilingualFields({name:{...pair,counterpartStatus:"pending"}},canonical),/Unexpected/);
});
test("prevents declaring unreviewed translation as manual without text", () => {
  assert.throws(()=>validateBilingualFields({name:{...pair,nameGu:""}},canonical),/Missing/);
});
test("accepts only bounded translatable text", () => {
  assert.equal(translationRequest({text:"Javed",kind:"name"}).targetLanguage,"gu");
  assert.equal(translationRequest({text:"હું ભુજમાં રહું છું",kind:"description"}).targetLanguage,"en");
  for(const input of [{text:"12345678",kind:"name"},{text:"A",kind:"name"},
    {text:"x".repeat(101),kind:"name"},{text:"a\0b",kind:"name"},
    {text:"Javed",kind:"password"},{text:"Javed",kind:"name",uid:"admin"}]) {
      assert.equal(translationRequest(input),null);
  }
});
test("never activates translation on production project", () => {
  const env={GOOGLE_CLOUD_PROJECT:"kmc-staging",KMC_TRANSLATION_STAGING_PROJECT_ID:"kmc-staging",
    KMC_ENABLE_BILINGUAL_TRANSLATION_V2:"true",KMC_TRANSLATION_RATE_SALT:"x".repeat(40)};
  assert.equal(translationStagingEnabled(env),true);
  assert.equal(translationStagingEnabled({...env,GOOGLE_CLOUD_PROJECT:"kutchmuslimcommunity-12f45",
    KMC_TRANSLATION_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(translationStagingEnabled({...env,KMC_TRANSLATION_RATE_SALT:"short"}),false);
});
