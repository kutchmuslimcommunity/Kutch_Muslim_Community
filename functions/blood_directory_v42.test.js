"use strict";
const test=require('node:test');const assert=require('node:assert/strict');
const {parseDirectoryRequest}=require('./census_directory_policy');
const {bloodPhotoTransport}=require('./blood_photo_transport');
test('blood facet-only pagination and three filters are supported',()=>{
 const cursor='blood_'+ 'a'.repeat(24);
 assert.deepEqual(parseDirectoryRequest({type:'blood',limit:25,cursor,bloodFacetsOnly:true}),{type:'blood',limit:25,cursor,bloodGroup:'',taluka:'',cityVillage:'',bloodFacetsOnly:true});
 assert.equal(parseDirectoryRequest({type:'blood',bloodGroup:'O+',taluka:'Bhuj',cityVillage:'Madhapar'}).cityVillage,'Madhapar');
 for(const input of [{type:'career',cityVillage:'Bhuj'},{type:'matrimonial',bloodFacetsOnly:true},{type:'blood',bloodFacetsOnly:'true'},{type:'blood',bloodFacetsOnly:true,taluka:'Bhuj'},{type:'blood',cityVillage:'\u0000'},{type:'blood',cityVillage:1}]) assert.equal(parseDirectoryRequest(input),null);
});
const jpeg=Buffer.from([255,216,1,2,255,217]);
function fake(contentType,bytes=jpeg,generation='42') {
 const meta={contentType,size:String(bytes.length),generation};
 let signed=0, pinned=0;
 const file={name:'authorized/test.jpg',getMetadata:async()=>[meta],getSignedUrl:async()=>{signed++;return ['https://storage.googleapis.com/signed'];},bucket:{file:(name,opts)=>{assert.equal(name,file.name);assert.equal(opts.generation,generation);pinned++;return {download:async()=>[bytes]};}}};
 return {file,counts:()=>({signed,pinned})};
}
test('authorized standard JPEG retains stable version and signed transport',async()=>{const f=fake('image/jpeg');const r=await bloodPhotoTransport(f.file);assert.equal(r.reason,'signed');assert.match(r.version,/^[a-f0-9]{64}$/);assert.equal(f.counts().signed,1);});
test('authorized legacy generic metadata falls back to generation-pinned inline JPEG',async()=>{for(const type of ['application/octet-stream','image/jpg',undefined]) {const f=fake(type);const r=await bloodPhotoTransport(f.file);assert.equal(r.reason,'legacyInline');assert.equal(r.url,'data:image/jpeg;base64,'+jpeg.toString('base64'));assert.match(r.version,/^[a-f0-9]{64}$/);assert.deepEqual(f.counts(),{signed:0,pinned:1});}});
test('unsupported media, malformed JPEG and missing generation are rejected',async()=>{for(const f of [fake('image/png'),fake('application/octet-stream',Buffer.from('not JPEG')),fake('application/octet-stream',jpeg,''),fake('image/jpeg',jpeg,'')]){assert.equal((await bloodPhotoTransport(f.file)).url,undefined);}});
