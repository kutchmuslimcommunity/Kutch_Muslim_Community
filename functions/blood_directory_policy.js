"use strict";
const {yes,years,censusDiscovery}=require("./census_directory_policy");
const {isUsableMemberAccount}=require("./member_lifecycle_policy");
const {normalizedIndianMobile}=require("./legacy_candidate_phone_policy");
const {primaryPhotoPath}=require("./profile_photo_revision");
const uidPattern=/^[A-Za-z0-9_-]{8,128}$/;
const validId=/^[0-9]{8}$/;
function ageOf(p,now){const s=String(p?.dob||"");const m=/^(\d{4})-(\d{2})-(\d{2})$/.exec(s);return years(m?`${m[3]}/${m[2]}/${m[1]}`:s,now);}
function bloodOptIn(p,now=new Date()) {
  const age=ageOf(p,now);
  return isUsableMemberAccount(p)&&p.directoryPermissionConfirmed!==false&&p.directoryOptOut!==true&&p.bloodDonorListingConsent!=="No"&&yes(p.contactForBloodDonation)&&age!==null&&age>=18&&age<=65&&/^(A|B|AB|O)[+-]$/.test(p.bloodGroup||"");
}
function unclaimed(member){return !!member&&member.uid==null&&member.accountStatus==="censusOnly"&&member.accountActivated===false&&(member.activationStatus==null||member.activationStatus==="unclaimed");}
function linkedOwner(owner,uid,member,source,now=new Date()){
  if(!uidPattern.test(uid||"")||!bloodOptIn(owner,now)||owner.uid!==uid||!validId.test(owner.memberId||"")||owner.accountStatus!=="active"||owner.accountActivated!==true||owner.phoneOwnershipVerified!==true)return false;
  return source==="census" ? !!member&&bloodOptIn(member,now)&&member.uid===uid&&owner.memberId===member.memberId&&owner.censusMemberId===member.memberId&&owner.mobile===member.mobile&&owner.bloodGroup===member.bloodGroup : source==="legacy"&&!member&&!owner.censusMemberId;
}
function contactPhone(source,owner){
  if(source?.bloodDonorPhoneConsent==="No"||owner?.bloodDonorPhoneConsent==="No")return "";
  return normalizedIndianMobile(owner?.mobile)||normalizedIndianMobile(source?.mobile)||normalizedIndianMobile(source?.phone);
}
const safe=v=>typeof v==="string"?v.replace(/[\u0000-\u001f\u007f]/g,"").trim().slice(0,100):"";
function directoryRow(record,source,owner){
  if(!record||!source)return null;
  const out={...record,phone:contactPhone(source,owner)};
  const current=owner||source;
  for(const field of ["name","surname"]){
    const value=current.bilingualFields?.[field];
    const fallback=safe(current[field])||safe(record[field]);
    for(const [suffix,key,flat] of [["En","nameEn","english"],["Gu","nameGu","gujarati"]]){
      const translation=(value?.originalText===current[field]?safe(value[key]):"")|| (current[`${field}_original`]===current[field]?safe(current[`${field}_${flat}`]):"");
      out[field+suffix]=translation||fallback;
    }
  }
  return out;
}
function registrationPath(member){
  if(!member||!(/^[A-Za-z0-9_-]{1,128}$/.test(member.sourceSubmissionId||"")))return null;
  const prefix=`census-intake-private/${member.sourceSubmissionId}/`;
  return typeof member.photoPath==="string"&&member.photoPath.startsWith(prefix)&&/^[a-f0-9]{16}\.jpg$/.test(member.photoPath.slice(prefix.length))?member.photoPath:null;
}
function eligiblePhotoPaths({member,owner,uid,source,now=new Date()}){
  if(source==="census"&&(!bloodOptIn(member,now)||!censusDiscovery(member,"blood",now)))return [];
  if(owner&&!linkedOwner(owner,uid,member,source,now))return [];
  if(!owner&&(source!=="census"||!unclaimed(member)))return [];
  // The existing donor opt-in is the publication choice; the current registration
  // and quick-preference notices include the donor portrait. Do not require an
  // additional path-specific permission marker for a donor already opted in.
  // Honor explicit photo withdrawal on either authoritative record. Only resolve
  // the verified owner's primary portrait and the exact submission-owned JPEG;
  // never accept a client path, another owner's path, or a specialized gallery.
  if([member?.bloodDonorPhotoConsent,owner?.bloodDonorPhotoConsent].some(v=>String(v??"").trim().toLowerCase()==="no"||v===false))return [];
  const paths=[];
  if(owner){
    const main=primaryPhotoPath(uid,owner);
    if(main)paths.push(main);
  }
  const reg=registrationPath(member);
  // A stored explicit registration-photo withdrawal must not be reversed by
  // compatibility fallback. The normal informed Yes can re-authorize it.
  if(reg&&(member.bloodRegistrationPhotoAuthorized!==false||owner?.bloodDirectoryRegistrationPhotoPath===reg))paths.push(reg);
  return [...new Set(paths)];
}
module.exports={bloodOptIn,unclaimed,linkedOwner,contactPhone,directoryRow,registrationPath,eligiblePhotoPaths};
