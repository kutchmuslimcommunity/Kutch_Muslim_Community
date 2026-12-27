"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const {requestId} = require("./specialized_contact_policy");
class HttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
const SELF = "requesterAccount123";
const OWNER = "ownerAccount123";
const FOREIGN = "unrelatedAccount123";
const identity = uid => {
  const memberId = uid === OWNER ? "12345678" : uid === FOREIGN ? "22222222" : "87654321";
  const mobile = uid === OWNER ? "9876543210" : uid === FOREIGN ? "9888888888" : "9123456780";
  return {memberId, mobile, dob:"15/02/1995", name:"Test", surname:"Member",
    accountStatus:"active", accountActivated:true, phoneOwnershipVerified:true};
};
const authUser = uid => {
  const member = identity(uid);
  return {uid, disabled:false, email:`${member.memberId}@kutchmuslim.com`, phoneNumber:`+91${member.mobile}`};
};
const records = new Map();
const allUsers = new Map([[SELF,identity(SELF)],[OWNER,identity(OWNER)],[FOREIGN,identity(FOREIGN)]]);
const authOverrides = new Map();
let db;
const snapshot = (id, data) => ({id, exists:Boolean(data), data:()=>data});
function collectionQuery(filters=[], order=[], cursorId="", limit=20) {
  const query = {
    where(key, op, value) { assert.equal(op,"=="); return collectionQuery([...filters,[key,value]],order,cursorId,limit); },
    orderBy(field,dir) { return collectionQuery(filters,[...order,[field,dir]],cursorId,limit); },
    startAfter(marker) { return collectionQuery(filters,order,marker.id,limit); },
    limit(n) { return collectionQuery(filters,order,cursorId,n); },
    async get() {
      assert.deepEqual(order,[["createdAt","desc"],["__name__","desc"]]);
      const values=[...records].filter(([,r])=>filters.every(([f,v])=>r[f]===v))
        .sort(([a,ar],[b,br])=>br.createdAt-ar.createdAt || b.localeCompare(a));
      const offset=cursorId ? values.findIndex(([id])=>id===cursorId) + 1 : 0;
      const filtered=values.slice(offset,offset+limit).map(([id,r])=>snapshot(id,r));
      return {docs:filtered,empty:filtered.length===0};
    }
  };
  return query;
}
const document = (name,id) => ({id, path:`${name}/${id}`, get: async()=> {
  if (name === "users") return snapshot(id,allUsers.get(id));
  return snapshot(id,records.get(id));
}});
db = {
  collection(name) {return {
    doc(id) {return document(name,id);},
    where(key,op,val) {assert.equal(name,"enterprise_contact_requests");return collectionQuery().where(key,op,val);}
  };},
  getAll:async(...refs)=>refs.map(ref=>{
    if (ref.path.includes("specializedProfiles")) return snapshot(ref.id,{status:"published", contactVisibility:"After Approval",photoConsent:"Yes"});
    return snapshot(ref.id,allUsers.get(ref.id));
  })
};
const auth={
  getUser:async uid=>authOverrides.get(uid) ?? authUser(uid),
  getUsers:async entries=>({users:entries.map(e=>authOverrides.get(e.uid) ?? authUser(e.uid)),notFound:[]})
};
const original=Module._load;
Module._load=function(id,parent,main) {
  if(id==="firebase-functions/v2/https") return {onCall:(_,fn)=>fn,HttpsError};
  if(id==="firebase-functions/v2/firestore") return {onDocumentWritten:(_,fn)=>fn};
  if(id==="firebase-admin/firestore") return {getFirestore:()=>db,FieldValue:{serverTimestamp:()=>"now"}};
  if(id==="firebase-admin/auth")return {getAuth:()=>auth};
  if(id==="firebase-admin/storage")return {getStorage:()=>({})};
  return original.call(this,id,parent,main);
};
let api;
try {delete require.cache[require.resolve("./specialized_contact")]; api=require("./specialized_contact");}
finally {Module._load=original;}
const saved=Object.fromEntries(["GCLOUD_PROJECT","KMC_ENABLE_SPECIALIZED_CONTACT_V2","KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID"].map(k=>[k,process.env[k]]));
process.env.GCLOUD_PROJECT="kmc-pass14-stage";
process.env.KMC_ENABLE_SPECIALIZED_CONTACT_V2="true";
process.env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID="kmc-pass14-stage";
process.on("exit",()=>{for(const [k,v] of Object.entries(saved)) if(v===undefined) delete process.env[k]; else process.env[k]=v;});
const req=(data,uid=SELF)=>({auth:{uid},data});
function insert(n=27) {
  records.clear(); authOverrides.clear();
  for(let i=0;i<n;i++) {
    const ownerUid=i===10? FOREIGN: OWNER;
    const requesterUid=i===10 ? FOREIGN : SELF;
    // Only records with the authenticated requester are visible as outgoing.
    const id=requestId("career",requesterUid,`${ownerUid}${i}`);
    records.set(id,{ownerUid,requesterUid,type:"career",status:"pending",createdAt:1000+i,updatedAt:1000+i,
      requesterName:"Private requester",ownerName:`Member ${i}`,approvedMobile:"1234567890"});
  }
  return records.size;
}
test("outgoing history loads all requests in bounded pages without repetition",async()=>{
  insert(29);
  let cursor=""; const seen=new Set(); let pages=0;
  do {
    const result=await api.listEnterpriseContactRequests(req({type:"career",direction:"outgoing",cursor}));
    assert.ok(result.requests.length<=20);
    for(const row of result.requests){assert.ok(!seen.has(row.id));seen.add(row.id);
      assert.equal(row.mobile,""); assert.equal(row.ownerUid,undefined);assert.equal(row.approvedMobile,undefined);}
    cursor=result.nextCursor || ""; pages++;
  } while (cursor);
  assert.equal(seen.size,28);assert.equal(pages,2);
});
test("cross-owner, wrong-direction and mismatched-type cursors are rejected",async()=>{
  insert(27);
  const foreign=[...records].find(([,r])=>r.ownerUid===FOREIGN)[0];
  const own=[...records].find(([,r])=>r.requesterUid===SELF)[0];
  for(const payload of [
    {type:"career",direction:"outgoing",cursor:foreign},
    {type:"career",direction:"incoming",cursor:own},
    {type:"matrimonial",direction:"outgoing",cursor:own},
    {type:"career",direction:"outgoing",cursor:"career_bad"},
    {type:"career",direction:"outgoing",cursor:100}
  ]) {
    await assert.rejects(api.listEnterpriseContactRequests(req(payload)),e=>e.code==="invalid-argument");
  }
});
test("denies disabled actors and production project regardless of pagination",async()=>{
  insert(1);
  authOverrides.set(SELF,{...authUser(SELF),disabled:true});
  await assert.rejects(api.listEnterpriseContactRequests(req({type:"career",direction:"outgoing"})),e=>e.code==="permission-denied");
  authOverrides.clear();
  process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  try {await assert.rejects(api.listEnterpriseContactRequests(req({type:"career",direction:"outgoing"})),e=>e.code==="failed-precondition");}
  finally {process.env.GCLOUD_PROJECT="kmc-pass14-stage";}
});
test("empty history returns no cursor",async()=>{
  records.clear();authOverrides.clear();
  const result=await api.listEnterpriseContactRequests(req({type:"career",direction:"outgoing"}));
  assert.deepEqual(result,{nextCursor:null,requests:[]});
});
test("incoming history never includes someone else's requests",async()=>{
  insert(4);
  const first=[...records][0];
  records.set(first[0],{...first[1],ownerUid:SELF,requesterUid:OWNER,requesterName:"Pending visitor"});
  const response=await api.listEnterpriseContactRequests(req({type:"career",direction:"incoming"}));
  assert.equal(response.requests.length,1);
  assert.equal(response.requests[0].name,"Pending visitor");
  assert.equal(response.requests[0].mobile,"");
  assert.equal(response.requests[0].requesterUid,undefined);
});

test("approval and revocation between pages do not move cursor boundary",async()=>{
  insert(31);
  const expected = [...records].filter(([,r])=>r.requesterUid===SELF).map(([id])=>id);
  const first = await api.listEnterpriseContactRequests(req({type:"career",direction:"outgoing"}));
  assert.equal(first.requests.length,20);
  assert.ok(first.nextCursor);
  // Mutate rows on BOTH sides of the paging boundary. updatedAt moves, createdAt never does.
  const alreadySeen = first.requests[0].id;
  const yetToSee = expected.find(id=>!first.requests.some(r=>r.id===id));
  records.set(alreadySeen,{...records.get(alreadySeen), status:"revoked",updatedAt:999999});
  records.set(yetToSee,{...records.get(yetToSee), status:"declined",updatedAt:999998});
  const second = await api.listEnterpriseContactRequests(req({
    type:"career",direction:"outgoing",cursor:first.nextCursor
  }));
  const ids = [...first.requests,...second.requests].map(r=>r.id);
  assert.equal(ids.length,expected.length);
  assert.equal(new Set(ids).size,expected.length);
  assert.deepEqual(new Set(ids),new Set(expected));
});
test("legacy cursor missing the immutable creation field fails closed",async()=>{
  insert(3);
  const marker = [...records.keys()][0];
  const original = records.get(marker);
  records.set(marker,{...original,createdAt:undefined});
  await assert.rejects(api.listEnterpriseContactRequests(req({
    type:"career",direction:"outgoing",cursor:marker
  })),e=>e.code==="invalid-argument");
});
