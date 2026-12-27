"use strict";
const test=require('node:test'), assert=require('node:assert/strict');
const {validateCareer,careerProductionAllowed}=require('./career_profile_v33_policy');
const {validateSpecialized,careerPublicationEligible}=require('./profile_save_policy');
const {productionPatch}=require('./main_profile_production_policy');
const member={dob:'01/01/1990',lookingForJob:'Yes'};
const trade={careerTrack:'Trade / Service',jobTitle:'Plumber',industry:'Construction',employmentType:'Daily wage',locationScope:'Anywhere in Kutch',skills:'Pipe Fitting',isFresher:'No',experienceYears:'3',experienceMonths:'2',expectedPayUnit:'Daily',expectedPayAmount:'700',educationRecords:[],employmentRecords:[]};
const req=values=>[{type:'career',revision:null,values}];
const env={GCLOUD_PROJECT:'kutchmuslimcommunity-12f45',KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION:'true',KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID:'kutchmuslimcommunity-12f45',KMC_ENABLE_CAREER_PROFILE_PRODUCTION:'true'};
test('trade worker can publish with no formal employer or education',()=>{assert.equal(careerPublicationEligible(member,trade),true);assert.ok(validateSpecialized(req(trade),member,{}));});
test('general labour fresher does not need certificates or a CV',()=>{assert.equal(careerPublicationEligible(member,{...trade,careerTrack:'General Labour',jobTitle:'General Labourer',isFresher:'Yes',experienceYears:'0',experienceMonths:'0'}),true);});
test('informal work requires adult opt-in but not complete skills or experience',()=>{assert.equal(careerPublicationEligible({...member,lookingForJob:'No'},trade),false);assert.equal(careerPublicationEligible(member,{...trade,skills:''}),true);assert.equal(careerPublicationEligible(member,{...trade,experienceYears:'0',experienceMonths:'0'}),true);});
test('daily, hourly, monthly and annual pay validate without forcing a CTC',()=>{for(const expectedPayUnit of ['Hourly','Daily','Weekly','Monthly','Annual','Per job']) assert.equal(validateCareer({...trade,expectedPayUnit}),null);});
test('invalid wages and experience are rejected',()=>{for(const extra of [{expectedPayAmount:'-1'},{expectedPayUnit:'Negotiable'},{experienceMonths:'12'},{experienceYears:'71'},{isFresher:'Yes'},{careerEmail:'bad'}]) assert.ok(validateCareer({...trade,...extra}));});
test('projects, IT skills and languages persist through the allowed write contract',()=>{const value={...trade,projectRecords:[{name:'Shop repairs',status:'Completed',startDate:'01/01/2024',endDate:'31/01/2024',skillsUsed:'Pipe Fitting'}],itSkillRecords:[{name:'MS Excel',years:'1',months:'2',lastUsedYear:'2024',proficiency:'Basic'}],languageRecords:[{name:'Gujarati',read:'Yes',write:'Yes',speak:'Yes',proficiency:'Expert'}]};const [out]=validateSpecialized(req(value),member,{});assert.deepEqual(out.values.languageRecords,value.languageRecords);assert.deepEqual(out.values.projectRecords,value.projectRecords);});
test('invalid dates, proficiency, forged fields, and private CV pointers rejected',()=>{for(const extra of [{projectRecords:[{startDate:'31/02/2024'}]},{itSkillRecords:[{months:'12'}]},{languageRecords:[{speak:'Maybe'}]},{educationRecords:[{startYear:'2025',passingYear:'2024'}]},{cvUrl:'public-url'},{verified:'true'},{projectRecords:[{secret:'no'}]}]) assert.equal(validateSpecialized(req({...trade,...extra}),member,{}),null);});
test('new production gate is narrow and project bound',()=>{assert.equal(careerProductionAllowed(env),true);assert.equal(careerProductionAllowed({...env,KMC_ENABLE_CAREER_PROFILE_PRODUCTION:'false'}),false);assert.equal(careerProductionAllowed({...env,GCLOUD_PROJECT:'other'}),false);assert.equal(productionPatch({main:{},bilingualFields:{},specialized:[{type:'matrimonial'}]},member,member,member,env),null);assert.ok(productionPatch({main:{},bilingualFields:{},specialized:[{type:'career'}]},member,member,member,env));});
test('raw malformed rows do not throw',()=>{assert.equal(validateCareer({projectRecords:[null]}),'CAREER_INVALID_RECORD');assert.equal(validateCareer(null),'CAREER_INVALID_RECORD');});

test("expanded work categories accept stable IDs and acknowledgement is optional",()=>{
 for(const careerTrack of ["General Labour","Science & Research","Information Technology & Data","Healthcare & Medical","Other","Any"]) assert.equal(validateCareer({...trade,careerTrack,jobsMediaConsent:"Yes"}),null);
 assert.ok(validateCareer({...trade,jobsMediaConsent:"arbitrary"}));
 assert.ok(validateCareer({...trade,careerTrack:"arbitrary"}));
});

 test("three section form validates dates, annual CTC and catalog IDs",()=>{
 const now=new Date("2026-11-29T12:00:00Z");
 const v={highestQualification:"Graduate",employerIndustry:"Science & Research",employerLocation:"Bhuj",employmentStatus:"Unemployed",employerStartDate:"01/01/2020",employerEndDate:"01/01/2024",currentAnnualCtc:"1200000",expectedAnnualCtc:"1500000"};
 assert.equal(validateCareer(v,now),null);
 assert.equal(validateSpecialized(req(v),member,{},now)[0].values.expectedAnnualCtc,"1500000");
 assert.equal(validateSpecialized(req({...v,careerPhotoPath:"forged"}),member,{},now),null);
 for(const extra of [{highestQualification:"fake"},{employerIndustry:"fake"},{currentAnnualCtc:"-1"},{expectedAnnualCtc:"1000000000"},{employerStartDate:"01/12/2027"},{employerEndDate:"01/12/2019"},{employmentStatus:"Employed"},{employerStartDate:""}]) assert.ok(validateCareer({...v,...extra},now));
 });
