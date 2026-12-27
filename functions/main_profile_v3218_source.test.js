"use strict";
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname, '../app/src/main/java/com/kutchmuslim/enterprise/features/profile');
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
test('Professional only exposes education and work in both languages', () => {
 const ui = read('main/ui/MemberProfileEducationTabUi.kt');
 for (const key of ['education','islamicQualification','occupation','monthlyIncome']) assert.ok(ui.includes(`"${key}"`));
 for (const key of ['bio','samajikPosition','politicalPosition','Additional Positions','વધારાના હોદ્દા']) assert.ok(!ui.includes(`"${key}"`));
});
test('Removed fields are not included in outgoing ordinary main patch', () => {
 const logic = read('main/logic/MemberProfileSaveLogic.kt');
 const updated = logic.slice(logic.indexOf('val updated ='), logic.indexOf('val editableKeys'));
 const allowed = logic.slice(logic.indexOf('val editableKeys'), logic.indexOf('val changedMain'));
 for (const key of ['bio','samajikPosition','politicalPosition','isNRI']) {
   assert.ok(!updated.includes(`"${key}" to`)); assert.ok(!allowed.includes(`"${key}"`));
 }
 assert.ok(logic.includes('filterNot { it in setOf("bio", "samajikPosition", "politicalPosition") }'));
});
test('Offline queue uses original revision and does not claim server success while waiting', () => {
 const logic = read('main/logic/MemberProfileSaveLogic.kt');
 const waiting = logic.slice(logic.indexOf('val request = PendingMainProfileSave'), logic.indexOf('internal fun MemberProfileController.retryPendingMainSave'));
 assert.ok(waiting.includes('pendingMainSave = request')); assert.ok(waiting.includes('PrivateProfileSaveOutbox.put'));
 assert.ok(!waiting.includes('Profile updated successfully')); 
 assert.ok(logic.includes('baseline.matches('));
 assert.ok(read('common/data/ProfileSaveWorker.kt').includes('request.specialized, "revision" to requireNotNull(request.baseline.revision)'));
 assert.ok(read('main/controller/MemberProfileEffects.kt').includes('ProfileSaveWork.restore'));
});
test('Photo processing uses background dispatchers and bounded cache', () => {
 assert.ok(read('main/controller/MemberProfileEffects.kt').includes('withContext(Dispatchers.IO) { decodeImage'));
 assert.ok(read('common/media/ProfilePhotoCropUi.kt').includes('withContext(Dispatchers.Default)'));
 const photo = read('common/media/ProfileImageLogic.kt');
 assert.ok(!photo.includes('stream.readBytes()')); assert.ok(photo.includes('AtomicFile')); assert.ok(photo.includes('PHOTO_CACHE_TTL_MS'));
 assert.ok(read('main/controller/MemberProfileController.kt').includes('cached?.fresh == true'));
});
test('Cache miss is distinct from server missing and pending writes are non-authoritative', () => {
 const source=read('main/data/MemberProfileFirebaseDataSource.kt');
 assert.ok(source.includes('!snapshot.exists() && snapshot.metadata.isFromCache -> ProfileEvent.CacheMiss'));
 assert.ok(source.includes('snapshot.metadata.hasPendingWrites()'));
});
