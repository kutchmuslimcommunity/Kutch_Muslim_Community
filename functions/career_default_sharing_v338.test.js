"use strict";
const test = require("node:test"), assert = require("node:assert/strict");
const fs = require("node:fs"), path = require("node:path");
const {careerJobsOverlay} = require("./career_jobs_overlay");
const {careerSharingAllowed} = require("./job_candidate_photo_policy");
const {careerProductionAllowed} = require("./career_profile_v33_policy");
const uid = "test-owner-uid", memberId = "00000001";
const owner = {uid, memberId, accountStatus:"active", accountActivated:true, phoneOwnershipVerified:true, lookingForJob:"Yes", dob:"01/01/1990"};
const career = {ownerUid:uid, memberId, type:"career", status:"published", jobsMediaConsent:"Yes", careerEmail:"career@example.test", cvUrl:`specialized_profiles/${uid}/career/resume_test.pdf`};
const base = {type:"career", phone:"9876543210"};
test("ordinary disclosed Career save shares email and CV availability without exposing path",()=>{
 const row=careerJobsOverlay(base,memberId,uid,owner,career); assert.equal(row.careerEmail,career.careerEmail); assert.equal(row.careerCvAvailable,true); assert.equal(row.cvUrl,undefined); assert.equal(careerSharingAllowed(owner,uid,career),true);
});
test("legacy No and opt-out remain protected; no automatic migration",()=>{
 for(const c of [{...career,jobsMediaConsent:"No"},{...career,jobsMediaConsent:undefined},{...career,ownerUid:"different-owner"}]) {assert.equal(careerJobsOverlay(base,memberId,uid,owner,c).careerEmail,undefined); assert.equal(careerSharingAllowed(owner,uid,c),false);}
 for(const o of [{...owner,lookingForJob:"No"},{...owner,directoryOptOut:true},{...owner,accountStatus:"suspended"}]) {assert.equal(careerJobsOverlay(base,memberId,uid,o,career).careerEmail,undefined); assert.equal(careerSharingAllowed(o,uid,career),false);}
});
test("production gate requires existing project and both save flags",()=>{
 const env={GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",KMC_ENABLE_MAIN_PROFILE_SAVE_PRODUCTION:"true",KMC_MAIN_PROFILE_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45",KMC_ENABLE_CAREER_PROFILE_PRODUCTION:"true"};
 assert.equal(careerProductionAllowed(env),true); for(const key of Object.keys(env)) assert.equal(careerProductionAllowed({...env,[key]:"wrong"}),false);
});
test("Android source: no checkbox; disclosure precedes media actions; save sends default",()=>{
 const root=path.join(__dirname,"../app/src/main/java/com/kutchmuslim/enterprise/features/profile");
 const content=fs.readFileSync(path.join(root,"specialized/career/CareerDirectoryContent.kt"),"utf8");
 const save=fs.readFileSync(path.join(root,"main/logic/MemberProfileSaveLogic.kt"),"utf8");
 assert.doesNotMatch(content,/Checkbox\(/); assert.ok(content.indexOf("including existing Career uploads")<content.indexOf("CareerPhotoEditor(uid"));
 assert.match(save,/if \(memberForSpecial\.str\("lookingForJob"\) == "Yes"\) values\["jobsMediaConsent"\] = "Yes"/);
 assert.match(save,/saveOpenCareer/);
});
