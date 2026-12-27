"use strict";
const {isCustomId}=require("./career_shared_catalog_policy");
const choices = {
  careerTrack:["General Labour", "Domestic & Personal Services", "Agriculture & Fisheries", "Driving & Transport", "Trade / Service", "Construction & Infrastructure", "Manufacturing & Production", "Retail & Sales", "Hospitality & Food", "Security & Public Safety", "Logistics & Warehousing", "Office & Administration", "Banking, Finance & Insurance", "Education & Training", "Healthcare & Medical", "Engineering & Architecture", "Information Technology & Data", "Media, Arts & Design", "Law & Public Administration", "Professional", "Management & Leadership", "Science & Research", "Other", "Any"],
  jobsMediaConsent:["Yes","No"],
  jobsMainPhotoConsent:["Yes","No"],
  preferredContract:["Permanent","Contractual","Daily wage","Seasonal","Self-employed","Any"],
  preferredShift:["Day","Night","Rotational","Flexible","Any"],
  expectedPayUnit:["Hourly","Daily","Weekly","Monthly","Annual","Per job","Negotiable"],
  currentPayUnit:["Hourly","Daily","Weekly","Monthly","Annual","Per job","Negotiable"]
};
const whole = (v,min,max) => v === undefined || v === "" || (typeof v === "string" && /^\d+$/.test(v) && Number(v)>=min && Number(v)<=max);
function validateCareer(v, now = new Date()) {
  if (!v || typeof v !== "object" || Array.isArray(v)) return "CAREER_INVALID_RECORD";
  for (const [key, allowed] of Object.entries(choices)) if (v[key] && !allowed.includes(v[key])) return "CAREER_INVALID_" + key.toUpperCase();
  for (const prefix of ["expected", "current"]) {
    const amount = v[prefix+"PayAmount"], unit = v[prefix+"PayUnit"];
    if (!whole(amount,0,999999999) || (amount && (!unit || unit === "Negotiable"))) return "CAREER_INVALID_PAY";
  }
  if (!whole(v.currentAnnualCtc,0,999999999) || !whole(v.expectedAnnualCtc,0,999999999)) return "CAREER_INVALID_PAY";
  if (["jobTitle","preferredLocation"].some(k => typeof v[k] === "string" && v[k].length > 500)) return "CAREER_INVALID_PREFERENCES_LENGTH";
  if (v.highestQualification && !["No formal education","Primary","Secondary / 10th","Higher Secondary / 12th","ITI","Diploma","Graduate","Postgraduate","Professional qualification","PhD","Islamic Education","Other"].includes(v.highestQualification) && !isCustomId(v.highestQualification)) return "CAREER_INVALID_HIGHEST_QUALIFICATION";
  if (v.employerIndustry && !choices.careerTrack.includes(v.employerIndustry) && !isCustomId(v.employerIndustry)) return "CAREER_INVALID_EMPLOYER_INDUSTRY";
  if (!whole(v.experienceYears,0,70) || !whole(v.experienceMonths,0,11)) return "CAREER_INVALID_EXPERIENCE";
  if (v.isFresher === "Yes" && (Number(v.experienceYears || 0) || Number(v.experienceMonths || 0))) return "CAREER_FRESHER_EXPERIENCE";
  if (v.careerEmail && (v.careerEmail.length>254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v.careerEmail))) return "CAREER_INVALID_EMAIL";
  for (const row of Array.isArray(v.educationRecords) ? v.educationRecords : []) {
    if (!row || typeof row !== "object" || Array.isArray(row)) return "CAREER_INVALID_RECORD";
    if (!whole(row.startYear,1900,now.getUTCFullYear()+1) || !whole(row.passingYear,1900,now.getUTCFullYear()+1) ||
      (row.startYear && row.passingYear && +row.startYear > +row.passingYear)) return "CAREER_INVALID_EDUCATION_YEAR";
    if (row.courseType && !["Full-time","Part-time","Distance","Apprenticeship"].includes(row.courseType)) return "CAREER_INVALID_COURSE_TYPE";
  }
  const proficiency = ["Basic","Intermediate","Advanced","Expert"];
  const date = s => { const m=/^(\d{2})\/(\d{2})\/(\d{4})$/.exec(s); if(!m)return NaN; const t=Date.UTC(+m[3],+m[2]-1,+m[1]); const d=new Date(t);return +m[3]>=1900 && d.getUTCFullYear()===+m[3] && d.getUTCMonth()===+m[2]-1 && d.getUTCDate()===+m[1] ? t:NaN; };
  const a = v.employerStartDate ? date(v.employerStartDate) : null, b = v.employerEndDate ? date(v.employerEndDate) : null;
  const month = t => new Date(t).getUTCFullYear()*12+new Date(t).getUTCMonth();
  if ((a!==null&&(!Number.isFinite(a)||a>now.getTime())) || (b!==null&&(!Number.isFinite(b)||b>now.getTime()||a===null||month(b)<month(a)||["Employed","Self-employed"].includes(v.employmentStatus)))) return "CAREER_INVALID_EMPLOYER_DATE";
  for (const key of ["projectRecords","itSkillRecords","languageRecords"]) {
    const rows=v[key] || [];
    if (!Array.isArray(rows) || rows.length>12) return "CAREER_TOO_MANY_RECORDS";
    for (const row of rows) {
      if (!row || typeof row !== "object" || Array.isArray(row)) return "CAREER_INVALID_RECORD";
      if (row.proficiency && !proficiency.includes(row.proficiency)) return "CAREER_INVALID_PROFICIENCY";
      if (key === "languageRecords" && ["read","write","speak"].some(k=>row[k] && !["Yes","No"].includes(row[k]))) return "CAREER_INVALID_LANGUAGE";
      if (key === "itSkillRecords" && (!whole(row.years,0,70) || !whole(row.months,0,11) || !whole(row.lastUsedYear,1900,now.getUTCFullYear()))) return "CAREER_INVALID_IT_EXPERIENCE";
      if (key === "projectRecords") {
        if(row.status && !["Completed","In Progress"].includes(row.status))return "CAREER_INVALID_PROJECT_STATUS";
        const a=row.startDate?date(row.startDate):null,b=row.endDate?date(row.endDate):null;
        if((a!==null&&(!Number.isFinite(a)||a>now.getTime()))||(b!==null&&(!Number.isFinite(b)||b>now.getTime()))||(a!==null&&b!==null&&new Date(b).getUTCFullYear()*12+new Date(b).getUTCMonth()<new Date(a).getUTCFullYear()*12+new Date(a).getUTCMonth()))return "CAREER_INVALID_PROJECT_DATE";
      }
    }
  }
  return null;
}
function careerProductionAllowed(env) { return require("./main_profile_production_policy").productionMainProfileAllowed(env) && env.KMC_ENABLE_CAREER_PROFILE_PRODUCTION === "true"; }
module.exports={validateCareer,careerProductionAllowed};
