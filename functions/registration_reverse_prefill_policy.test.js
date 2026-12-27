"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const P = require("./registration_reverse_prefill_policy");
const owner = {memberId:"51357924",status:"approved",name:"TestOwner",surname:"Example",gender:"Male",
  wifeAadhaar:"64271835",wifeName:"TestPartner",wifeSurname:"Example"};
test("reverse spouse link suggests spouse, female and married, without verification", () => {
  const ref = P.fromOwner(owner,"64271835","wife");
  const reply = P.reconcile([ref],"TestPartner","Example");
  assert.equal(reply.gender,"Female"); assert.equal(reply.maritalStatus,"Married");
  assert.deepEqual(reply.suggestions.map(x=>[x.relation,x.memberId]),[["Husband","51357924"]]);
  assert.equal(reply.verified,false);
  assert.equal(reply.suggestions[0].mobile,undefined);
});
test("child dependent suggests the directly recorded parent only", () => {
  const ref = P.fromDependent(owner,{memberId:"86423857",givenName:"Muhammad",surname:"Example",relationship:"Son"},"86423857");
  const reply = P.reconcile([ref],"Muhammad","Example");
  assert.equal(reply.gender,"Male");
  assert.deepEqual(reply.suggestions.map(x=>x.relation),["Father"]);
  assert.equal(reply.suggestions[0].memberId,"51357924");
});
test("separate parent references can suggest both directly recorded parents", () => {
  const child="86423857";
  const father=P.fromDependent({...owner,memberId:"51357924"},
    {memberId:child,givenName:"TestChild",surname:"Example",relationship:"Son"}, child);
  const mother=P.fromDependent({...owner,memberId:"75318642",name:"OtherParent",gender:"Female"},
    {memberId:child,givenName:"TestChild",surname:"Example",relationship:"Son"},child);
  const result=P.reconcile([father,mother],"TestChild","Example");
  assert.deepEqual(result.suggestions.map(x=>x.relation).sort(),["Father","Mother"]);
  assert.equal(result.verified,false);
});
test("V4 dependent Gujarati spelling is preserved exactly", () => {
  const child="86423857";
  const candidate=P.fromDependent(owner,{memberId:child,givenName:"TestChild",surname:"Example",
    relationship:"Son",givenName_original:"TestChild",givenName_english:"TestChild",
    givenName_gujarati:"બાળક",surname_original:"Example",surname_english:"Example",
    surname_gujarati:"ઉદાહરણ"},child);
  const result=P.reconcile([candidate],"TestChild","Example");
  assert.equal(result.givenDraft.nameGu,"બાળક");
  assert.equal(result.surnameDraft.nameGu,"ઉદાહરણ");
});
test("never disclose family details when entered name does not match", () => {
  const ref=P.fromOwner(owner,"64271835","wife");
  assert.deepEqual(P.reconcile([ref],"Another Person","Example"),{found:false,reason:"no-matching-reference"});
});
test("conflicting spouses require manual review", () => {
  const one=P.fromOwner(owner,"64271835","wife");
  const two=P.fromOwner({...owner,memberId:"43271586",name:"Other Partner"},"64271835","wife");
  assert.deepEqual(P.reconcile([one,two],"TestPartner","Example"),{found:false,reason:"conflicting-references"});
});
test("surname disagreement in other references is not silently ignored", () => {
  const one=P.fromOwner(owner,"64271835","wife");
  const two=P.fromOwner({...owner,memberId:"43271586",surname:"OtherFamily",wifeSurname:"OtherFamily"},"64271835","wife");
  const result=P.reconcile([one,two],"TestPartner","Example");
  assert.deepEqual(result,{found:false,reason:"conflicting-references"});
});
test("refuse a family-sharing opt-out", () => {
  assert.equal(P.fromOwner({...owner,familyTreeSharingConsent:"No"},"64271835","wife"),null);
});
test("id validation is exactly 8 decimal digits", () => {
  assert.equal(P.validId("64271835"),true);
  assert.equal(P.validId("2424242"),false);
});
