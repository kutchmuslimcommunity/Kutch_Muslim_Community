'use strict';
// Synthetic CPU-only benchmark; no Firebase, Android, disk or network timing.
const {performance}=require('node:perf_hooks');
const {parse}=require('../functions/main_profile_custom_catalog');
const {maritalPatchAllowed}=require('../functions/main_profile_marital_policy');
const owner={memberId:'01234567',gender:'Male',dob:'01/01/1990',maritalStatus:'Single',interestedInMarriage:'No',taluka:'Bhuj'};
const env={KMC_ENABLE_CENSUS_DISCOVERY_V3:'true',KMC_CENSUS_STAGING_PROJECT_ID:'kutchmuslimcommunity-12f45'};
const now=new Date('2026-11-29T00:00:00Z');
const input={samaj:{mode:'custom',bilingual:{originalText:'Example community',nameEn:'Example community',nameGu:'ઉદાહરણ સમાજ',sourceLanguage:'en',counterpartStatus:'manual'}}};
function check(){if(!parse(input,{samaj:'Example community'},owner)||!maritalPatchAllowed({maritalStatus:'Married'},owner,owner,owner,env,now))throw Error('benchmark validation failed');}
for(let i=0;i<2000;i++)check();
const batches=[];for(let i=0;i<100;i++){const start=performance.now();for(let j=0;j<100;j++)check();batches.push((performance.now()-start)/100);}
batches.sort((a,b)=>a-b);
console.log(JSON.stringify({node:process.version,workload:'custom catalog plus marital-status policy, synthetic',iterations:10000,batches:100,p50MeanBatchMs:batches[49],p95MeanBatchMs:batches[94],note:'CPU-only batch mean; not measured app latency or scale test'},null,2));
