"use strict";
const {createHash}=require("node:crypto");
const {photoTransport,MAX_INLINE_BYTES}=require("./matrimonial_photo_transport");
async function bloodPhotoTransport(file,{inline=false}={}) {
  const normal=await photoTransport(file,{inline});
  if(normal.url && normal.version) return normal;
  if(normal.reason!=="invalidMetadata") return normal.url ? {reason:"invalidGeneration"} : normal;
  // Legacy JPEGs may have generic or missing content type. Do not sign them:
  // validate bounded, generation-pinned bytes before sending an inline JPEG.
  try {
    const [meta]=await file.getMetadata();
    const size=Number(meta?.size), generation=String(meta?.generation??"");
    if(![undefined,null,"","application/octet-stream","image/jpg"].includes(meta?.contentType) ||
      !Number.isSafeInteger(size)||size<4||size>MAX_INLINE_BYTES||!/^\d{1,30}$/.test(generation)) return normal;
    const [bytes]=await file.bucket.file(file.name,{generation}).download({validation:"crc32c"});
    if(!Buffer.isBuffer(bytes)||bytes.length!==size||bytes[0]!==255||bytes[1]!==216||bytes.at(-2)!==255||bytes.at(-1)!==217) return {reason:"invalidMetadata"};
    return {url:"data:image/jpeg;base64,"+bytes.toString("base64"),reason:"legacyInline",version:createHash("sha256").update(file.name+"\0"+generation).digest("hex")};
  } catch(_) {return {reason:"legacyInlineFailed"};}
}
module.exports={bloodPhotoTransport};
