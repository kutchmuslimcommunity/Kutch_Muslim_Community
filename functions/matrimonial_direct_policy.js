"use strict";
const {censusDiscovery,directoryOutput}=require('./census_directory_policy');
const {matrimonialBaseEligible,matrimonialDirectoryOverlay}=require('./matrimonial_directory_overlay');
const {normalizedIndianMobile}=require('./legacy_candidate_phone_policy');
const {validPath,ownedSpecializedDocument}=require('./specialized_write_policy');
const {primaryPhotoPath}=require('./profile_photo_revision');
function linkedOwner(owner,uid,memberId,registry,source) {
  if (!owner || owner.uid!==uid || owner.memberId!==memberId || owner.accountStatus!=="active" || owner.accountActivated!==true || owner.phoneOwnershipVerified!==true || !matrimonialBaseEligible(owner)) return false;
  if(source==='census') return !!registry && registry.uid===uid && registry.memberId===memberId && owner.censusMemberId===memberId && registry.mobile===owner.mobile && !!censusDiscovery(registry,'matrimonial') && matrimonialBaseEligible(registry);
  return source==='legacy' && !registry && !owner.censusMemberId;
}
function directSaved(owner,special) {
  return !!owner && ownedSpecializedDocument(special,owner.uid,owner.memberId,'matrimonial') && special.status==='published' && special.publicationMode==='ownerSaveV34' && ['V35','V36'].includes(special.directSharingVersion) && matrimonialBaseEligible(owner);
}
function contactPhone(owner,special,basePhone) {
  if (!matrimonialBaseEligible(owner)) return '';
  if(directSaved(owner,special)) return normalizedIndianMobile(owner.mobile) || normalizedIndianMobile(basePhone);
  // Registration/legacy directory consent already covered mobile; a previous explicit
  // private/approval-only specialized selection is respected until an informed V35 save.
  if (special?.contactVisibility === 'Private' || special?.contactVisibility === 'After Approval') return '';
  if (owner.matrimonialPhoneConsent === 'No') return '';
  return normalizedIndianMobile(basePhone) || (owner.accountStatus === 'active' && owner.accountActivated === true && owner.phoneOwnershipVerified === true ? normalizedIndianMobile(owner.mobile) : '');
}
function registrationPhoto(member,candidateUid,ownerAuthorized=false) {
  // The earlier registration form explicitly asked whether to allow the photo on
  // the matrimonial profile. A recorded Yes is affirmative; absent/No is not.
  // Canonical directory consent and exact submission-owned JPEG remain mandatory.
  if(!matrimonialBaseEligible(member) || censusDiscovery(member,'matrimonial')?.uid!==candidateUid || (!ownerAuthorized && member.showPhotoInMatrimonial!=='Yes') || !/^[A-Za-z0-9_-]{1,128}$/.test(member.sourceSubmissionId||'')) return null;
  const prefix=`census-intake-private/${member.sourceSubmissionId}/`;
  return typeof member.photoPath==='string' && member.photoPath.startsWith(prefix) && /^[a-f0-9]{16}\.jpg$/.test(member.photoPath.slice(prefix.length)) ? member.photoPath : null;
}
function updatedDirectPhotoPaths(previous,parsed) {
  const prior = new Set(Array.isArray(previous.directPhotoPaths) ? previous.directPhotoPaths : []);
  const existing = new Set(Array.isArray(previous.photoUrls) ? previous.photoUrls : []);
  return parsed.photoUrls.filter(path=>prior.has(path) || (parsed.directPhotoDisclosureVersion===1 && !existing.has(path)));
}
function eligiblePaths({owner,special,member,candidateUid}) {
  const registration=registrationPhoto(member,candidateUid);
  if (!owner) return member?.uid==null && member?.accountStatus==='censusOnly' && member?.accountActivated===false && member?.activationStatus==='unclaimed' && registration ? [registration] : [];
  if (!matrimonialBaseEligible(owner)) return [];
  const owned=ownedSpecializedDocument(special,owner.uid,owner.memberId,'matrimonial') && (special.status==='published' || (special.status==='draft' && special.directPhotoUploadVersion===1));
  const allowed=new Set(owned && Array.isArray(special.directPhotoPaths) ? special.directPhotoPaths : []);
  const gallery=owned && Array.isArray(special.photoUrls) ? special.photoUrls.filter(path=>allowed.has(path) && validPath('matrimonial',owner.uid,path)).slice(0,6) : [];
  const current=primaryPhotoPath(owner.uid,owner);
  const main=owner.matrimonialOwnerPhotoAuthorized===true || (directSaved(owner,special) && special.directMainPhotoPath===current) ? current : null;
  const reg=directSaved(owner,special) || owner.matrimonialOwnerPhotoAuthorized===true || (special?.photoConsent!=='No' && owner.showPhotoInMatrimonial!=='No') ? registration : null;
  const ownerRegistration = directSaved(owner,special) && special.directSharingVersion==='V36' && member?.uid===owner.uid && member.memberId===owner.memberId
    ? registrationPhoto(member,candidateUid,true) : null;
  const fallback = ownerRegistration && special.directRegistrationPhotoPath===ownerRegistration ? ownerRegistration : null;
  return [...new Set([...gallery,main,reg,fallback].filter(Boolean))].slice(0,7);
}
function ownMatrimonial(uid,owner,registry,special,legacy) {
  const source=registry?'census':'legacy';
  if(!linkedOwner(owner,uid,owner?.memberId,registry,source)) return null;
  let row;
  if(registry) row=directoryOutput(censusDiscovery(registry,'matrimonial'));
  else {const raw=legacy(owner,uid,'matrimonial'); if(raw){const {sourceUid,sourceMemberId,...safe}=raw; row=safe;}}
  const overlay=row && matrimonialDirectoryOverlay(row,owner.memberId,uid,owner,special);
  return overlay ? {...overlay,isOwnProfile:true} : null;
}
module.exports={linkedOwner,directSaved,contactPhone,registrationPhoto,eligiblePaths,updatedDirectPhotoPaths,ownMatrimonial};
