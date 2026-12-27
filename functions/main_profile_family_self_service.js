"use strict";
// Self-service edits are assertions by the owner, not changes to the referenced
// person's identity, lifecycle, claim, or reciprocal records.
const {validateBilingualPatch} = require('./profile_save_policy');
const {detectLanguage} = require('./bilingual_translation_policy');
const {isLivingPerson} = require('./member_lifecycle_policy');
const {ageAt} = require('./community_statistics_policy');
const {oldIds} = require('./main_profile_dependent_policy');
const {isDeepStrictEqual: equal} = require('node:util');
const ROLES={Father:'father',Mother:'mother',Wife:'wife',Husband:'husband'};
const GENDER={Father:'Male',Mother:'Female',Wife:'Female',Husband:'Male'};
const MAPS=['dependentNamesById','dependentRelationsById','dependentGivenNamesById','dependentSurnamesById','dependentBilingualNamesById','dependentBilingualGivenNamesById','dependentBilingualSurnamesById'];
const SUFFIX={original:'originalText',english:'nameEn',gujarati:'nameGu',sourceLanguage:'sourceLanguage',translationStatus:'counterpartStatus'};
const validId=v=>typeof v==='string'&&/^[0-9]{8}$/.test(v);
const text=v=>typeof v==='string'?v.trim():'';
const obj=v=>v&&typeof v==='object'&&!Array.isArray(v);
const keys=(v,a)=>obj(v)&&Object.keys(v).sort().join(',')===a.slice().sort().join(',');
const name=v=>typeof v==='string'&&v===v.trim()&&v.length<=100&&!/[\x00-\x1f\x7f]/.test(v);
const flat=(k,b)=>Object.fromEntries(Object.entries(SUFFIX).map(([s,p])=>[`${k}_${s}`,b[p]]));
function join(g,s){return !s||g.toLowerCase()===s.toLowerCase()||g.toLowerCase().endsWith(' '+s.toLowerCase())?g:`${g} ${s}`;}
function draft(raw){const l=detectLanguage(raw);return {originalText:raw,nameEn:l==='en'?raw:'',nameGu:l==='gu'?raw:'',sourceLanguage:l,counterpartStatus:'pending'};}
function fullDraft(g,s){const result=draft(join(g.originalText,s.originalText)); if(!['en','gu'].includes(result.sourceLanguage))return result;
 const alt=result.sourceLanguage==='en'?'nameGu':'nameEn';if(g[alt]&&(!s.originalText||s[alt])){const combined=join(g[alt],s[alt]||'');if(combined.length<=100&&detectLanguage(combined)===(alt==='nameGu'?'gu':'en')){result[alt]=combined;result.counterpartStatus=g.counterpartStatus==='manual'||s.counterpartStatus==='manual'?'manual':'suggested';}}return result;}
function validRequest(data){
 if(!keys(data,['main','bilingualFields','revision','specialized'])||!keys(data.main,['familyReferenceEdit'])||!keys(data.bilingualFields,[])||!Array.isArray(data.specialized)||data.specialized.length||!(data.revision===null||Number.isSafeInteger(data.revision)&&data.revision>=0))return false;
 const e=data.main.familyReferenceEdit;
 if(!keys(e,['role','memberId','givenName','surname','alive','fatherMobile','bilingualFields'])||!Object.hasOwn(ROLES,e.role)||!(e.memberId===''||validId(e.memberId))||!name(e.givenName)||!e.givenName||!name(e.surname))return false;
 const parent=['Father','Mother'].includes(e.role);
 if(parent?!['Yes','No'].includes(e.alive):e.alive!=='')return false;
 if(typeof e.fatherMobile!=='string'||(e.role==='Father'? !/^(?:[6-9][0-9]{9})?$/.test(e.fatherMobile):e.fatherMobile!==''))return false;
 return keys(e.bilingualFields,['givenName','surname'])&&!!validateBilingualPatch(e.bilingualFields,{givenName:e.givenName,surname:e.surname},{givenName:100,surname:100});
}
function roleAllowed(p,r){return r==='Father'||r==='Mother'||r==='Wife'&&p.gender==='Male'&&p.maritalStatus==='Married'||r==='Husband'&&p.gender==='Female'&&['Married','Widowed'].includes(p.maritalStatus);}
function context(profile,v2,v4,e){
 if(![profile,v2,v4].every(p=>roleAllowed(p,e.role)))return null;
 const prefix=ROLES[e.role], key=prefix+'Aadhaar', role=e.role;
 // The edit is explicit; existing differing values for this one role may be corrected.
 // Never guess by name, nor allow the new ID to duplicate a different relationship.
 const old=[...new Set([profile,v2,v4].map(p=>text(p[key])).filter(validId))];
 if(e.memberId&&(e.memberId===profile.memberId||[profile,v2,v4].some(p=>Object.values(ROLES).some(r=>r!==prefix&&p[r+'Aadhaar']===e.memberId))))return null;
 const related=[...new Set([profile,v2].flatMap(p=>[...Object.entries(p.dependentRelationsById||{}).filter(([,r])=>r===role).map(([i])=>i),...(Array.isArray(p.dependentDetails)?p.dependentDetails.filter(r=>r?.relation===role).map(r=>r.memberId):[])]))];
 if(related.length>1||related.some(i=>!validId(i)))return null;
 const depId=related[0]||'';
 if(depId&&old.length&&!old.includes(depId))return null;
 // If the same role only exists in dependent records, the exact role + ID is sufficient.
 const all=[profile.dependentsPendingMemberIds,v2.dependentsPendingMemberIds,v4.dependentMemberIds].flatMap(a=>Array.isArray(a)?a:[]);
 if(e.memberId&&all.includes(e.memberId)&&e.memberId!==depId)return null;
 return {prefix,key,role,depId};
}
function targetAllowed(profile,e,records,claim){
 if(!e.memberId)return !records.length&&!claim;
 if(records.length===0)return !claim; // an unregistered self-reported reference, never a claim
 if(records.some(p=>!p||p.memberId!==e.memberId||p.gender!==GENDER[e.role]||p.deleted===true||p.isDeleted===true||p.status==='rejected'))return false;
 if(claim&&(claim.memberId!==e.memberId||claim.kind!=='census'||!['active','unclaimed'].includes(claim.status)))return false;
 const uids=[...new Set(records.map(p=>text(p.uid)).filter(Boolean))];
 if(uids.length>1||(claim?.status==='active'&&(!claim.uid||uids.some(u=>u!==claim.uid)))||(claim?.status==='unclaimed'&&(claim.uid||uids.length)))return false;
 const ages=records.map(p=>ageAt(p.dob)).filter(a=>a!==null);
 if(['Wife','Husband'].includes(e.role)&&ages.some(a=>a<18))return false;
 // Living status here is the owner's historical assertion; it does not modify the target.
 if(['Wife','Husband'].includes(e.role)&&profile.maritalStatus==='Married'&&records.some(p=>!isLivingPerson(p)))return false;
 if(['Father','Mother'].includes(e.role)&&e.alive==='Yes'&&records.some(p=>!isLivingPerson(p)))return false;
 // Do not create a known contradictory new spouse link to a different member.
 const reverse=e.role==='Wife'?'husbandAadhaar':e.role==='Husband'?'wifeAadhaar':null;
 if(reverse&&records.some(p=>text(p[reverse])&&p[reverse]!==profile.memberId))return false;
 // Prevent immediate parent/child cycles, not based on names.
 if(['Father','Mother'].includes(e.role)&&records.some(p=>p.fatherAadhaar===profile.memberId||p.motherAadhaar===profile.memberId))return false;
 return true;
}
/**
 * Recover precisely one missing V2 dependent reference during an explicit
 * family edit. This is an in-memory validation view, not a Firestore write.
 * Users and V4 must agree on the old reference and ordered list; V2 must
 * already have the requested new spouse ID and omit only the old dependent.
 * All other rows/maps must still pass the existing strict consistency policy.
 */
function recoverPartialSpouseEdit({profile,v2,v4,e,c,records}){
 if(!['Wife','Husband'].includes(e.role)||!c.depId||!e.memberId||
    e.memberId===c.depId||!records.some(r=>r.memberId===e.memberId))return null;
 const old=c.depId, next=e.memberId;
 if(profile[c.key]!==old||v4[c.key]!==old||v2[c.key]!==next)return null;
 const a=profile.dependentsPendingMemberIds,b=v2.dependentsPendingMemberIds,d=v4.dependentMemberIds;
 if(!Array.isArray(a)||!Array.isArray(b)||!Array.isArray(d)||
    !equal(a,d)||!a.includes(old)||a.includes(next)||
    !equal(b,a.filter(i=>i!==old)))return null;
 if(profile.dependentRelationsById?.[old]!==e.role)return null;
 const view={...v2,dependentsPendingMemberIds:[...a]};
 for(const key of MAPS){
   const source=profile[key]||{}, mirror=v2[key]||{};
   if(!obj(source)||!obj(mirror)||Object.hasOwn(mirror,next))return null;
   // Restore only the missing old key for validation; never overwrite a
   // present value or reconcile any unrelated dependent.
   view[key]={...mirror};
   if(!Object.hasOwn(mirror,old)&&Object.hasOwn(source,old))view[key][old]=source[old];
 }
 return oldIds(profile,view,v4)?view:null;
}

function dependentPatch({profile,v2,v4,e,c,oldDoc,newDoc,records}){
 if(!c.depId)return {registry:{},fieldwise:{},user:{},dependent:null};
 // Use a narrow, validated compatibility view only for the known partial
 // spouse correction. No blanket relaxation of oldIds().
 const consistent=oldIds(profile,v2,v4);
 const validationV2=consistent?v2:recoverPartialSpouseEdit({profile,v2,v4,e,c,records});
 if(!validationV2)return null;
 const before=oldIds(profile,validationV2,v4), old=c.depId, next=e.memberId;
 if(!before||!before.includes(old)||!oldDoc||oldDoc.memberId!==old||oldDoc.parentMemberId!==profile.memberId||oldDoc.relationship!==e.role||oldDoc.registrationSchemaVersion!==4||oldDoc.position!==before.indexOf(old)||text(oldDoc.fullName)!==text(validationV2.dependentNamesById?.[old])||next&&next!==old&&newDoc)return null;
 // An explicit removal/ID correction revokes the owner's previous link verification only.
 // Marking a parent deceased removes that owner's active dependent reference.
 const remove=!next||e.alive==='No';
 const given=e.bilingualFields.givenName;
 const last=e.role==='Wife'?(profile.surname===e.surname?e.bilingualFields.surname:draft(text(profile.surname))):e.bilingualFields.surname;
 const full=fullDraft(given,last); if(!remove&&full.originalText.length>100)return null;
 const values=[full.originalText,e.role,given.originalText,last.originalText,full,given,last];
 const registry={}; for(let i=0;i<MAPS.length;i++){const m=MAPS[i], copy={...(v2[m]||{})};delete copy[old];if(!remove)copy[next]=values[i];registry[m]=copy;}
 const nextIds=before.flatMap(i=>i===old?(remove?[]:[next]):[i]);
 registry.dependentsPendingMemberIds=nextIds;
 const verified=p=>(Array.isArray(p.dependentsVerifiedMemberIds)?p.dependentsVerifiedMemberIds:[]).filter(i=>i!==old&&i!==next&&nextIds.includes(i));
 const user={...registry,dependentsVerifiedMemberIds:verified(profile)};
 if(Object.hasOwn(v2,'dependentsVerifiedMemberIds'))registry.dependentsVerifiedMemberIds=verified(v2);
 if(Array.isArray(profile.dependentDetails)&&profile.dependentDetails.length)user.dependentDetails=profile.dependentDetails.flatMap(r=>r.memberId===old?(remove?[]:[{memberId:next,name:full.originalText,givenName:given.originalText,surname:last.originalText,relation:e.role,registered:false,linkStatus:'pendingVerification'}]):[r]);
 const fieldwise={dependentMemberIds:nextIds,dependentCount:nextIds.length};
 if(Object.hasOwn(v4,'dependentsVerifiedMemberIds'))fieldwise.dependentsVerifiedMemberIds=verified(v4);
 // Positions following a removal must be updated by the transaction after reading their documents.
 const positions=remove?nextIds.slice(before.indexOf(old)).map(i=>({id:i,position:nextIds.indexOf(i)})):[];
 const dependent={old,next,remove,positions,data:remove?null:{parentMemberId:profile.memberId,registrationSchemaVersion:4,relationship:e.role,position:oldDoc.position,memberId:next,givenName:given.originalText,surname:last.originalText,fullName:full.originalText,verifiedIdentity:false,...flat('givenName',given),...flat('surname',last),...flat('fullName',full)}};
 return {registry,fieldwise,user,dependent};
}
function plan({profile,v2,v4,e,records=[],claim,oldDoc,newDoc}){
 const c=context(profile,v2,v4,e);if(!c||!targetAllowed(profile,e,records,claim))return null;
 const b=validateBilingualPatch(e.bilingualFields,{givenName:e.givenName,surname:e.surname},{givenName:100,surname:100});if(!b)return null;
 const {prefix,key,role}=c, parent=['Father','Mother'].includes(role);
 const combined=fullDraft(b.givenName,b.surname);if(combined.originalText.length>100)return null;
 const names=role==='Mother'?{motherName:combined.originalText,motherGivenName:e.givenName,motherSurname:e.surname}:{[prefix+'Name']:e.givenName,[prefix+'Surname']:e.surname};
 const translations=role==='Mother'?{motherName:combined,motherGivenName:b.givenName,motherSurname:b.surname}:{[prefix+'Name']:b.givenName,[prefix+'Surname']:b.surname};
 const registry={[key]:e.memberId,...names}, fieldwise={...registry};if(parent){registry['is'+role+'Alive']=fieldwise['is'+role+'Alive']=e.alive;}
 if(role==='Father'){registry.fatherMobile=fieldwise.fatherMobile=e.alive==='No'?'':e.fatherMobile;}
 for(const [k,v] of Object.entries(translations)){registry['bilingualFields.'+k]=v;Object.assign(fieldwise,flat(k,v));}
 const dep=dependentPatch({profile,v2,v4,e:{...e,bilingualFields:b},c,oldDoc,newDoc,records});if(!dep)return null;
 return {key,registry:{...registry,...dep.registry},fieldwise:{...fieldwise,...dep.fieldwise},user:{...registry,...dep.user},dependent:dep.dependent};
}
module.exports={validRequest,context,plan};
