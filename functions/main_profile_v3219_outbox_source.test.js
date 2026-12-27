"use strict";
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const root = path.join(__dirname,'../app/src/main/java/com/kutchmuslim/enterprise/features/profile');
const read = f => fs.readFileSync(path.join(root,f),'utf8');
const store = read('common/data/PrivateProfileSaveOutbox.kt');
const save = read('main/logic/MemberProfileSaveLogic.kt');
test('outbox uses per-UID no-backup encrypted atomic file',()=> {
 for(const s of ['noBackupFilesDir','accountKey(uid)','AndroidKeyStore','AES/GCM/NoPadding','updateAAD(aad(uid))','AtomicFile','finishWrite','failWrite']) assert.ok(store.includes(s));
});
test('queue never replaces a pending request and removal checks token',()=> {
 assert.ok(store.includes('check(read(context, uid) == null)'));
 assert.ok(store.includes('check(current.token == token)'));
});
test('persist before send; restored request preserves non-null revision',()=> {
 assert.ok(save.indexOf('PrivateProfileSaveOutbox.put') < save.indexOf('ProfileSaveWork.enqueuePersisted'));
 assert.ok(!save.includes('MemberProfileRepository.saveProfile('));
 assert.ok(save.includes('request.baseline.revision == null'));
 assert.ok(store.includes('MainProfileEditBaseline.restore(revision)'));
 assert.ok(read('common/data/ProfileSaveWorker.kt').includes('requireNotNull(request.baseline.revision)'));
});
test('pending queue restored before allowing main edits',()=> {
 const effects=read('main/controller/MemberProfileEffects.kt');
 assert.ok(effects.indexOf('PrivateProfileSaveOutbox.read')<effects.indexOf('outboxReady = true'));
 assert.ok(read('main/controller/MemberProfileController.kt').includes('if (!outboxReady || editing || saving'));
});
test('failed acknowledgements retain queue and explicit retry is gated',()=> {
 const worker = read('common/data/ProfileSaveWorker.kt');
 assert.ok(worker.indexOf('?.get("saved") != true') < worker.indexOf('PrivateProfileSaveOutbox.remove'));
 assert.ok(read('main/controller/MemberProfileEffects.kt').includes('Pending data retained; retry'))
 assert.ok(save.includes('pendingWorkerRunning || !outboxReady'));
 assert.ok(save.includes('fun MemberProfileController.retryPendingMainSave()'));
});
