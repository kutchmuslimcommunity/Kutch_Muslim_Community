"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const originalLoad = Module._load;
Module._load = function(id, parent, isMain) {
  if (id === "firebase-functions/v2/https") {
    return { onCall: (options, handler) => handler,
      HttpsError: class HttpsError extends Error { constructor(code, message) {super(message);this.code=code;} } };
  }
  if (id === "firebase-admin/firestore") return {
    getFirestore: () => null, Timestamp: { fromMillis: ms => ms }
  };
  if (id === "firebase-admin/auth") return { getAuth: () => null };
  return originalLoad.call(this,id,parent,isMain);
};
const { createRegistrationFamilyLookupCallable } = require("./registration_family_lookup");
Module._load = originalLoad;

const targetId="31415926", registering="27182818";
const environment = {
  GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",
  KMC_CENSUS_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45",
  KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1:"true",
  KMC_CENSUS_RATE_SALT:"Z".repeat(32)
};

function dbFixture({v2={},v4={},users={}}={}) {
  const databases={enterpriseCensusMembersV2:v2,enterpriseCensusMembersV4:v4,users};
  const lookupCounts = new Map();
  function getCollection(name) {
    const rows=databases[name]||{};
    return {
      doc(id) {
        return {
          async get() { return {id,exists:!!rows[id],data:()=>rows[id]}; },
          collection(sub) {
            return {
              doc(subId) {return {async get() {
                const data=rows[id]?.__dependents?.[subId];
                return {exists:!!data,data:()=>data};
              }}}
            };
          }
        };
      },
      where(field, op, value) {
        return {limit(count) {return {async get() {
          const matches=Object.entries(rows).filter(([id, record]) => op === "array-contains" ?
            Array.isArray(record[field]) && record[field].includes(value) : record[field]===value);
          return {docs:matches.slice(0,count).map(([id,data])=>({id,data:()=>data}))};
        }}}};
      }
    };
  }
  return {
    collection: getCollection,
    runTransaction: async operation => operation({
      async get(ref) {return {data:()=>lookupCounts.get(ref._id) || null};},
      set(ref,data) {lookupCounts.set(ref._id,data);}
    })
  };
}
function fixtureStore(data) {
  const inner=dbFixture(data);
  // The rate-limit counter uses a named collection. All refs must retain ID.
  const coll=inner.collection;
  inner.collection=function(name) {
    if (name === "enterpriseRegistrationFamilyLookupLimitsV1") {
      return {doc(id) {return {_id:id};}};
    }
    return coll(name);
  };
  return inner;
}
function run(db, memberId=targetId, relation="Husband") {
  const handler=createRegistrationFamilyLookupCallable({db,auth:{getUser:async uid=>({uid,disabled:false,phoneNumber:"+919000000000"})}});
  return handler({data:{memberId,registrantMemberId:registering,relation},rawRequest:{ip:"198.51.100.1"}});
}

const withEnv=async fn=>{
  const old=Object.fromEntries(Object.keys(environment).map(k=>[k,process.env[k]]));
  Object.assign(process.env,environment);
  try {await fn();} finally {for(const [k,v] of Object.entries(old)) {if(v===undefined)delete process.env[k];else process.env[k]=v;}}
};

test("census-only husband can be fetched before Firebase activation", async () => withEnv(async () => {
  const db=fixtureStore({v2:{[targetId]:{
    memberId:targetId,status:"approved",gender:"Male",name:"Given",surname:"Family",
    mobile:"9000000000",dob:"01/01/1990",accountActivated:false
  }}});
  const result=await run(db);
  assert.equal(result.member.givenName,"Given");
  assert.equal(result.member.source,"census");
  assert.equal(result.member.verifiedIdentity,false);
  assert.equal(result.member.mobile,undefined);
  assert.equal(result.member.dob,undefined);
}));

test("referenced-only deceased father is a historical suggestion", async () => withEnv(async () => {
  const db=fixtureStore({v2:{[registering]:{
    memberId:registering,status:"approved",fatherAadhaar:targetId,
    fatherName:"Elder",fatherSurname:"Family",isFatherAlive:"No"
  }}});
  const result=await run(db,targetId,"Father");
  assert.equal(result.member.givenName,"Elder");
  assert.equal(result.member.lifeStatus,"deceased");
  assert.equal(result.member.source,"familyReference");
  assert.equal(result.member.verifiedIdentity,false);
}));

test("registered woman cannot be fetched as husband", async () => withEnv(async () => {
  const db=fixtureStore({v2:{[targetId]:{
    memberId:targetId,status:"approved",gender:"Female",name:"Given",surname:"Family"
  }}});
  await assert.rejects(()=>run(db),err=>err.code==="failed-precondition");
}));

test("activated legacy member with verified Firebase phone can be referenced", async () => withEnv(async () => {
  const db=fixtureStore({users:{["generatedAuthUid_abcdefgh"]:{
    memberId:targetId,name:"Existing",surname:"Surname",gender:"Male",
    accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
    mobile:"9000000000"
  }}});
  const result=await run(db,targetId,"Husband");
  assert.equal(result.member.source,"activated");
  assert.equal(result.member.fullName,"Existing Surname");
  assert.equal(result.member.uid,undefined);
}));

test("reference-only records entered as dependents are available as suggestions", async () => withEnv(async () => {
  const db=fixtureStore({v4:{[registering]:{
    memberId:registering,status:"approved",dependentMemberIds:[targetId],
    __dependents:{[targetId]:{memberId:targetId,relationship:"Daughter",givenName:"Younger",surname:"Family"}}
  }}});
  const result=await run(db,targetId,"Daughter");
  assert.equal(result.member.givenName,"Younger");
  assert.equal(result.member.source,"familyReference");
}));

test("reference collisions are not silently resolved", async () => withEnv(async () => {
  const db=fixtureStore({v2:{
    [registering]:{memberId:registering,status:"approved",fatherAadhaar:targetId,fatherName:"One",fatherSurname:"Family"},
    ["61803398"]:{memberId:"61803398",status:"approved",fatherAadhaar:targetId,fatherName:"Different",fatherSurname:"Family"}
  }});
  const result=await run(db,targetId,"Father");
  assert.equal(result.member,null);
  assert.equal(result.reason,"conflicting-references");
}));

test("empty reference matches do not expose another record", async () => withEnv(async () => {
  const result=await run(fixtureStore(),targetId,"Mother");
  assert.equal(result.member,null);
  assert.equal(result.reason,"not-found");
}));

test("not enabled by default", async () => {
  const old=process.env.KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1;
  process.env.KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1="false";
  try {await assert.rejects(()=>run(fixtureStore()),error=>error.code==="failed-precondition");}
  finally {if(old===undefined)delete process.env.KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1;else process.env.KMC_ENABLE_REGISTRATION_FAMILY_LOOKUP_V1=old;}
});
