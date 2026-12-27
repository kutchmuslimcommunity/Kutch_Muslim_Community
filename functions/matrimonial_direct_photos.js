"use strict";
const {onCall,HttpsError}=require('firebase-functions/v2/https');
const {getFirestore}=require('firebase-admin/firestore');
const {getAuth}=require('firebase-admin/auth');
const {getStorage}=require('firebase-admin/storage');
const logger=require('firebase-functions/logger');
const {activePrivacyOwner}=require('./member_privacy_policy');
const {parsePhotoRequest}=require('./job_candidate_photo_policy');
const {discoveryEnabled}=require('./census_directory');
const {linkedOwner,eligiblePaths}=require('./matrimonial_direct_policy');
const {legacyDiscovery}=require('./legacy_directory_bridge');
const {censusDiscovery}=require('./census_directory_policy');
const {photoTransport}=require('./matrimonial_photo_transport');
function createMatrimonialDirectPhotos({db=getFirestore(),auth=getAuth(),storage=getStorage(),enabled=discoveryEnabled}={}) {
  return onCall({region:'asia-south1',enforceAppCheck:true,timeoutSeconds:30,memory:'256MiB',maxInstances:10},async request=>{
    if(!enabled()) throw new HttpsError('failed-precondition','MATRIMONIAL_DIRECTORY_DISABLED');
    const inline=request.data?.inline===true;
    const uids=parsePhotoRequest(inline && Object.keys(request.data).length===2 ? {uids:request.data.uids} : request.data);
    if(inline && uids?.length!==1) throw new HttpsError('invalid-argument','MATRIMONIAL_INLINE_REQUEST');
    if(!uids) throw new HttpsError('invalid-argument','MATRIMONIAL_PHOTO_REQUEST');
    const viewer=request.auth?.uid;
    if(!viewer) throw new HttpsError('unauthenticated','MATRIMONIAL_SIGN_IN');
    const [viewerDoc,viewerAuth]=await Promise.all([db.collection('users').doc(viewer).get(),auth.getUser(viewer)]);
    if(!activePrivacyOwner(viewer,viewerDoc.data(),viewerAuth)) throw new HttpsError('permission-denied','MATRIMONIAL_VERIFIED_VIEWER');
    const photos={}, photoVersions={}; let failed=0, missing=0;
    const transport={signed:0,inline:0,missingObject:0,invalidMetadata:0,metadataFailed:0,signingFailed:0,inlineUnavailable:0,inlineFailed:0};
    let noAuthorizedPath=0;
    const eligibility={projectionMissing:0,projectionMismatch:0,canonicalMismatch:0,ownerMismatch:0,viewerSelfUnavailable:0,legacyMismatch:0};
    await Promise.all(uids.map(async candidateUid=>{
      try {
        const id=`matrimonial_${candidateUid.split('_')[1]}`;
        let projection=(await db.collection('enterpriseCensusDiscoveryV3').doc(id).get()).data();
        const registry=db.collection('enterpriseCensusMembersV2');
        if(!projection) {
          const self = viewerDoc.data();
          if (!/^\d{8}$/.test(self?.memberId || '')) {missing++;eligibility.viewerSelfUnavailable++;return;}
          const canonical = (await registry.doc(self.memberId).get()).data();
          if (canonical?.uid === viewer) projection = censusDiscovery(canonical,'matrimonial');
          else if (!canonical) projection = legacyDiscovery(self,viewer,'matrimonial');
        }
        if(!projection) {missing++;eligibility.projectionMissing++;return;}
        if(projection.uid!==candidateUid || projection.type!=='matrimonial') {missing++;eligibility.projectionMismatch++;return;}
        const users=db.collection('users');
        let member,owner,special,uid;
        if(candidateUid.startsWith('census_')) {
          if(projection.source!=='census'|| !/^\d{8}$/.test(projection.sourceMemberId||'')) {eligibility.canonicalMismatch++;missing++;return;}
          member=(await registry.doc(projection.sourceMemberId).get()).data();
          if(censusDiscovery(member,'matrimonial')?.uid!==candidateUid) {eligibility.canonicalMismatch++;missing++;return;}
          uid=member.uid;
        } else {
          if(projection.source!=='legacy') {eligibility.legacyMismatch++;missing++;return;}
          uid=projection.sourceUid;
          if(!uid) {eligibility.legacyMismatch++;missing++;return;}
        }
        if(uid!=null) {
          if(!/^[A-Za-z0-9_-]{8,128}$/.test(uid)) {eligibility.ownerMismatch++;missing++;return;}
          const [user,account,profile]=await Promise.all([users.doc(uid).get(),auth.getUser(uid),users.doc(uid).collection('specializedProfiles').doc('matrimonial').get()]);
          owner=user.data();special=profile.data();
          if(!activePrivacyOwner(uid,owner,account)) {eligibility.ownerMismatch++;missing++;return;}
          if(candidateUid.startsWith('legacy_')) {
            if(legacyDiscovery(owner,uid,'matrimonial')?.uid!==candidateUid || (await registry.doc(owner.memberId).get()).exists) {eligibility.legacyMismatch++;missing++;return;}
          }
          if(!linkedOwner(owner,uid,owner.memberId,member,projection.source)) {eligibility.ownerMismatch++;missing++;return;}
        }
        const paths=eligiblePaths({owner,special,member,candidateUid});
        if (!paths.length) { missing++; noAuthorizedPath++; return; }
        // Resolve a candidate's gallery concurrently. For a list batch, only one
        // inline fallback per candidate is returned (bounded response size).
        const primaryPaths=paths.filter(path=>path!==special?.directRegistrationPhotoPath || member?.matrimonialRegistrationPhotoAuthorized);
        const fallbackPaths=paths.filter(path=>!primaryPaths.includes(path));
        const resolve=async path=>{
          const result=await photoTransport(storage.bucket().file(path),{inline});
          transport[result.reason]++;
          if(!result.url) failed++;
          return result;
        };
        let resolved=await Promise.all(primaryPaths.map(resolve));
        if(!resolved.some(x=>x.url)) resolved=await Promise.all(fallbackPaths.map(resolve));
        const urls=[], versions=[]; let inlineCount=0;
        for(const item of resolved) {
          if(!item.url || urls.length>=6) continue;
          if(item.reason==='inline' && !inline && inlineCount>=1) continue;
          if(item.reason==='inline') inlineCount++;
          urls.push(item.url); versions.push(item.version || null);
        }
        if(urls.length) {photos[candidateUid]=urls;photoVersions[candidateUid]=versions;}
      } catch (_) {failed++;}
    }));
    logger.info('KMC_MATRIMONIAL_PHOTO_ELIGIBILITY',{revision:"V38",requested:uids.length,missing,failed,noAuthorizedPath,...eligibility,...transport});
    const issue = Object.keys(photos).length===0 ? ((transport.signingFailed+transport.inlineFailed+transport.metadataFailed+transport.inlineUnavailable)>0 ? 'TRANSPORT_FAILED' : (transport.missingObject>0 ? 'OBJECT_MISSING' : null)) : null;
    return {photos,photoVersions,expiresInSeconds:120,issue};
  });
}
module.exports={createMatrimonialDirectPhotos};
