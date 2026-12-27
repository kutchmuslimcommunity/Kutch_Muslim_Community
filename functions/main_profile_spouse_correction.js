"use strict";
const {isDeepStrictEqual: equal} = require('node:util');
const {isUsableMemberAccount} = require('./member_lifecycle_policy');
const {fromRegistered} = require('./registration_family_lookup_policy');
const {oldIds} = require('./main_profile_dependent_policy');
const {validateBilingualPatch} = require('./profile_save_policy');
const {ageAt} = require('./community_statistics_policy');
const id = x => typeof x === 'string' && /^[0-9]{8}$/.test(x);
const str = x => typeof x === 'string' ? x.trim() : '';
const maps = ['dependentNamesById','dependentRelationsById','dependentGivenNamesById','dependentSurnamesById','dependentBilingualNamesById','dependentBilingualGivenNamesById','dependentBilingualSurnamesById'];
const props = {original:'originalText',english:'nameEn',gujarati:'nameGu',sourceLanguage:'sourceLanguage',translationStatus:'counterpartStatus'};
const flat = (key,b) => Object.fromEntries(Object.entries(props).map(([s,p])=>[`${key}_${s}`,b?.[p]||'']));
const roleFor = p => p.gender==='Male' && p.maritalStatus==='Married' ? 'Wife' : p.gender==='Female' && p.maritalStatus==='Married' ? 'Husband' : null;
function validRequest(data) {
 const c=data?.main?.spouseCorrection;
 return c && typeof c === 'object' && !Array.isArray(c) && typeof data.main === 'object' && !Array.isArray(data.main) && typeof data.bilingualFields === 'object' && !Array.isArray(data.bilingualFields) && Object.keys(data).every(k=>['main','revision','specialized','bilingualFields'].includes(k)) && Object.keys(data.main).length===1 && Array.isArray(data.specialized) && !data.specialized.length && data.bilingualFields && !Object.keys(data.bilingualFields).length && Number.isSafeInteger(data.revision) && data.revision>=0 && Object.keys(c).sort().join(',')==='memberId,previewGiven,previewSurname' && id(c.memberId) && typeof c.previewGiven==='string' && c.previewGiven.length<=100 && typeof c.previewSurname==='string' && c.previewSurname.length<=100;
}
function context(profile,v2,v4) {
 const role=roleFor(profile); if(!role || ![v2,v4].every(p=>roleFor(p)===role)) return null;
 const prefix=role.toLowerCase(), key=prefix+'Aadhaar';
 for(const k of ['gender','maritalStatus','fatherAadhaar','motherAadhaar','surname',key,prefix+'Name',prefix+'Surname']) if(str(profile[k])!==str(v2[k]) || str(profile[k])!==str(v4[k])) return null;
 const before=oldIds(profile,v2,v4); if(!before) return null;
 const roleIds=before.filter(i=>v2.dependentRelationsById?.[i]===role);
 if(roleIds.length>1) return null;
 const old=str(profile[key]); if((old && !id(old)) || (roleIds.length && old && roleIds[0]!==old) || (before.includes(old) && roleIds[0]!==old)) return null;
 return {role,prefix,key,old:old||roleIds[0]||'',depId:roleIds[0]||'',before};
}
function plan({profile,v2,v4,target2,target4,targetClaim,targetUsers=[],oldTargets=[],oldDoc,newDoc,correction,now=new Date()}) {
 const c=context(profile,v2,v4); if(!c || !id(correction.memberId)) return null;
 const next=correction.memberId, {role,prefix,key,old,depId,before}=c, owner=profile.memberId;
 if(next===owner || [profile.fatherAadhaar,profile.motherAadhaar].includes(next) || before.includes(next)&&next!==depId) return null;
 const reverse=role==='Wife'?'husbandAadhaar':'wifeAadhaar', expected=role==='Wife'?'Female':'Male';
 if(![target2,target4].every(p=>p && p.memberId===next && p.status==='approved' && p.gender===expected && isUsableMemberAccount(p) && (ageAt(p.dob,now)??0)>=18 && (!str(p[reverse])||p[reverse]===owner))) return null;
 if(!['name','surname','dob','gender',reverse].every(k=>str(target2[k])===str(target4[k]))) return null;
 if(!targetClaim || targetClaim.memberId!==next || targetClaim.kind!=='census' || !['active','unclaimed'].includes(targetClaim.status)) return null;
 if(targetClaim.status==='active' && (!targetClaim.uid || target2.uid!==targetClaim.uid || target4.uid!==targetClaim.uid || targetUsers.length!==1 || targetUsers[0].uid!==targetClaim.uid)) return null;
 if(targetClaim.status==='unclaimed' && (targetClaim.uid || target2.uid || target4.uid || targetUsers.length)) return null;
 if(targetUsers.length>1 || targetUsers.some(p=>p.memberId!==next || p.gender!==expected || !isUsableMemberAccount(p) || (str(p[reverse])&&p[reverse]!==owner))) return null;
 // Never detach a reciprocal link by an ordinary self-service correction.
 if(old && old!==next && oldTargets.some(p=>p && p[reverse]===owner)) return null;
 const person=fromRegistered(next,target2,target4); if(!person || person.givenName!==correction.previewGiven || person.surname!==correction.previewSurname) return null;
 const names={[prefix+'Name']:person.givenName,[prefix+'Surname']:person.surname};
 const bilingual=validateBilingualPatch({[prefix+'Name']:person.nameDraft,[prefix+'Surname']:person.surnameDraft},names,{[prefix+'Name']:100,[prefix+'Surname']:100});
 if(!bilingual) return null;
 const registry={[key]:next,...names}, fieldwise={...registry}, user={...registry};
 for(const [k,b] of Object.entries(bilingual)) {
   const a=profile.bilingualFields?.[k]||{}, b0=v2.bilingualFields?.[k]||{};
   if(Object.entries(props).some(([s,p])=>(a[p]||'')!==(b0[p]||'') || (a[p]||'')!==(v4[`${k}_${s}`]||''))) return null;
   registry[`bilingualFields.${k}`]=user[`bilingualFields.${k}`]=b; Object.assign(fieldwise,flat(k,b));
 }
 let dependent=null;
 if(depId) {
   if(!oldDoc || oldDoc.position!==before.indexOf(depId) || oldDoc.memberId!==depId || oldDoc.parentMemberId!==owner || oldDoc.registrationSchemaVersion!==4 || oldDoc.relationship!==role || oldDoc.verifiedIdentity===true || (profile.dependentsVerifiedMemberIds||[]).includes(depId) || (v2.dependentsVerifiedMemberIds||[]).includes(depId) || (next!==depId&&newDoc)) return null;
   if(str(oldDoc.fullName)!==str(v2.dependentNamesById?.[depId]) || str(oldDoc.givenName)!==str(v2.dependentGivenNamesById?.[depId]) || str(oldDoc.surname)!==str(v2.dependentSurnamesById?.[depId])) return null;
   for(const [k,m] of [['fullName',maps[4]],['givenName',maps[5]],['surname',maps[6]]]) if(Object.entries(flat(k,v2[m]?.[depId])).some(([f,v])=>str(oldDoc[f])!==str(v))) return null;
   const given=person.givenName, surname=role==='Wife'?str(profile.surname):person.surname;
   const full=given.toLowerCase().endsWith(' '+surname.toLowerCase())||given.toLowerCase()===surname.toLowerCase()||!surname?given:`${given} ${surname}`;
   if(full.length>100 || given.length>100 || surname.length>100) return null;
   const {detectLanguage}=require('./bilingual_translation_policy');
   const draft=t=>{const l=detectLanguage(t);return {originalText:t,nameEn:l==='en'?t:'',nameGu:l==='gu'?t:'',sourceLanguage:l,counterpartStatus:'pending'};};
   const g=person.nameDraft,s=surname===person.surname?person.surnameDraft:draft(surname), f=draft(full);
   const values=[full,role,given,surname,f,g,s];
   for(let i=0;i<maps.length;i++){const m=maps[i], copy={...(v2[m]||{})};delete copy[depId];copy[next]=values[i];registry[m]=user[m]=copy;}
   const nextIds=before.map(x=>x===depId?next:x);registry.dependentsPendingMemberIds=user.dependentsPendingMemberIds=nextIds;
   fieldwise.dependentMemberIds=nextIds;fieldwise.dependentCount=nextIds.length;
   if(Array.isArray(profile.dependentDetails)&&profile.dependentDetails.length) user.dependentDetails=profile.dependentDetails.map(r=>r.memberId===depId?{memberId:next,name:full,givenName:given,surname,relation:role,registered:false,linkStatus:'pendingVerification'}:r);
   dependent={old:depId,next,data:{parentMemberId:owner,registrationSchemaVersion:4,relationship:role,position:oldDoc.position,memberId:next,givenName:given,surname,fullName:full,verifiedIdentity:false,...flat('givenName',g),...flat('surname',s),...flat('fullName',f)}};
 }
 return {registry,fieldwise,user,dependent};
}
module.exports={validRequest,context,plan};
