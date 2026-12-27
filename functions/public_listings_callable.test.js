"use strict";
// Offline transaction simulation: confirms real booking callable behavior,
// not only its pure validator. Emulator and Android verification remain separate.
const {test}=require("node:test");
const assert=require("node:assert/strict");
const Module=require("node:module");
class HttpsError extends Error {constructor(code,message){super(message);this.code=code;}}
const UID="activated-user-10001";
const auth={getUser: async uid=>({uid,disabled:false,phoneNumber:"+919876543210",email:"12345678@kutchmuslim.com"})};
const oldLoad=Module._load;
Module._load=function(id,parent,isMain){
  if(id==="firebase-functions/v2/https") return {onCall:(_,callback)=>callback,HttpsError};
  if(id==="firebase-admin/auth") return {getAuth:()=>auth};
  if(id==="firebase-admin/firestore") return {getFirestore:()=>{throw Error("inject db");},
    FieldPath:{documentId:()=>"__name__"},FieldValue:{serverTimestamp:()=>"SERVER_TS"}};
  return oldLoad.call(this,id,parent,isMain);
};
let api;
try {delete require.cache[require.resolve("./public_listings")];api=require("./public_listings");}
finally {Module._load=oldLoad;}
function fixture(){
  const data=new Map();
  const profile={uid:UID,memberId:"12345678",mobile:"9876543210",accountStatus:"active",
    accountActivated:true,phoneOwnershipVerified:true};
  data.set(`users/${UID}`,profile);
  const approved={category:"ambulance",status:"active",approved:true,publicListingConsent:true,
    serviceName:"Hospital ambulance",phone:"9876543210"};
  data.set("enterprisePublicListingsV2/amb_1",approved);
  let revokedOnTransaction=false;
  const snapshot=path=>({id:path.split("/").at(-1),exists:data.has(path),data:()=>data.get(path)});
  const doc=path=>({path,id:path.split("/").at(-1),get:async()=>snapshot(path)});
  const db={collection:name=>({doc:id=>doc(`${name}/${id}`)}),
    runTransaction:async fn=>{
      const writes=[];
      const tx={get:async ref=>{
        if(revokedOnTransaction && ref.path==="enterprisePublicListingsV2/amb_1")
          return {id:"amb_1",data:()=>({...approved,approved:false})};
        return snapshot(ref.path);
      },create:(ref,row)=>writes.push(()=>data.set(ref.path,row)),
      set:(ref,row)=>writes.push(()=>data.set(ref.path,row))};
      const answer=await fn(tx);writes.forEach(fn=>fn());return answer;
    }};
  return {db,data,revokeInside:()=>{revokedOnTransaction=true;}};
}
function withStaging(fn){
  const names=["GCLOUD_PROJECT","KMC_ENABLE_PUBLIC_LISTINGS_V2","KMC_LISTINGS_STAGING_PROJECT_ID"];
  const previous=Object.fromEntries(names.map(n=>[n,process.env[n]]));
  process.env.GCLOUD_PROJECT="kmc-audit-stage";
  process.env.KMC_ENABLE_PUBLIC_LISTINGS_V2="true";
  process.env.KMC_LISTINGS_STAGING_PROJECT_ID="kmc-audit-stage";
  return Promise.resolve().then(fn).finally(()=>{
    for(const name of names) if(previous[name]===undefined)delete process.env[name];
    else process.env[name]=previous[name];
  });
}
const when=new Date(Date.now()+330*60000+3600000).toISOString().slice(0,16).replace("T"," ");
const payload={serviceId:"amb_1",requestId:"12345678-1234-1234-1234-123456789abc",
  patientName:"Example",mobile:"9876543210",pickupLocation:"Bhuj",dropLocation:"Hospital",
  requiredDateTime:when};
const request=data=>({data,auth:{uid:UID}});
test("same ambulance intent can retry, but a changed request cannot claim success",()=>withStaging(async()=>{
  const f=fixture();const run=api.createAmbulanceBookingCallable({db:f.db,auth});
  assert.equal((await run(request(payload))).status,"Pending");
  assert.equal((await run(request(payload))).status,"Pending");
  assert.equal([...f.data.keys()].filter(k=>k.startsWith("enterpriseAmbulanceRequestsV2/")).length,1);
  assert.equal(f.data.get(`enterpriseAmbulanceRequestLimitsV2/${UID}`).count,1);
  await assert.rejects(run(request({...payload,dropLocation:"Other hospital"})),
    e=>e.code==="already-exists");
}));
test("service revoked during transaction cannot receive a new booking",()=>withStaging(async()=>{
  const f=fixture();f.revokeInside();
  const run=api.createAmbulanceBookingCallable({db:f.db,auth});
  await assert.rejects(run(request(payload)),e=>e.code==="failed-precondition");
  assert.equal([...f.data.keys()].filter(k=>k.startsWith("enterpriseAmbulanceRequestsV2/")).length,0);
}));
test("production deployment stays blocked despite feature flags",async()=>{
  const f=fixture();const run=api.createAmbulanceBookingCallable({db:f.db,auth});
  const previous=[process.env.GCLOUD_PROJECT,process.env.KMC_ENABLE_PUBLIC_LISTINGS_V2,
    process.env.KMC_LISTINGS_STAGING_PROJECT_ID];
  try {process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
    process.env.KMC_ENABLE_PUBLIC_LISTINGS_V2="true";
    process.env.KMC_LISTINGS_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
    await assert.rejects(run(request(payload)),e=>e.code==="failed-precondition");
  } finally {
    ["GCLOUD_PROJECT","KMC_ENABLE_PUBLIC_LISTINGS_V2","KMC_LISTINGS_STAGING_PROJECT_ID"].forEach((key,i)=>{
      if(previous[i]===undefined)delete process.env[key];else process.env[key]=previous[i];
    });
  }
});
