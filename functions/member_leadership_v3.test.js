'use strict';
const {test}=require('node:test'); const assert=require('node:assert/strict');
const {requestScope,eligibleProjection,toMember,enabled}=require('./member_leadership_v3');
test('production-only gate and caller-owned samaj',()=>{
 assert.equal(enabled({GCLOUD_PROJECT:'kutchmuslimcommunity-12f45',KMC_ENABLE_MEMBER_LEADERSHIP_V3:'true'}),true);
 assert.equal(enabled({GCLOUD_PROJECT:'other',KMC_ENABLE_MEMBER_LEADERSHIP_V3:'true'}),false);
 assert.equal(enabled({GCLOUD_PROJECT:'kutchmuslimcommunity-12f45'}),false);
 assert.equal(requestScope({tab:'my',level:'district'},'Memon').samaj,'Memon');
 assert.equal(requestScope({tab:'my',level:'district',samaj:'Other'},'Memon'),null);
 assert.equal(requestScope({tab:'akhil',level:'city',taluka:'Bhuj'},'Memon'),null);
});
test('no geographic inference, no cross-samaj roles',()=>{
 const scope=requestScope({tab:'akhil',level:'city',taluka:'Bhuj',cityVillage:'Bhuj'},'Memon');
 const p={samaj:scope.samaj,level:'city',taluka:'Bhuj',cityVillage:'Bhuj',role:'Member'};
 assert.equal(eligibleProjection(p,scope),true);
 assert.equal(eligibleProjection({...p,level:undefined},scope),false);
 assert.equal(eligibleProjection({...p,cityVillage:'Mandvi'},scope),false);
 assert.equal(eligibleProjection({...p,samaj:'Memon'},scope),false);
 assert.equal(toMember(p,{},'safeid',scope),null);
});
