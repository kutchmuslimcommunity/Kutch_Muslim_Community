"use strict";
const test=require('node:test');const assert=require('node:assert/strict');
const {resolveOwnerPortrait}=require('./member_owner_portrait');
const {createHash}=require('node:crypto');
const uid='valid_member_uid';const legacy=`member_profile_photos/${uid}/profile.jpg`;
const modern=`member_profile_photos/${uid}/photo_12345678-1234-1234-1234-123456789abc.jpg`;
const meta={contentType:'image/jpeg',size:'5000',generation:'123'};
function bucket(m,expected){return {file(p){assert.equal(p,expected);return {async getMetadata(){if(m instanceof Error)throw m;return [m];}}}};}
test('legacy photo uses owner path and a generation-specific stable version',async()=>{const a=await resolveOwnerPortrait(bucket(meta,legacy),uid,{});const b=await resolveOwnerPortrait(bucket({...meta,generation:'124'},legacy),uid,{});assert.equal(a.path,legacy);assert.equal(a.generation,'123');assert.match(a.version,/^[a-f0-9]{64}$/);assert.notEqual(a.version,b.version);assert.equal(a.version,(await resolveOwnerPortrait(bucket(meta,legacy),uid,{})).version);});
test('immutable photo preserves existing cache version',async()=>{const a=await resolveOwnerPortrait(bucket(meta,modern),uid,{profilePhotoPath:modern});assert.equal(a.version,createHash('sha256').update(modern).digest('hex'));});
test('foreign or malformed explicit paths never access storage',async()=>{const never={file(){throw Error('unexpected storage read');}};assert.equal(await resolveOwnerPortrait(never,uid,{profilePhotoPath:'member_profile_photos/another/profile.jpg'}),null);assert.equal(await resolveOwnerPortrait(never,'../bad',{}),null);});
test('absent and unsupported photos fail closed',async()=>{assert.equal(await resolveOwnerPortrait(bucket(Object.assign(Error('missing'),{code:404}),legacy),uid,{}),null);for(const m of [{...meta,contentType:'image/png'},{...meta,size:'120001'},{...meta,generation:''}])assert.equal(await resolveOwnerPortrait(bucket(m,legacy),uid,{}),null);});
test('non-not-found metadata failures are not mistaken for missing photos',async()=>{await assert.rejects(resolveOwnerPortrait(bucket(Object.assign(Error('denied'),{code:403}),legacy),uid,{}),/denied/);});
