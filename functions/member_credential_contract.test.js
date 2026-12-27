"use strict";
const test=require('node:test');const assert=require('node:assert/strict');const fs=require('node:fs');const path=require('node:path');
const root=path.join(__dirname,'..');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
const dir='app/src/main/java/com/kutchmuslim/enterprise/features/';
const client=read(dir+'members/LeadershipCallable.kt');
test('member calls explicitly use same default session, App Check and regional callable',()=>{
 for(const expected of ['FirebaseAuth.getInstance(app)','getIdToken(force)','FirebaseAppCheck.getInstance(app).getAppCheckToken(force)','FirebaseFunctions.getInstance(app, "asia-south1")','requireOwner(uid)'])assert.ok(client.includes(expected),expected);
});
test('unauthenticated read retry is bounded and writes are not retried',()=>{
 assert.ok(client.includes('args["operation"] == "save"'));assert.ok(client.includes('prepare(uid, true)'));assert.ok(client.includes('return invoke()'));
});
test('directory, photo and position operations use shared credential boundary',()=>{
 const repo=read(dir+'members/LeadershipRepository.kt');assert.ok(repo.includes('LeadershipCallable.call(uid,args)'));assert.ok(repo.includes('LeadershipCallable.call(uid,scope.args(cursor))'));
 assert.ok(read(dir+'profile/specialized/samajik/LeadershipPositionsUi.kt').includes('LeadershipCallable.call(uid,args)'));
});
test('App Check and active member policy remain enforced server side',()=>{
 const server=read('functions/member_leadership_v3.js');assert.ok(server.includes('enforceAppCheck:true'));assert.ok(server.includes('activePrivacyOwner(uid,caller.data(),account)'));assert.ok(server.includes('authPresent: !!request.auth?.uid, appCheckPresent: !!request.app'));
});
