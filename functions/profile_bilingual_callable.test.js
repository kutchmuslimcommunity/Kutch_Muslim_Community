"use strict";
const { test } = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error { constructor(code, message) { super(message); this.code=code; } }
const originalLoad = Module._load;
Module._load = function(id, parent, main) {
  if (id === "firebase-functions/v2/https") return {onCall: (_opts, handler) => handler, HttpsError};
  if (id === "firebase-admin/firestore") return {
    getFirestore: () => {throw Error("Inject fake Firestore");},
    FieldValue:{serverTimestamp: () => "SERVER_TIME",delete:()=>"DELETE_FOR_TEST"}
  };
  if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Inject fake Auth");}};
  return originalLoad.call(this, id, parent, main);
};
let create;
try {
  delete require.cache[require.resolve("./profile_save")];
  create = require("./profile_save").createSaveMyProfileCallable;
} finally { Module._load = originalLoad; }
const UID="user-activated-123";
const profile={uid:UID,memberId:"12345678",mobile:"9876543210",name:"Javed", surname:"Saiyad",
  gender:"Male",dob:"01/01/1992",maritalStatus:"Single",lookingForJob:"Yes",
  interestedInMarriage:"No",contactForBloodDonation:"No",
  accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,
  bilingualFields:{surname:{originalText:"Saiyad",nameEn:"Saiyad",nameGu:"સૈયદ",sourceLanguage:"en",counterpartStatus:"manual"}}};
const auth={getUser:async uid => ({uid, disabled:false,
  email:"12345678@kutchmuslim.com",phoneNumber:"+919876543210"})};
const en=(text,translation)=>({originalText:text,nameEn:text,nameGu:translation,
  sourceLanguage:"en",counterpartStatus:"manual"});
function fakeDb() {
  let serial=0;
  const docs=new Map([[`users/${UID}`,structuredClone(profile)]]);
  const ref=path=>({path,collection:name=>({doc:id=>ref(`${path}/${name}/${id}`)})});
  const db={collection:name=>({doc:id=>ref(`${name}/${id||`audit-${++serial}`}`),
    where:(field,op,value)=>({limit:n=>({query:{name,field,value,n}})})}),
    runTransaction:async callback=>{
      const writes=[];
      const tx={
        get:async target=>target.query ? {docs:[...docs.entries()].filter(([path,value])=>path.startsWith(target.query.name+"/") && path.split("/").length===2 && value[target.query.field]===target.query.value).slice(0,target.query.n).map(([path,value])=>({id:path.split("/")[1],data:()=>value}))} : ({data:()=>{const d=docs.get(target.path);return typeof d?.updatedAt === "number" ? {...d,updatedAt:{toMillis:()=>d.updatedAt}} : d;}}),
        update:(target, patch)=>writes.push(()=>{
          const data=structuredClone(docs.get(target.path));
          for (const [key,value] of Object.entries(patch)) {
            const parts=key.split(".");let target=data;
            for(const part of parts.slice(0,-1)) {target[part]??={};target=target[part];}
            if(value==="DELETE_FOR_TEST") delete target[parts.at(-1)];else target[parts.at(-1)]=value;
          }
          docs.set(target.path,data);
        }),
        set:(target,fields,opts)=>writes.push(()=>{
          const previous=docs.get(target.path)||{};
          const next={...previous,...fields};
          if (opts?.merge && fields.bilingualFields)next.bilingualFields={
            ...previous.bilingualFields,...fields.bilingualFields};
          docs.set(target.path,next);
        }),
        delete:target=>writes.push(()=>docs.delete(target.path)),
        create:(target,fields)=>writes.push(()=>{
          assert.equal(docs.has(target.path),false);
          docs.set(target.path,fields);
        })
      };
      const result=await callback(tx);
      for(const apply of writes)apply();
      return result;
    }};
  return {db,docs};
}
async function staged(fn) {
  const keys=["GCLOUD_PROJECT","GOOGLE_CLOUD_PROJECT","KMC_ENABLE_PROFILE_SAVE_V2","KMC_PROFILE_SAVE_STAGING_PROJECT_ID"];
  const old=Object.fromEntries(keys.map(k=>[k,process.env[k]]));
  process.env.GCLOUD_PROJECT="kmc-isolated-stage";delete process.env.GOOGLE_CLOUD_PROJECT;
  process.env.KMC_ENABLE_PROFILE_SAVE_V2="true";
  process.env.KMC_PROFILE_SAVE_STAGING_PROJECT_ID="kmc-isolated-stage";
  try {return await fn();}finally{
    for(const k of keys) if(old[k]===undefined)delete process.env[k];else process.env[k]=old[k];
  }
}
const request=body=>({auth:{uid:UID},data:body});
test("actual callable: partial bilingual update preserves surname and canonical name",()=>staged(async()=>{
  const f=fakeDb(), handler=create({db:f.db,auth});
  const out=await handler(request({main:{},bilingualFields:{name:en("Javed","જાવેદ")},specialized:[],revision:null}));
  assert.equal(out.saved,true);
  const user=f.docs.get(`users/${UID}`);
  assert.equal(user.name,"Javed");
  assert.equal(user.bilingualFields.name.nameGu,"જાવેદ");
  assert.equal(user.bilingualFields.surname.nameGu,"સૈયદ");
}));
test("actual callable: specialist translation merges existing independent fields",()=>staged(async()=>{
  const f=fakeDb();
  f.docs.set(`users/${UID}/specializedProfiles/career`,{
    ownerUid:UID,memberId:"12345678",type:"career",
    bilingualFields:{skills:en("Coding","કોડિંગ")}
  });
  const handler=create({db:f.db,auth});
  await handler(request({main:{},bilingualFields:{},specialized:[{type:"career",revision:null,
    values:{careerObjective:"I like coding",bilingualFields:{careerObjective:en("I like coding","મને કોડિંગ ગમે છે")}}}],revision:null}));
  const saved=f.docs.get(`users/${UID}/specializedProfiles/career`);
  assert.equal(saved.bilingualFields.skills.nameGu,"કોડિંગ");
  assert.equal(saved.bilingualFields.careerObjective.nameGu,"મને કોડિંગ ગમે છે");
}));
test("actual callable: unverified text or admin translation is rejected",()=>staged(async()=>{
  const f=fakeDb(),handler=create({db:f.db,auth});
  await assert.rejects(handler(request({main:{},bilingualFields:{role:en("Admin","પ્રબંધક")},specialized:[],revision:null})),
    err=>err.code==="invalid-argument");
  assert.equal(f.docs.get(`users/${UID}`).role,undefined);
}));


test("actual callable: partial and complete eligible Career auto-publish without review", () => staged(async () => {
  for (const [complete, expected] of [[false,"published"],[true,"published"]]) {
    const f = fakeDb();
    const handler = create({db:f.db,auth});
    const values = complete ? {
      isFresher:"Yes",jobTitle:"Analyst",industry:"IT",employmentType:"Full-time",
      locationScope:"Anywhere in Kutch",educationRecords:[{qualification:"BCom"}]
    } : {jobTitle:"Analyst"};
    const out = await handler(request({main:{}, bilingualFields:{},
      specialized:[{type:"career",revision:null,values}],revision:null}));
    assert.equal(out.saved,true);
    const saved = f.docs.get(`users/${UID}/specializedProfiles/career`);
    assert.equal(saved.status,expected);
    assert.equal(saved.reviewRequestStatus,"notRequired");
    assert.equal(saved.requiresReverification,false);
    assert.equal(saved.moderationStatus,"selfReported");
  }
}));

// Production-path tests use in-memory transactions, never a real project.
const LIVE = "kutchmuslimcommunity-12f45";
const CLAIM = "enterpriseMemberIdClaimsV2/12345678";
const V2 = "enterpriseCensusMembersV2/12345678";
const V4 = "enterpriseCensusMembersV4/12345678";
const USER = `users/${UID}`;
function productionDb() {
  const f = fakeDb();
  const user = {...f.docs.get(USER), censusMemberId:"12345678", monthlyIncome:"No Income"};
  f.docs.set(USER, user);
  const record = {...user, status:"approved", activationStatus:"active", preservedField:"untouched"};
  f.docs.set(V2, structuredClone(record));
  f.docs.set(V4, {...structuredClone(record), registrationSchemaVersion:4,
    surname_original:"Saiyad", surname_english:"Saiyad", surname_gujarati:"સૈયદ",
    surname_sourceLanguage:"en", surname_translationStatus:"manual"});
  f.docs.set(CLAIM,{kind:"census",status:"active",memberId:"12345678",uid:UID});
  return f;
}
async function live(fn) {
  const values={GCLOUD_PROJECT:LIVE, GOOGLE_CLOUD_PROJECT:LIVE,
    KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION:"true",KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID:LIVE,
    KMC_ENABLE_CENSUS_DISCOVERY_V3:"true",KMC_CENSUS_STAGING_PROJECT_ID:LIVE};
  const old=Object.fromEntries(Object.keys(values).map(k=>[k,process.env[k]]));
  Object.assign(process.env,values);
  try {await fn();} finally {
    for(const k of Object.keys(old)) if(old[k]===undefined)delete process.env[k];else process.env[k]=old[k];
  }
}
const body=(main={},bilingualFields={},specialized=[],revision=null)=>request({main,bilingualFields,specialized,revision});
const sharedAuth={getUser:async uid=>({uid,email:"12345678@kutchmuslim.com",customClaims:{kmcMemberId:"12345678",kmcSharedPhoneActivated:true}})};
async function rejected(f, input, code, a=sharedAuth) {
  const before=structuredClone(f.docs);
  await assert.rejects(create({db:f.db,auth:a})(input),err=>err.code===code);
  assert.deepEqual(f.docs,before);
}
test("production gate defaults off and staging flag cannot enable production",()=>live(async()=>{
  delete process.env.KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION;
  await rejected(productionDb(),body({monthlyIncome:"No Income"}),"failed-precondition");
}));
test("production rejects ambiguous project aliases",()=>live(async()=>{
  process.env.GCLOUD_PROJECT="other-project";
  await rejected(productionDb(),body({monthlyIncome:"No Income"}),"failed-precondition");
}));
test("production shared-phone member can save private bio without changing census",()=>live(async()=>{
  const f=productionDb();const old=structuredClone(f.docs.get(V2));
  const out=await create({db:f.db,auth:sharedAuth})(body({bio:"Hello"},{bio:en("Hello","નમસ્તે")}));
  assert.equal(out.saved,true);assert.equal(f.docs.get(USER).bio,"Hello");
  assert.deepEqual(f.docs.get(V2),old);assert.equal(f.docs.get(V4).bio,undefined);
}));
test("production name update mirrors V2 and flat V4 bilingual fields without changing identity",()=>live(async()=>{
  const f=productionDb();const out=await create({db:f.db,auth:sharedAuth})(body({name:"Example"},{name:en("Example","ઉદાહરણ")}));
  assert.equal(out.saved,true);
  for (const k of [USER,V2,V4]) {assert.equal(f.docs.get(k).name,"Example");assert.equal(f.docs.get(k).uid,UID);}
  assert.equal(f.docs.get(V2).bilingualFields.name.nameGu,"ઉદાહરણ");
  assert.equal(f.docs.get(V4).name_gujarati,"ઉદાહરણ");
  assert.equal(f.docs.get(V4).surname_gujarati,"સૈયદ");
  assert.equal(f.docs.get(V4).preservedField,"untouched");
}));
test("production income sync includes derived disclosure fields",()=>live(async()=>{
  const f=productionDb();await create({db:f.db,auth:sharedAuth})(body({monthlyIncome:"Do Not Want to Disclose"}));
  for(const k of [USER,V2,V4]){assert.equal(f.docs.get(k).monthlyIncome,"Do Not Want to Disclose");assert.equal(f.docs.get(k).incomeDisclosureStatus,"undisclosed");assert.equal(f.docs.get(k).excludeFromLowIncomeMIS,true);}
}));
test("production rejects arbitrary income values",()=>live(async()=>{
  await rejected(productionDb(),body({monthlyIncome:"arbitrary"}),"failed-precondition");
}));
test("production rejects another member even when phone matches",()=>live(async()=>{
  await rejected(productionDb(),body({monthlyIncome:"No Income"}),"permission-denied",{getUser:async uid=>({uid,email:"87654321@kutchmuslim.com",phoneNumber:"+919876543210"})});
}));
test("production rejects mismatched claim, missing V4, suspended registry and stale profile",()=>live(async()=>{
  for(const mutate of [f=>f.docs.get(CLAIM).uid="different-uid",f=>f.docs.delete(V4),f=>f.docs.get(V2).suspended=true]){
    const f=productionDb();mutate(f);await rejected(f,body({monthlyIncome:"No Income"}),"permission-denied");
  }
  await rejected(productionDb(),body({monthlyIncome:"No Income"},{},[],99),"aborted");
}));
test("production refuses separately corrected census or translation data",()=>live(async()=>{
  let f=productionDb();f.docs.get(V4).name="Corrected";
  await rejected(f,body({name:"Example"},{name:en("Example","ઉદાહરણ")}),"failed-precondition");
  f=productionDb();f.docs.get(V4).surname_gujarati="સુધારેલું";
  await rejected(f,body({},{surname:en("Saiyad","સૈયદ")}),"failed-precondition");
}));
test("production refuses family edges, opt-in changes and specialized saves",()=>live(async()=>{
  for(const input of [body({fatherAadhaar:"87654321"}),body({lookingForJob:"No"}),body({}, {}, [{type:"career",revision:null,values:{jobTitle:"Analyst"}}])]){
    await rejected(productionDb(),input,"failed-precondition");
  }
}));
test("production refuses name edit without translation or discovery configuration",()=>live(async()=>{
  await rejected(productionDb(),body({name:"Example"}),"failed-precondition");
  delete process.env.KMC_ENABLE_CENSUS_DISCOVERY_V3;
  await rejected(productionDb(),body({name:"Example"},{name:en("Example","ઉદાહરણ")}),"failed-precondition");
}));

test("production professional edit mirrors only selected standard fields and keeps identity",()=>live(async()=>{
  const f=productionDb();
  for(const k of [USER,V2,V4]) Object.assign(f.docs.get(k),{education:"B.A.",islamicQualification:"No",occupation:"Service"});
  const out=await create({db:f.db,auth:sharedAuth})(body({education:"Masters",occupation:"Business"}));
  assert.equal(out.saved,true);
  for(const k of [USER,V2,V4]) {
    const record=f.docs.get(k);
    assert.equal(record.education,"Masters"); assert.equal(record.occupation,"Business");
    assert.equal(record.islamicQualification,"No"); assert.equal(record.uid,UID);
    assert.equal(record.memberId,"12345678");
  }
}));
test("production professional edit rejects arbitrary, Other, age-ineligible and gender-ineligible choices",()=>live(async()=>{
  for(const main of [{education:"arbitrary"},{education:"Other"},{occupation:"Housewife"},{occupation:"Retired"}]) {
    const f=productionDb();
    const today=new Date(); const birth=`01/01/${today.getUTCFullYear()-25}`;
    for(const k of [USER,V2,V4]) f.docs.get(k).dob=birth;
    await rejected(f,body(main),"failed-precondition");
  }
}));
test("production professional edit rejects existing custom metadata in any record",()=>live(async()=>{
  for(const [k,metadata] of [[USER,{catalogIds:{education:"custom_x"}}],
    [V2,{pendingCatalogOptions:{education:{nameEn:"Custom"}}}], [V4,{custom_education_nameGu:"ઉદાહરણ"}],
    [V4,{catalog_education_id:"custom_x"}]]) {
    const f=productionDb(); Object.assign(f.docs.get(k),metadata);
    await rejected(f,body({education:"Masters"}),"failed-precondition");
  }
}));
test("production professional edit rejects census disagreement and missing discovery gate",()=>live(async()=>{
  let f=productionDb(); f.docs.get(V4).education="Corrected";
  await rejected(f,body({education:"Masters"}),"failed-precondition");
  f=productionDb(); f.docs.get(V2).dob="01/01/1993";
  await rejected(f,body({education:"Masters"}),"failed-precondition");
  delete process.env.KMC_ENABLE_CENSUS_DISCOVERY_V3;
  await rejected(productionDb(),body({occupation:"Business"}),"failed-precondition");
  const clean=productionDb();
  const out=await create({db:clean.db,auth:sharedAuth})(body({islamicQualification:"Basic Islamic Studies"}));
  assert.equal(out.saved,true);
}));

// New self-service correction is a dedicated, atomic owner-only operation.
function spouseFixture(){
 const f=productionDb();
 for(const path of [USER,V2,V4]) Object.assign(f.docs.get(path),{gender:"Male",maritalStatus:"Married",wifeAadhaar:"11111111",wifeName:"Old",wifeSurname:"Example",dependentsPendingMemberIds:[],updatedAt:12});
 Object.assign(f.docs.get(V4),{dependentCount:0,dependentMemberIds:[]});
 const target={memberId:"02222222",gender:"Female",dob:"01/01/1990",status:"approved",name:"New",surname:"Example",husbandAadhaar:"12345678"};
 f.docs.set("enterpriseCensusMembersV2/02222222",structuredClone(target));
 f.docs.set("enterpriseCensusMembersV4/02222222",structuredClone(target));
 f.docs.set("enterpriseMemberIdClaimsV2/02222222",{memberId:"02222222",kind:"census",status:"unclaimed",uid:null});
 return f;
}

test("spouse correction: actual callable writes owner references only; target unchanged",()=>live(async()=>{
 const old=process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION;process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION="true";
 try {
 const f=spouseFixture();const target=structuredClone(f.docs.get("enterpriseCensusMembersV2/02222222"));
 const input=body({spouseCorrection:{memberId:"02222222",previewGiven:"New",previewSurname:"Example"}},{},[],12);
 const result=await create({db:f.db,auth:sharedAuth})(input);assert.equal(result.saved,true);
 for(const p of [USER,V2,V4]) assert.equal(f.docs.get(p).wifeAadhaar,"02222222");
 assert.deepEqual(f.docs.get("enterpriseCensusMembersV2/02222222"),target);
 const bad=spouseFixture();bad.docs.get("enterpriseMemberIdClaimsV2/02222222").status="blocked";await rejected(bad,input,"failed-precondition");
 await rejected(spouseFixture(),{...input,data:{...input.data,revision:11}},"aborted");
 } finally {if(old===undefined)delete process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION;else process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION=old;}
}));

// V32.15: explicit owner edit; no admin review and no referenced-account writes.
const familyEditBody=(edit={})=>body({familyReferenceEdit:{role:"Mother",memberId:"08888888",givenName:"Example",surname:"Family",alive:"Yes",fatherMobile:"",bilingualFields:{givenName:en("Example","ઉદાહરણ"),surname:en("Family","પરિવાર")},...edit}}, {}, [], null);
test("production self-service family edit updates owner three documents, not target",()=>live(async()=>{
  const f=productionDb(), previous=process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION;
  process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION="true";
  try {
    const targetPath="enterpriseCensusMembersV2/08888888", target={memberId:"08888888",gender:"Female",name:"Different",surname:"Name",status:"approved"};
    f.docs.set(targetPath,structuredClone(target));
    const out=await create({db:f.db,auth:sharedAuth})(familyEditBody());
    assert.equal(out.saved,true);
    for(const k of [USER,V2,V4]) {assert.equal(f.docs.get(k).motherAadhaar,"08888888");assert.equal(f.docs.get(k).motherName,"Example Family");assert.equal(f.docs.get(k).uid,UID);}
    assert.equal(f.docs.get(V4).motherName_gujarati,"ઉદાહરણ પરિવાર");assert.deepEqual(f.docs.get(targetPath),target);
  } finally {if(previous===undefined)delete process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION;else process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION=previous;}
}));
test("production self-service family edit rejects wrong owner, duplicate ID, and stale revision without writes",()=>live(async()=>{
  const prev=process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION;process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION="true";
  try {
    const f=productionDb();f.docs.get(CLAIM).uid="other";await rejected(f,familyEditBody(),"permission-denied");
    await rejected(productionDb(),familyEditBody({memberId:"12345678"}),"failed-precondition");
    const stale=familyEditBody();stale.data.revision=10;await rejected(productionDb(),stale,"aborted");
  } finally {if(prev===undefined)delete process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION;else process.env.KMC_ENABLE_MAIN_PROFILE_DEPENDENTS_PRODUCTION=prev;}
}));

test("production catalog save updates only owner and canonical census documents",()=>live(async()=>{
  const f=productionDb();
  for(const key of [USER,V2,V4]) Object.assign(f.docs.get(key), {samaj:"Memon",taluka:"Bhuj",cityVillage:"Bhuj"});
  const next={samaj:"Arab",taluka:"Anjar",cityVillage:require("./main_profile_catalog_data.json").villages.Anjar[0]};
  const untouched={memberId:"09876543",samaj:"Memon"};
  f.docs.set("enterpriseCensusMembersV4/09876543",untouched);
  const out=await create({db:f.db,auth:sharedAuth})(body(next));
  assert.equal(out.saved,true);
  for(const key of [USER,V2,V4]) {
    for(const [field,value] of Object.entries(next)) assert.equal(f.docs.get(key)[field],value);
    assert.equal(f.docs.get(key).uid,UID);
  }
  assert.deepEqual(f.docs.get("enterpriseCensusMembersV4/09876543"),untouched);
  assert.equal(f.docs.get(V4).preservedField,"untouched");
}));
test("production catalog save rejects invalid pair without any writes",()=>live(async()=>{
  const f=productionDb();
  for(const key of [USER,V2,V4]) Object.assign(f.docs.get(key),{taluka:"Bhuj",cityVillage:"Bhuj"});
  const other=require("./main_profile_catalog_data.json").villages.Anjar.find(x=>!require("./main_profile_catalog_data.json").villages.Bhuj.includes(x));
  await rejected(f,body({cityVillage:other}),"failed-precondition");
}));

test("queued save rejects different authenticated owner before transaction or auth lookup",()=>staged(async()=>{
  const f=fakeDb(); const before=structuredClone([...f.docs]);
  const handler=create({db:{runTransaction:()=>{throw Error('must not reach transaction');}},auth:{getUser:()=>{throw Error('must not reach auth lookup');}}});
  await assert.rejects(handler(request({main:{},bilingualFields:{name:en("Javed","જાવેદ")},specialized:[],revision:null,queuedOwnerUid:"other-account"})),e=>e.code==="permission-denied");
  assert.deepEqual([...f.docs],before);
}));
test("queued save accepts matching owner and preserves strict request validation",()=>staged(async()=>{
  const f=fakeDb(),handler=create({db:f.db,auth});
  const out=await handler(request({main:{},bilingualFields:{name:en("Javed","જાવેદ")},specialized:[],revision:null,queuedOwnerUid:UID}));
  assert.equal(out.saved,true);
  assert.equal(f.docs.get(`users/${UID}`).bilingualFields.name.nameGu,"જાવેદ");
  const g=fakeDb(), invalid=create({db:g.db,auth});
  await assert.rejects(invalid(request({main:{},bilingualFields:{},specialized:[],revision:null,queuedOwnerUid:UID,extra:true})),e=>e.code==="invalid-argument");
}));
test("queued save does not bypass stale revision guard",()=>staged(async()=>{
  const f=fakeDb(),handler=create({db:f.db,auth});
  f.docs.get(`users/${UID}`).updatedAt=500;
  const before=structuredClone([...f.docs]);
  await assert.rejects(handler(request({main:{},bilingualFields:{name:en("Javed","જાવેદ")},specialized:[],revision:100,queuedOwnerUid:UID})),e=>e.code==="aborted");
  assert.deepEqual([...f.docs],before);
}));

const TOKEN="01234567-89ab-4cde-8fab-0123456789ab";
const queued=input=>({...input,data:{...input.data,queuedOwnerUid:UID,requestToken:TOKEN}});
test("V32.21: lost acknowledgement replays the atomic receipt after revision changed",()=>live(async()=>{
  const f=productionDb(),handler=create({db:f.db,auth:sharedAuth});
  for(const path of [USER,V2,V4]) f.docs.get(path).updatedAt=100;
  const input=queued(body({name:"Example"},{name:en("Example","ઉદાહરણ")},[],100));
  const response=await handler(input);assert.equal(response.requestToken,TOKEN);
  f.docs.get(USER).updatedAt=200;
  const before=structuredClone(f.docs);
  assert.deepEqual(await handler(input),response);assert.deepEqual(f.docs,before);
  assert.equal([...f.docs.keys()].filter(p=>p.startsWith("enterpriseProfileSaveReceiptsV1/")).length,1);
  await rejected(f,queued(body({name:"Different"},{name:en("Different","અલગ")},[],100)),"failed-precondition");
  f.docs.get(USER).accountStatus="suspended";
  await rejected(f,input,"permission-denied");
}));
test("V32.25: custom catalog value and Gujarati text synchronized, standard choice clears metadata",()=>live(async()=>{
 const f=productionDb(),handler=create({db:f.db,auth:sharedAuth});
 for(const p of [USER,V2,V4]) Object.assign(f.docs.get(p),{samaj:"Memon",updatedAt:12});
 const val="Example community";
 const first=await handler(queued(body({samaj:val,catalogSelectionEdit:{samaj:{mode:"custom",bilingual:en(val,"ઉદાહરણ સમાજ")}}},{},[],12)));
 assert.equal(first.saved,true);
 for(const p of [USER,V2,V4]) assert.equal(f.docs.get(p).samaj,val);
 assert.equal(f.docs.get(USER).pendingCatalogOptions.samaj.nameGu,"ઉદાહરણ સમાજ");
 assert.equal(f.docs.get(V4).custom_samaj_nameGu,"ઉદાહરણ સમાજ");
 for(const p of [USER,V2,V4]) f.docs.get(p).updatedAt=13;
 await handler(body({samaj:"Memon",catalogSelectionEdit:{samaj:{mode:"standard"}}},{},[],13));
 assert.equal(f.docs.get(USER).pendingCatalogOptions.samaj,undefined);
 assert.equal(f.docs.get(V4).custom_samaj_nameGu,"");
}));
test("V32.26: safe marital-status correction mirrors canonical records",()=>live(async()=>{
 const f=productionDb();await create({db:f.db,auth:sharedAuth})(body({maritalStatus:"Married"}));
 for(const p of [USER,V2,V4]) assert.equal(f.docs.get(p).maritalStatus,"Married");
 const g=productionDb();for(const p of [USER,V2,V4]) Object.assign(g.docs.get(p),{maritalStatus:"Married",wifeAadhaar:"08888888"});
 await rejected(g,body({maritalStatus:"Single"}),"failed-precondition");
}));

// Synthetic JPEG fixture, not a member photograph.
const JPEG="/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAAQABADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwD26iiigD//2Q==";
test("V32.24: versioned photo upload is immutable and acknowledgement replay does not re-upload",()=>live(async()=>{
 const f=productionDb();f.docs.get(USER).updatedAt=100;
 let stored, writes=0;
 const storage={bucket:()=>({file:path=>({save:async(bytes,opts)=>{assert.equal(opts.preconditionOpts.ifGenerationMatch,0);writes++;if(stored)throw Object.assign(Error(),{code:412});stored={path,bytes,opts};},getMetadata:async()=>[{contentType:"image/jpeg",size:stored.bytes.length,metadata:stored.opts.metadata.metadata}]})})};
 const input=queued(body({profilePhotoJpeg:JPEG},{},[],100));
 const handler=create({db:f.db,auth:sharedAuth,storage});
 const result=await handler(input);
 assert.equal(result.requestToken,TOKEN);assert.equal(writes,1);
 assert.equal(f.docs.get(USER).profilePhotoPath,`member_profile_photos/${UID}/photo_${TOKEN}.jpg`);
 assert.equal(f.docs.get(USER).profilePhotoUrl,"");
 const before=structuredClone(f.docs);assert.deepEqual(await handler(input),result);assert.deepEqual(f.docs,before);assert.equal(writes,1);
 const g=productionDb();g.docs.get(USER).updatedAt=100;
 await assert.rejects(create({db:g.db,auth:sharedAuth,storage})(queued(body({profilePhotoJpeg:"/9j/2Q=="},{},[],100))),e=>e.code==="invalid-argument");
 assert.equal(writes,1);
}));


test("V34.8 ordinary informed photo save records owner authorization without a second approval",()=>live(async()=>{
 const f=productionDb();f.docs.get(USER).updatedAt=100;
 let stored;
 const storage={bucket:()=>({file:path=>({save:async(bytes,opts)=>{stored={path,bytes,opts};},getMetadata:async()=>[{contentType:"image/jpeg",size:stored.bytes.length,metadata:stored.opts.metadata.metadata}]})})};
 await create({db:f.db,auth:sharedAuth,storage})(queued(body({profilePhotoJpeg:JPEG,jobsPhotoDisclosureVersion:1},{},[],100)));
 assert.equal(f.docs.get(USER).jobsOwnerPhotoAuthorized,true);
 assert.equal(f.docs.get(USER).jobPhotoConsent,"Yes");
}));
