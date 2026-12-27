const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const root='app/src/main/java/com/kutchmuslim/enterprise/';
const read=p=>fs.readFileSync(root+p,'utf8');
test('owner cache uses explicit cache-only read, same UID and existing owner identity checks',()=>{
 const src=read('features/profile/main/data/MemberProfileFirebaseDataSource.kt');
 const local=src.slice(src.indexOf('suspend fun readOwnCachedProfile'),src.indexOf('fun saveQuickPreference'));
 assert.match(local,/document\(uid\)[\s\S]*?Source\.CACHE/);
 assert.match(local,/snapshot\.metadata\.hasPendingWrites\(\)/);
 assert.match(local,/MemberProfileIdentity\.matches/);
 assert.equal((local.match(/auth\.currentUser\?\.uid != uid/g)||[]).length,2);
 assert.doesNotMatch(local,/addSnapshotListener|functions\.|Source\.SERVER/);
});
test('offline owner profile skips normal effects, writes and fresh media fetches',()=>{
 const screen=read('features/profile/main/screen/KmcMemberProfileScreen.kt');
 const local=screen.slice(screen.indexOf('if (cachedReadOnly) {'),screen.indexOf('val photoActions = controller.bindProfileEffects()'));
 assert.match(local,/readOwnCachedProfile\(verifiedUid\)/);
 assert.match(local,/!latestAllowed\(\) \|\| !controller\.authenticated/);
 assert.match(local,/controller\.fromCache = true/);
 assert.match(local,/MemberProfilePhotoActions\(\{\}, \{\}\)/);
 assert.doesNotMatch(local,/bindProfileEffects|ProfileSaveWork|outboxReady = true/);
 const ctrl=read('features/profile/main/controller/MemberProfileController.kt');
 for(const name of ['savePhoto','beginEdit','quickSet']) {
  const start=ctrl.indexOf('fun '+name+'('); assert.match(ctrl.slice(start,start+650),/cachedReadOnly \|\| !outboxReady/);
 }
 assert.match(ctrl,/if \(cachedReadOnly \|\| fromCache \|\| cached\?\.fresh == true\) return/);
 const ui=read('features/profile/main/ui/MemberProfileUi.kt');
 assert.match(ui,/canEdit = !cachedReadOnly/); assert.match(ui,/canSave = !cachedReadOnly/);
 assert.match(ui,/3 -> if \(cachedReadOnly && specializedPageOpen/);
 assert.match(ctrl,/if \(\(!cachedReadOnly && !outboxReady\)/);
});
test('offline ranking is local and existing permission remains mandatory',()=>{
 const screen=read('features/religious/KmcReligiousScreen.kt');
 assert.match(screen,/if \(!stillAllowed\(\)\) return\s+if \(InstitutionDirectoryLocation.permitted\(context\)\)/);
 assert.match(screen,/if \(!InstitutionDirectoryLocation.permitted\(context\)\) \{ origin = null/);
 assert.match(screen,/rankInstitutions\(rows, origin\)/);
 assert.match(screen,/if \(!stillAllowed\(\) \|\| cachedReadOnly\) return/);
});
