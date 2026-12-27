"use strict";
const {oldIds} = require('./main_profile_dependent_policy');
const {fromRegistered} = require('./registration_family_lookup_policy');
const {validateBilingualPatch} = require('./profile_save_policy');
const {ageAt} = require('./community_statistics_policy');
const {isUsableMemberAccount} = require('./member_lifecycle_policy');
const {detectLanguage} = require('./bilingual_translation_policy');
const validId = v => typeof v === 'string' && /^[0-9]{8}$/.test(v);
const text = v => typeof v === 'string' ? v.trim() : '';
const fields = {original:'originalText',english:'nameEn',gujarati:'nameGu',sourceLanguage:'sourceLanguage',translationStatus:'counterpartStatus'};
function validRequest(data) {
 const c=data?.main?.parentCorrection;
 return !!(c && typeof c==='object' && !Array.isArray(c) && Object.keys(data).sort().join(',')==='bilingualFields,main,revision,specialized' && Object.keys(data.main).length===1 && Array.isArray(data.specialized) && !data.specialized.length && data.bilingualFields && typeof data.bilingualFields==='object' && !Array.isArray(data.bilingualFields) && !Object.keys(data.bilingualFields).length && Number.isSafeInteger(data.revision) && data.revision>=0 && Object.keys(c).sort().join(',')==='alive,memberId,previewGiven,previewSurname,role' && ['Father','Mother'].includes(c.role) && validId(c.memberId) && ['Yes','No'].includes(c.alive) && typeof c.previewGiven==='string' && c.previewGiven.length<=100 && typeof c.previewSurname==='string' && c.previewSurname.length<=100);
}
function context(profile,v2,v4,role) {
 if (!['Father','Mother'].includes(role)) return null;
 const prefix=role.toLowerCase(), key=prefix+'Aadhaar', alive='is'+role+'Alive';
 const keys=[key,alive,prefix+'Name',prefix+'Surname', 'dob','fatherAadhaar','motherAadhaar','wifeAadhaar','husbandAadhaar'];
 if(role==='Mother') keys.push('motherGivenName');
 // Older activated profiles omit split mother fields; only tolerate absence, not disagreement.
 for(const k of keys) {
  if(text(v2[k])!==text(v4[k])) return null;
  if(!(role==='Mother' && ['motherGivenName','motherSurname'].includes(k) && !Object.hasOwn(profile,k)) && text(profile[k])!==text(v2[k])) return null;
 }
 const old=text(profile[key]), deps=oldIds(profile,v2,v4);
 if(!deps || (old&&!validId(old))) return null;
 return {prefix,key,alive,old,deps};
}
function joined(a,b) {return !b || a.toLowerCase()===b.toLowerCase() || a.toLowerCase().endsWith(' '+b.toLowerCase())?a:`${a} ${b}`;}
function combined(g,s,original) {
 const language=detectLanguage(original), out={originalText:original,nameEn:language==='en'?original:'',nameGu:language==='gu'?original:'',sourceLanguage:language,counterpartStatus:'pending'};
 if(!['en','gu'].includes(language)) return out;
 const alt=language==='en'?'nameGu':'nameEn';
 if(g[alt] && (!s.originalText || s[alt])) {const t=joined(g[alt],s[alt]); if(t.length<=100 && detectLanguage(t)===(language==='en'?'gu':'en')) {out[alt]=t;out.counterpartStatus=g.counterpartStatus==='manual'||s.counterpartStatus==='manual'?'manual':'suggested';}}
 return out;
}
function plan({profile,v2,v4,target2,target4,targetClaim,targetUsers=[],oldRecords=[],correction,now=new Date()}) {
 const c=context(profile,v2,v4,correction.role); if(!c) return null;
 const {prefix,key,alive,old,deps}=c, next=correction.memberId;
 if(!validId(next)||next===profile.memberId||['fatherAadhaar','motherAadhaar','wifeAadhaar','husbandAadhaar'].some(k=>k!==key&&profile[k]===next)) return null;
 // Existing real identities, or dependent links needing coordinated repair, go to review.
 if(old!==next && (oldRecords.some(Boolean)||deps.includes(old)||deps.includes(next))) return null;
 const expected=correction.role==='Father'?'Male':'Female', ownerAge=ageAt(profile.dob,now);
 if(ownerAge===null || ![target2,target4].every(p=>p&&p.memberId===next&&p.status==='approved'&&p.gender===expected&&p.fatherAadhaar!==profile.memberId&&p.motherAadhaar!==profile.memberId&&isUsableMemberAccount(p)&&(ageAt(p.dob,now)??-1)>=ownerAge+12)) return null;
 if(!['name','surname','dob','gender'].every(k=>text(target2[k])===text(target4[k]))) return null;
 if(!targetClaim||targetClaim.kind!=='census'||targetClaim.memberId!==next||!['active','unclaimed'].includes(targetClaim.status)) return null;
 if(targetClaim.status==='active'&&(!targetClaim.uid||target2.uid!==targetClaim.uid||target4.uid!==targetClaim.uid||targetUsers.length!==1||targetUsers[0].uid!==targetClaim.uid)) return null;
 if(targetClaim.status==='unclaimed'&&(targetClaim.uid||target2.uid||target4.uid||targetUsers.length)) return null;
 if(targetUsers.some(p=>p.memberId!==next||p.gender!==expected||!isUsableMemberAccount(p))) return null;
 // A living census identity must not be marked deceased via this correction path.
 if(correction.alive!=='Yes') return null;
 const person=fromRegistered(next,target2,target4); if(!person||person.givenName!==correction.previewGiven||person.surname!==correction.previewSurname) return null;
 const names=correction.role==='Mother'?{motherName:person.fullName,motherGivenName:person.givenName,motherSurname:person.surname}:{fatherName:person.givenName,fatherSurname:person.surname};
 const drafts=correction.role==='Mother'?{motherName:combined(person.nameDraft,person.surnameDraft,person.fullName),motherGivenName:person.nameDraft,motherSurname:person.surnameDraft}:{fatherName:person.nameDraft,fatherSurname:person.surnameDraft};
 const bilingual=validateBilingualPatch(drafts,names,Object.fromEntries(Object.keys(names).map(k=>[k,100]))); if(!bilingual) return null;
 const registry={[key]:next,[alive]:'Yes',...names},user={...registry},fieldwise={...registry};
 for(const [k,b] of Object.entries(bilingual)) {
  const a=profile.bilingualFields?.[k], prev=v2.bilingualFields?.[k]||{};
  if(Object.entries(fields).some(([suffix,p])=>(a && (a[p]||'')!==(prev[p]||'')) || (prev[p]||'')!==(v4[`${k}_${suffix}`]||''))) return null;
  user[`bilingualFields.${k}`]=registry[`bilingualFields.${k}`]=b;
  for(const [suffix,p] of Object.entries(fields)) fieldwise[`${k}_${suffix}`]=b[p];
 }
 return {user,registry,fieldwise,key};
}
module.exports={validRequest,context,plan};
