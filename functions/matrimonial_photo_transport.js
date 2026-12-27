"use strict";
const {createHash}=require("node:crypto");
const MAX_INLINE_BYTES=256*1024;
const MAX_IMAGE_BYTES=6*1024*1024;
const INLINE_PREFIX='data:image/jpeg;base64,';
function validMetadata(meta) {
  const size=Number(meta?.size);
  return meta?.contentType==='image/jpeg' && Number.isSafeInteger(size) && size>0 && size<=MAX_IMAGE_BYTES;
}
async function inlinePhoto(file,meta) {
  if(!validMetadata(meta)||Number(meta.size)>MAX_INLINE_BYTES) return null;
  // Bind read to the checked object generation, preventing replacement races.
  if(!meta.generation) return null;
  const [bytes]=await file.bucket.file(file.name,{generation:meta.generation}).download({validation:'crc32c'});
  if(!Buffer.isBuffer(bytes)||bytes.length!==Number(meta.size)||bytes.length<4||bytes[0]!==255||bytes[1]!==216||bytes.at(-2)!==255||bytes.at(-1)!==217) return null;
  return INLINE_PREFIX+bytes.toString('base64');
}
async function photoTransport(file, {inline=false, now=Date.now()}={}) {
  let meta;
  try { [meta]=await file.getMetadata(); } catch(e) {return {reason:Number(e?.code)===404?'missingObject':'metadataFailed'};}
  if(!validMetadata(meta)) return {reason:'invalidMetadata'};
  const generation = String(meta.generation ?? "");
  const version = /^[0-9]{1,30}$/.test(generation) ? createHash("sha256").update(file.name+"\0"+generation).digest("hex") : null;
  if(!inline) {
    try {
      const [url]=await file.getSignedUrl({version:'v4',action:'read',expires:now+120000,...(version ? {queryParams:{generation}} : {})});
      if(typeof url==='string'&&url.startsWith('https://storage.googleapis.com/')) return {url,reason:'signed',version};
    } catch (_) { /* The authenticated fallback does not require signBlob IAM. */ }
  }
  try {
    const url=await inlinePhoto(file,meta);
    return url?{url,reason:'inline',version}:{reason:inline?'inlineUnavailable':'signingFailed'};
  } catch(_) {return {reason:'inlineFailed'};}
}
module.exports={photoTransport,validMetadata,MAX_INLINE_BYTES};
