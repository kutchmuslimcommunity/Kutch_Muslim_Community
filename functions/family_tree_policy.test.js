"use strict";
const test=require("node:test");const assert=require("node:assert/strict");
const {id,safeRelationIds,familyProjection,familyStagingAllowed,MAX_RECORDS}=require("./family_tree_policy");
const own={memberId:"12345678",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
  name:"Amina",surname:"Shah",mobile:"9876543210",dob:"01/01/1988",fatherAadhaar:"87654321",fatherName:"Rahim"};
test("self record is a minimal allowlist without sensitive fields",()=>{
  const item=familyProjection(own,true);assert.equal(item.fatherAadhaar,"87654321");
  assert.equal(item.mobile,undefined);assert.equal(item.dob,undefined);assert.equal(item.memberSearchConsent,undefined);
});
test("approved/census family relationships appear unless sharing is declined",()=>{
  assert.equal(familyProjection(own,false)?.name,"Amina");
  assert.equal(familyProjection({...own,accountStatus:"censusOnly",status:"approved"},false)?.name,"Amina");
  assert.equal(familyProjection({...own,familyTreeSharingConsent:"No"},false),null);
  assert.equal(familyProjection({...own,familyTreeVisibility:false},false),null);
  assert.equal(familyProjection({...own,directoryPermissionConfirmed:false},false),null);
});
test("suspended members are withheld; census-only members can appear",()=>{
  assert.equal(familyProjection({...own,suspended:true},true),null);
  assert.equal(familyProjection({...own,disabled:true},false),null);
  assert.equal(familyProjection({...own,accountStatus:"suspended"},true),null);
  assert.equal(familyProjection({...own,accountActivated:false,accountStatus:"censusOnly"},false)?.name,"Amina");
});
test("relationship IDs are bounded, valid and deduplicated",()=>{
  assert.deepEqual(safeRelationIds({...own,children:["87654321","foo","23456789","23456789"]}),["87654321","23456789"]);
  assert.equal(id("10527658"),"10527658");assert.equal(id("123"),"");assert.equal(MAX_RECORDS,128);
});
test("family service requires explicit gate and exact authorized project",()=>{
  const env={GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_FAMILY_TREE_V2:"true",KMC_FAMILY_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"};
  assert.equal(familyStagingAllowed(env),true);
  assert.equal(familyStagingAllowed({...env,KMC_ENABLE_FAMILY_TREE_V2:"false"}),false);
  assert.equal(familyStagingAllowed({...env,KMC_FAMILY_STAGING_PROJECT_ID:"unapproved-project"}),false);
});

test("Step 33 family projection returns only safe bilingual name data to consented relatives", () => {
  const {familyProjection} = require("./family_tree_policy");
  const base={memberId:"12345678",name:"Javed",surname:"Saiyad",accountStatus:"active",
    accountActivated:true,phoneOwnershipVerified:true,familyTreeSharingConsent:"Yes",
    bilingualFields:{name:{originalText:"Javed",nameEn:"Javed",nameGu:"જાવેદ",
      sourceLanguage:"en",counterpartStatus:"manual"},
      mobile:{originalText:"9876543210",nameEn:"9876543210",nameGu:"ફોન",
      sourceLanguage:"undetermined",counterpartStatus:"manual"}}};
  const result=familyProjection(base,false);
  assert.equal(result.bilingualFields.name.nameGu,"જાવેદ");
  assert.equal(result.bilingualFields.mobile,undefined);
  assert.equal(result.phone,undefined);
  assert.equal(familyProjection({...base,familyTreeSharingConsent:"No"},false),null);
});
