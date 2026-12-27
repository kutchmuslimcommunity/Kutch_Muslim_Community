"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error {constructor(code, message) {super(message); this.code=code;}}
const UID = "member-uid-100";
const REVIEW = "reviewer-uid-200";
const profile = id => ({uid:id,memberId:id===UID ? "12345678":"12345679",
  mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true});
const auth = {getUser:async id=>({uid:id,disabled:false,
  email:`${id===UID ? "12345678":"12345679"}@kutchmuslim.com`,phoneNumber:"+919876543210",
  customClaims:id===REVIEW ? {communityInstitutionReviewer:true}:{}})};
const original=Module._load;
Module._load=function(id,parent,isMain) {
  if(id==="firebase-functions/v2/https")return {onCall:(_,cb)=>cb,HttpsError};
  if(id==="firebase-admin/auth")return {getAuth:()=>auth};
  if(id==="firebase-admin/firestore")return {getFirestore:()=>{throw Error("Inject test DB");},
    FieldValue:{serverTimestamp:()=>"SERVER_TIME"},FieldPath:{documentId:()=>"__name__"}};
  return original.call(this,id,parent,isMain);
};
let api;
try {delete require.cache[require.resolve("./institutions")];api=require("./institutions");}
finally {Module._load=original;}

function fixture() {
  const data=new Map();let seq=0;
  const identities=new Map([
    [UID, {uid:UID,disabled:false,phoneNumber:"+919876543210"}],
    [REVIEW, {uid:REVIEW,disabled:false,phoneNumber:"+919876543210"}]
  ]);
  let authLookupCount=0;
  let authUnavailable=false;
  const directoryAuth={
    getUser:auth.getUser,
    getUsers:async identifiers=>{
      authLookupCount++;
      if(authUnavailable)throw Error("Auth unavailable");
      return {users:identifiers.map(x=>identities.get(x.uid)).filter(Boolean),notFound:[]};
    }
  };
  data.set(`users/${UID}`,profile(UID));data.set(`users/${REVIEW}`,profile(REVIEW));
  data.set(`enterpriseInstitutionReviewerScopesV2/${REVIEW}`,
    {status:"active",canReview:true,level:"district"});
  const snap=path=>({id:path.split("/").at(-1),exists:data.has(path),data:()=>data.get(path)});
  const doc=path=>({id:path.split("/").at(-1),path,get:async()=>snap(path)});
  function query(collection,cursor="",size=40) {
    return {get:async()=>{
      const docs=[...data].filter(([p])=>p.startsWith(`${collection}/`) &&
        !p.slice(collection.length+1).includes("/") &&p.slice(collection.length+1)>cursor)
        .sort(([a],[b])=>a.localeCompare(b)).slice(0,size)
        .map(([p,d])=>({id:p.split("/").at(-1),data:()=>d}));
      return {docs,size:docs.length};
    },startAfter:id=>query(collection,id,size),limit:n=>query(collection,cursor,n)};
  }
  const db={collection:name=>({doc:id=>doc(`${name}/${id||`generated-${++seq}`}`),
      orderBy:()=>query(name)}),
    runTransaction:async cb=>cb({get:async ref=>snap(ref.path),
      create:(ref,item)=>{assert.equal(data.has(ref.path),false);data.set(ref.path,item);},
      update:(ref,changes)=>{assert.ok(data.has(ref.path));data.set(ref.path,{...data.get(ref.path),...changes});},
      set:(ref,item)=>data.set(ref.path,item)})};
  return {db,data,identities,directoryAuth,
    lookups:()=>authLookupCount,failAuth:()=>{authUnavailable=true;}};
}
const example=()=>({category:"masjids",requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841bc",
  values:{name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",fajrJamat:"05:45 AM",
    contactNo:"9876543210"}});
const req=(data,uid=UID)=>({auth:{uid},data});
const saved={GCLOUD_PROJECT:process.env.GCLOUD_PROJECT,KMC_ENABLE_INSTITUTIONS_V2:process.env.KMC_ENABLE_INSTITUTIONS_V2,
  KMC_INSTITUTIONS_STAGING_PROJECT_ID:process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID};
process.env.GCLOUD_PROJECT="kmc-stage-isolated";
process.env.KMC_ENABLE_INSTITUTIONS_V2="true";
process.env.KMC_INSTITUTIONS_STAGING_PROJECT_ID="kmc-stage-isolated";
process.on("exit",()=>{for(const [k,v] of Object.entries(saved)) {if(v===undefined)delete process.env[k];else process.env[k]=v;}});

test("new institution request is pending, not direct public write",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const result=await submit(req(example()));
  assert.equal(result.status,"Pending");
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${result.id}`).uid,UID);
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,0);
  const repeat=await submit(req(example()));
  assert.equal(repeat.id,result.id);
  assert.equal([...data.keys()].filter(k=>k.startsWith("enterpriseInstitutionSubmissionsV2/")).length,1);
});

test("non-reviewer cannot approve even with an existing submission",async()=>{
  const {db}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},UID)),
    e=>e.code==="permission-denied");
});

test("scoped reviewer approves, publishes and redacts phone",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const list=api.createListInstitutionsCallable({db,auth});
  const item=await submit(req(example()));
  const before=await list(req({category:"masjids",limit:30}));
  assert.equal(before.records.length,0);
  const decided=await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  assert.equal(decided.status,"Approved");
  assert.equal(data.get(`masjids/community_${item.id}`).status,"Approved");
  const after=await list(req({category:"masjids",limit:30}));
  assert.equal(after.records.length,1);
  assert.equal(after.records[0].name,"Noor Masjid");
  assert.equal(after.records[0].contactNo,undefined);
  assert.equal(after.records[0].ownerUid,undefined);
});

test("repeated review is rejected and leaves only one public record",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},REVIEW)),
    e=>e.code==="not-found");
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,1);
});

test("reviewer rejects pending submission without publishing",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(example()));
  await review(req({id:item.id,revision:1,action:"reject",reason:"UNVERIFIED"},REVIEW));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Rejected");
  assert.equal([...data.keys()].filter(k=>k.startsWith("masjids/")).length,0);
});

test("approved edit preserves prayer values and masked contact when not changed",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    fajrAzan:"05:10 AM",contactNo:"9876543210",publicContactConsent:false});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    fajrJamat:"05:50 AM",contactNo:""};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.fajrJamat,"05:50 AM");
  assert.equal(saved.fajrAzan,"05:10 AM");
  assert.equal(saved.contactNo,"9876543210");
  assert.equal(saved.revision,3);
});

test("stale edit is rejected before submission",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:5});
  const input=example();input.institutionId="masjid-one";input.baseRevision=4;
  await assert.rejects(api.createSubmitInstitutionChangeCallable({db,auth})(req(input)),
    e=>e.code==="failed-precondition");
});


test("approved phone replacement withdraws old public consent and invalidates stale consent revision",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    ownerUid:UID,contactNo:"9876543210",publicContactConsent:true,contactConsentRevision:4});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    contactNo:"9999999999"};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({
    id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.contactNo,"9999999999");
  assert.equal(saved.publicContactConsent,false);
  assert.equal(saved.contactConsentRevision,5);
  assert.equal(saved.revision,3);
  const {institutionProjection}=require("./institution_policy");
  assert.equal(institutionProjection(saved,"masjid-one","masjids").contactNo,undefined);
});

test("approved masked or unchanged phone retains existing consent state",async()=>{
  const {db,data}=fixture();
  data.set("masjids/masjid-one",{...example().values,status:"Approved",revision:2,
    ownerUid:UID,contactNo:"9876543210",publicContactConsent:true,contactConsentRevision:8});
  const input=example();input.institutionId="masjid-one";input.baseRevision=2;
  input.values={name:"Noor Masjid Updated",taluka:"Bhuj",cityVillage:"Madhapar",
    contactNo:""};
  const submitted=await api.createSubmitInstitutionChangeCallable({db,auth})(req(input));
  await api.createReviewInstitutionChangeCallable({db,auth})(req({
    id:submitted.id,revision:1,action:"approve"},REVIEW));
  const saved=data.get("masjids/masjid-one");
  assert.equal(saved.contactNo,"9876543210");
  assert.equal(saved.publicContactConsent,true);
  assert.equal(saved.contactConsentRevision,8);
  assert.equal(saved.name,"Noor Masjid Updated");
});

// Step 40: existing public opt-in cannot outlive phone ownership.
function consentedMasjid(owner=UID, phone="9876543210") {
  return {name:"Noor Masjid",taluka:"Bhuj",cityVillage:"Madhapar",
    status:"Approved",revision:2,ownerUid:owner,contactNo:phone,
    email:"private@example.com",publicContactConsent:true};
}
test("directory shows opted-in contact only when Auth still verifies exact owner phone",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  data.set("masjids/one",consentedMasjid());
  const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
  const result=await list(req({category:"masjids",limit:20}));
  assert.equal(result.records[0].contactNo,"9876543210");
  assert.equal(result.records[0].ownerUid,undefined);
  assert.equal(result.records[0].email,undefined);
  assert.equal(lookups(),1);
});
test("directory immediately redacts phone if owner changes verified Auth number",async()=>{
  const {db,data,directoryAuth,identities}=fixture();
  data.set("masjids/one",consentedMasjid());
  identities.set(UID,{uid:UID,disabled:false,phoneNumber:"+919999999999"});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records.length,1);
  assert.equal(result.records[0].contactNo,undefined);
});
test("disabled, missing and mismatched owner records do not disclose phone",async()=>{
  const {db,data,directoryAuth,identities}=fixture();
  data.set("masjids/disabled",consentedMasjid());
  data.set("masjids/missing",consentedMasjid("missing-uid"));
  data.set("masjids/without-owner",{...consentedMasjid(),ownerUid:""});
  identities.set(UID,{uid:UID,disabled:true,phoneNumber:"+919876543210"});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records.length,3);
  assert.ok(result.records.every(x=>x.contactNo===undefined));
});
test("Auth lookup failure fails closed without breaking public directory",async()=>{
  const {db,data,directoryAuth,failAuth}=fixture();
  data.set("masjids/one",consentedMasjid());failAuth();
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records[0].name,"Noor Masjid");
  assert.equal(result.records[0].contactNo,undefined);
});
test("not consented means no Auth batch call and no contact",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  data.set("masjids/one",{...consentedMasjid(),publicContactConsent:false});
  const result=await api.createListInstitutionsCallable({db,auth:directoryAuth})(
    req({category:"masjids",limit:20}));
  assert.equal(result.records[0].contactNo,undefined);
  assert.equal(lookups(),0);
});
test("consented directory pagination batches unique UIDs with one Auth request per page",async()=>{
  const {db,data,directoryAuth,lookups}=fixture();
  for(let i=0;i<22;i++)data.set(`masjids/${String(i).padStart(3,"0")}`,consentedMasjid());
  const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
  const first=await list(req({category:"masjids",limit:20}));
  assert.equal(first.records.length,20);
  assert.ok(first.records.every(x=>x.contactNo==="9876543210"));
  const next=await list(req({category:"masjids",limit:20,cursor:first.cursor}));
  assert.equal(next.records.length,2);
  assert.equal(next.cursor,null);
  assert.equal(lookups(),2);
});
test("anonymous callers cannot use directory to request verified contacts",async()=>{
  const {db,data,directoryAuth}=fixture();
  data.set("masjids/one",consentedMasjid());
  await assert.rejects(api.createListInstitutionsCallable({db,auth:directoryAuth})(
    {auth:null,data:{category:"masjids",limit:20}}),e=>e.code==="unauthenticated");
});

// Step 41: Trust uses the same owner-only, scoped reviewer and approved-only flow.
function trustExample() {
  return {category:"trusts",requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841be",
    values:{name:"Noor Charitable Trust",taluka:"Bhuj",cityVillage:"Madhapar",
      registrationNo:"TR-2026-87",trustType:"Charitable",services:"Community education",
      contactNo:"9876543210",email:"private@example.com"}};
}
test("Trust submission stays private until a different authorized reviewer approves",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const list=api.createListInstitutionsCallable({db,auth});
  const item=await submit(req(trustExample()));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Pending");
  assert.equal((await list(req({category:"trusts",limit:20}))).records.length,0);
  await assert.rejects(review(req({id:item.id,revision:1,action:"approve"},UID)),e=>e.code==="permission-denied");
  await review(req({id:item.id,revision:1,action:"approve"},REVIEW));
  const result=await list(req({category:"trusts",limit:20}));
  assert.equal(result.records.length,1);
  assert.equal(result.records[0].registrationNo,"TR-2026-87");
  assert.equal(result.records[0].services,"Community education");
  for(const secret of ["email","ownerUid","uid","contactNo","approvedByUid"])
    assert.equal(result.records[0][secret],undefined);
});
test("Trust draft rejection never publishes into the public directory",async()=>{
  const {db,data}=fixture();
  const submit=api.createSubmitInstitutionChangeCallable({db,auth});
  const review=api.createReviewInstitutionChangeCallable({db,auth});
  const item=await submit(req(trustExample()));
  await review(req({id:item.id,revision:1,action:"reject",reason:"UNVERIFIED"},REVIEW));
  assert.equal(data.get(`enterpriseInstitutionSubmissionsV2/${item.id}`).status,"Rejected");
  assert.equal([...data.keys()].filter(x=>x.startsWith("trusts/")).length,0);
});

test("institution totals count eligible records across pages without returning identities", async () => {
  const {db,data}=fixture();
  for (let i=0;i<275;i++) data.set(`masjids/masjid-${String(i).padStart(3,"0")}`, {status:"Approved",name:"Masjid",taluka:"Bhuj",cityVillage:"Bhuj"});
  data.set("masjids/pending",{status:"Pending",name:"Hidden",taluka:"Bhuj",cityVillage:"Bhuj"});
  data.set("masjids/invalid",{status:"Approved",name:"Incomplete"});
  data.set("madresas/active",{status:"active",name:"Madresa",taluka:"Bhuj",cityVillage:"Bhuj"});
  const totals=api.createInstitutionTotalsCallable({db,auth});
  assert.deepEqual(await totals(req({})), {masjids:275,madresas:1,trusts:0});
  await assert.rejects(totals(req({},"")), e=>e.code==="unauthenticated");
  await assert.rejects(totals(req({category:"masjids"})), e=>e.code==="invalid-argument");
});


test("production directory and totals require active membership; writes stay disabled", async () => {
  const keys = ["GCLOUD_PROJECT", "KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION", "KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID", "KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION"];
  const old = Object.fromEntries(keys.map(k => [k, process.env[k]]));
  try {
    const {db,data,directoryAuth}=fixture();
    data.set("masjids/one",{...consentedMasjid(),publicContactConsent:false});
    data.set("masjids/two",{...consentedMasjid(),status:"Pending"});
    data.set("masjids/legacy",{name:"Legacy",taluka:"Bhuj",cityVillage:"Bhuj"});
    const before=JSON.stringify([...data]);
    const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
    const totals=api.createInstitutionTotalsCallable({db,auth:directoryAuth});
    process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
    process.env.KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID="kutchmuslimcommunity-12f45";
    process.env.KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION="false";
    await assert.rejects(list(req({category:"masjids",limit:20})),e=>e.code==="failed-precondition");
    await assert.rejects(totals(req({})),e=>e.code==="failed-precondition");
    process.env.KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION="true";
    process.env.KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION="false";
    const result=await list(req({category:"masjids",limit:20}));
    assert.equal(result.records.length,2);
    assert.ok(result.records.some(row=>row.id==="legacy"));
    for (const row of result.records) {
      assert.equal(row.contactNo,undefined);
      assert.equal(row.ownerUid,undefined);
      assert.notEqual(row.canEdit,true);
    }
    assert.deepEqual(await totals(req({})),{masjids:2,madresas:0,trusts:0});
    await assert.rejects(list({data:{category:"masjids",limit:20}}),e=>e.code==="unauthenticated");
    await assert.rejects(totals({data:{}}),e=>e.code==="unauthenticated");
    const disabledAuth={...directoryAuth,getUser:async uid=>({...await auth.getUser(uid),disabled:true})};
    await assert.rejects(api.createInstitutionTotalsCallable({db,auth:disabledAuth})(req({})),e=>e.code==="permission-denied");
    await assert.rejects(api.createSubmitInstitutionChangeCallable({db,auth})(req(example())),e=>e.code==="failed-precondition");
    await assert.rejects(api.createReviewInstitutionChangeCallable({db,auth})(req({})),e=>e.code==="failed-precondition");
    await assert.rejects(api.createSetMyInstitutionContactConsentCallable({db,auth})(req({})),e=>e.code==="failed-precondition");
    assert.equal(JSON.stringify([...data]),before);
  } finally {
    for (const k of keys) { if(old[k]===undefined) delete process.env[k]; else process.env[k]=old[k]; }
  }
});

test("V46 production direct publication includes legacy, publishes immediately and preserves private records", async () => {
  const keys=["GCLOUD_PROJECT","KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION","KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID","KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION"];
  const prior=Object.fromEntries(keys.map(k=>[k,process.env[k]]));
  try {
    Object.assign(process.env,{GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION:"true",KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45",KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION:"true"});
    const {db,data,directoryAuth}=fixture();
    const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
    const totals=api.createInstitutionTotalsCallable({db,auth:directoryAuth});
    const save=api.createSubmitInstitutionChangeCallable({db,auth});
    for (const category of ["masjids","madresas","trusts"]) {
      data.set(`${category}/legacy`,{name:"જૂની સંસ્થા",taluka:"Bhuj",cityVillage:"Bhuj",latitude:23.25,contactNo:"9876543210"});
      data.set(`${category}/pending`,{name:"Pending",taluka:"Bhuj",cityVillage:"Bhuj",status:"Pending"});
      data.set(`${category}/rejected`,{name:"Rejected",taluka:"Bhuj",cityVillage:"Bhuj",status:"Rejected"});
    }
    assert.deepEqual(await totals(req({})),{masjids:1,madresas:1,trusts:1});
    for (const category of ["masjids","madresas","trusts"]) {
      const result=await list(req({category,limit:20}));
      assert.equal(result.records.length,1);
      assert.equal(result.records[0].id,"legacy");
      assert.equal(result.records[0].canEdit,true);
      assert.equal(result.records[0].canEditContact,false);
      assert.equal(result.records[0].contactNo,undefined);
    }
    const input=example();
    const result=await save(req(input));
    assert.equal(result.status,"Published");
    assert.equal(data.get(`masjids/${result.id}`).ownerUid,UID);
    assert.equal(data.get(`masjids/${result.id}`).publicContactConsent,false);
    assert.deepEqual(await save(req(input)),result);
    assert.equal([...data.keys()].some(k=>k.startsWith("enterpriseInstitutionSubmissionsV2/")),false);
    assert.equal((await list(req({category:"masjids",limit:20}))).records.find(r=>r.id===result.id).canEdit,true);
    const update={...input,requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841bd",institutionId:result.id,baseRevision:1,values:{...input.values,name:"Updated Masjid",contactNo:""}};
    await save(req({...update,values:{...update.values,contactNo:"9999999999"}},REVIEW));
    assert.equal(data.get(`masjids/${result.id}`).ownerUid,UID);
    assert.equal(data.get(`masjids/${result.id}`).lastEditedByUid,REVIEW);
    await save(req({...update,requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841bf",institutionId:"legacy",baseRevision:0},REVIEW));
    assert.equal(data.get("masjids/legacy").ownerUid,undefined);
    assert.equal(data.get("masjids/legacy").contactNo,"9876543210");
    assert.equal(data.get(`masjids/${result.id}`).name,"Updated Masjid");
    assert.equal(data.get(`masjids/${result.id}`).contactNo,"9876543210");
    assert.equal(data.get(`masjids/${result.id}`).revision,2);
    await assert.rejects(save(req({...update,requestId:"e11ad55d-07da-4dfd-854b-0b98d5e841be"})),e=>e.code==="failed-precondition");
    assert.deepEqual(await totals(req({})),{masjids:2,madresas:1,trusts:1});
    for (const [i,category] of ["madresas","trusts"].entries()) {
      const result=await save(req({category,requestId:`e11ad55d-07da-4dfd-854b-0b98d5e841c${i}`,values:{name:"New institution",taluka:"Bhuj",cityVillage:"Bhuj"}}));
      assert.equal(data.get(`${category}/${result.id}`).status,"Published");
    }
    assert.deepEqual(await totals(req({})),{masjids:2,madresas:2,trusts:2});
    await assert.rejects(save({data:input}),e=>e.code==="unauthenticated");
    process.env.KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION="false";
    await assert.rejects(save(req(input)),e=>e.code==="failed-precondition");
    assert.equal((await totals(req({}))).masjids,2);
  } finally {
    for(const k of keys) if(prior[k]===undefined)delete process.env[k];else process.env[k]=prior[k];
  }
});


test("production legacy Masjid recovery traverses empty and full pages with original IDs and details", async () => {
  const keys=["GCLOUD_PROJECT","KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION","KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID","KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION"];
  const old=Object.fromEntries(keys.map(k=>[k,process.env[k]]));
  try {
    Object.assign(process.env,{GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_INSTITUTION_DIRECTORY_PRODUCTION:"true",KMC_INSTITUTION_DIRECTORY_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45"});
    delete process.env.KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION;
    const {db,data,directoryAuth}=fixture();
    // The first scan page contains only ineligible documents; it must still advance.
    for(let i=0;i<40;i++) data.set(`masjids/a-${String(i).padStart(3,"0")}`,{name:"Hidden",cityVillage:"Bhuj",taluka:"Bhuj",status:"Rejected"});
    const legacy={name:"જૂની મસ્જિદ",cityVillage:"Bhuj",taluka:"Bhuj",latitude:23.25778,longitude:69.669136,
      fajrAzan:"5:20 AM",fajrJamat:"5:50 AM",zuhrAzan:"1:00 PM",zuhrJamat:"1:30 PM",asrAzan:null,asrJamat:null,
      maghribAzan:"6:10 PM",maghribJamat:"6:15 PM",ishaAzan:"7:45 PM",ishaJamat:"8:00 PM",jumaAzan:"1:00 PM",jumaJamat:"1:30 PM",
      capacity:null,waqfNo:null,imamName:null,mutawalliName:null,contactNo:"9876543210",email:"private@example.com",ownerUid:"private-owner"};
    const expected=[];
    for(let i=0;i<83;i++) {
      const id=`m-${String(i).padStart(3,"0")}`; expected.push(id);
      data.set(`masjids/${id}`,{...legacy,...(i%3===0?{status:null}:i%3===1?{status:""}:{})});
    }
    data.set("madresas/legacy",{name:"Madresa",cityVillage:"Bhuj",taluka:"Bhuj"});
    data.set("trusts/legacy",{name:"Trust",cityVillage:"Bhuj",taluka:"Bhuj"});
    data.set("masjids/z-hidden",{...legacy,status:"Hidden"});
    data.set("masjids/z-pending",{...legacy,status:"Pending"});
    const before=JSON.stringify([...data]);
    const list=api.createListInstitutionsCallable({db,auth:directoryAuth});
    const totals=api.createInstitutionTotalsCallable({db,auth:directoryAuth});
    for (const direct of [undefined,"false","true"]) {
      if(direct===undefined) delete process.env.KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION;
      else process.env.KMC_ENABLE_INSTITUTION_DIRECT_PUBLICATION=direct;
      let cursor="", pages=0; const rows=[];
      do {
        const result=await list(req({category:"masjids",limit:40,cursor}));
        if(pages===0) {assert.equal(result.records.length,0);assert.ok(result.cursor);}
        rows.push(...result.records); cursor=result.cursor; assert.ok(++pages<10);
      } while(cursor);
      assert.deepEqual(rows.map(row=>row.id),expected);
      for(const row of rows) {
        assert.equal(row.name,legacy.name);assert.equal(row.taluka,"Bhuj");assert.equal(row.cityVillage,"Bhuj");
        assert.equal(row.latitude,String(legacy.latitude));assert.equal(row.longitude,String(legacy.longitude));
        for(const key of ["fajrAzan","fajrJamat","zuhrAzan","zuhrJamat","maghribAzan","maghribJamat","ishaAzan","ishaJamat","jumaAzan","jumaJamat"]) assert.equal(row[key],legacy[key]);
        for(const key of ["asrAzan","asrJamat","capacity","waqfNo","imamName","mutawalliName","contactNo","email","ownerUid"]) assert.equal(row[key],undefined);
        assert.equal(row.canEdit===true,direct==="true");
      }
      assert.deepEqual(await totals(req({})),{masjids:83,madresas:1,trusts:1});
      for(const category of ["madresas","trusts"]) assert.equal((await list(req({category,limit:40}))).records[0].id,"legacy");
    }
    assert.equal(JSON.stringify([...data]),before);
  } finally {for(const k of keys) if(old[k]===undefined)delete process.env[k];else process.env[k]=old[k];}
});
