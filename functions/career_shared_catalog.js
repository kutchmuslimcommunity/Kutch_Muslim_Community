"use strict";
const {onCall,HttpsError}=require('firebase-functions/v2/https');
const {getFirestore}=require('firebase-admin/firestore');
const {getAuth}=require('firebase-admin/auth');
const {createHash}=require('node:crypto');
const {activePrivacyOwner}=require('./member_privacy_policy');
const {careerProductionAllowed}=require('./career_profile_v33_policy');
const {parseEntry,mergeEntry,groups}=require('./career_shared_catalog_policy');
const options={region:'asia-south1',enforceAppCheck:true,maxInstances:5,timeoutSeconds:20};
function createCareerCatalogCallable({db=getFirestore(),auth=getAuth()}={}) {
  return onCall(options,async req=>{
    if(!careerProductionAllowed(process.env)) throw new HttpsError('failed-precondition','Career catalog is disabled.');
    const uid=req.auth?.uid;
    if(!uid) throw new HttpsError('unauthenticated','Sign in again.');
    const [account,user]=await Promise.all([auth.getUser(uid),db.collection('users').doc(uid).get()]);
    if(!activePrivacyOwner(uid,user.data(),account)) throw new HttpsError('permission-denied','Verified account required.');
    const data=req.data;
    if(data?.action==='list') {
      const docs=await db.getAll(...groups.map(g=>db.collection('enterpriseCareerCatalogV1').doc(g)));
      return {groups:Object.fromEntries(groups.map((g,i)=>[g,docs[i].data()?.entries || []]))};
    }
    const entry=parseEntry(data);
    if(!entry) throw new HttpsError('invalid-argument','Enter a valid English and Gujarati option.');
    const ref=db.collection('enterpriseCareerCatalogV1').doc(entry.group);
    const quota=db.collection('enterpriseCareerCatalogQuotaV1').doc(createHash('sha256').update(uid).digest('hex'));
    return db.runTransaction(async tx=>{
      const [snap,budget]=await Promise.all([tx.get(ref),tx.get(quota)]);
      const merged=mergeEntry(snap.data()?.entries || [],entry);
      if(merged.error) throw new HttpsError('resource-exhausted','Catalog capacity reached.');
      if(!merged.added) return {entry:merged.entry};
      const day=Math.floor(Date.now()/86400000), previous=budget.data() || {};
      const count=previous.day===day ? Number(previous.count)||0 : 0;
      if(count>=10) throw new HttpsError('resource-exhausted','Daily catalog addition limit reached.');
      tx.set(ref,{entries:merged.entries});
      tx.set(quota,{day,count:count+1});
      return {entry:merged.entry};
    });
  });
}
module.exports={createCareerCatalogCallable};
