"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {allowedProfessionalValue: allowed}=require("./main_profile_professional_policy");
test("education minimum ages match existing dropdowns",()=>{
  for(const [value,min] of [["Uneducated",3],["Pre-Primary",3],["Primary",6],["Secondary",13],
    ["Higher Secondary",16],["ITI",16],["Graduation",18],["Masters",21],["Ph.D.",24]]){
    assert.equal(allowed("education",value,min-1,"Male"),false);
    assert.equal(allowed("education",value,min,"Male"),true);
  }
});
test("Islamic qualification minimum ages match existing dropdowns",()=>{
  for(const [value,min] of [["No",3],["Basic Islamic Studies",3],["Quran Reading",5],
    ["Hafiz / Hafiza (حافظ / حافظة)",8],["Qari / Qariyah (قاريء / قارية)",12],
    ["Alim / Alimah (عالم / عالمة)",16],["Mufti (مفتي)",21]]){
    assert.equal(allowed("islamicQualification",value,min-1,"Female"),false);
    assert.equal(allowed("islamicQualification",value,min,"Female"),true);
  }
});
test("occupation conditions and invalid values",()=>{
  for(const value of ["Business","Service","Agriculture","Teacher","Doctor","Engineer","IT Professional","Unemployed","Student"]){
    assert.equal(allowed("occupation",value,17,"Male"),false);
    assert.equal(allowed("occupation",value,18,"Male"),true);
  }
  assert.equal(allowed("occupation","Housewife",18,"Female"),true);
  assert.equal(allowed("occupation","Housewife",18,"Male"),false);
  assert.equal(allowed("occupation","Retired",39,"Male"),false);
  assert.equal(allowed("occupation","Retired",40,"Male"),true);
  for(const key of ["education","islamicQualification","occupation"]) {
    assert.equal(allowed(key,"Other",45,"Male"),false);
    assert.equal(allowed(key,"",45,"Male"),false);
    assert.equal(allowed(key,"arbitrary",45,"Male"),false);
  }
  assert.equal(allowed("occupation","Business",null,"Male"),false);
});
