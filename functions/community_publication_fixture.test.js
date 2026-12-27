"use strict";
// Real callable handler, isolated in-memory Auth/Firestore/Storage. No network.
const {test} = require('node:test');
const assert = require('node:assert/strict');
const Module = require('node:module');
class HttpsError extends Error { constructor(code, message) { super(message); this.code = code; } }
const original = Module._load;
Module._load = function(id, parent, main) {
  if (id === 'firebase-functions/v2/https') return {onCall: (_, handler) => handler, HttpsError};
  if (id === 'firebase-admin/auth') return {getAuth: () => {throw Error('Inject test auth');}};
  if (id === 'firebase-admin/firestore') return {getFirestore: () => {throw Error('Inject test DB');}, FieldPath:{documentId:()=> '__name__'}, FieldValue:{serverTimestamp:()=> 'TEST_TIME'}};
  if (id === 'firebase-admin/storage') return {getStorage: () => {throw Error('Inject test storage');}};
  if (id.startsWith('firebase-admin') || id.startsWith('firebase-functions')) throw Error('Unexpected Firebase SDK '+id);
  return original.call(this,id,parent,main);
};
let api;
try { api = require('./community_publication'); } finally { Module._load=original; }
const owner='fixture_owner', other='fixture_other';
function fixture(){
 const docs=new Map(); let seq=0;
 const profile = (uid, memberId) => ({uid, memberId, mobile:'9876543210', accountStatus:'active', accountActivated:true, phoneOwnershipVerified:true});
 docs.set('users/'+owner, profile(owner,'87654321')); docs.set('users/'+other,profile(other,'87654322'));
 const snap=path=>({id:path.split('/').at(-1),exists:docs.has(path),data:()=>docs.has(path)?structuredClone(docs.get(path)):undefined});
 const ref=path=>({path,id:path.split('/').at(-1),get:async()=>snap(path)});
 const query=(path,conditions=[])=>{ let cursor='',limit=25;
  const q={where:(k,o,v)=>{conditions.push([k,v]);return q;},orderBy:()=>q,startAfter:c=>{cursor=c;return q;},limit:n=>{limit=n;return q;},get:async()=>{
   const rows=[...docs.keys()].filter(k=>k.startsWith(path+'/')&&!k.slice(path.length+1).includes('/')).map(snap).filter(d=>d.id>cursor&&conditions.every(([k,v])=>d.data()[k]===v)).sort((a,b)=>a.id.localeCompare(b.id)).slice(0,limit); return {docs:rows,size:rows.length}; }}; return q;};
 const db={collection:path=>({doc:id=>ref(path+'/'+(id??'fixture_'+(++seq))),where:(k,o,v)=>query(path,[[k,v]]),orderBy:()=>query(path)}),runTransaction:async fn=>{
  const writes=[];const tx={get:async r=>snap(r.path),create:(r,v)=>writes.push(()=>{assert.ok(!docs.has(r.path));docs.set(r.path,v);}),update:(r,v)=>writes.push(()=>{assert.ok(docs.has(r.path));docs.set(r.path,{...docs.get(r.path),...v});}),set:(r,v)=>writes.push(()=>docs.set(r.path,v)),delete:r=>writes.push(()=>docs.delete(r.path))};
  const result=await fn(tx);writes.forEach(f=>f());return result;}};
 const auth={getUser:async uid=>({uid,disabled:false,email:docs.get('users/'+uid).memberId+'@kutchmuslim.com',phoneNumber:'+919876543210'})};
 let metadata={contentType:'image/jpeg',size:100}; const storage={bucket:()=>({file:()=>({getMetadata:async()=>[metadata],delete:async()=>{}})})};
 return {docs,submit:api.createSubmitPublicationCallable({db,auth}),list:api.createListMySubmissionsCallable({db,auth}),remove:api.createRemovePublicationCallable({db,auth,storage}),attach:api.createAttachPublicationPhotoCallable({db,auth,storage}),setMetadata:m=>metadata=m};
}
const req=(data,uid=owner)=>({auth:{uid},data});
const day=new Intl.DateTimeFormat('en-GB',{timeZone:'Asia/Kolkata',day:'2-digit',month:'2-digit',year:'numeric'}).format(new Date());
const death={kind:'death',fields:{aadhaar:'12345678',nameOfDeceased:'Synthetic fixture member',date:day,description:'Synthetic death fixture only'}};
const job={kind:'job',fields:{title:'Synthetic job',company:'Fixture company',location:'Bhuj',contact:'9876543210',description:'Synthetic job fixture'},contactConsent:true};
const event={kind:'event',fields:{title:'Synthetic event',date:day,description:'Synthetic event fixture'}};
async function localOnly(fn){const keys=['GCLOUD_PROJECT','GOOGLE_CLOUD_PROJECT','KMC_ENABLE_PUBLICATIONS_V2','KMC_PUBLICATIONS_STAGING_PROJECT_ID','KMC_ENABLE_PUBLICATION_DELTAS_V1'];const before=Object.fromEntries(keys.map(k=>[k,process.env[k]]));try{process.env.GCLOUD_PROJECT='local-fixture-only';delete process.env.GOOGLE_CLOUD_PROJECT;process.env.KMC_ENABLE_PUBLICATIONS_V2='true';process.env.KMC_PUBLICATIONS_STAGING_PROJECT_ID='local-fixture-only';await fn();}finally{for(const k of keys)if(before[k]===undefined)delete process.env[k];else process.env[k]=before[k];}}
test('all categories submit, list, edit and delete through actual handlers (isolated)',()=>localOnly(async()=>{const f=fixture();for(const data of [death,job,event]){const a=await f.submit(req(data));assert.equal(a.status,data.kind==='job'?'Approved':'Pending');const result=await f.list(req({kind:data.kind,limit:10}));assert.equal(result.records[0].id,a.id);assert.equal(result.records[0].description,data.fields.description);assert.equal(result.records[0].revision,1);assert.equal((await f.list(req({kind:data.kind,limit:10},other))).records.length,0);await assert.rejects(f.remove(req({id:a.id},other)),{code:'permission-denied'});await f.submit(req({...data,id:a.id,revision:1,fields:{...data.fields,description:'Updated synthetic description'}}));await assert.rejects(f.submit(req({...data,id:a.id,revision:1})),{code:'failed-precondition'});assert.equal((await f.list(req({kind:data.kind,limit:10}))).records[0].revision,2);await f.remove(req({id:a.id}));assert.equal((await f.list(req({kind:data.kind,limit:10}))).records.length,0);}}));
test('death identity protection, duplicate, photo and unauthenticated request',()=>localOnly(async()=>{const f=fixture();await assert.rejects(f.submit({data:death}),{code:'unauthenticated'});await assert.rejects(f.submit(req({...death,fields:{...death.fields,aadhaar:'87654321'}})),{code:'failed-precondition'});const a=await f.submit(req(death));await assert.rejects(f.submit(req(death)),{code:'already-exists'});await assert.rejects(f.submit(req({...death,id:a.id,revision:1,fields:{...death.fields,aadhaar:'12345679'}})),{code:'failed-precondition'});f.setMetadata({contentType:'image/png',size:100});await assert.rejects(f.attach(req({id:a.id})),{code:'invalid-argument'});f.setMetadata({contentType:'image/jpeg',size:100});await f.attach(req({id:a.id}));assert.equal((await f.list(req({kind:'death',limit:10}))).records[0].imageAttached,true);assert.equal((await f.list(req({kind:'death',limit:10}))).records[0].revision,2);}));

test('idempotent create retries do not duplicate or consume budget and reject altered payload',()=>localOnly(async()=>{
 const f=fixture();const requestId='12345678-1234-4234-8234-123456789abc';
 for(const [index,data] of [death,job,event].entries()) {
  const token=requestId.slice(0,-1)+index;
  const a=await f.submit(req({...data,requestId:token}));
  const b=await f.submit(req({...data,requestId:token}));assert.equal(a.id,b.id);
  assert.equal((await f.list(req({kind:data.kind,limit:10}))).records.length,1);
  await assert.rejects(f.submit(req({...data,requestId:token,fields:{...data.fields,description:'Altered request'}})),{code:'failed-precondition'});
  await f.remove(req({id:a.id}));
  await assert.rejects(f.submit(req({...data,requestId:token})),{code:'failed-precondition'});
 }
 assert.equal(f.docs.get('enterpriseCommunitySubmissionLimitsV2/'+owner).count,3);
}));

test('direct job creates public rows, supports owner edits and withdrawal without reviewer',()=>localOnly(async()=>{
 const f=fixture();const a=await f.submit(req({...job,contactConsent:false}));
 const listing='enterprisePublicListingsV2/publication_'+a.id, news='news/community_'+a.id;
 assert.equal(a.status,'Approved'); assert.equal(f.docs.get(listing).status,'active');
 assert.equal(f.docs.get(listing).approved,true); assert.equal(f.docs.get(news).status,'Approved');
 assert.equal(f.docs.get(listing).phone,undefined); assert.equal(f.docs.get(listing).uid,undefined);
 assert.equal((await f.list(req({kind:'job',limit:10}))).records[0].publicationMode,'direct');
 await assert.rejects(f.submit(req({...job,id:a.id,revision:1},other)),{code:'failed-precondition'});
 await f.submit(req({...job,id:a.id,revision:1,fields:{...job.fields,title:'Updated job'}}));
 assert.equal(f.docs.get(listing).title,'Updated job'); assert.equal(f.docs.get(listing).phone,job.fields.contact);
 await f.submit(req({...job,id:a.id,revision:2,contactConsent:false}));assert.equal(f.docs.get(listing).phone,undefined);
 await assert.rejects(f.remove(req({id:a.id},other)),{code:'permission-denied'});
 await f.remove(req({id:a.id})); assert.equal(f.docs.has(listing),false);assert.equal(f.docs.has(news),false);
}));
test('death and event still pending and legacy approved jobs cannot be edited',()=>localOnly(async()=>{
 const f=fixture();for(const data of [death,event]){const a=await f.submit(req(data));assert.equal(a.status,'Pending');assert.equal(f.docs.has('news/community_'+a.id),false);}
 const a=await f.submit(req(job)); const path='enterpriseCommunitySubmissionsV2/'+a.id;delete f.docs.get(path).publicationMode;
 await assert.rejects(f.submit(req({...job,id:a.id,revision:1})),{code:'failed-precondition'});
 await assert.rejects(f.remove(req({id:a.id})),{code:'permission-denied'});
}));

test('direct job retry preserves exactly one Jobs projection and passes existing directory DTO contract',()=>localOnly(async()=>{
 const f=fixture(), input={...job,requestId:'12345678-1234-4234-8234-123456789abc'};
 const a=await f.submit(req(input)); const b=await f.submit(req(input));assert.deepEqual(a,b);
 const rows=[...f.docs.entries()].filter(([k])=>k.startsWith('enterprisePublicListingsV2/')); assert.equal(rows.length,1);
 const {publicListing}=require('./public_listing_policy');const dto=publicListing(rows[0][1],rows[0][0].split('/').at(-1),'job');
 assert.equal(dto.title,job.fields.title); assert.equal(dto.phone,job.fields.contact); assert.equal(dto.uid,undefined);
}));

test('queued owner binding rejects account switch on submit, list, attach and remove',()=>localOnly(async()=>{
 const f=fixture(), requestId='12345678-1234-4234-8234-123456789abc';
 const data={...job,requestId,expectedOwnerUid:owner};
 await assert.rejects(f.submit(req(data,other)),{code:'permission-denied'});
 const a=await f.submit(req(data)); assert.equal((await f.submit(req(data))).id,a.id);
 await assert.rejects(f.list(req({kind:'job',limit:10,expectedOwnerUid:owner},other)),{code:'permission-denied'});
 await assert.rejects(f.remove(req({id:a.id,expectedOwnerUid:owner},other)),{code:'permission-denied'});
 await assert.rejects(f.attach(req({id:a.id,expectedOwnerUid:owner},other)),{code:'permission-denied'});
}));

test('retrying an already attached photo does not increment revision twice',()=>localOnly(async()=>{
 const f=fixture(), a=await f.submit(req({...death,expectedOwnerUid:owner,requestId:'12345678-1234-4234-8234-123456789abc'}));
 await f.attach(req({id:a.id,expectedOwnerUid:owner,attachmentRequestId:'12345678-1234-4234-8234-123456789abc'}));
 await f.attach(req({id:a.id,expectedOwnerUid:owner,attachmentRequestId:'12345678-1234-4234-8234-123456789abc'}));
 const row=(await f.list(req({kind:'death',limit:10,expectedOwnerUid:owner}))).records[0];
 assert.equal(row.revision,2);assert.equal(row.imageAttached,true);
}));


test('owner journal returns bounded ordered updates and deletion tombstones; retry does not advance cursor',()=>localOnly(async()=>{
 process.env.KMC_ENABLE_PUBLICATION_DELTAS_V1='true';
 const f=fixture(); const head=()=>f.list(req({kind:'job',syncMode:'head'}));
 assert.deepEqual(await head(),{available:true,head:0});
 const payload={...job,requestId:'12345678-1234-4234-8234-123456789abc'};
 const a=await f.submit(req(payload)); await f.submit(req(payload));
 assert.equal((await head()).head,1);
 await f.submit(req({...job,id:a.id,revision:1,fields:{...job.fields,title:'Changed title'}}));
 const page=await f.list(req({kind:'job',syncMode:'delta',after:0,limit:1}));
 assert.equal(page.more,true);assert.equal(page.cursor,1);assert.equal(page.changes[0].record.id,a.id);assert.equal(page.changes[0].record.title,'Changed title');
 const update=await f.list(req({kind:'job',syncMode:'delta',after:1,limit:2}));assert.equal(update.cursor,2);assert.equal(update.changes[0].record.title,'Changed title');
 await f.remove(req({id:a.id}));
 const tail=await f.list(req({kind:'job',syncMode:'delta',after:update.cursor,limit:2}));
 assert.equal(tail.cursor,3);assert.equal(tail.more,false);assert.equal(tail.changes[0].record,null);
 assert.equal((await f.list(req({kind:'job',syncMode:'head'},other))).head,0);
 await assert.rejects(f.list(req({kind:'job',syncMode:'delta',after:0,limit:2,expectedOwnerUid:owner},other)),{code:'permission-denied'});
 process.env.KMC_ENABLE_PUBLICATION_DELTAS_V1='false';assert.deepEqual(await head(),{available:false});
}));
