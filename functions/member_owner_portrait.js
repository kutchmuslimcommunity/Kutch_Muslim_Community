"use strict";
const {createHash}=require('node:crypto');
const {primaryPhotoPath}=require('./profile_photo_revision');
const digest=s=>createHash('sha256').update(s).digest('hex');
const MAX=120000;
function eligibleMetadata(m){return m?.contentType==='image/jpeg'&&Number.isSafeInteger(Number(m.size))&&Number(m.size)>=4&&Number(m.size)<=MAX&&/^\d+$/.test(String(m.generation||''));}
// Caller must already have checked active owner and an eligible published owner position.
// Legacy paths are account-owned only; reject an explicitly malformed or foreign path.
async function resolveOwnerPortrait(bucket,uid,owner){
 const path=primaryPhotoPath(uid,owner);if(!path)return null;
 const explicit=owner?.profilePhotoPath;
 if(explicit&&explicit!==path)return null;
 const immutable=path.endsWith('.jpg')&&path.includes('/photo_')&&explicit===path;
 const file=bucket.file(path);
 let metadata;try{[metadata]=await file.getMetadata();}catch(e){if(Number(e.code)===404)return null;throw e;}
 if(!eligibleMetadata(metadata))return null;
 const generation=String(metadata.generation);
 // Preserve the immutable version contract. Legacy mutable objects are generation-versioned.
 const version=immutable?digest(path):digest(JSON.stringify([path,generation]));
 return {path,generation,version};
}
module.exports={resolveOwnerPortrait,eligibleMetadata};
