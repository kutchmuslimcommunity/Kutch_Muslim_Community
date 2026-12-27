"use strict";
const {isUsableMemberAccount} = require("./member_lifecycle_policy");
const {yes} = require("./census_directory_policy");
const {ageAt} = require("./community_statistics_policy");
const UID = /^[A-Za-z0-9_-]{8,128}$/;
const safe = (v,max=160) => typeof v === "string" ? v.replace(/[\u0000-\u001f\u007f]/g," ").trim().slice(0,max) : "";
const summary = (rows, keys) => Array.isArray(rows) ? rows.slice(0,20).map(row =>
  keys.map(key => safe(row?.[key],140)).filter(Boolean).join(" · ")
).filter(Boolean).join("\n").slice(0,1200) : "";
// Overlay only the already eligible candidate's own saved professional details.
// Never publish CV pointers, current pay or unfiltered records. Only opted-in owner email and CV availability are returned.
function careerJobsOverlay(base, memberId, uid, owner, career, now=new Date()) {
  if (!base || base.type!=="career" || !UID.test(uid||"") || !owner || owner.uid!==uid ||
      owner.memberId!==memberId || owner.directoryOptOut===true || !isUsableMemberAccount(owner) || owner.accountStatus!=="active" ||
      owner.accountActivated!==true || owner.phoneOwnershipVerified!==true || !yes(owner.lookingForJob) ||
      (ageAt(owner.dob,now)??-1)<18 || career?.status!=="published" || career.ownerUid!==uid ||
      career.memberId!==memberId || career.type!=="career") return base;
  const out={...base,careerProfileAvailable:true};
  if (career.jobsMediaConsent === "Yes") {
    const email = safe(career.careerEmail,254);
    if (/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) out.careerEmail=email;
    if (require("./specialized_write_policy").validPath("career", uid, career.cvUrl)) out.careerCvAvailable=true;
  }
  const fields={employerIndustry:120,employerIndustryOther:160,employerLocation:160,employerStartDate:10,employerEndDate:10,jobTitle:500,industry:120,employmentType:80,workMode:80,locationScope:100,
    preferredLocation:500,preferredContract:80,preferredShift:80,careerTrack:80,
    currentEmployer:160,department:160,designation:160,currentRole:160,
    professionalIntroduction:800,skills:800,availability:80,qualifications:160,certifications:550,languagesKnown:250,
    employmentStatus:80,isFresher:10,experienceYears:2,experienceMonths:2,experience:80,careerObjective:600,industryOther:160,careerTrackOther:160,
    expectedAnnualCtc:9,expectedPayUnit:30,expectedPayAmount:9,expectedSalary:80};
  const currentWork = ["Employed", "Self-employed"].includes(career.employmentStatus) || (!career.employmentStatus && career.isFresher !== "Yes");
  const employerDetails = career.isFresher !== "Yes" && !["Student", "Fresher"].includes(career.employmentStatus);
  for (const [key,max] of Object.entries(fields)) {
    if (!employerDetails && ["currentEmployer","department","designation","currentRole","employerIndustry","employerIndustryOther","employerLocation","employerStartDate","employerEndDate"].includes(key)) continue;
    if (key === "employerIndustryOther" && career.employerIndustry !== "Other") continue;
    const value=safe(career[key],max); if(value)out[key]=value;
  }
  for (const key of ["jobTitle","preferredLocation","currentEmployer","department","designation","currentRole","employerLocation","employerIndustryOther","employerIndustry","professionalIntroduction","careerObjective"]) {
    const entry=career.bilingualFields?.[key];
    if (!out[key] || !entry || entry.originalText !== career[key]?.trim()) continue;
    for (const [suffix,name] of [["En","nameEn"],["Gu","nameGu"]]) {
      const value=safe(entry[name],fields[key]); if(value)out[key+suffix]=value;
    }
  }
  if(career.careerTrack==="Other" && safe(career.careerTrackOther))out.careerTrack=safe(career.careerTrackOther);
  if(career.industry==="Other" && safe(career.industryOther))out.industry=safe(career.industryOther);
  const unit=safe(career.expectedPayUnit,30), amount=safe(career.expectedPayAmount,9);
  if (safe(career.highestQualification,160)) {
    out.education=safe(career.highestQualification,160).replace(/^Custom: /, "");
    const entry=career.bilingualFields?.highestQualification;
    if (entry?.originalText === career.highestQualification.trim()) {
      if(safe(entry.nameEn,160))out.educationEn=safe(entry.nameEn,160).replace(/^Custom: /, "");
      if(safe(entry.nameGu,160))out.educationGu=safe(entry.nameGu,160);
    }
  }
  if (out.employerIndustry) out.employerIndustry=out.employerIndustry.replace(/^Custom: /, "");
  if (out.employerIndustryEn) out.employerIndustryEn=out.employerIndustryEn.replace(/^Custom: /, "");
  if(currentWork && /^\d{2}\/\d{2}\/\d{4}$/.test(career.employerStartDate || "")) {
    const parts=career.employerStartDate.split("/").map(Number);
    const months=now.getUTCFullYear()*12+now.getUTCMonth()-(parts[2]*12+parts[1]-1);
    if(months>=0 && parts[1]>=1 && parts[1]<=12) out.employerDurationMonths=months;
  }
  if (/^\d{1,9}$/.test(safe(career.expectedAnnualCtc,9))) out.expectedPay=`₹${career.expectedAnnualCtc} / Annual`;
  else if(unit==="Negotiable")out.expectedPay="Negotiable";
  else if(["Hourly","Daily","Weekly","Monthly","Annual","Per job"].includes(unit)&&/^\d{1,9}$/.test(amount))out.expectedPay=`₹${amount} / ${unit}`;
  else if(safe(career.expectedSalary,80))out.expectedPay=safe(career.expectedSalary,80);
  const y=safe(career.experienceYears,2),m=safe(career.experienceMonths,2);
  if(career.isFresher==="Yes")out.careerExperience="Fresher";
  else if((y||m)&&(!y||/^\d{1,2}$/.test(y)&&+y<=70)&&(!m||/^\d{1,2}$/.test(m)&&+m<=11))out.careerExperience=`${y||0} years · ${m||0} months`;
  const sections={careerEmployment:["employmentRecords",["role","employer","startDate","endDate","currentlyWorkingHere"]],
    careerProjects:["projectRecords",["name","client","role","status","startDate","endDate","skillsUsed"]],
    careerITSkills:["itSkillRecords",["name","version","lastUsedYear","years","months","proficiency"]],
    careerEducation:["educationRecords",["qualification","course","institution","specialization","passingYear"]],
    careerLanguages:["languageRecords",["name","proficiency"]]};
  for(const [key,[source,keys]] of Object.entries(sections)){const value=summary(career[source],keys);if(value)out[key]=value;}
  // Full records are emitted only for informed owner publication. No arbitrary fields,
  // raw document, storage pointers, current pay or private identity are included.
  if (career.jobsMediaConsent === "Yes") {
    const schemas = {
      educationRecords:[30,["qualification","course","institution","passingYear","specialization","startYear","grade","courseType"]],
      employmentRecords:[20,["employer","role","startDate","endDate","currentlyWorkingHere","responsibilities"]],
      projectRecords:[30,["name","client","role","description","status","startDate","endDate","skillsUsed"]],
      itSkillRecords:[30,["name","version","lastUsedYear","years","months","proficiency"]],
      languageRecords:[30,["name","proficiency","read","write","speak"]]
    };
    out.careerRecords = {};
    for (const [section,[limit,keys]] of Object.entries(schemas)) {
      if (!Array.isArray(career[section])) continue;
      const rows = career[section].slice(0,limit).map(row => Object.fromEntries(keys.map(key => [key,safe(row?.[key],500)]).filter(([,v])=>v)) ).filter(row=>Object.keys(row).length);
      if (rows.length) out.careerRecords[section]=rows;
    }
    // Portfolio is an optional owner-entered professional link; reject other schemes.
    const portfolio=safe(career.portfolio,500);
    if (/^https:\/\/[^\s]+$/i.test(portfolio)) out.portfolio=portfolio;
  }
  return out;
}
module.exports={careerJobsOverlay};
