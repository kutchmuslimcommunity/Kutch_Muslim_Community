"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const data = require("./main_profile_catalog_data.json");
const {validateSaveRequest} = require("./profile_save_policy");
const {productionPatch} = require("./main_profile_production_policy");
const owner = {memberId:"01234567", dob:"01/01/1990", gender:"Male", maritalStatus:"Single", samaj:"Memon", taluka:"Bhuj", cityVillage:"Bhuj"};
const env = {KMC_ENABLE_CENSUS_DISCOVERY_V3:"true",KMC_CENSUS_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"};
function patch(main, user=owner, v2=user, v4=user, config=env) {
  const parsed = validateSaveRequest({main, revision:null, specialized:[]}, user);
  return parsed && productionPatch(parsed,user,v2,v4,config);
}
test("server catalog exactly matches Registration fixed IDs and village scopes",()=>{
  const source=fs.readFileSync(path.join(__dirname,"../app/src/main/java/com/kutchmuslim/enterprise/features/registration/RegistrationCatalog.kt"),"utf8");
  for(const key of ["samaj","taluka"]){
    const block=source.split(`val ${key} = listOf(`)[1].split("\n    )")[0];
    assert.deepEqual(data[key],[...block.matchAll(/option\("([^"\\]+)",/g)].map(m=>m[1]).filter(x=>x!=="Other"));
  }
  const block=source.split("private val villageMap:")[1].split("fun villages(")[0];
  const rows=[...block.matchAll(/RegOption\("([^"\\]+)", "[^"\\]+", "[^"\\]+", scope = "([^"\\]+)"/g)];
  assert.equal(rows.length,block.split("\n").filter(l=>l.includes("RegOption(")).length);
  const groups={}; for(const [,id,scope] of rows) if(id!=="Other") (groups[scope]??=[]).push(id);
  assert.deepEqual(data.villages,groups);
});
test("every standard Samaj choice synchronizes field-wise",()=>{
  for(const samaj of data.samaj) assert.deepEqual(patch({samaj}),{registry:{samaj},fieldwise:{samaj}});
});
test("every standard taluka and village pair synchronizes",()=>{
  for(const [taluka, cities] of Object.entries(data.villages)) for(const cityVillage of cities) {
    const main={taluka,cityVillage}; assert.deepEqual(patch(main),{registry:main,fieldwise:main});
  }
});
test("city-only changes validate against saved taluka",()=>{
  const cityVillage=data.villages.Bhuj.find(x=>x!==owner.cityVillage);
  assert.deepEqual(patch({cityVillage}),{registry:{cityVillage},fieldwise:{cityVillage}});
  const invalid=data.villages.Anjar.find(x=>!data.villages.Bhuj.includes(x));
  assert.equal(patch({cityVillage:invalid}),null);
});
test("reject invalid, blank or Other choices and invalid taluka-only change",()=>{
  for(const main of [{samaj:"Other"},{samaj:""},{samaj:"Unknown"},{taluka:"Other"},{cityVillage:"Other"},{cityVillage:""},{taluka:"Anjar"},{taluka:"Fake",cityVillage:"Bhuj"}]) assert.equal(patch(main),null);
});
test("require projection configuration; reject stale location pair and samaj",()=>{
  assert.equal(patch({samaj:"Arab"},owner,owner,owner,{}),null);
  assert.equal(patch({cityVillage:data.villages.Bhuj[0]},owner,{...owner,taluka:"Anjar"}),null);
  assert.equal(patch({taluka:"Anjar",cityVillage:data.villages.Anjar[0]},owner,owner,{...owner,cityVillage:"Other"}),null);
  assert.equal(patch({samaj:"Arab"},owner,{...owner,samaj:"Jat"}),null);
});
test("protect existing custom metadata and preserve unrelated historic values",()=>{
  for(const record of [{catalogIds:{samaj:"custom_x"}},{pendingCatalogOptions:{samaj:{nameEn:"Legacy"}}},{catalog_samaj_id:"custom_y"},{custom_samaj_nameGu:"અન્ય"}]) assert.equal(patch({samaj:"Arab"},owner,owner,{...owner,...record}),null);
  assert.equal(patch({taluka:"Anjar",cityVillage:data.villages.Anjar[0]},owner,owner,{...owner,catalog_cityVillage_id:"custom_z"}),null);
  const legacy={...owner,samaj:"Legacy",taluka:"Legacy",cityVillage:"Legacy"};
  assert.deepEqual(patch({bloodGroup:"A+"},legacy),{registry:{bloodGroup:"A+"},fieldwise:{bloodGroup:"A+"}});
});
