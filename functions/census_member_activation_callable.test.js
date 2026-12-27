"use strict";

// Real callable under isolated Firestore/Auth fakes. Does not send SMS, deploy,
// modify live records, or replace a device-level end-to-end test.
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");

class HttpsError extends Error {
  constructor(code, message) {super(message); this.code = code;}
}
const DELETE = "__DELETE_FIELD__";
function load() {
  const original = Module._load;
  Module._load = function(name, parent, main) {
    if (name === "firebase-functions/v2/https") {
      return {onCall: (opts, handler) => {
        assert.equal(opts.enforceAppCheck, true);
        return handler;
      }, HttpsError};
    }
    if (name === "firebase-admin/auth") return {getAuth: () => {throw Error("inject auth");}};
    if (name === "firebase-admin/firestore") return {
      getFirestore: () => {throw Error("inject db");},
      FieldValue: {serverTimestamp: () => "SERVER_TIMESTAMP", delete: () => DELETE}
    };
    return original.call(this, name, parent, main);
  };
  try {
    delete require.cache[require.resolve("./census_member_activation")];
    return require("./census_member_activation").createCensusMemberActivationCallable;
  } finally {Module._load = original;}
}
const create = load();
const PHONE_UID = "verified-shared-phone-uid";
const MOBILE = "9876543210";
const IDS = ["87123456", "86234567", "85345678"];
function doc(id, collection) {return `${collection}/${id}`;}
const CENSUS = "enterpriseCensusMembersV2";
const CLAIMS = "enterpriseMemberIdClaimsV2";
const FIELD = "enterpriseCensusMembersV4";
const USERS = "users";

function fixture() {
  const docs = new Map();
  const phone = {uid: PHONE_UID, email: `${IDS[0]}@kutchmuslim.com`,
    password: "CHANGED_LEGACY_PASSWORD", phoneNumber: `+91${MOBILE}`,
    disabled: false, customClaims: {}};
  const authUsers = new Map([[PHONE_UID, phone]]);
  // Earlier activated member with this shared contact number.
  docs.set(doc(PHONE_UID, USERS), {uid:PHONE_UID, memberId:IDS[0],
    accountActivated:true,phoneOwnershipVerified:true, accountStatus:"active"});
  for (const id of IDS.slice(1)) {
    docs.set(doc(id, CENSUS), {memberId:id, mobile:MOBILE, status:"approved",
      accountStatus:"censusOnly", activationStatus:"unclaimed", uid:null,
      name:"Census-only person", interestedInMarriage:"Yes"});
    docs.set(doc(id, CLAIMS), {memberId:id,kind:"census",status:"unclaimed",uid:null});
    docs.set(doc(id, FIELD), {memberId:id,name_gujarati:"કસોટી",accountActivated:false});
  }
  let failCreate = false;
  let failClaim = false;
  const auth = {
    getUser: async uid => {
      const u = authUsers.get(uid);
      if (!u) throw Object.assign(Error("not found"), {code:"auth/user-not-found"});
      return structuredClone(u);
    },
    createUser: async fields => {
      if (failCreate) {failCreate = false; throw Error("temporary create outage");}
      if (authUsers.has(fields.uid)) throw Object.assign(Error("uid exists"),{code:"auth/uid-already-exists"});
      if ([...authUsers.values()].some(u => u.email === fields.email))
        throw Object.assign(Error("email exists"),{code:"auth/email-already-exists"});
      authUsers.set(fields.uid, {...fields,disabled:false,customClaims:{},phoneNumber:null});
      return structuredClone(authUsers.get(fields.uid));
    },
    setCustomUserClaims: async (uid, claims) => {
      if (failClaim) {failClaim = false; throw Error("temporary claims outage");}
      authUsers.get(uid).customClaims = structuredClone(claims);
    }
  };
  function snap(path) {return {id:path.split("/").at(-1),exists:docs.has(path),
    data: () => docs.has(path) ? structuredClone(docs.get(path)) : undefined};}
  function ref(path) {return {path,id:path.split("/").at(-1),get:async()=>snap(path)};}
  const db = {
    collection: name => ({
      doc: id => ref(doc(id || `audit_${docs.size}`, name)),
      where: (key, op, value) => {
        assert.equal(key, "memberId");assert.equal(op,"==");
        const query = {limit: n => {assert.equal(n,2); return query;},
          get: async () => ({docs: [...docs.keys()].filter(p =>
            p.startsWith(`${name}/`) && p.split("/").length === 2 &&
            docs.get(p)?.memberId === value).map(snap).slice(0,2)})};
        return query;
      }
    }),
    runTransaction: async task => {
      const changes = [];
      const tx = {
        get: target => target.get(),
        update: (target, data) => changes.push(() => {
          assert.ok(docs.has(target.path),`missing ${target.path}`);
          const next = structuredClone(docs.get(target.path));
          for (const [key,value] of Object.entries(data)) {
            if (value === DELETE) delete next[key]; else next[key]=value;
          }
          docs.set(target.path,next);
        }),
        create: (target, data) => changes.push(() => {
          assert.equal(docs.has(target.path),false,`collision ${target.path}`);
          docs.set(target.path,structuredClone(data));
        })
      };
      const value = await task(tx);
      changes.forEach(fn => fn());
      return value;
    }
  };
  return {docs,authUsers,phone,db,auth,
    failOneCreate:()=>{failCreate=true;},failOneClaims:()=>{failClaim=true;}};
}
function request(memberId = IDS[1], tokenOverrides={}) {
  return {data:{memberId},auth:{uid:PHONE_UID,token:{
    phone_number:`+91${MOBILE}`,firebase:{sign_in_provider:"phone"},
    auth_time: Math.floor(Date.now()/1000),...tokenOverrides
  }}};
}
async function enabled(task) {
  const keys = ["GCLOUD_PROJECT","GOOGLE_CLOUD_PROJECT",
    "KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION","KMC_CENSUS_PRODUCTION_PROJECT_ID"];
  const old = Object.fromEntries(keys.map(k=>[k,process.env[k]]));
  process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  delete process.env.GOOGLE_CLOUD_PROJECT;
  process.env.KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION="true";
  process.env.KMC_CENSUS_PRODUCTION_PROJECT_ID="kutchmuslimcommunity-12f45";
  try {return await task();} finally {
    for (const k of keys) old[k] === undefined ? delete process.env[k] : process.env[k]=old[k];
  }
}

test("shared phone activation creates its OWN UID and default mobile password",()=>enabled(async()=>{
  const f=fixture();
  const result=await create({db:f.db,auth:f.auth})(request());
  assert.deepEqual(result,{activated:true,alreadyActive:false});
  const claimed=f.docs.get(doc(IDS[1],CLAIMS));
  assert.notEqual(claimed.uid,PHONE_UID);
  assert.equal(claimed.status,"active");
  assert.equal(f.authUsers.get(claimed.uid).password,MOBILE);
  assert.equal(f.authUsers.get(claimed.uid).phoneNumber,null);
  assert.equal(f.authUsers.get(claimed.uid).customClaims.kmcMemberId,IDS[1]);
  assert.equal(f.authUsers.get(claimed.uid).customClaims.kmcSharedPhoneActivated,true);
  assert.equal(f.docs.get(doc(claimed.uid,USERS)).memberId,IDS[1]);
  assert.equal(f.docs.get(doc(IDS[1],FIELD)).name_gujarati,"કસોટી");
  assert.equal(f.phone.email,`${IDS[0]}@kutchmuslim.com`);
  assert.equal(f.phone.password,"CHANGED_LEGACY_PASSWORD");
  assert.equal(f.docs.get(doc(PHONE_UID,USERS)).memberId,IDS[0]);
}));

test("two people using same phone get two distinct accounts and same default password",()=>enabled(async()=>{
  const f=fixture(); const handle=create({db:f.db,auth:f.auth});
  await handle(request(IDS[1]));
  await handle(request(IDS[2]));
  const u1=f.docs.get(doc(IDS[1],CLAIMS)).uid;
  const u2=f.docs.get(doc(IDS[2],CLAIMS)).uid;
  assert.notEqual(u1,u2);assert.notEqual(u1,PHONE_UID);assert.notEqual(u2,PHONE_UID);
  assert.equal(f.authUsers.get(u1).password,MOBILE);
  assert.equal(f.authUsers.get(u2).password,MOBILE);
}));

test("repeat activation never resets a changed password",()=>enabled(async()=>{
  const f=fixture(); const handle=create({db:f.db,auth:f.auth});
  await handle(request());
  const uid=f.docs.get(doc(IDS[1],CLAIMS)).uid;
  f.authUsers.get(uid).password="MEMBER_CHANGED_PASSWORD";
  assert.deepEqual(await handle(request()),{activated:true,alreadyActive:true});
  assert.equal(f.authUsers.get(uid).password,"MEMBER_CHANGED_PASSWORD");
}));

test("wrong SMS provider and mismatched token are rejected",()=>enabled(async()=>{
  const f=fixture();const call=create({db:f.db,auth:f.auth});
  await assert.rejects(call(request(IDS[1],{firebase:{sign_in_provider:"password"}})),
    err=>err.code==="permission-denied");
  await assert.rejects(call(request(IDS[1],{phone_number:"+919000000000"})),
    err=>err.code==="permission-denied");
  assert.equal(f.docs.get(doc(IDS[1],CLAIMS)).status,"unclaimed");
}));

test("registered phone mismatch cannot reserve account",()=>enabled(async()=>{
  const f=fixture();f.docs.get(doc(IDS[1],CENSUS)).mobile="9999999999";
  await assert.rejects(create({db:f.db,auth:f.auth})(request()),err=>err.code==="permission-denied");
  assert.equal(f.docs.get(doc(IDS[1],CLAIMS)).status,"unclaimed");
}));

test("deceased or suspended member cannot activate",()=>enabled(async()=>{
  const f=fixture();const call=create({db:f.db,auth:f.auth});
  f.docs.get(doc(IDS[1],CENSUS)).isDeceased=true;
  await assert.rejects(call(request()),err=>err.code==="failed-precondition");
  f.docs.get(doc(IDS[1],CENSUS)).isDeceased=false;
  f.docs.get(doc(IDS[1],CENSUS)).suspended=true;
  await assert.rejects(call(request()),err=>err.code==="failed-precondition");
}));

test("Auth create failure retains claim and retry is idempotent",()=>enabled(async()=>{
  const f=fixture();f.failOneCreate();const call=create({db:f.db,auth:f.auth});
  await assert.rejects(call(request()));
  const pending=f.docs.get(doc(IDS[1],CLAIMS));
  assert.equal(pending.status,"provisioning");
  await call(request());
  assert.equal(f.docs.get(doc(IDS[1],CLAIMS)).uid,pending.uid);
  assert.equal(f.authUsers.get(pending.uid).password,MOBILE);
}));

test("claims outage retries without resetting default or changed password",()=>enabled(async()=>{
  const f=fixture();f.failOneClaims();const call=create({db:f.db,auth:f.auth});
  await assert.rejects(call(request()));
  const uid=f.docs.get(doc(IDS[1],CLAIMS)).uid;
  f.authUsers.get(uid).password="INDEPENDENT_CHOICE";
  await call(request());
  assert.equal(f.authUsers.get(uid).password,"INDEPENDENT_CHOICE");
}));

test("preexisting email account refuses to overwrite another UID",()=>enabled(async()=>{
  const f=fixture();f.authUsers.set("other-uid",{uid:"other-uid",email:`${IDS[1]}@kutchmuslim.com`,
    password:"DO_NOT_CHANGE",disabled:false});
  await assert.rejects(create({db:f.db,auth:f.auth})(request()));
  assert.equal(f.authUsers.get("other-uid").password,"DO_NOT_CHANGE");
  assert.equal(f.docs.get(doc(IDS[1],CLAIMS)).status,"provisioning");
}));

test("fieldwise member-ID collision blocks provisioning before Auth creation",()=>enabled(async()=>{
  const f=fixture();f.docs.get(doc(IDS[1],FIELD)).memberId="99999999";
  await assert.rejects(create({db:f.db,auth:f.auth})(request()),err=>err.code==="failed-precondition");
  assert.equal(f.docs.get(doc(IDS[1],CLAIMS)).status,"unclaimed");
}));

test("activation stays separately disabled without the explicit live flag",async()=>{
  const f=fixture();const old=process.env.KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION;
  process.env.KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION="false";
  try {await assert.rejects(create({db:f.db,auth:f.auth})(request()),
    err=>err.code==="failed-precondition");}
  finally {old===undefined?delete process.env.KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION:
    process.env.KMC_ENABLE_CENSUS_ACTIVATION_V2_PRODUCTION=old;}
});
