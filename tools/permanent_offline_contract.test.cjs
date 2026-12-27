'use strict';
const {test}=require('node:test'); const assert=require('node:assert/strict'); const fs=require('node:fs');
const b='app/src/main/java/com/kutchmuslim/enterprise/'; const read=p=>fs.readFileSync(b+p,'utf8');
test('persistent local grants are not live server credentials and cannot cross accounts',()=>{
 const store=read('app/startup/OfflineHomeLeaseStore.kt'), policy=read('app/startup/OfflineHomeLease.kt'), nav=read('app/navigation/KmcNavigation.kt');
 assert.match(store,/FirebaseAuth.getInstance\(\).currentUser\?\.uid == uid/);
 assert.match(store,/\.permits\(key\(uid\)\)/); assert.doesNotMatch(policy,/MAX_AGE|elapsedNow|wallNow|bootNow/);
 assert.match(nav,/accountGeneration == generation/); assert.match(nav,/if \(localAllowed && localUid != null\)[\s\S]*?return[\s\S]*?NavDisplay\(/);
 assert.match(nav,/result is MemberLoginResult.Success && result.uid == uid/);
 assert.match(store,/OfflineContactGrants.clearAll/); assert.match(store,/OfflinePortraitGrants.clearAll/);
});
test('contact and photo grants retain authorization without read deadlines or arbitrary count eviction',()=>{
 for(const name of ['OfflineContactGrants','OfflinePortraitGrants']){
  const s=read('features/shared/'+name+'.kt'); assert.match(s,/OfflineHomeLeaseStore\(context\).hasGrant/); assert.doesNotMatch(s,/remainingMs|512|511/);
  assert.match(s,/JobsPhotoConnectivity.hasNetwork\(\)/); assert.match(s,/clearFeature/); assert.match(s,/editor.commit\(\)/);
 }
 for(const name of ['OfflineDirectoryContact','OfflineDirectoryPortrait']) assert.doesNotMatch(read('features/shared/'+name+'.kt'),/delay\(.*remainingMs/);
});
test('normal refresh resets live photo authorization without erasing offline grants',()=>{
 for(const [feature,name,repo] of [['matrimonial','Matrimonial','MatrimonialScreen'],['emergency/Blood','Blood','BloodRepository']]){
  assert.match(read('features/'+feature+'/'+name+'PhotoRepository.kt'),/fun clear\(revokeOffline: Boolean = true\)[\s\S]*?if \(revokeOffline\)/);
  assert.match(read('features/'+feature+'/'+repo+'.kt'),/clear\(revokeOffline = false\)/);
 }
});
test('photo downloads retain short-lived transport credentials but disk files are persistent',()=>{
 for(const p of ['jobs/JobPhotoReference','matrimonial/MatrimonialPhotoReference','emergency/Blood/BloodPhotoReference']){
  const s=read('features/'+p+'.kt'); assert.match(s,/LEASE_MS = 110_000L/); assert.match(s,/noBackupFilesDir/); assert.match(s,/PersistentPhotoFiles.promote/); assert.match(s,/MAX_FILE/); assert.doesNotMatch(s,/MAX_AGE|total > MAX_BYTES/);
 }
 assert.match(read('features/profile/common/media/ProfileImageLogic.kt'),/noBackupFilesDir/);
});
