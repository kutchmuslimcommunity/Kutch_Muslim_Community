"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
class HttpsError extends Error {constructor(code,message){super(message);this.code=code;}}
const original = Module._load;
Module._load = function(id,parent,isMain){
  if(id==="firebase-functions/v2/https") return {onCall:(_,handler)=>handler,HttpsError};
  if(id==="firebase-admin/firestore") return {getFirestore:()=>{throw Error("Inject Firestore")}};
  return original.call(this,id,parent,isMain);
};
let factory;
try {
  delete require.cache[require.resolve("./bilingual_translation")];
  factory = require("./bilingual_translation");
} finally {Module._load=original;}

function stubDb(){
  const docs=new Map();
  const db={collection: name=>({doc:id=>({path:`${name}/${id}`})}),
    runTransaction: async callback=>callback({
      get: async ref=>({data:()=>docs.get(ref.path)}),
      set: (ref,data)=>docs.set(ref.path,data)
    })};
  return {db,docs};
}
function stage(callback){
  const names=["GOOGLE_CLOUD_PROJECT","GCLOUD_PROJECT","KMC_TRANSLATION_STAGING_PROJECT_ID",
    "KMC_ENABLE_BILINGUAL_TRANSLATION_V2","KMC_TRANSLATION_RATE_SALT"];
  const old=Object.fromEntries(names.map(k=>[k,process.env[k]]));
  process.env.GOOGLE_CLOUD_PROJECT="kmc-bilingual-sandbox";
  delete process.env.GCLOUD_PROJECT;
  process.env.KMC_TRANSLATION_STAGING_PROJECT_ID="kmc-bilingual-sandbox";
  process.env.KMC_ENABLE_BILINGUAL_TRANSLATION_V2="true";
  process.env.KMC_TRANSLATION_RATE_SALT="x".repeat(40);
  return Promise.resolve().then(callback).finally(()=>{
    for(const key of names) if(old[key]===undefined) delete process.env[key];
      else process.env[key]=old[key];
  });
}
const req=(text,kind="name",ip="198.51.100.8")=>({data:{text,kind},rawRequest:{ip}});

test("callable suggests Gujarati spelling without exposing extra fields",()=>stage(async()=>{
  const {db}=stubDb();
  const handler=factory.createBilingualSuggestionCallable({db,translator:async()=>"જાવેદ"});
  const result=await handler(req("Javed"));
  assert.deepEqual(result,{suggestion:"જાવેદ",targetLanguage:"gu",type:"suggestedSpelling"});
}));
test("Gujarati description translates into English",()=>stage(async()=>{
  const {db}=stubDb();
  const handler=factory.createBilingualSuggestionCallable({db,translator:async()=>"Welcome to Bhuj"});
  const result=await handler(req("ભુજમાં આપનું સ્વાગત છે","description"));
  assert.equal(result.targetLanguage,"en");
  assert.equal(result.type,"translation");
}));
test("staging translation rejects invalid and mixed-script requests",()=>stage(async()=>{
  const {db}=stubDb();
  const handler=factory.createBilingualSuggestionCallable({db,translator:async()=>"જાવેદ"});
  for(const request of [req("12345678"), req("Javed જાવેદ"),
      {data:{text:"Javed",kind:"name",uid:"other"},rawRequest:{ip:"198.51.100.8"}}]){
    await assert.rejects(handler(request),err=>err.code==="invalid-argument");
  }
}));
test("callable refuses suggestions returned in wrong script",()=>stage(async()=>{
  const {db}=stubDb();
  const handler=factory.createBilingualSuggestionCallable({db,translator:async()=>"English"});
  await assert.rejects(handler(req("Javed")),err=>err.code==="unavailable");
}));
test("per-IP budget caps calls without storing raw IP",()=>stage(async()=>{
  const {db,docs}=stubDb();
  const handler=factory.createBilingualSuggestionCallable({db,translator:async()=>"જાવેદ"});
  for(let n=0;n<35;n++) await handler(req("Javed"));
  await assert.rejects(handler(req("Javed")),err=>err.code==="resource-exhausted");
  assert.equal(docs.size,1);
  assert.ok(![...docs.keys()][0].includes("198.51.100"));
}));
test("conversion cannot be enabled in the existing production project",()=>stage(async()=>{
  process.env.GOOGLE_CLOUD_PROJECT="kutchmuslimcommunity-12f45";
  process.env.KMC_TRANSLATION_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  const {db}=stubDb();
  const handler=factory.createBilingualSuggestionCallable({db,translator:async()=>"જાવેદ"});
  await assert.rejects(handler(req("Javed")),err=>err.code==="failed-precondition");
}));
test("Google Translate adapter requests explicit language pair and does not need an API key",async()=>{
  let call;
  const fetcher=async(url,options)=>{
    call={url,options};
    return {ok:true,json:async()=>({translations:[{translatedText:"જાવેદ"}]})};
  };
  const result=await factory.suggestTranslation({text:"Javed",sourceLanguage:"en",targetLanguage:"gu"},
    "kmc-bilingual-sandbox",fetcher,async()=>"bearer-token");
  assert.equal(result,"જાવેદ");
  assert.match(call.url,/translation\.googleapis\.com\/v3\/projects\/kmc-bilingual-sandbox/);
  assert.deepEqual(JSON.parse(call.options.body).contents,["Javed"]);
  assert.equal(JSON.parse(call.options.body).targetLanguageCode,"gu");
  assert.equal(call.options.headers.Authorization,"Bearer bearer-token");
});
