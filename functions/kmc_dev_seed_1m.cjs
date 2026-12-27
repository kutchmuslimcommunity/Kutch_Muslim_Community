'use strict';
// Development fixture generator. No production deployment or rule changes.
const crypto=require('node:crypto'),fs=require('node:fs'),assert=require('node:assert/strict');
const {CENSUS_FIELDS,buildFieldWiseMemberRecord}=require('./census_registration_field_storage');
const {censusDiscovery}=require('./census_directory_policy');
const {bloodOptIn}=require('./blood_directory_policy');
const {matrimonialBaseEligible}=require('./matrimonial_directory_overlay');
const {publicListing}=require('./public_listing_policy');
const {safeRelationIds}=require('./family_tree_policy');
const catalog=require('./main_profile_catalog_data.json');
const PROJECT='kutchmuslimcommunity-12f45', TAG='KMC_DEV_10000_V1', BASE=98000000;
const mode=process.argv[2]||'plan', target=process.argv[3]||'cloud';
const total=Number(process.argv[4]||1000000);
const tagFor=f=>f<1000?TAG:'KMC_DEV_1M_V2';
const phone=process.env.KMC_CONTROLLED_TEST_PHONE || (target==='emulator'||mode==='plan'?'6000000000':'');

const hash=s=>crypto.createHash('sha256').update(s).digest('hex');
const first=[['Yusuf','યુસુફ'],['Amina','આમિના'],['Imran','ઇમરાન'],['Fatima','ફાતિમા'],['Zainab','ઝૈનબ'],['Bilal','બિલાલ'],['Hamza','હમઝા'],['Maryam','મરિયમ'],['Omar','ઉમર'],['Sara','સારા']];
const surnames=[['Memon','મેમણ'],['Saiyad','સૈયદ'],['Khatri','ખત્રી'],['Mansuri','મન્સૂરી'],['Sangar','સંઘાર']];
const sexes=['Male','Female','Male','Female','Female','Male','Male','Female','Male','Female'];
const ages=[72,69,49,46,45,47,25,23,16,14];
const groups=['A+','A-','B+','B-','AB+','AB-','O+','O-'];
const id=(f,r)=>String(BASE+f*10+r);
const now=new Date(),year=2026;
const bi=(en,gu)=>({originalText:en,nameEn:en,nameGu:gu,sourceLanguage:'en',counterpartStatus:'confirmed'});
function make(f,r){
 const marker={kmcSynthetic:true,kmcSeedRun:tagFor(f)};
 const memberId=id(f,r), taluka=catalog.taluka[f%10],cityVillage=catalog.villages[taluka][Math.floor(f/10)%catalog.villages[taluka].length];
 const [sn,sg]=surnames[Math.floor(f/10)%surnames.length];
 const suffix=` ${String(f*10+r+1).padStart(5,'0')}`;
 const label=j=>`TEST ${first[j][0]} ${String(f*10+j+1).padStart(5,'0')}`;
 const gLabel=j=>`ટેસ્ટ ${first[j][1]} ${String(f*10+j+1).padStart(5,'0')}`;
 const m=Object.fromEntries(CENSUS_FIELDS.map(k=>[k,'']));
 Object.assign(m,{memberId,name:label(r),surname:sn,dob:`01/01/${year-ages[r]-(f%3)}`,mobile:phone,gender:sexes[r],bloodGroup:groups[(f+r)%8],maritalStatus:r<6?'Married':'Single',hasDisability:'No',contactForBloodDonation:[2,3,4,5].includes(r)?'Yes':'No',interestedInMarriage:[6,7].includes(r)?'Yes':'No',lookingForJob:[2,6,7].includes(r)?'Yes':'No',showPhotoInMatrimonial:'No',taluka,cityVillage,samaj:catalog.samaj[f%catalog.samaj.length],education:r>=8?'Secondary':'Graduate',islamicQualification:'',occupation:r>=8?'Student':['Retired','Homemaker','Technician','Teacher','Accountant','Driver','Job Seeker','Job Seeker'][r],monthlyIncome:r>=8?'':['₹6,000 - ₹10,000','₹11,000 - ₹20,000','₹21,000 - ₹30,000'][f%3],incomeDisclosureStatus:'reported',excludeFromLowIncomeMIS:false,directoryPermissionConfirmed:true,discoveryId:hash(`${tagFor(f)}:${memberId}`).slice(0,24),status:'approved',accountStatus:'censusOnly',accountActivated:false,phoneOwnershipVerified:false,verifiedIdentity:false,activationStatus:'unclaimed',registrationSchemaVersion:4,photoPath:null,photoUploaded:false,isAlive:true,bloodDonorPhoneConsent:'No',matrimonialPhoneConsent:'No',familyTreeSharingConsent:'Yes',bilingualFields:{name:bi(label(r),gLabel(r)),surname:bi(sn,sg)},catalogIds:{},pendingCatalogOptions:{},dependentsPendingMemberIds:[],dependentRelationsById:{},dependentGivenNamesById:{},dependentSurnamesById:{},dependentNamesById:{},dependentBilingualGivenNamesById:{},dependentBilingualSurnamesById:{},dependentBilingualNamesById:{},sourceSubmissionId:`${f<1000?"kmc_dev10000":"kmc_dev1m"}_${memberId}`,...marker});
 const parent=(a,b)=>{m.fatherAadhaar=id(f,a);m.motherAadhaar=id(f,b);m.fatherName=label(a);m.motherName=label(b);m.fatherSurname=sn;m.motherSurname=sn;m.isFatherAlive='Yes';m.isMotherAlive='Yes';};
 if(r===2||r===4)parent(0,1); if(r===6||r===7)parent(2,3); if(r===8||r===9)parent(5,4);
 const spouse=({1:0,3:2,4:5})[r]; if(spouse!==undefined){m.husbandAadhaar=id(f,spouse);m.husbandName=label(spouse);m.husbandSurname=sn;}
 return m;
}
// Each group is independently generated: memory is bounded by one chunk.
function generate(families){
 const docs=new Map(), counts={male:0,female:0,blood:0,career:0,matrimonial:0,job:0};
 function add(path,data,tag){assert(!docs.has(path),path);docs.set(path,{...data,kmcSynthetic:true,kmcSeedRun:tag});}
 for(const f of families){
  const tag=tagFor(f), ids=new Set(Array.from({length:10},(_,r)=>id(f,r)));
  for(let r=0;r<10;r++){
   const m=make(f,r),mid=m.memberId; counts[m.gender.toLowerCase()]++;
   for(const other of safeRelationIds(m))assert(ids.has(other)&&other!==mid);
   add(`enterpriseCensusMembersV2/${mid}`,m,tag);
   add(`enterpriseCensusMembersV4/${mid}`,buildFieldWiseMemberRecord(m,{sourceSubmissionId:m.sourceSubmissionId,photoPath:null,discoveryId:m.discoveryId}),tag);
   add(`enterpriseMemberIdClaimsV2/${mid}`,{memberId:mid,kind:'census',uid:null,status:'unclaimed',sourceSubmissionId:m.sourceSubmissionId},tag);
   add(`enterpriseCensusSubmissionsV2/${m.sourceSubmissionId}`,{status:'approved',member:m,memberId:mid,discoveryId:m.discoveryId,source:'kmcSyntheticDevelopmentFixture',registrationSchemaVersion:4,fieldWiseMemberPath:`enterpriseCensusMembersV4/${mid}`,fieldWiseDependentCount:0,photoPath:null,photoStatus:'notProvided'},tag);
   for(const t of ['blood','career','matrimonial']){const p=censusDiscovery(m,t);if(p){if(t==='blood')assert(bloodOptIn(m));if(t==='matrimonial')assert(matrimonialBaseEligible(m));counts[t]++;add(`enterpriseCensusDiscoveryV3/${p.id}`,p,tag);}}
  }
  if(f%2===0){const i=f/2,m=make(f,2),category='job',key=`${f<1000?'kmc_dev10000':'kmc_dev1m'}_job_${i}`,record={category,approved:true,status:'active',publicListingConsent:true,publicPhoneConsent:false,title:`TEST Vacancy ${i+1}`,company:'TEST employer',location:m.cityVillage,taluka:m.taluka,cityVillage:m.cityVillage,type:'Full Time',salary:'₹20,000',description:'Synthetic development fixture — not a real vacancy'};assert(publicListing(record,key,category));add(`enterprisePublicListingsV2/${key}`,record,tag);counts.job++;}
 }
 return {docs,counts};
}
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
let lastProgress=Date.now(), progressPhase='startup';
function progress(phase,detail=''){
 lastProgress=Date.now();progressPhase=phase;
 if(require.main===module&&mode!=='plan')console.log('PROGRESS '+JSON.stringify({phase,detail,at:new Date().toISOString()}));
}
const groupsOf=(a,n)=>Array.from({length:Math.ceil(a.length/n)},(_,i)=>a.slice(i*n,i*n+n));
const expected=n=>({male:n/2,female:n/2,blood:n*0.4,career:n*0.3,matrimonial:n*0.2,job:n*0.05});
const projectionPath=p=>p.startsWith('enterpriseCensusDiscoveryV3/');
const sourcePath=p=>p.startsWith('enterpriseCensusMembersV2/');
const sameMarker=(a,b)=>a?.kmcSynthetic===true&&a.kmcSeedRun===b.kmcSeedRun;
const inactive=a=>!a.uid&&!a.accountActivated&&a.activationStatus!=='active'&&a.accountStatus!=='active'&&a.status!=='active';
function checkSource(a,b){return sameMarker(a,b)&&inactive(a)&&a.memberId===b.memberId&&a.mobile===b.mobile&&a.discoveryId===b.discoveryId&&a.status==='approved'&&a.sourceSubmissionId===b.sourceSubmissionId;}
async function owned(db,path,a,b,docs){
 if(projectionPath(path)){
  if(!a||a.source!=='census'||a.id!==b.id||a.sourceMemberId!==b.sourceMemberId||a.uid!==b.uid||a.type!==b.type||a.name!==b.name||a.phone!==b.phone)return false;
  const key=`enterpriseCensusMembersV2/${b.sourceMemberId}`, want=docs.get(key), snap=await db.doc(key).get();
  return !!want&&snap.exists&&checkSource(snap.data(),want);
 }
 if(!sameMarker(a,b))return false;
 if(sourcePath(path)||path.startsWith('enterpriseCensusMembersV4/'))return checkSource(a,b);
 if(path.startsWith('enterpriseMemberIdClaimsV2/'))return inactive(a)&&a.memberId===b.memberId&&a.kind==='census'&&a.sourceSubmissionId===b.sourceSubmissionId&&a.status==='unclaimed';
 if(path.startsWith('enterpriseCensusSubmissionsV2/'))return a.memberId===b.memberId&&a.source==='kmcSyntheticDevelopmentFixture'&&a.status==='approved'&&a.discoveryId===b.discoveryId&&a.member?.mobile===b.member.mobile&&inactive(a.member);
 return a.category===b.category&&a.title===b.title;
}
async function readExisting(db,entries,docs,report){
 const existing=new Set();
 for(const part of groupsOf(entries,100)){
  const byPath=new Map(part);const snaps=await db.getAll(...part.map(([p])=>db.doc(p)));
  report.documentLookups+=snaps.length;lastProgress=Date.now();
  // Projection checks reread the source; bounded parallelism within 100 records.
  const verdicts=await Promise.all(snaps.map(async s=>!s.exists||await owned(db,s.ref.path,s.data(),byPath.get(s.ref.path),docs)));
  for(let i=0;i<snaps.length;i++){const s=snaps[i];assert(verdicts[i],`Unowned, activated or altered fixture at ${s.ref.path}; stop for manual review`);if(s.exists)existing.add(s.ref.path);}
 }
 return existing;
}
// Atomic create-only WriteBatch commits; reconcile conflicts and ambiguous outcomes.
async function createPhase(db,entries,docs,report,rate,FieldValue){
 if(!entries.length)return;
 assert(Number.isInteger(rate)&&rate>0);
 const size=Math.min(100,rate);
 for(const part of groupsOf(entries,size)){
  let pending=part,attempt=0;
  while(pending.length){
   attempt++;
   const begin=Date.now(), batch=db.batch();
   for(const [p,b] of pending){
    const timestamps=projectionPath(p)?{}:{createdAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()};
    batch.create(db.doc(p),{...b,...timestamps});
   }
   try{
    const result=await batch.commit();
    assert.equal(result.length,pending.length,'Incomplete commit receipt');
    report.created+=pending.length;
    progress(progressPhase,`committed ${pending.length}; created=${report.created}; reconciled=${report.raceReconciled}`);
    await sleep(Math.max(0,Math.ceil(pending.length*1000/rate)-(Date.now()-begin)));
    break;
   }catch(e){
    const code=e.code;
    if(![4,6,8,10,13,14,'already-exists','aborted','deadline-exceeded','unavailable','internal','resource-exhausted'].includes(code))throw e;
    // Commit is atomic. A conflict or ambiguous transport failure requires rereading
    // every attempted path; only matching owned fixtures can be accepted.
    const existing=await readExisting(db,pending,docs,report);
    report.raceReconciled+=existing.size;
    pending=pending.filter(([p])=>!existing.has(p));
    progress(progressPhase,`commit retry code=${code}; attempt=${attempt}; remaining=${pending.length}; reconciled=${report.raceReconciled}`);
    if(!pending.length)break;
    if(attempt>=5)throw Error(`WriteBatch retry limit reached (${code}); ${pending.length} remaining; resume after review`);
    await sleep(Math.max(1000,Math.min(16000,1000*2**(attempt-1))));
   }
  }
 }
}
function familyOrder(){
 // Preserve old 10k; spread subsequent writes across the new ID range.
 // The step 7919 is coprime with 99000; filtering allows smaller stage targets.
 const all=Array.from({length:1000},(_,i)=>i);
 for(let i=0;i<99000;i++)all.push(1000+(i*7919)%99000);
 assert.equal(new Set(all).size,100000);
 return [...all.filter(f=>f<1000),...all.filter(f=>f>=1000&&f<Math.min(10000,total/10)),...all.filter(f=>f>=10000&&f<total/10)];
}
async function main(){
 assert(['plan','seed','verify'].includes(mode));assert(['cloud','emulator'].includes(target));assert([10000,100000,1000000].includes(total));assert(/^[6-9]\d{9}$/.test(phone));
 progress('fixture-validation');const order=familyOrder(), chunks=groupsOf(order,100);
 // Generate and validate every stage's representative chunk, including legacy, new and final ID.
 const sampleSets=[Array.from({length:100},(_,i)=>i),Array.from({length:100},(_,i)=>Math.max(0,total/10-100)+i)];
 for(const f of sampleSets){const sample=generate(f);assert.deepEqual(sample.counts,expected(1000));assert.equal(sample.docs.size,4950);}
 if(mode==='plan'){console.log(JSON.stringify({mode,target,total,counts:expected(total),intendedDocuments:total*4.95,chunks:chunks.length,range:[String(BASE),String(BASE+total-1)],samplePolicyChecks:'PASS',authAccounts:0,photos:0,cloudWrites:0},null,2));return;}
 if(target==='cloud'){assert(process.env.KMC_PRIVATE_DEV_CONFIRM===PROJECT);assert(!process.env.FIRESTORE_EMULATOR_HOST&&!process.env.FIREBASE_AUTH_EMULATOR_HOST);}
 else for(const k of ['FIRESTORE_EMULATOR_HOST','FIREBASE_AUTH_EMULATOR_HOST'])assert(/^(127\.0\.0\.1|localhost):\d+$/.test(process.env[k]||''));
 const {initializeApp,deleteApp}=require('firebase-admin/app'),{getFirestore,FieldValue}=require('firebase-admin/firestore'),{getAuth}=require('firebase-admin/auth');
 progress('sdk-initialization');const app=initializeApp({projectId:PROJECT}),db=getFirestore(app),auth=getAuth(app);
 const checkpoint=process.env.KMC_SEED_CHECKPOINT;assert(checkpoint,'Checkpoint path required');
 // Stage-specific checkpoint uses chunk content IDs, not chunk number, so changing stage is safe.
 const header=JSON.stringify({version:2,project:PROJECT,target,phoneDigest:hash(`KMC-dev-checkpoint:${phone}`)});
 const completed=new Set();
 if(fs.existsSync(checkpoint)){
  const lines=fs.readFileSync(checkpoint,'utf8').trim().split(/\r?\n/);assert.equal(lines.shift(),header,'Checkpoint belongs to different project, target, version or controlled phone');
  for(const l of lines)if(l){assert(/^[a-f0-9]{64}$/.test(l),'Damaged checkpoint; archive and reverify');completed.add(l);}
 }else if(mode==='seed')fs.writeFileSync(checkpoint,header+'\n',{flag:'wx'});
 const report={mode,target,total,created:0,raceReconciled:0,documentLookups:0,verifiedThisRun:0,checkpointDocuments:0,checkpointMembers:0,completedChunks:0};
 try{
  progress('live-firestore-preflight');const legacy=await db.collection('users').where('memberId','>=',String(BASE)).where('memberId','<=',String(BASE+total-1)).limit(1).get();assert(legacy.empty,'Existing users in reserved range; manual review required');
  // Check the initial actual connection before any writes.
  progress('live-firestore-preflight-complete');
  for(const [index,families] of chunks.entries()){
   progress('chunk-start',`${index+1}/${chunks.length}`);
   const key=hash(families.join(','));
   if(mode==='seed'&&completed.has(key)){report.checkpointDocuments+=families.length*49+families.filter(f=>f%2===0).length;report.checkpointMembers+=families.length*10;report.completedChunks++;continue;}
   const {docs}=generate(families), entries=[...docs];
   // Verify all reserved auth emails before writes, not just the Firestore claim.
   progress('auth-collision-check',`${index+1}`);
   if(mode==='seed')for(const part of groupsOf(families.flatMap(f=>Array.from({length:10},(_,r)=>({email:`${id(f,r)}@kutchmuslim.com`}))),100)){const found=await auth.getUsers(part);assert.equal(found.users.length,0,'Existing Auth identity in fixture range; manual review required');}
   progress('document-collision-check',`${index+1}`);
   const existing=await readExisting(db,entries,docs,report);
   if(mode==='seed'){
    const pending=entries.filter(([p])=>!existing.has(p));
    // Canonical V2 source last among identity documents. Triggers may create projections.
    progress('identity-document-creation',`${index+1}`);
    await createPhase(db,pending.filter(([p])=>!sourcePath(p)&&!projectionPath(p)),docs,report,100,FieldValue);
    // Deliberately limited source throughput because stats transactions fan out.
    progress('census-source-creation',`${index+1}`);
    await createPhase(db,pending.filter(([p])=>sourcePath(p)),docs,report,10,FieldValue);
    progress('directory-projection-creation',`${index+1}`);
    await createPhase(db,pending.filter(([p])=>projectionPath(p)),docs,report,100,FieldValue);
   }
   progress('chunk-verification',`${index+1}`);
   const verified=await readExisting(db,entries,docs,report);assert.equal(verified.size,docs.size,'Missing fixture documents; rerun after review');report.verifiedThisRun+=verified.size;
   if(mode==='seed')fs.appendFileSync(checkpoint,key+'\n');
   report.completedChunks++;
   console.log(JSON.stringify({chunk:index+1,of:chunks.length,...report}));
  }
  progress('query-samples');report.querySamples=[];for(const type of ['blood','career','matrimonial']){const start=Date.now();const page=await db.collection('enterpriseCensusDiscoveryV3').where('type','==',type).limit(25).get();report.querySamples.push({type,returned:page.size,adminQueryMs:Date.now()-start});}
  return report;
 }catch(e){console.log('PARTIAL '+JSON.stringify(report));throw e;}finally{await deleteApp(app);}
}
if(require.main===module){
 console.log('START '+JSON.stringify({mode,target,total,node:process.version,at:new Date().toISOString()}));
 const heartbeat=setInterval(()=>{
  const idleMs=Date.now()-lastProgress;
  console.log('HEARTBEAT '+JSON.stringify({phase:progressPhase,idleMs,at:new Date().toISOString()}));
  if(idleMs>300000){
   console.error('KMC_SEED_FAILED: NO_PROGRESS_TIMEOUT '+progressPhase+'; some in-flight writes may have committed. Resume using existing checkpoint.');
   process.exit(1);
  }
 },15000);
 main().then(report=>{
  if(mode!=='plan'){
   assert(report,'Missing result');
   const receipt=process.env.KMC_SEED_RECEIPT;
   assert(receipt,'Missing stage receipt path');
   fs.writeFileSync(receipt,JSON.stringify(report,null,2)+'\n',{flag:'wx'});
   console.log('FINAL '+JSON.stringify(report));
  }
 }).catch(e=>{console.error('KMC_SEED_FAILED:',e.code||e.name,e.message);process.exitCode=1;})
 .finally(()=>clearInterval(heartbeat));
}
module.exports={generate,owned,checkSource,createPhase,familyOrder};
