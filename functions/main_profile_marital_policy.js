"use strict";
const {ageAt}=require("./community_statistics_policy");
function maritalPatchAllowed(main,profile,v2,v4,env,now=new Date()){
 if(!Object.hasOwn(main,"maritalStatus"))return true;
 if(env.KMC_ENABLE_CENSUS_DISCOVERY_V3!=="true"||env.KMC_CENSUS_STAGING_PROJECT_ID!=="kutchmuslimcommunity-12f45")return false;
 const status=main.maritalStatus, age=ageAt(profile.dob,now), gender=profile.gender;
 if(age===null||!["Male","Female","Other"].includes(gender)||
  !(gender==="Male"?["Single","Married","Divorced","Widower"]:["Single","Married","Divorced","Widowed"]).includes(status)||age<18&&status!=="Single")return false;
 const wife=gender==="Male"&&status==="Married", husband=gender==="Female"&&["Married","Widowed"].includes(status);
 for(const record of [profile,v2,v4]){
  if(record.gender!==gender||record.dob!==profile.dob||record.maritalStatus!==profile.maritalStatus||record.interestedInMarriage!==profile.interestedInMarriage)return false;
  if(record.wifeAadhaar&&!wife||record.husbandAadhaar&&!husband)return false;
  const relations=[...Object.values(record.dependentRelationsById||{}),...(Array.isArray(record.dependentDetails)?record.dependentDetails.map(x=>x?.relation):[])];
  if(relations.includes("Wife")&&!wife||relations.includes("Husband")&&!husband)return false;
 }
 return !(profile.interestedInMarriage==="Yes"&&gender==="Female"&&status==="Married");
}
module.exports={maritalPatchAllowed};
