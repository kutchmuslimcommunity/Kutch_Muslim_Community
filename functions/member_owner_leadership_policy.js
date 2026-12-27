"use strict";
const {createHash}=require('node:crypto');
const catalog=require('./main_profile_catalog_data.json');
const AKHIL='Akhil Kutch Muslim Samaj';
const ROLES=['President','Vice President','Treasurer','Member'];
const digest=x=>createHash('sha256').update(x).digest('hex');
function scopeKey(x){return digest(JSON.stringify([x.samaj,x.level,x.taluka||'',x.cityVillage||'']));}
function parsePositions(raw, ownSamaj){
 if(!Array.isArray(raw)||raw.length>12)return null;
 const result=[];const seen=new Set();
 for(const p of raw){
  if(!p||typeof p!=='object'||Array.isArray(p)||Object.keys(p).sort().join(',')!=='cityVillage,level,role,samaj,taluka')return null;
  if(p.samaj!==AKHIL&&(!ownSamaj||p.samaj!==ownSamaj))return null;
  if(!ROLES.includes(p.role)||!['district','taluka','city'].includes(p.level))return null;
  if(p.level==='district'?(p.taluka!==''||p.cityVillage!==''):!catalog.taluka.includes(p.taluka))return null;
  if(p.level==='taluka'&&p.cityVillage!=='')return null;
  if(p.level==='city'&&!catalog.villages[p.taluka]?.includes(p.cityVillage))return null;
  const k=scopeKey(p)+':'+p.role;if(seen.has(k))return null;seen.add(k);result.push({...p});
 }
 return result;
}
function recordId(uid,p){return `${scopeKey(p)}_${ROLES.indexOf(p.role)}_${digest(uid).slice(0,48)}`;}
function eligible(p,owner,uid,scope){
 return !!p&&p.memberUid===uid&&owner?.uid===uid&&p.memberId===owner.memberId&&p.active===true&&
 (p.samaj===AKHIL||p.samaj===owner.samaj)&&scopeKey(p)===scopeKey(scope)&&ROLES.includes(p.role);
}
module.exports={AKHIL,ROLES,digest,scopeKey,parsePositions,recordId,eligible};
