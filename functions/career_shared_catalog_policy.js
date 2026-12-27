"use strict";
const groups=['roles','departments','employerLocations','qualifications','industries'];
const norm=s=>s.normalize('NFKC').trim().replace(/ +/g,' ');
function parseEntry(raw) {
  if(!raw||raw.action!=='add'||!groups.includes(raw.group)||Object.keys(raw).sort().join('|')!=='action|en|group|gu')return null;
  if(typeof raw.en!=='string'||typeof raw.gu!=='string'||raw.en.length>80||raw.gu.length>80)return null;
  const en=norm(raw.en),gu=norm(raw.gu);
  // Descriptive labels only, never phone numbers, addresses, URLs, email or markup.
  if(!/^[A-Za-z][A-Za-z0-9 &/().+-]{1,79}$/.test(en)||!/[A-Za-z]{2}/.test(en)||!/[\u0A80-\u0AFF]/.test(gu)||!(/^[\u0A80-\u0AFF 0-9&/().+-]{2,80}$/u.test(gu))||/\d{5,}|https?|www\./i.test(en+' '+gu))return null;
  return {group:raw.group,id:["qualifications","industries"].includes(raw.group)?"Custom: "+en:en,en,gu};
}
function mergeEntry(entries,input) {
  const {id,en,gu}=input;
  const found=entries.find(x=>norm(x.en).toLowerCase()===norm(en).toLowerCase()||norm(x.gu)===norm(gu));
  if(found)return {entry:found,entries,added:false};
  if(entries.length>=500)return {error:true};
  const entry={id,en,gu};
  return {entry,entries:[...entries,entry],added:true};
}
const preferredLocations = new Set(["Bhuj","Gandhidham","Anjar","Mandvi","Mundra","Nakhatrana","Rapar","Bhachau","Abdasa","Lakhpat","Anywhere in Gujarat","Anywhere in India","Abroad","Any"]);
function validPreferredChange(next,old) {
  if(next===undefined || next===old || next==="")return true;
  if(typeof next!=="string")return false;
  const values=next.split(',').map(s=>s.trim());
  return values.every(x=>preferredLocations.has(x)) && new Set(values).size===values.length;
}
function isCustomId(v) {return typeof v==='string' && /^Custom: [A-Za-z][A-Za-z0-9 &/().+-]{1,79}$/.test(v);}
module.exports={groups,parseEntry,mergeEntry,validPreferredChange,isCustomId};
