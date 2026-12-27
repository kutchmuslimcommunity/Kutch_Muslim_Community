"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {validateSaveRequest} = require("./profile_save_policy");
const {productionPatch} = require("./main_profile_production_policy");
const member = Object.freeze({memberId:"01234567", dob:"01/01/1990", gender:"Male", maritalStatus:"Single",
  bloodGroup:"A+", hasDisability:"No", disabilityType:"", disabilityPercentage:"", contactForBloodDonation:"No"});
const env = {KMC_ENABLE_CENSUS_DISCOVERY_V3:"true", KMC_CENSUS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"};
function patch(main, user=member, v2=user, v4=user, config=env) {
  const parsed = validateSaveRequest({main, specialized:[], revision:null}, user);
  return parsed && productionPatch(parsed, user, v2, v4, config);
}
test("each blood group including the existing unknown option synchronizes individually",()=>{
  for (const bloodGroup of ["A+","A-","B+","B-","AB+","AB-","O+","O-","Don't Know"]) {
    assert.deepEqual(patch({bloodGroup}), {registry:{bloodGroup}, fieldwise:{bloodGroup}});
  }
});
test("unknown group requires separate donor opt out; invalid group rejected",()=>{
  assert.equal(patch({bloodGroup:"Don't Know"}, {...member,contactForBloodDonation:"Yes"}),null);
  for (const bloodGroup of ["X+","", "Unknown"]) assert.equal(patch({bloodGroup}),null);
});
test("donor blood group change respects discovery gate and canonical demographics",()=>{
  assert.equal(patch({bloodGroup:"B+"},member,member,member,{}),null);
  for(const mismatch of [{bloodGroup:"O+"},{dob:"01/01/1991"},{gender:"Female"},{contactForBloodDonation:"Yes"}]) {
    assert.equal(patch({bloodGroup:"B+"},member,{...member,...mismatch}),null);
  }
});
test("complete standard disability details synchronize as individual fields",()=>{
  const main={hasDisability:"Yes",disabilityType:"Physical",disabilityPercentage:"21-40%"};
  assert.deepEqual(patch(main),{registry:main,fieldwise:main});
});
test("incomplete, malformed or custom disability fields rejected",()=>{
  for (const main of [{hasDisability:"Yes"},{hasDisability:"Other"},
    {hasDisability:"Yes",disabilityType:"Other",disabilityPercentage:"21-40%"},
    {hasDisability:"Yes",disabilityType:"Physical",disabilityPercentage:"101%"},
    {disabilityType:"Physical"}]) assert.equal(patch(main),null);
});
test("disability opt-out explicitly clears dependent fields and cannot overwrite corrected registry",()=>{
  const user={...member,hasDisability:"Yes",disabilityType:"Visual",disabilityPercentage:"41-60%"};
  assert.equal(patch({hasDisability:"No"},user),null);
  const main={hasDisability:"No",disabilityType:"",disabilityPercentage:""};
  assert.deepEqual(patch(main,user),{registry:main,fieldwise:main});
  assert.equal(patch(main,user,{...user,disabilityPercentage:"61-80%"}),null);
  assert.equal(patch(main,user,user,{...user,catalog_disabilityType_id:"custom-id"}),null);
});
test("other saves preserve historical disability details and protected identity remains blocked",()=>{
  const user={...member,hasDisability:"Yes",disabilityType:"Legacy custom"};
  assert.deepEqual(patch({bloodGroup:"B+"},user),{registry:{bloodGroup:"B+"},fieldwise:{bloodGroup:"B+"}});
  for(const main of [{gender:"Female"},{mobile:"9876543210"},{dob:"01/01/1991"},{samaj:"Other"},{taluka:"Bhuj"}]) assert.equal(patch(main),null);
});
