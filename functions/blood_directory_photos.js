"use strict";
const {onCall,HttpsError}=require("firebase-functions/v2/https");
const {getFirestore}=require("firebase-admin/firestore");
const {getAuth}=require("firebase-admin/auth");
const {getStorage}=require("firebase-admin/storage");
const logger=require("firebase-functions/logger");
const {activePrivacyOwner}=require("./member_privacy_policy");
const {discoveryEnabled}=require("./census_directory");
const {censusDiscovery}=require("./census_directory_policy");
const {legacyDiscovery}=require("./legacy_directory_bridge");
const {parsePhotoRequest}=require("./job_candidate_photo_policy");
const {bloodOptIn,linkedOwner,eligiblePhotoPaths}=require("./blood_directory_policy");
const {bloodPhotoTransport}=require("./blood_photo_transport");
function createBloodDirectoryPhotos({db=getFirestore(),auth=getAuth(),storage=getStorage(),enabled=discoveryEnabled}={}){
 return onCall({region:"asia-south1",enforceAppCheck:true,maxInstances:10,timeoutSeconds:30,memory:"256MiB"},async request=>{
  if(!enabled())throw new HttpsError("failed-precondition","Blood directory disabled. [BLOOD_DIRECTORY_DISABLED]");
  const inline=request.data?.inline===true&&Object.keys(request.data).length===2;
  const ids=parsePhotoRequest(inline?{uids:request.data.uids}:request.data);
  if(!ids||(inline&&ids.length!==1))throw new HttpsError("invalid-argument","Invalid donor photo request. [BLOOD_PHOTO_REQUEST]");
  const viewer=request.auth?.uid;
  if(!viewer)throw new HttpsError("unauthenticated","Sign in required. [BLOOD_SIGN_IN]");
  const [v,a]=await Promise.all([db.collection("users").doc(viewer).get(),auth.getUser(viewer)]);
  if(!activePrivacyOwner(viewer,v.data(),a))throw new HttpsError("permission-denied","Verified membership required. [BLOOD_VIEWER]");
  const photos={},photoVersions={};let missing=0,notShared=0,failed=0;
  const eligibility={projectionMissing:0,projectionMismatch:0,canonicalMismatch:0,ownerMismatch:0,legacyMismatch:0,noAuthorizedPath:0};
  const transport={signed:0,inline:0,legacyInline:0,missingObject:0,invalidMetadata:0,metadataFailed:0,signingFailed:0,inlineUnavailable:0,inlineFailed:0,invalidGeneration:0,legacyInlineFailed:0};
  const registry=db.collection("enterpriseCensusMembersV2"),users=db.collection("users");
  await Promise.all(ids.map(async id=>{
   try{
    const projection=(await db.collection("enterpriseCensusDiscoveryV3").doc(`blood_${id.split("_")[1]}`).get()).data();
    if(!projection){missing++;eligibility.projectionMissing++;return;}
    if(projection.uid!==id||projection.type!=="blood"){missing++;eligibility.projectionMismatch++;return;}
    let member,owner,uid;
    if(id.startsWith("census_")){
     if(projection.source!=="census"||!/^\d{8}$/.test(projection.sourceMemberId||"")){missing++;eligibility.canonicalMismatch++;return;}
     member=(await registry.doc(projection.sourceMemberId).get()).data();
     if(censusDiscovery(member,"blood")?.uid!==id||!bloodOptIn(member)){missing++;eligibility.canonicalMismatch++;return;}
     uid=member.uid;
    }else{
     if(projection.source!=="legacy"){missing++;eligibility.legacyMismatch++;return;}
     uid=projection.sourceUid;
     if(!uid){missing++;eligibility.legacyMismatch++;return;}
    }
    if(uid!=null){
     if(!/^[A-Za-z0-9_-]{8,128}$/.test(uid)){missing++;eligibility.ownerMismatch++;return;}
     const [o,account]=await Promise.all([users.doc(uid).get(),auth.getUser(uid)]);owner=o.data();
     if(!activePrivacyOwner(uid,owner,account)||!linkedOwner(owner,uid,member,projection.source)){missing++;eligibility.ownerMismatch++;return;}
     if(projection.source==="legacy"&&(legacyDiscovery(owner,uid,"blood")?.uid!==id||(await registry.doc(owner.memberId).get()).exists)){missing++;eligibility.legacyMismatch++;return;}
    }
    const paths=eligiblePhotoPaths({member,owner,uid,source:projection.source});
    if(!paths.length){notShared++;eligibility.noAuthorizedPath++;return;}
    for(const path of paths){
     const result=await bloodPhotoTransport(storage.bucket().file(path),{inline});
     if(Object.hasOwn(transport,result.reason)) transport[result.reason]++;
     if(result.url){photos[id]=[result.url];photoVersions[id]=[result.version||null];return;}
    }
    failed++;
   }catch(_){failed++;}
  }));
  logger.info("KMC_BLOOD_DIRECTORY_PHOTO",{revision:"BLOOD_PORTRAIT_FIX_20261209",requested:ids.length,returned:Object.keys(photos).length,missing,notShared,failed,...eligibility,...transport});
  return {photos,photoVersions,expiresInSeconds:120,issue:failed?"BLOOD_PHOTO_TRANSPORT":null,diagnostics:{requested:ids.length,returned:Object.keys(photos).length,missing,notShared,failed}};
 });
}
module.exports={createBloodDirectoryPhotos};
