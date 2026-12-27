"use strict";
const test=require('node:test');const assert=require('node:assert/strict');const fs=require('node:fs');const path=require('node:path');
const root=path.join(__dirname,'..','app/src/main/java/com/kutchmuslim/enterprise/features');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
const text=read('members/LeadershipPresentation.kt');
test('approved bilingual labels retain stable scope IDs',()=>{
 for(const row of [['district','District Level','જિલ્લા સ્તર'],['taluka','Taluka Level','તાલુકા સ્તર'],['city','City/Village Level','શહેર/ગામ સ્તર']])assert.ok(text.includes(`RegOption("${row[0]}", "${row[1]}", "${row[2]}")`));
});
test('directory and specialized editor consume one level catalog',()=>{
 assert.ok(read('members/LeadershipUi.kt').includes('leadershipLevels.forEach'));
 assert.ok(read('profile/specialized/samajik/LeadershipPositionsUi.kt').includes('val levels=leadershipLevels'));
});
test('directory uses shared components and semantic error color',()=>{
 const ui=read('members/LeadershipUi.kt');for(const x of ['MemberScreen(', 'Panel {','ActionButton(', 'MaterialTheme.colorScheme.error','KmcBlue','KmcInk'])assert.ok(ui.includes(x),x);
});
test('diagnostic messages preserve real codes and both screens use them',()=>{
 for(const code of ['MEMBER_SIGN_IN_REQUIRED','MEMBER_APP_CHECK_UNAVAILABLE','MEMBER_ACCESS_DENIED','MEMBER_SCOPE_UNAVAILABLE','MEMBER_POSITIONS_CHANGED','MEMBER_CACHE_COMMIT_FAILED','MEMBER_CALLABLE_UNAVAILABLE'])assert.ok(text.includes(`"${code}"`),code);
 assert.ok(read('members/KmcLeadershipScreen.kt').includes('leadershipDiagnosticText(gu,diagnostic)'));
 assert.ok(read('profile/specialized/samajik/LeadershipPositionsUi.kt').includes('leadershipDiagnosticText(gu,code'));
});
