'use strict';
const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { doc, setDoc } = require('firebase/firestore');
const { ref, uploadBytes, getMetadata, deleteObject } = require('firebase/storage');

const ROOT = path.join(__dirname, '..');
const FS_RULES = fs.readFileSync(path.join(ROOT,'firestore.rules'),'utf8');
const ST_RULES = fs.readFileSync(path.join(ROOT,'storage.rules'),'utf8');
const { PROJECT_ID, BUCKET } = require('./emulator_config.cjs');
const UID = 'verified-user-111';
const SUSPENDED = 'suspended-user-555';
const DISABLED = 'disabled-user-666';
let env;
const jpeg = new Uint8Array([0xff,0xd8,0xff,0xd9]);
const pdf = new Uint8Array(Buffer.from('%PDF-1.4\n'));
const storage = (uid, phone) => env.authenticatedContext(uid, {phone_number: phone}).storage(BUCKET);
const own = () => storage(UID,'+919876543210');
const other = () => storage('verified-user-222','+919876543211');
const phoneOnly = () => storage('phone-only-333','+919876543212');

test.before(async () => {
  env = await initializeTestEnvironment({projectId:PROJECT_ID,firestore:{
    host:'127.0.0.1',port:8080,rules:FS_RULES
  },storage:{host:'127.0.0.1',port:9199,rules:ST_RULES}});
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(),'users',UID),{
      memberId:'12345678',mobile:'9876543210',accountStatus:'active',
      accountActivated:true,phoneOwnershipVerified:true
    });
    await setDoc(doc(context.firestore(),'users','verified-user-222'),{
      memberId:'12345679',mobile:'9876543211',accountStatus:'active',
      accountActivated:true,phoneOwnershipVerified:true
    });
    for (const [uid, mobile, stateField] of [
      [SUSPENDED, '9876543215', 'suspended'],
      [DISABLED, '9876543216', 'disabled']
    ]) {
      await setDoc(doc(context.firestore(),'users',uid),{
        memberId: uid === SUSPENDED ? '12345685' : '12345686',
        mobile,
        accountStatus:'active', accountActivated:true, phoneOwnershipVerified:true,
        [stateField]:true
      });
      // Seed server-owned files so tests can verify that reads are rejected.
      await uploadBytes(ref(context.storage(BUCKET),`member_profile_photos/${uid}/profile.jpg`),jpeg,{contentType:'image/jpeg'});
    }
    await uploadBytes(ref(context.storage(BUCKET),`member_profile_photos/${UID}/profile.jpg`),jpeg,{contentType:'image/jpeg'});
  });
});
test.after(async () => { if(env) await env.cleanup(); });

test('activated owner can access own profile photo',async () =>
  assertSucceeds(getMetadata(ref(own(),`member_profile_photos/${UID}/profile.jpg`))));

for (const [uid, mobile, state] of [
  [SUSPENDED,'9876543215','suspended'],
  [DISABLED,'9876543216','disabled']
]) {
  test(`${state} member loses access to existing private media`, async () =>
    assertFails(getMetadata(ref(storage(uid,`+91${mobile}`),`member_profile_photos/${uid}/profile.jpg`))));
  test(`${state} member cannot upload new private media`, async () =>
    assertFails(uploadBytes(ref(storage(uid,`+91${mobile}`),`specialized_photos/${uid}/photo_new.jpg`),jpeg,{contentType:'image/jpeg'})));
}

test('linked email/password login can access own media without phone_number token',async () =>
  assertSucceeds(getMetadata(ref(env.authenticatedContext(UID,{email:'12345678@kutchmuslim.com'}).storage(BUCKET),
    `member_profile_photos/${UID}/profile.jpg`))));
test('incorrect email cannot access private media',async () =>
  assertFails(getMetadata(ref(env.authenticatedContext(UID,{email:'different@kutchmuslim.com'}).storage(BUCKET),
    `member_profile_photos/${UID}/profile.jpg`))));
test('other member cannot read a private profile photo',async () =>
  assertFails(getMetadata(ref(other(),`member_profile_photos/${UID}/profile.jpg`))));
test('phone-only UID cannot upload a member profile photo',async () =>
  assertFails(uploadBytes(ref(phoneOnly(),'member_profile_photos/phone-only-333/profile.jpg'),jpeg,{contentType:'image/jpeg'})));
test('activated owner can upload a JPEG photo',async () =>
  assertSucceeds(uploadBytes(ref(own(),`specialized_photos/${UID}/photo_abc-012.jpg`),jpeg,{contentType:'image/jpeg'})));
test('previously uploaded specialized JPEG is immutable after verification',async () =>
  assertFails(uploadBytes(ref(own(),`specialized_photos/${UID}/photo_abc-012.jpg`),jpeg,{contentType:'image/jpeg'})));
test('other member cannot upload into owner specialized photos',async () =>
  assertFails(uploadBytes(ref(other(),`specialized_photos/${UID}/photo_wrong.jpg`),jpeg,{contentType:'image/jpeg'})));
test('sensitive CV upload requires PDF content-type',async () =>
  assertFails(uploadBytes(ref(own(),`specialized_profiles/${UID}/career/resume_abc.pdf`),pdf,{contentType:'text/plain'})));
test('owner can upload their own PDF CV',async () =>
  assertSucceeds(uploadBytes(ref(own(),`specialized_profiles/${UID}/career/resume_abc.pdf`),pdf,{contentType:'application/pdf'})));
test('previously uploaded private CV cannot be replaced in place',async () =>
  assertFails(uploadBytes(ref(own(),`specialized_profiles/${UID}/career/resume_abc.pdf`),pdf,{contentType:'application/pdf'})));
test('other member cannot read private CV metadata',async () =>
  assertFails(getMetadata(ref(other(),`specialized_profiles/${UID}/career/resume_abc.pdf`))));
test('client cannot upload census registration photos',async () =>
  assertFails(uploadBytes(ref(own(),'census-intake-private/secret/photo.jpg'),jpeg,{contentType:'image/jpeg'})));
test('owner can delete their own specialized photo',async () =>
  assertSucceeds(deleteObject(ref(own(),`specialized_photos/${UID}/photo_abc-012.jpg`))));

// Step 20: only activated owner can upload private submission JPEGs.
test('Step 20 submission JPEG is private to the activated owner', async () => {
  const object = `community_publication_photos/${UID}/draft_test123.jpg`;
  await assertSucceeds(uploadBytes(ref(own(),object),jpeg,{contentType:'image/jpeg'}));
  await assertSucceeds(getMetadata(ref(own(),object)));
  await assertFails(getMetadata(ref(other(),object)));
  await assertFails(uploadBytes(ref(other(),object),jpeg,{contentType:'image/jpeg'}));
});
test('Step 20 rejects non-JPEG publication photos and wrong paths', async () => {
  await assertFails(uploadBytes(ref(own(),`community_publication_photos/${UID}/draft_wrong.png`),jpeg,{contentType:'image/png'}));
  await assertFails(uploadBytes(ref(own(),`community_publication_photos/${UID}/draft_other.jpg`),pdf,{contentType:'application/pdf'}));
  await assertFails(uploadBytes(ref(phoneOnly(),`community_publication_photos/phone-only-333/draft_new.jpg`),jpeg,{contentType:'image/jpeg'}));
});

// V32.28: client cannot create, replace or delete server-owned immutable photo.
test('versioned primary photo is owner-readable and server-write-only', async () => {
  const path=`member_profile_photos/${UID}/photo_01234567-89ab-4cde-8fab-0123456789ab.jpg`;
  await env.withSecurityRulesDisabled(async c=>{
    await uploadBytes(ref(c.storage(BUCKET),path),jpeg,{contentType:'image/jpeg'});
  });
  await assertSucceeds(getMetadata(ref(own(),path)));
  await assertFails(getMetadata(ref(other(),path)));
  await assertFails(uploadBytes(ref(own(),path),jpeg,{contentType:'image/jpeg'}));
  await assertFails(deleteObject(ref(own(),path)));
  const next=`member_profile_photos/${UID}/photo_11234567-89ab-4cde-8fab-0123456789ab.jpg`;
  await assertFails(uploadBytes(ref(own(),next),jpeg,{contentType:'image/jpeg'}));
});
