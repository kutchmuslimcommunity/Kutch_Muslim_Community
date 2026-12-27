"use strict";
const test=require("node:test"),assert=require("node:assert/strict");
const {careerJobsOverlay}=require("./career_jobs_overlay");
const {validateSpecialized,careerPublicationEligible}=require("./profile_save_policy");
const uid="test-owner-uid", id="00000001";
const base={id:"career_test",uid:"census_test",type:"career",jobTitle:"Labourer",phone:"9876543210",education:"Primary"};
const owner={uid,memberId:id,accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true,lookingForJob:"Yes",dob:"01/01/1990"};
const career={type:"career",ownerUid:uid,memberId:id,status:"published",jobTitle:"Electrician",skills:"Wiring",expectedPayUnit:"Daily",expectedPayAmount:"800",currentPayAmount:"500",careerEmail:"private@example.test",cvUrl:"secret",employmentRecords:[{role:"Helper",employer:"Example",privateField:"secret"}]};
test("census basic fallback; saved partial profile enriches same identity",()=>{assert.equal(careerJobsOverlay(base,id,uid,owner,null),base);const row=careerJobsOverlay(base,id,uid,owner,career);assert.equal(row.id,base.id);assert.equal(row.uid,base.uid);assert.equal(row.jobTitle,"Electrician");assert.equal(row.expectedPay,"₹800 / Daily");assert.equal(row.phone,base.phone);assert.equal(row.careerProfileAvailable,true);assert.equal(row.careerEmployment,"Helper · Example");for(const key of ["ownerUid","memberId","careerEmail","cvUrl","currentPayAmount","employmentRecords"])assert.equal(row[key],undefined);});
test("owner, consent, adult and published gates are retained",()=>{for(const bad of [{uid:"another-user"},{memberId:"00000002"},{accountStatus:"suspended"},{lookingForJob:"No"},{dob:"01/01/2020"}])assert.equal(careerJobsOverlay(base,id,uid,{...owner,...bad},career),base);for(const bad of [{ownerUid:"wrong-user"},{memberId:"00000002"},{status:"hidden"},{type:"matrimonial"}])assert.equal(careerJobsOverlay(base,id,uid,owner,{...career,...bad}),base);});
test("valid optional fields publish without a review flag or degree",()=>{for(const listingRequest of ["","Private","Request Review"]){const result=validateSpecialized([{type:"career",revision:null,values:{listingRequest,jobTitle:"Driver"}}],owner,{});assert.ok(result);assert.equal(result[0].values.listingRequest,undefined);assert.equal(careerPublicationEligible(owner,result[0].values),true);}assert.equal(careerPublicationEligible({...owner,lookingForJob:"No"},{}),false);});

test("previous private media remains hidden until owner acknowledges sharing; only email and availability are projected",()=>{
 const shared={...career,jobsMediaConsent:"Yes",cvUrl:`specialized_profiles/${uid}/career/resume_test.pdf`};
 const row=careerJobsOverlay(base,id,uid,owner,shared);
 assert.equal(row.careerEmail,career.careerEmail);assert.equal(row.careerCvAvailable,true);assert.equal(row.cvUrl,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,owner,{...shared,cvUrl:"https://example.test/file.pdf"}).careerCvAvailable,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,{...owner,lookingForJob:"No"},shared).careerEmail,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,owner,{...shared,jobsMediaConsent:"No"}).careerEmail,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,owner,{...shared,ownerUid:"different-owner"}).careerEmail,undefined);
});

 test("annual CTC projection, education and bilingual employer fields are allowlisted",()=>{
 const v={...career,employmentStatus:"Employed",highestQualification:"Graduate",expectedAnnualCtc:"1200000",currentAnnualCtc:"999999",employerLocation:"Bhuj",employerStartDate:"01/01/2020",careerPhotoPath:"private",bilingualFields:{employerLocation:{originalText:"Bhuj",nameEn:"Bhuj",nameGu:"ભુજ"},currentAnnualCtc:{originalText:"999999",nameGu:"private"}}};
 const out=careerJobsOverlay(base,id,uid,owner,v,new Date("2026-11-29T12:00:00Z"));
 assert.equal(out.expectedPay,"₹1200000 / Annual"); assert.equal(out.education,"Graduate"); assert.equal(out.employerLocationGu,"ભુજ"); assert.equal(out.employerDurationMonths,82);
 for(const key of ["currentAnnualCtc","careerPhotoPath","bilingualFields","currentAnnualCtcGu"])assert.equal(out[key],undefined);
 });

test("full owner-authorized records include supported entries and exclude private keys", () => {
 const saved = {...career,jobsMediaConsent:"Yes",currentAnnualCtc:"900000",careerObjective:"Professional goal",employmentStatus:"Unemployed",employerStartDate:"01/01/2020",employerEndDate:"01/01/2022",designation:"Engineer",portfolio:"https://example.test/career",employmentRecords:[{role:"Engineer",responsibilities:"Detailed duties",secret:"private"}],educationRecords:[{course:"MBA",grade:"A",startYear:"2015",passingYear:"2017",courseType:"Full-time",secret:"private"}],projectRecords:[{name:"Project",description:"Detailed project",skillsUsed:"Excel"}],itSkillRecords:[{name:"Excel",version:"2024",years:"3",proficiency:"Advanced"}],languageRecords:[{name:"Gujarati",read:"Yes",write:"Yes",speak:"Yes"}]};
 const row=careerJobsOverlay(base,id,uid,owner,saved);
 assert.equal(row.employmentStatus,"Unemployed"); assert.equal(row.employerEndDate,"01/01/2022"); assert.equal(row.designation,"Engineer");
 assert.equal(row.careerObjective,"Professional goal"); assert.equal(row.portfolio,saved.portfolio);
 assert.equal(row.careerRecords.employmentRecords[0].responsibilities,"Detailed duties");
 assert.equal(row.careerRecords.educationRecords[0].grade,"A"); assert.equal(row.careerRecords.projectRecords[0].description,"Detailed project");
 assert.equal(row.careerRecords.itSkillRecords[0].version,"2024"); assert.equal(row.careerRecords.languageRecords[0].write,"Yes");
 assert.equal(row.careerRecords.employmentRecords[0].secret,undefined); assert.equal(row.careerRecords.educationRecords[0].secret,undefined);
 assert.equal(row.currentAnnualCtc,undefined); assert.equal(row.cvUrl,undefined); assert.equal(row.ownerUid,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,owner,{...saved,jobsMediaConsent:"No"}).careerRecords,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,{...owner,lookingForJob:"No"},saved).careerRecords,undefined);
 assert.equal(careerJobsOverlay(base,id,uid,owner,{...saved,portfolio:"javascript:alert(1)"}).portfolio,undefined);
});
