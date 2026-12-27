'use strict';
const {test}=require('node:test'),assert=require('node:assert/strict');
const {photoTransport,MAX_INLINE_BYTES}=require('./matrimonial_photo_transport');
const jpeg=Buffer.from([255,216,1,2,255,217]);
function fake({signFail=false,meta={contentType:'image/jpeg',size:String(jpeg.length),generation:'10'},bytes=jpeg,metaError,downloadError}={}) {
 let reads=0,signs=0;
 const file={name:'authorized.jpg',getMetadata:async()=>{if(metaError)throw metaError;return [meta]},getSignedUrl:async()=>{signs++;if(signFail)throw Error('signing');return ['https://storage.googleapis.com/bucket/photo']},bucket:{file:(name,opts)=>{assert.equal(name,'authorized.jpg');assert.equal(opts.generation,'10');return {download:async()=>{reads++;if(downloadError)throw downloadError;return [bytes]}}}}};
 return {file,reads:()=>reads,signs:()=>signs};
}
test('normal signed link requires no download',async()=>{const x=fake();assert.equal((await photoTransport(x.file)).reason,'signed');assert.equal(x.reads(),0);});
test('signing denial uses authenticated generation-bound JPEG bytes',async()=>{const x=fake({signFail:true});const r=await photoTransport(x.file);assert.equal(r.reason,'inline');assert.equal(r.url,'data:image/jpeg;base64,'+jpeg.toString('base64'));assert.equal(x.reads(),1);});
test('explicit device fallback skips signer',async()=>{const x=fake();assert.equal((await photoTransport(x.file,{inline:true})).reason,'inline');assert.equal(x.signs(),0);});
test('missing, malformed or oversized objects do not leak bytes',async()=>{for(const [x,reason] of [[fake({metaError:{code:404}}),'missingObject'],[fake({meta:{contentType:'text/plain',size:'6',generation:'10'}}),'invalidMetadata'],[fake({signFail:true,meta:{contentType:'image/jpeg',size:String(MAX_INLINE_BYTES+1),generation:'10'}}),'signingFailed'],[fake({signFail:true,bytes:Buffer.alloc(6)}),'signingFailed'],[fake({signFail:true,meta:{contentType:'image/jpeg',size:'6'}}),'signingFailed']]) {const r=await photoTransport(x.file);assert.equal(r.reason,reason);assert.equal(r.url,undefined);}});
test('storage read failure is reported without leaking raw errors',async()=>{const r=await photoTransport(fake({signFail:true,downloadError:Error('secret')}).file);assert.deepEqual(r,{reason:'inlineFailed'});});
