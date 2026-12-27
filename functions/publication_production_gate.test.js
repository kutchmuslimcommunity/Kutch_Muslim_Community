"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const {productionAllowed,parseSubmission}=require("./community_publication_policy");
const {reviewProductionAllowed}=require("./publication_review_policy");
const project="kutchmuslimcommunity-12f45";
const owner={GCLOUD_PROJECT:project,KMC_ENABLE_PUBLICATIONS_V2_PRODUCTION:"true",KMC_PUBLICATIONS_PRODUCTION_PROJECT_ID:project};
const review={...owner,KMC_ENABLE_PUBLICATION_REVIEW_V2_PRODUCTION:"true",KMC_PUBLICATION_REVIEW_PRODUCTION_PROJECT_ID:project};
test("production gate is exact, explicit and rejects contradictory project metadata",()=>{
 assert.equal(productionAllowed({}),false);
 assert.equal(productionAllowed({GCLOUD_PROJECT:project}),false);
 assert.equal(productionAllowed(owner),true);
 assert.equal(productionAllowed({...owner,GCLOUD_PROJECT:"other"}),false);
 assert.equal(productionAllowed({...owner,GOOGLE_CLOUD_PROJECT:"other"}),false);
 assert.equal(productionAllowed({...owner,KMC_ENABLE_PUBLICATIONS_V2_PRODUCTION:"false"}),false);
 assert.equal(productionAllowed({...owner,KMC_PUBLICATIONS_PRODUCTION_PROJECT_ID:"other"}),false);
});
test("review requires independent opt-in and owner gate",()=>{
 assert.equal(reviewProductionAllowed(owner),false);
 assert.equal(reviewProductionAllowed(review),true);
 assert.equal(reviewProductionAllowed({...review,KMC_ENABLE_PUBLICATIONS_V2_PRODUCTION:"false"}),false);
 assert.equal(reviewProductionAllowed({...review,KMC_PUBLICATION_REVIEW_PRODUCTION_PROJECT_ID:"other"}),false);
});
test("create request token validation and edit exclusion",()=>{
 const data={kind:"job",fields:{title:"Fixture",company:"Fixture",location:"Bhuj",contact:"9876543210",description:"Synthetic data"}};
 assert.ok(parseSubmission(data));assert.equal(parseSubmission({...data,requestId:"invalid"}),null);
 const requestId="12345678-1234-4234-8234-123456789abc";
 assert.equal(parseSubmission({...data,requestId}).requestId,requestId);
 assert.equal(parseSubmission({...data,requestId,id:"abc",revision:1}),null);
});
