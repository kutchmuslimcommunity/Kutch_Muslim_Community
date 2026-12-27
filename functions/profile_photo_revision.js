"use strict";
const {createHash}=require("node:crypto");
const TOKEN=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const UID=/^[A-Za-z0-9_-]{1,128}$/;
const MAX=120000;
function primaryPhotoPath(uid, profile) {
  if (!UID.test(uid||"")) return null;
  const prefix=`member_profile_photos/${uid}/`;
  const stored=profile?.profilePhotoPath;
  if (typeof stored==="string" && stored.startsWith(prefix) && /^photo_[0-9a-f-]{36}\.jpg$/.test(stored.slice(prefix.length)) && TOKEN.test(stored.slice(prefix.length+6,-4))) return stored;
  return prefix+"profile.jpg";
}
// Bound frame dimensions before accepting a photo. This is a structural
// check, not a complete JPEG decoder or malware scanner.
function boundedJpeg(bytes) {
  let p=2, frame=false;
  while(p+4<=bytes.length){
    if(bytes[p++]!==255)return false;
    while(bytes[p]===255)p++;
    const marker=bytes[p++];
    if(marker===0xda)return frame && p+2<=bytes.length && bytes.readUInt16BE(p)>=6 && p+bytes.readUInt16BE(p)<bytes.length-2;
    if(marker===0xd9||marker===0||p+2>bytes.length)return false;
    const length=bytes.readUInt16BE(p);
    if(length<2||p+length>bytes.length)return false;
    if([0xc0,0xc1,0xc2].includes(marker)){
      if(frame||length<8||bytes[p+2]!==8)return false;
      const h=bytes.readUInt16BE(p+3), w=bytes.readUInt16BE(p+5);
      if(w<1||h<1||w>1024||h>1024)return false;
      frame=true;
    }
    p+=length;
  }
  return false;
}
function parsePhoto(data, receipt, uid) {
  if(!receipt||!UID.test(uid)||!TOKEN.test(receipt.token)||!Number.isSafeInteger(data.revision)||data.revision<0||
     Object.keys(data).sort().join("|")!=="bilingualFields|main|revision|specialized"||
     !["profilePhotoJpeg", "jobsPhotoDisclosureVersion|profilePhotoJpeg", "matrimonialPhotoDisclosureVersion|profilePhotoJpeg", "jobsPhotoDisclosureVersion|matrimonialPhotoDisclosureVersion|profilePhotoJpeg"].includes(Object.keys(data.main||{}).filter(k=>k!=="bloodPhotoDisclosureVersion").sort().join("|")) || (Object.hasOwn(data.main,"bloodPhotoDisclosureVersion") && data.main.bloodPhotoDisclosureVersion!==1) || (Object.hasOwn(data.main,"jobsPhotoDisclosureVersion") && data.main.jobsPhotoDisclosureVersion !== 1)||(Object.hasOwn(data.main,"matrimonialPhotoDisclosureVersion") && data.main.matrimonialPhotoDisclosureVersion !== 1)||!data.bilingualFields||Object.keys(data.bilingualFields).length||
     !Array.isArray(data.specialized)||data.specialized.length) return null;
  const encoded=data.main.profilePhotoJpeg;
  if(typeof encoded!=="string"||encoded.length>160000||!encoded.length||! /^[A-Za-z0-9+/]+={0,2}$/.test(encoded)) return null;
  const bytes=Buffer.from(encoded,"base64");
  if(bytes.toString("base64")!==encoded||bytes.length<4||bytes.length>MAX||bytes[0]!==255||bytes[1]!==216||bytes.at(-2)!==255||bytes.at(-1)!==217||!boundedJpeg(bytes)) return null;
  return {bytes,path:`member_profile_photos/${uid}/photo_${receipt.token}.jpg`,digest:createHash("sha256").update(bytes).digest("hex")};
}
// Immutable upload: a retry may find the object created before a lost response.
// Never replace an object, and never expose a download token. An uncommitted
// upload is an orphan, not a published photo; retention cleanup is operational work.
async function ensurePhoto(storage, photo, HttpsError) {
  const file=storage.bucket().file(photo.path);
  try { await file.save(photo.bytes,{resumable:false,preconditionOpts:{ifGenerationMatch:0},metadata:{contentType:"image/jpeg",cacheControl:"private, max-age=0",metadata:{kmcSha256:photo.digest}}}); }
  catch(e) { if(Number(e.code)!==412) throw new HttpsError("unavailable","Photo upload not confirmed."); }
  const [meta]=await file.getMetadata();
  if(meta.contentType!=="image/jpeg"||Number(meta.size)!==photo.bytes.length||meta.metadata?.kmcSha256!==photo.digest)
    throw new HttpsError("failed-precondition","Photo request token conflict.");
}
module.exports={primaryPhotoPath,parsePhoto,ensurePhoto};
