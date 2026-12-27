"use strict";
const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const root=path.join(__dirname,'../app/src/main/java/com/kutchmuslim/enterprise');
const read=f=>fs.readFileSync(path.join(root,f),'utf8');
const p='features/profile/';
const work=read(p+'common/data/ProfileSaveWork.kt'),worker=read(p+'common/data/ProfileSaveWorker.kt'),save=read(p+'main/logic/MemberProfileSaveLogic.kt');
test('application recovers durable work after auth initialization',()=>{
 const app=read('KmcApplication.kt');assert.ok(app.indexOf('FirebaseApp.initializeApp(this)')<app.indexOf('ProfileSaveWork.install(this)'));
 assert.ok(work.includes('addAuthStateListener'));assert.ok(work.includes('PrivateProfileSaveOutbox.read(app, uid)'));assert.ok(work.includes('restoreNow(app, uid, pending.token)'));
});
test('single network constrained work per account and request; no profile data in WorkManager input',()=>{
 for(const v of ['ExistingWorkPolicy.KEEP','NetworkType.CONNECTED','BackoffPolicy.EXPONENTIAL','accountKey(uid)','RUN_AS_NON_EXPEDITED_WORK_REQUEST']) assert.ok(work.includes(v));
 assert.ok(work.includes('workDataOf("account" to PrivateProfileSaveOutbox.accountKey(uid), "token" to token)'));
 assert.ok(!save.includes('MemberProfileRepository.saveProfile('));
});
test('worker authenticates account, validates token, submits original revision and owner',()=>{
 for(const v of ['currentUser?.uid','inputData.getString("account") != PrivateProfileSaveOutbox.accountKey(uid)','request.token != token','requireNotNull(request.baseline.revision)','"queuedOwnerUid" to uid']) assert.ok(worker.includes(v));
 assert.ok(worker.indexOf('request.token != token')<worker.indexOf('.call(mapOf('));
});
test('discard serialized with send, local data only removed after positive acknowledgement or explicit discard',()=>{
 assert.ok(worker.includes('ProfileSaveWork.gate.withLock'));assert.ok(work.includes('gate.tryLock()'));
 assert.ok(worker.indexOf('?.get("saved") != true')<worker.indexOf('PrivateProfileSaveOutbox.remove'));
 assert.ok(work.includes('PrivateProfileSaveOutbox.read(context, uid)?.token != token'));
});
test('transient retry and permanent error handling keep original request',()=>{
 assert.ok(worker.includes('ProfileSaveRetryPolicy.shouldRetry(code, runAttemptCount)'));assert.ok(worker.includes('Result.retry()'));
 assert.ok(read(p+'main/controller/MemberProfileEffects.kt').includes('"ABORTED" -> label'));
 assert.ok(read(p+'main/logic/MemberProfileSaveLogic.kt').includes('ProfileSaveWork.discardIfIdle'));
});
