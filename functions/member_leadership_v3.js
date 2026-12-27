"use strict";
const { onCall, HttpsError } = require('firebase-functions/v2/https');
const logger = require('firebase-functions/logger');
const { getFirestore, FieldPath } = require('firebase-admin/firestore');
const { getAuth } = require('firebase-admin/auth');
const { activePrivacyOwner, effectivePublicLeadership } = require('./member_privacy_policy');
const { publicLeadership, DOC_ID } = require('./member_directory_policy');
const { ageAt } = require('./community_statistics_policy');
const {getStorage}=require('firebase-admin/storage');
const {resolveOwnerPortrait}=require('./member_owner_portrait');
const own=require('./member_owner_leadership_policy');
const OWN='enterpriseOwnerLeadershipV3';
const AKHIL = 'Akhil Kutch Muslim Samaj';
const ROLES = ['President','Vice President','Treasurer','Member'];
function requestScope(data, ownSamaj) {
  if (!data || typeof data !== 'object' || Array.isArray(data) || Object.keys(data).some(k=>!['tab','level','taluka','cityVillage','cursor'].includes(k))) return null;
  const {tab,level}=data;
  if (!['akhil','my'].includes(tab)||!['district','taluka','city'].includes(level)) return null;
  const clean = x => typeof x === 'string' && x.length<=100 && !/[\u0000-\u001f]/.test(x) ? x.trim() : '';
  const samaj=tab==='akhil'?AKHIL:clean(ownSamaj);
  const taluka=clean(data.taluka),cityVillage=clean(data.cityVillage),cursor=data.cursor||'';
  if (!samaj || (level!=='district'&&!taluka) || (level==='city'&&!cityVillage) || typeof cursor!=='string' || (cursor&&!DOC_ID.test(cursor))) return null;
  return {samaj,level,taluka:level==='district'?'':taluka,cityVillage:level==='city'?cityVillage:'',cursor};
}
function eligibleProjection(p, scope) {
  return p && p.samaj===scope.samaj && p.level===scope.level && ROLES.includes(p.role) &&
    (scope.level==='district'||p.taluka===scope.taluka) && (scope.level!=='city'||p.cityVillage===scope.cityVillage);
}
function toMember(p, owner, id, scope) {
  if (!eligibleProjection(p,scope)) return null;
  const safe=publicLeadership(effectivePublicLeadership(scope.level==='district'?{...p,taluka:p.taluka||'Kutch'}:p,owner),id);
  if (!safe) return null;
  // No phone, DOB, UID, private specialized fields or raw storage path returned.
  const age=ageAt(owner.dob,new Date());
  const nameGu=[owner.nameGu,owner.surnameGu].filter(x=>typeof x==='string'&&x.trim()).join(' ').trim().slice(0,100);
  return {id:safe.id,name:safe.name,nameGu,selfDeclared:false,photoVersion:'',role:safe.role,samaj:safe.samaj,level:scope.level,
    taluka:scope.taluka,cityVillage:scope.cityVillage,age:Number.isInteger(age)&&age>=0&&age<=126?age:null};
}
function enabled(env) {return (env.GCLOUD_PROJECT||env.GOOGLE_CLOUD_PROJECT)==='kutchmuslimcommunity-12f45'&&env.KMC_ENABLE_MEMBER_LEADERSHIP_V3==='true';}
async function ownerMember(p,owner,id,scope){
 if(!own.eligible(p,owner,p.memberUid,scope))return null;
 const name=[owner.name,owner.surname].filter(x=>typeof x==='string'&&x.trim()).join(' ').trim().slice(0,100);
 if(!name)return null;
 const nameGu=[owner.nameGu,owner.surnameGu].filter(x=>typeof x==='string'&&x.trim()).join(' ').trim().slice(0,100);
 let portrait=null;
 try { portrait=await resolveOwnerPortrait(getStorage().bucket(),p.memberUid,owner); }
 catch(e) { logger.warn('KMC_MEMBER_PORTRAIT_METADATA_UNAVAILABLE',{code:Number(e.code)||0}); }
 return {id,name,nameGu,role:p.role,samaj:p.samaj,level:p.level,taluka:p.taluka,cityVillage:p.cityVillage,age:ageAt(owner.dob),selfDeclared:true,photoVersion:portrait?.version||''};
}
async function ownerOperation(db,auth,uid,caller,data){
 const ref=db.collection('users').doc(uid).collection('specializedProfiles').doc('samajikLeadershipV3');
 if(data.operation==='own'){
  if(Object.keys(data).length!==1)throw new HttpsError('invalid-argument','MEMBER_INVALID_REQUEST');
  const d=(await ref.get()).data();return {positions:d?.positions||[],revision:d?.revision||0};
 }
 if(data.operation!=='save'||Object.keys(data).sort().join(',')!=='operation,positions,revision'||!Number.isSafeInteger(data.revision)||data.revision<0)throw new HttpsError('invalid-argument','MEMBER_INVALID_REQUEST');
 const positions=own.parsePositions(data.positions,caller.samaj);
 if(!positions)throw new HttpsError('invalid-argument','MEMBER_INVALID_POSITIONS');
 const account=await auth.getUser(uid);
 return db.runTransaction(async tx=>{
  const profile=(await tx.get(db.collection('users').doc(uid))).data();const old=(await tx.get(ref)).data();
  if(!activePrivacyOwner(uid,profile,account)||profile.uid!==uid||!own.parsePositions(positions,profile.samaj))throw new HttpsError('permission-denied','MEMBER_ACCESS_DENIED');
  if((old?.revision||0)!==data.revision)throw new HttpsError('aborted','MEMBER_POSITIONS_CHANGED');
  const ids=new Set(positions.map(p=>own.recordId(uid,p)));
  for(const p of old?.positions||[]){const id=own.recordId(uid,p);if(!ids.has(id))tx.delete(db.collection(OWN).doc(id));}
  for(const p of positions)tx.set(db.collection(OWN).doc(own.recordId(uid,p)),{...p,memberUid:uid,memberId:profile.memberId,active:true});
  const revision=data.revision+1;tx.set(ref,{ownerUid:uid,positions,revision});return {positions,revision};
 });
}
function createMemberLeadershipCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall({region:'asia-south1',memory:'256MiB',timeoutSeconds:30,maxInstances:10,enforceAppCheck:true},async request=>{
    logger.info('KMC_MEMBER_CALLABLE_ENTRY', {authPresent: !!request.auth?.uid, appCheckPresent: !!request.app});
    if (!enabled(process.env)) throw new HttpsError('failed-precondition','MEMBER_DIRECTORY_NOT_ENABLED');
    const uid=request.auth?.uid;
    if (!uid) throw new HttpsError('unauthenticated','MEMBER_SIGN_IN_REQUIRED');
    const [caller,account]=await Promise.all([db.collection('users').doc(uid).get(),auth.getUser(uid)]);
    if (!activePrivacyOwner(uid,caller.data(),account)) { logger.warn('KMC_MEMBER_ACCESS_DENIED'); throw new HttpsError('permission-denied','MEMBER_ACCESS_DENIED'); }
    const data=request.data||{};
    if(['own','save'].includes(data.operation))return ownerOperation(db,auth,uid,caller.data(),data);
    if(data.operation==='photo'){
      const {operation,id,version,...scopeData}=data;
      const scope=requestScope(scopeData,caller.data()?.samaj);
      if(!scope||!DOC_ID.test(id||'')||!/^([a-f0-9]{64})$/.test(version||''))throw new HttpsError('invalid-argument','MEMBER_INVALID_PHOTO');
      const p=(await db.collection(OWN).doc(id).get()).data();
      if(!p||!DOC_ID.test(p.memberUid||''))throw new HttpsError('not-found','MEMBER_PHOTO_UNAVAILABLE');
      const [member,account]=await Promise.all([db.collection('users').doc(p.memberUid).get(),auth.getUser(p.memberUid).catch(()=>null)]);
      const owner=member.data();
      if(!activePrivacyOwner(p.memberUid,owner,account)||!own.eligible(p,owner,p.memberUid,scope))throw new HttpsError('permission-denied','MEMBER_PHOTO_UNAVAILABLE');
      const bucket=getStorage().bucket();
      const portrait=await resolveOwnerPortrait(bucket,p.memberUid,owner);
      if(!portrait||portrait.version!==version)throw new HttpsError('permission-denied','MEMBER_PHOTO_UNAVAILABLE');
      const file=bucket.file(portrait.path,{generation:portrait.generation});
      const [metadata]=await file.getMetadata();
      if(metadata.contentType!=='image/jpeg'||Number(metadata.size)>120000||Number(metadata.size)<4)throw new HttpsError('failed-precondition','MEMBER_PHOTO_UNAVAILABLE');
      const [bytes]=await file.download();if(bytes.length>120000||bytes[0]!==255||bytes[1]!==216)throw new HttpsError('failed-precondition','MEMBER_PHOTO_UNAVAILABLE');
      return {version,jpeg:bytes.toString('base64')};
    }
    const scope=requestScope(data,caller.data()?.samaj);
    if (!scope) throw new HttpsError('invalid-argument','MEMBER_SCOPE_UNAVAILABLE');
    // Owner declarations are distinct from verified appointments. Rank-ordered ID range needs no composite index.
    const prefix=own.scopeKey(scope)+'_';
    if(!scope.cursor||scope.cursor.startsWith(prefix)){
      let ownerQuery=db.collection(OWN).orderBy(FieldPath.documentId()).endAt(prefix+'~');
      ownerQuery=scope.cursor?ownerQuery.startAfter(scope.cursor):ownerQuery.startAt(prefix);
      const declared=await ownerQuery.limit(20).get();
      const rows=await Promise.all(declared.docs.map(async doc=>{
        const p=doc.data();if(!DOC_ID.test(p.memberUid||''))return null;
        const [owner,account]=await Promise.all([db.collection('users').doc(p.memberUid).get(),auth.getUser(p.memberUid).catch(()=>null)]);
        return activePrivacyOwner(p.memberUid,owner.data(),account)?ownerMember(p,owner.data(),doc.id,scope):null;
      }));
      if(declared.size)return {members:rows.filter(Boolean),cursor:declared.size===20?declared.docs.at(-1).id:'verified_start',organization:scope.samaj};
      if(scope.cursor&&scope.cursor!=='verified_start')scope.cursor='verified_start';
    }
    // An explicit approved level is mandatory. Legacy appointments lacking level are not guessed.
    let q=db.collection('enterprisePublicLeadershipV2').where('samaj','==',scope.samaj).where('level','==',scope.level);
    if(scope.taluka)q=q.where('taluka','==',scope.taluka);
    if(scope.cityVillage)q=q.where('cityVillage','==',scope.cityVillage);
    q=q.orderBy(FieldPath.documentId()); if(scope.cursor&&scope.cursor!=='verified_start')q=q.startAfter(scope.cursor);
    const snapshot=await q.limit(20).get();
    const verified=await Promise.all(snapshot.docs.map(async doc=>{
      const p=doc.data(); if(!eligibleProjection(p,scope)||p.approved!==true||p.status!=='active'||!DOC_ID.test(p.memberUid||''))return null;
      const [owner,ownerAuth]=await Promise.all([db.collection('users').doc(p.memberUid).get(),auth.getUser(p.memberUid).catch(()=>null)]);
      if(!activePrivacyOwner(p.memberUid,owner.data(),ownerAuth))return null;
      return toMember(p,owner.data(),doc.id,scope);
    }));
    return {members:verified.filter(Boolean),cursor:snapshot.size===20?snapshot.docs.at(-1).id:null,organization:scope.samaj};
  });
}
module.exports={createMemberLeadershipCallable,requestScope,eligibleProjection,toMember,enabled};
