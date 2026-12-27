'use strict';
// Development fixture generator. No production deployment or rule changes.
const crypto=require('node:crypto'),fs=require('node:fs'),assert=require('node:assert/strict');
const {CENSUS_FIELDS,buildFieldWiseMemberRecord}=require('./census_registration_field_storage');
const {censusDiscovery}=require('./census_directory_policy');
const {bloodOptIn}=require('./blood_directory_policy');
const {matrimonialBaseEligible}=require('./matrimonial_directory_overlay');
const {buildActivatedProfile}=require('./census_member_activation_policy');
const {signInState}=require('./member_sign_in_policy');
const leadership=require('./member_owner_leadership_policy');
const {publicListing}=require('./public_listing_policy');
const {safeRelationIds}=require('./family_tree_policy');
const catalog=require('./main_profile_catalog_data.json');
const PROJECT='kutchmuslimcommunity-12f45', TAG='KMC_DEV_10000_V1', BASE=98000000;
const mode=process.argv[2]||'plan', target=process.argv[3]||'emulator';
const phone=process.env.KMC_CONTROLLED_TEST_PHONE || (target==='emulator'||mode==='plan'?'6000000000':'');
const marker={kmcSynthetic:true,kmcSeedRun:TAG};
const hash=s=>crypto.createHash('sha256').update(s).digest('hex');
const uid=id=>`kmc_dev10000_${id}`;
const first=[['Yusuf','યુસુફ'],['Amina','આમિના'],['Imran','ઇમરાન'],['Fatima','ફાતિમા'],['Zainab','ઝૈનબ'],['Bilal','બિલાલ'],['Hamza','હમઝા'],['Maryam','મરિયમ'],['Omar','ઉમર'],['Sara','સારા']];
const surnames=[['Memon','મેમણ'],['Saiyad','સૈયદ'],['Khatri','ખત્રી'],['Mansuri','મન્સૂરી'],['Sangar','સંઘાર']];
const sexes=['Male','Female','Male','Female','Female','Male','Male','Female','Male','Female'];
const ages=[72,69,49,46,45,47,25,23,16,14];
const groups=['A+','A-','B+','B-','AB+','AB-','O+','O-'];
const id=(f,r)=>String(BASE+f*10+r);
const now=new Date(),year=2026;
const bi=(en,gu)=>({originalText:en,nameEn:en,nameGu:gu,sourceLanguage:'en',counterpartStatus:'confirmed'});
function make(f,r){
 const memberId=id(f,r), taluka=catalog.taluka[f%10],cityVillage=catalog.villages[taluka][Math.floor(f/10)%catalog.villages[taluka].length];
 const [sn,sg]=surnames[Math.floor(f/10)%surnames.length];
 const suffix=` ${String(f*10+r+1).padStart(5,'0')}`;
 const label=j=>`TEST ${first[j][0]} ${String(f*10+j+1).padStart(5,'0')}`;
 const gLabel=j=>`ટેસ્ટ ${first[j][1]} ${String(f*10+j+1).padStart(5,'0')}`;
 const m=Object.fromEntries(CENSUS_FIELDS.map(k=>[k,'']));
 Object.assign(m,{memberId,name:label(r),surname:sn,dob:`01/01/${year-ages[r]-(f%3)}`,mobile:phone,gender:sexes[r],bloodGroup:groups[(f+r)%8],maritalStatus:r<6?'Married':'Single',hasDisability:'No',contactForBloodDonation:[2,3,4,5].includes(r)?'Yes':'No',interestedInMarriage:[6,7].includes(r)?'Yes':'No',lookingForJob:[2,6,7].includes(r)?'Yes':'No',showPhotoInMatrimonial:'No',taluka,cityVillage,samaj:catalog.samaj[f%catalog.samaj.length],education:r>=8?'Secondary':'Graduate',islamicQualification:'',occupation:r>=8?'Student':['Retired','Homemaker','Technician','Teacher','Accountant','Driver','Job Seeker','Job Seeker'][r],monthlyIncome:r>=8?'':['₹6,000 - ₹10,000','₹11,000 - ₹20,000','₹21,000 - ₹30,000'][f%3],incomeDisclosureStatus:'reported',excludeFromLowIncomeMIS:false,directoryPermissionConfirmed:true,discoveryId:hash(`${TAG}:${memberId}`).slice(0,24),status:'approved',accountStatus:'censusOnly',accountActivated:false,phoneOwnershipVerified:false,verifiedIdentity:false,activationStatus:'unclaimed',registrationSchemaVersion:4,photoPath:null,photoUploaded:false,isAlive:true,bloodDonorPhoneConsent:'No',matrimonialPhoneConsent:'No',familyTreeSharingConsent:'Yes',bilingualFields:{name:bi(label(r),gLabel(r)),surname:bi(sn,sg)},catalogIds:{},pendingCatalogOptions:{},dependentsPendingMemberIds:[],dependentRelationsById:{},dependentGivenNamesById:{},dependentSurnamesById:{},dependentNamesById:{},dependentBilingualGivenNamesById:{},dependentBilingualSurnamesById:{},dependentBilingualNamesById:{},sourceSubmissionId:`kmc_dev10000_${memberId}`,...marker});
 const parent=(a,b)=>{m.fatherAadhaar=id(f,a);m.motherAadhaar=id(f,b);m.fatherName=label(a);m.motherName=label(b);m.fatherSurname=sn;m.motherSurname=sn;m.isFatherAlive='Yes';m.isMotherAlive='Yes';};
 if(r===2||r===4)parent(0,1); if(r===6||r===7)parent(2,3); if(r===8||r===9)parent(5,4);
 const spouse=({1:0,3:2,4:5})[r]; if(spouse!==undefined){m.husbandAadhaar=id(f,spouse);m.husbandName=label(spouse);m.husbandSurname=sn;}
 return m;
}
function generate(){
 const docs=new Map(),members=[],accounts=[],counts={male:0,female:0,blood:0,career:0,matrimonial:0,doctor:0,lawyer:0,legal:0,leadership:0,job:0,ambulance:0};
 function add(path,data){assert(!docs.has(path),path);docs.set(path,{...data,...marker});}
 for(let f=0;f<1000;f++)for(let r=0;r<10;r++){
  const m=make(f,r); const mid=m.memberId; const active=target==='emulator' && ((f<500&&r===2)||(f===0&&r===6));
  if(active){Object.assign(m,{uid:uid(mid),accountStatus:'active',activationStatus:'active',accountActivated:true,phoneOwnershipVerified:true});}
  members.push(m); counts[m.gender.toLowerCase()]++;
  add(`enterpriseCensusMembersV2/${mid}`,m);
  add(`enterpriseCensusMembersV4/${mid}`,{...buildFieldWiseMemberRecord(m,{sourceSubmissionId:m.sourceSubmissionId,photoPath:null,discoveryId:m.discoveryId}),accountStatus:m.accountStatus,activationStatus:m.activationStatus,accountActivated:m.accountActivated,phoneOwnershipVerified:m.phoneOwnershipVerified,...(active?{uid:m.uid}:{})});
  add(`enterpriseMemberIdClaimsV2/${mid}`,{memberId:mid,kind:'census',uid:m.uid||null,status:active?'active':'unclaimed',sourceSubmissionId:m.sourceSubmissionId});
  add(`enterpriseCensusSubmissionsV2/${m.sourceSubmissionId}`,{status:'approved',member:m,memberId:mid,discoveryId:m.discoveryId,source:'kmcSyntheticDevelopmentFixture',registrationSchemaVersion:4,fieldWiseMemberPath:`enterpriseCensusMembersV4/${mid}`,fieldWiseDependentCount:0,photoPath:null,photoStatus:'notProvided'});
  for(const t of ['blood','career','matrimonial']){const p=censusDiscovery(m,t);if(p){if(t==='blood')assert(bloodOptIn(m));if(t==='matrimonial')assert(matrimonialBaseEligible(m));counts[t]++;add(`enterpriseCensusDiscoveryV3/${p.id}`,p);}}
  if(active){
   const p={...buildActivatedProfile(m,m.uid,mid),professionalListingConsent:'Yes',professionalPhoneConsent:'No',bloodDonorPhoneConsent:'No',matrimonialPhoneConsent:'No',familyTreeSharingConsent:'Yes'};
   const claims={kmcMemberId:mid,kmcSharedPhoneActivated:true}; assert.equal(signInState({uid:m.uid,email:`${mid}@kutchmuslim.com`,memberId:mid,memberClaims:claims,profile:p}),'active');
   add(`users/${m.uid}`,p);accounts.push({uid:m.uid,email:`${mid}@kutchmuslim.com`,claims});
   if(r===2){
    const positions=[];for(const samaj of [leadership.AKHIL,m.samaj])for(const level of ['district','taluka','city'])positions.push({samaj,level,role:'Member',taluka:level==='district'?'':m.taluka,cityVillage:level==='city'?m.cityVillage:''});
    assert(leadership.parsePositions(positions,m.samaj)); counts.leadership++;
    add(`users/${m.uid}/specializedProfiles/samajikLeadershipV3`,{positions,revision:1});
    for(const pos of positions)add(`enterpriseOwnerLeadershipV3/${leadership.recordId(m.uid,pos)}`,{...pos,memberUid:m.uid,memberId:mid,active:true});
    for(const category of f<300?['doctor']:['lawyer','legal']){
     const record={category,ownerUid:m.uid,memberId:mid,approved:true,status:'active',publicListingConsent:true,publicPhoneConsent:false,professionalCredentialsVerified:false,name:`${m.name} ${m.surname}`,taluka:m.taluka,cityVillage:m.cityVillage,description:'SYNTHETIC TEST ONLY — not a real professional or service',specialization:'TEST fixture',organisation:'TEST organisation'};
     assert(publicListing(record,`kmc_dev10000_${category}_${mid}`,category,p));counts[category]++;add(`enterprisePublicListingsV2/kmc_dev10000_${category}_${mid}`,record);
    }
   }
  }
 }
 // Clearly labelled vacancies have no phone or actual employer; emergency providers are emulator-only.
 for(let i=0;i<500;i++){const m=members[i*20+2],category='job',record={category,approved:true,status:'active',publicListingConsent:true,publicPhoneConsent:false,title:`TEST Vacancy ${i+1}`,company:'TEST employer',location:m.cityVillage,taluka:m.taluka,cityVillage:m.cityVillage,type:'Full Time',salary:'₹20,000',description:'Synthetic development fixture — not a real vacancy'};assert(publicListing(record,`kmc_dev10000_job_${i}`,category));add(`enterprisePublicListingsV2/kmc_dev10000_job_${i}`,record);counts.job++;}
 if(target==='emulator')for(let i=0;i<100;i++){const m=members[i*100],category='ambulance',record={category,approved:true,status:'active',publicListingConsent:true,publicPhoneConsent:false,name:`TEST Ambulance ${i+1}`,serviceName:'TEST ONLY — no dispatch',taluka:m.taluka,cityVillage:m.cityVillage,ambulanceType:'TEST',description:'Synthetic development fixture — no service'};assert(publicListing(record,`kmc_dev10000_ambulance_${i}`,category));add(`enterprisePublicListingsV2/kmc_dev10000_ambulance_${i}`,record);counts.ambulance++;}
 const set=new Set(members.map(x=>x.memberId));assert.equal(set.size,10000);for(const m of members)for(const other of safeRelationIds(m))assert(set.has(other));
 assert.equal(counts.male,5000);assert.equal(counts.female,5000);assert.equal(counts.blood,4000);assert.equal(counts.career,3000);assert.equal(counts.matrimonial,2000);
 return {docs,members,accounts,counts};
}
// Cloud execution intentionally excludes synthetic Auth accounts and fake professional/leadership listings.
// All cloud writes require a user-controlled phone and explicit operator confirmation.
async function main(){
 assert(['plan','seed','verify','cleanup'].includes(mode));assert(['emulator','cloud'].includes(target));
 if(target==='cloud'&&mode!=='plan'){assert(process.env.KMC_PRIVATE_DEV_CONFIRM===PROJECT,'Private development project confirmation required');assert(/^[6-9]\d{9}$/.test(phone),'Controlled test phone required');assert(!process.env.FIRESTORE_EMULATOR_HOST&&!process.env.FIREBASE_AUTH_EMULATOR_HOST,'Emulator env set during cloud operation');}
 assert(/^[6-9]\d{9}$/.test(phone),'Invalid test phone');
 const {docs,accounts,counts}=generate();const report={mode,target,project:PROJECT,seed:TAG,counts,documents:docs.size,authFixtures:accounts.length,actualCloudWrites:0,actualEmulatorWrites:0,verifiedDocuments:0};
 if(mode==='plan'){console.log(JSON.stringify(report,null,2));return;}
 if(target==='emulator'){for(const key of ['FIRESTORE_EMULATOR_HOST','FIREBASE_AUTH_EMULATOR_HOST'])assert(/^(127\.0\.0\.1|localhost):\d+$/.test(process.env[key]||''),`${key} must point to loopback`);}
 const {initializeApp,deleteApp}=require('firebase-admin/app');
 const {getFirestore,FieldValue}=require('firebase-admin/firestore');
 const {getAuth}=require('firebase-admin/auth');
 const app=initializeApp({projectId:PROJECT});const db=getFirestore(app),auth=getAuth(app);
 const entries=[...docs]; const batches=(arr,n)=>Array.from({length:Math.ceil(arr.length/n)},(_,i)=>arr.slice(i*n,i*n+n));
 const projection=(path,data)=>path.startsWith('enterpriseCensusDiscoveryV3/')&&data?.source==='census'&&data?.sourceMemberId===docs.get(path)?.sourceMemberId&&data?.id===docs.get(path)?.id;
 const owns=(path,data)=>data?.kmcSeedRun===TAG&&data?.kmcSynthetic===true||projection(path,data);
 // Preflight every intended path, before writes; guard legacy Member ID collisions using indexed range query.
 if(mode==='seed'){
  const legacy=await db.collection('users').where('memberId','>=',String(BASE)).where('memberId','<=',String(BASE+9999)).get();
  for(const s of legacy.docs)assert(owns(s.ref.path,s.data())&&docs.has(s.ref.path),'Existing legacy identity in reserved ID range; abort');
 }
 if(mode==='seed'&&target==='cloud'){for(const chunk of batches(Array.from({length:10000},(_,i)=>({email:`${BASE+i}@kutchmuslim.com`})),100)){const found=await auth.getUsers(chunk);assert.equal(found.users.length,0,'Existing Auth identity in reserved ID range; abort');}}
 const existing=new Map();
 for(const chunk of batches(entries,200))for(const s of await db.getAll(...chunk.map(([p])=>db.doc(p))))if(s.exists){assert(owns(s.ref.path,s.data()),`Collision: ${s.ref.path}`);existing.set(s.ref.path,s);}
 for(const [path,s] of existing){if(path.startsWith('enterpriseCensusMembersV2/')||path.startsWith('enterpriseCensusMembersV4/'))assert.equal(s.data().mobile,phone,'Existing fixture belongs to a different controlled test phone');if(projection(path,s.data())&&s.data().kmcSeedRun!==TAG){const source=existing.get(`enterpriseCensusMembersV2/${s.data().sourceMemberId}`);assert(source?.data().kmcSeedRun===TAG,'Projection without matching synthetic source; manual review required');}}
 // Refuse to continue if any cloud fixture has been activated or modified into a real account.
 if(target==='cloud')for(const [path,s] of existing)if(path.startsWith('enterpriseCensusMembersV2/')||path.startsWith('enterpriseCensusMembersV4/')||path.startsWith('enterpriseMemberIdClaimsV2/'))assert(!s.data().uid&&s.data().activationStatus!=='active'&&s.data().status!=='active','Activated fixture found; manual review required');
 if(mode==='seed'){
  for(const a of accounts){let old;try{old=await auth.getUser(a.uid);}catch(e){if(e.code!=='auth/user-not-found')throw e;}if(old){assert.equal(old.email,a.email);assert.equal(old.customClaims?.kmcMemberId,a.claims.kmcMemberId);}else{await auth.createUser({uid:a.uid,email:a.email,password:phone});await auth.setCustomUserClaims(a.uid,a.claims);}}
  // Create per batch, never overwrite. If a trigger races us, stop and rerun after it settles.
  for(const chunk of batches(entries.filter(([p])=>!existing.has(p)),200)){
   const batch=db.batch();for(const [p,data] of chunk){const timestamps=p.startsWith('enterpriseCensusDiscoveryV3/')?{}:{createdAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()};batch.create(db.doc(p),{...data,...timestamps});}await batch.commit();report[target==='cloud'?'actualCloudWrites':'actualEmulatorWrites']+=chunk.length; if(target==='cloud')await new Promise(r=>setTimeout(r,100)); if((report.actualCloudWrites+report.actualEmulatorWrites)%2000===0)console.log('Committed fixture documents: '+(report.actualCloudWrites+report.actualEmulatorWrites));
  }
 }
 if(mode==='cleanup'){
  // Delete sources first so deployed discovery triggers cannot recreate projections from a live source.
  const ordered=[...existing].sort(([a],[b])=>Number(!a.startsWith('enterpriseCensusMembersV2/'))-Number(!b.startsWith('enterpriseCensusMembersV2/')));
  for(const chunk of batches(ordered,150)){const batch=db.batch();for(const [p,s] of chunk)batch.delete(db.doc(p),{lastUpdateTime:s.updateTime});await batch.commit();}report.deletedDocuments=existing.size;
  for(const a of accounts){try{const old=await auth.getUser(a.uid);assert.equal(old.email,a.email);assert.equal(old.customClaims?.kmcMemberId,a.claims.kmcMemberId);await auth.deleteUser(a.uid);}catch(e){if(e.code!=='auth/user-not-found')throw e;}}
 }else{
  for(const chunk of batches(entries,200))for(const s of await db.getAll(...chunk.map(([p])=>db.doc(p))))if(s.exists&&owns(s.ref.path,s.data()))report.verifiedDocuments++;
  assert.equal(report.verifiedDocuments,docs.size,'Missing seed documents');
  report.querySamples=[];for(const type of ['blood','career','matrimonial']){const start=Date.now();const page=await db.collection('enterpriseCensusDiscoveryV3').where('type','==',type).limit(25).get();report.querySamples.push({type,returned:page.size,adminQueryMs:Date.now()-start});}
 }
 console.log(JSON.stringify(report,null,2));await deleteApp(app);
}
main().catch(e=>{console.error('KMC_SEED_FAILED:',e.code||e.name, e.message);process.exitCode=1;});
