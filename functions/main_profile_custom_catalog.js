"use strict";
const {validateBilingualEntry}=require("./bilingual_entry_policy");
const FIELDS=["samaj","cityVillage","education","islamicQualification","occupation","disabilityType"];
const PROPS=["originalText","nameEn","nameGu","sourceLanguage","scope"];
const obj=x=>x&&typeof x==="object"&&!Array.isArray(x);
function parse(raw,main,profile){
  if(raw===undefined)return {};
  if(!obj(raw)||!Object.keys(raw).length||Object.keys(raw).some(k=>!FIELDS.includes(k)))return null;
  const next={...profile,...main}, out={};
  for(const [key,item] of Object.entries(raw)){
    if(!obj(item)||!Object.hasOwn(main,key)||typeof main[key]!=="string")return null;
    if(item.mode==="standard"&&Object.keys(item).length===1){out[key]={mode:"standard"};continue;}
    if(item.mode!=="custom"||Object.keys(item).sort().join("|")!=="bilingual|mode"||main[key].length<2||main[key]==="Other"||/[\r\n\t]/.test(main[key]))return null;
    const text=validateBilingualEntry(item.bilingual,main[key],80);
    if(!text)return null;
    out[key]={mode:"custom",value:{originalText:text.originalText,nameEn:text.nameEn,nameGu:text.nameGu,sourceLanguage:text.sourceLanguage,scope:key==="cityVillage"?next.taluka:""}};
  }
  return out;
}
function patches(edits,deleteValue){
  const registry={},fieldwise={};
  for(const [key,edit] of Object.entries(edits)){
    registry[`catalogIds.${key}`]=deleteValue;
    registry[`pendingCatalogOptions.${key}`]=edit.mode==="custom"?edit.value:deleteValue;
    fieldwise[`catalog_${key}_id`]="";
    for(const prop of PROPS)fieldwise[`custom_${key}_${prop}`]=edit.value?.[prop]||"";
  }
  return {registry,fieldwise,user:{...registry}};
}
module.exports={FIELDS,parse,patches};
