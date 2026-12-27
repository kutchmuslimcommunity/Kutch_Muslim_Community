"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");

// Injection stubs replace only the Firebase SDKs in these isolated tests.
class TestHttpsError extends Error {
  constructor(code, message) { super(message); this.code = code; }
}
const originalLoad = Module._load;
try {
  Module._load = function(name, parent, isMain) {
    if (name === "firebase-functions/v2/https") {
      return {onCall: (_options, fn) => fn, HttpsError: TestHttpsError};
    }
    if (name === "firebase-admin/auth") return {getAuth: () => ({})};
    if (name === "firebase-admin/firestore") {
      return {
        getFirestore: () => ({}),
        Timestamp: {
          now: () => ({toMillis: () => Date.now()}),
          fromMillis: millis => ({toMillis: () => millis})
        },
        FieldValue: {serverTimestamp: () => "SERVER_TIMESTAMP"}
      };
    }
    if (name === "firebase-admin/storage") return {getStorage: () => ({})};
    return originalLoad.call(this, name, parent, isMain);
  };
  var {createCensusSubmissionCallable} = require("./census_registration");
} finally {
  Module._load = originalLoad;
}

const jpeg = Buffer.from([0xff, 0xd8, 0x00, 0xff, 0xd9]);
const bilingual = (en, gu) => ({
  originalText: en, nameEn: en, nameGu: gu,
  sourceLanguage: "en", counterpartStatus: "manual"
});
function form(extra = {}) {
  return {
    memberId:"12345678", name:"Javed", surname:"Saiyad", dob:"12/05/1995",
    mobile:"9876543210", gender:"Male", bloodGroup:"B+", maritalStatus:"Married",
    hasDisability:"No", disabilityType:"", disabilityPercentage:"",
    contactForBloodDonation:"Yes", interestedInMarriage:"No", showPhotoInMatrimonial:"No",
    fatherName:"Ahmed", fatherSurname:"Saiyad", fatherAadhaar:"22345678", fatherMobile:"",
    isFatherAlive:"Yes", motherName:"Amina Saiyad", motherGivenName:"Amina",
    motherSurname:"Saiyad", motherAadhaar:"32345678", isMotherAlive:"Yes",
    husbandName:"", husbandSurname:"", husbandAadhaar:"",
    wifeName:"Fatima", wifeSurname:"Saiyad", wifeAadhaar:"42345678",
    brotherName:"", brotherMobile:"", taluka:"Bhuj", cityVillage:"Madhapar",
    samaj:"Saiyad", education:"B.A.", islamicQualification:"No", occupation:"Service",
    lookingForJob:"No", monthlyIncome:"20000 to 30000", isNri:"No",
    dependentIds:["32345678", "42345678"],
    dependentNamesById:{"32345678":"Amina Saiyad", "42345678":"Fatima Saiyad"},
    dependentGivenNamesById:{"32345678":"Amina", "42345678":"Fatima"},
    dependentSurnamesById:{"32345678":"Saiyad", "42345678":"Saiyad"},
    dependentRelationsById:{"32345678":"Mother", "42345678":"Wife"},
    dependentBilingualNamesById:{"42345678":bilingual("Fatima Saiyad", "ફાતિમા સૈયદ")},
    dependentBilingualGivenNamesById:{
      "32345678":bilingual("Amina", "અમીના"),
      "42345678":bilingual("Fatima", "ફાતિમા")
    },
    dependentBilingualSurnamesById:{
      "32345678":bilingual("Saiyad", "સૈયદ"),
      "42345678":bilingual("Saiyad", "સૈયદ")
    },
    bilingualFields:{
      surname:bilingual("Saiyad", "સૈયદ"),
      motherName:bilingual("Amina Saiyad", "અમીના સૈયદ"),
      motherGivenName:bilingual("Amina", "અમીના"),
      motherSurname:bilingual("Saiyad", "સૈયદ")
    },
    selectedCatalogIds:{}, otherValues:{}, directoryPermissionConfirmed:true,
    ...extra
  };
}

class TestDb {
  constructor() {this.docs = new Map();this.commitCount = 0;this.legacyDocsByMemberId = new Map();this.failAfterCommit = false;}
  collection(col) {
    return {
      doc: (id = "generated-identifier-for-test") => ({
        key:`${col}/${id}`, id,
        collection: sub => ({doc: dependentId => ({key:`${col}/${id}/${sub}/${dependentId}`, id:dependentId})}),
        get:async () => {
          const item = this.docs.get(`${col}/${id}`);
          return {exists:item !== undefined, get:key => item?.[key]};
        }
      }),
      where: (_field, _op, value) => ({limit: _n => ({query:true,value})})
    };
  }
  async runTransaction(work) {
    const writes = [];
    const snapshot = ref => {
      if (ref.query) {
        const entries = this.legacyDocsByMemberId.get(ref.value) || [];
        return {empty:entries.length === 0, docs:entries.map(item => ({data: () => item}))};
      }
      const item = this.docs.get(ref.key);
      return {exists:item !== undefined,data: () => item,get: name => item?.[name]};
    };
    const tx = {
      get: async ref => snapshot(ref),
      create: (ref, item) => writes.push({op:"create",ref,item}),
      set: (ref, item) => writes.push({op:"set",ref,item})
    };
    const result = await work(tx);
    for (const w of writes) {
      if (w.op === "create" && this.docs.has(w.ref.key)) throw Error("Already exists");
    }
    for (const w of writes) this.docs.set(w.ref.key,w.item);
    this.commitCount++;
    if (this.failAfterCommit) throw Error("response lost after commit");
    return result;
  }
}
class TestStorage {
  constructor(fail = false) {this.files = new Map();this.fail = fail;this.deleteCount=0;}
  bucket() {
    return {file:path => ({
      save:async bytes => {if(this.fail) throw Error("storage failure");this.files.set(path,Buffer.from(bytes));},
      delete:async () => {this.files.delete(path);this.deleteCount++;}
    })};
  }
}
function makeApp(storage = new TestStorage(), db = new TestDb()) {
  const handler = createCensusSubmissionCallable({db, storage, requireCompleteFields:true});
  return {handler,db,storage};
}
async function useStaging(fn) {
  const keys = ["GCLOUD_PROJECT", "KMC_CENSUS_STAGING_PROJECT_ID",
    "KMC_ENABLE_CENSUS_INTAKE_V2", "KMC_CENSUS_RATE_SALT"];
  const old = keys.map(k => process.env[k]);
  Object.assign(process.env, {
    GCLOUD_PROJECT:"kmc-isolated-staging", KMC_CENSUS_STAGING_PROJECT_ID:"kmc-isolated-staging",
    KMC_ENABLE_CENSUS_INTAKE_V2:"true", KMC_CENSUS_RATE_SALT:"x".repeat(40)
  });
  try {return await fn();}
  finally {keys.forEach((k, i) => old[i] === undefined ? delete process.env[k] : process.env[k]=old[i]);}
}
const request = data => ({data,rawRequest:{ip:"192.0.2.10"},auth:null});

test("V3 persists every submitted component, exact bilingual values, and photo before success", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  const result = await handler(request(form({photoJpegBase64:jpeg.toString("base64")})));
  assert.deepEqual([result.submitted,result.status,result.schemaVersion,result.photoUploaded],
    [true,"approved",3,true]);
  assert.equal(db.commitCount,1);
  const registry = db.docs.get("enterpriseCensusMembersV2/12345678");
  const intake = db.docs.get("enterpriseCensusSubmissionsV2/generated-identifier-for-test");
  const claim = db.docs.get("enterpriseMemberIdClaimsV2/12345678");
  assert.ok(registry && intake && claim);
  assert.equal(intake.member.motherGivenName,"Amina");
  assert.equal(registry.motherSurname,"Saiyad");
  assert.equal(registry.dependentGivenNamesById["42345678"],"Fatima");
  assert.equal(registry.dependentSurnamesById["42345678"],"Saiyad");
  assert.equal(registry.dependentNamesById["42345678"],"Fatima Saiyad");
  assert.equal(registry.dependentBilingualGivenNamesById["42345678"].nameGu,"ફાતિમા");
  assert.equal(registry.dependentBilingualSurnamesById["42345678"].nameGu,"સૈયદ");
  assert.equal(registry.bilingualFields.motherSurname.nameGu,"સૈયદ");
  assert.equal(intake.photoPath,registry.photoPath);
  assert.equal(intake.photoStatus,"storedPrivate");
  assert.deepEqual(storage.files.get(intake.photoPath),jpeg);
  assert.ok(db.docs.has("enterpriseCensusDiscoveryV3/blood_"+registry.discoveryId));
  assert.equal(registry.accountActivated,false);
  assert.equal(registry.verifiedIdentity,false);
}));

test("V3 rejects incomplete schema before storage or Firestore writes", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  const payload = form({photoJpegBase64:jpeg.toString("base64")});
  delete payload.dependentSurnamesById;
  await assert.rejects(handler(request(payload)), error => error.code === "invalid-argument");
  assert.equal(db.docs.size,0);
  assert.equal(storage.files.size,0);
}));

test("V3 rejects inconsistent names without saving any data", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  const payload = form({dependentSurnamesById:{"32345678":"Saiyad","42345678":"Other"}});
  await assert.rejects(handler(request(payload)), error => error.code === "invalid-argument");
  assert.equal(db.docs.size,0);
  assert.equal(storage.files.size,0);
}));

test("V3 photo failure never creates partial member, claim, or intake", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp(new TestStorage(true));
  await assert.rejects(handler(request(form({photoJpegBase64:jpeg.toString("base64")}))),
    error => error.code === "unavailable");
  assert.equal(db.commitCount,0);
  assert.equal(db.docs.size,0);
  assert.equal(storage.files.size,0);
}));

test("V3 cleans staged private photo when a duplicate ID blocks the transaction", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  db.docs.set("enterpriseCensusMembersV2/12345678",{memberId:"12345678",name:"Previous"});
  await assert.rejects(handler(request(form({photoJpegBase64:jpeg.toString("base64")}))),
    error => error.code === "already-exists");
  assert.equal(db.commitCount,0);
  assert.equal(storage.files.size,0);
  assert.equal(storage.deleteCount,1);
  assert.equal(db.docs.size,1);
}));

test("V3 submits without an optional photo and returns complete confirmation", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  const result = await handler(request(form()));
  assert.equal(result.photoUploaded,true);
  assert.equal(result.schemaVersion,3);
  assert.equal(storage.files.size,0);
  assert.equal(db.docs.get("enterpriseCensusMembersV2/12345678").photoPath,null);
  assert.equal(db.docs.get("enterpriseCensusSubmissionsV2/generated-identifier-for-test").photoStatus,"notProvided");
}));

test("V3 rejects live production project even with staging flags enabled", async () => {
  const {handler,db} = makeApp();
  const old = process.env.GCLOUD_PROJECT;
  process.env.GCLOUD_PROJECT = "kutchmuslimcommunity-12f45";
  try {
    await assert.rejects(handler(request(form())), error => error.code === "failed-precondition");
    assert.equal(db.docs.size,0);
  } finally {
    if (old === undefined) delete process.env.GCLOUD_PROJECT;
    else process.env.GCLOUD_PROJECT = old;
  }
});

test("V3 reconciles a confirmed commit after an ambiguous Firebase response", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  db.failAfterCommit = true;
  const result = await handler(request(form({photoJpegBase64:jpeg.toString("base64")})));
  assert.equal(result.submitted,true);
  assert.equal(result.photoUploaded,true);
  assert.equal(db.commitCount,1);
  assert.equal(storage.files.size,1);
  assert.equal(storage.deleteCount,0);
}));

test("V3 refuses deceased or wrong-gender dependent IDs and removes staged photo", async () => useStaging(async () => {
  for (const record of [{gender:"Male",isAlive:true},{gender:"Female",isAlive:false}]) {
    const {handler,db,storage} = makeApp();
    db.docs.set("enterpriseCensusMembersV2/42345678",record);
    await assert.rejects(
      handler(request(form({photoJpegBase64:jpeg.toString("base64")}))),
      error => error.code === "failed-precondition");
    assert.equal(db.commitCount,0);
    assert.equal(storage.files.size,0);
    assert.equal(storage.deleteCount,1);
    assert.equal(db.docs.size,1);
  }
}));

test("V3 refuses missing individual Gujarati draft instead of silently dropping it", async () => useStaging(async () => {
  const {handler,db} = makeApp();
  const data = form();
  delete data.dependentBilingualGivenNamesById["32345678"];
  await assert.rejects(handler(request(data)), error => error.code === "invalid-argument");
  assert.equal(db.commitCount,0);
}));

test("V3 checks legacy-only dependent gender without a census registry projection", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  db.legacyDocsByMemberId.set("42345678",[{gender:"Male",isAlive:true}]);
  await assert.rejects(handler(request(form({photoJpegBase64:jpeg.toString("base64")}))),
    error => error.code === "failed-precondition");
  assert.equal(db.commitCount,0);
  assert.equal(storage.files.size,0);
  assert.equal(storage.deleteCount,1);
}));

test("V3 rejects deceased legacy-only dependent even with an otherwise valid family form", async () => useStaging(async () => {
  const {handler,db,storage} = makeApp();
  db.legacyDocsByMemberId.set("42345678",[{gender:"Female",isAlive:false}]);
  await assert.rejects(handler(request(form({photoJpegBase64:jpeg.toString("base64")}))),
    error => error.code === "failed-precondition");
  assert.equal(db.commitCount,0);
  assert.equal(storage.files.size,0);
}));

test("V4 writes independent member fields and one private document per dependent atomically", async () => useStaging(async () => {
  const {handler, db} = makeApp();
  const input = form();
  const result = await handler(request(input));
  assert.equal(result.schemaVersion, 3); // Callable name is V3 for compatibility.
  assert.equal(result.storageSchemaVersion, 4);
  assert.equal(result.fieldWiseSaved, true);
  assert.equal(result.dependentRecordsSaved, 2);
  assert.equal(db.commitCount, 1);

  const member = db.docs.get("enterpriseCensusMembersV4/12345678");
  assert.ok(member, "Canonical field-wise document must exist");
  for (const key of ["name","surname","dob","mobile","gender","fatherName","fatherSurname",
    "fatherAadhaar","motherName","motherGivenName","motherSurname","motherAadhaar",
    "wifeName","wifeSurname","wifeAadhaar","bloodGroup","education","islamicQualification",
    "occupation","monthlyIncome","lookingForJob","taluka","cityVillage","samaj",
    "contactForBloodDonation", "directoryPermissionConfirmed"]) {
    assert.equal(member[key],input[key], `Independent top-level field ${key} persisted`);
  }
  assert.equal(member.motherSurname_gujarati,"સૈયદ");
  assert.equal(member.surname_gujarati,"સૈયદ");
  assert.equal(member.surname_english,"Saiyad");
  assert.equal(member.dependentCount,2);
  assert.deepEqual(member.dependentMemberIds,["32345678","42345678"]);
  const wife = db.docs.get("enterpriseCensusMembersV4/12345678/dependents/42345678");
  assert.equal(wife.memberId,"42345678");
  assert.equal(wife.relationship,"Wife");
  assert.equal(wife.givenName,"Fatima");
  assert.equal(wife.surname,"Saiyad");
  assert.equal(wife.fullName,"Fatima Saiyad");
  assert.equal(wife.givenName_gujarati,"ફાતિમા");
  assert.equal(wife.surname_gujarati,"સૈયદ");
  assert.equal(wife.parentMemberId,"12345678");
  assert.ok(db.docs.get("enterpriseCensusMembersV4/12345678/dependents/32345678"));
  assert.ok(db.docs.get("enterpriseCensusMembersV2/12345678"),
    "Old readers still see the V2 compatibility document");
}));

test("V4 preserves each custom catalog entry and selected catalog ID as separate fields", async () => useStaging(async () => {
  const {handler,db} = makeApp();
  const input = form({
    selectedCatalogIds:{samaj:"saiyad_id",cityVillage:"madhapar_id"},
    otherValues:{education:{originalText:"Custom Education",nameEn:"Custom Education",
      nameGu:"વિશિષ્ટ શિક્ષણ",sourceLanguage:"en",scope:""}}
  });
  const result = await handler(request(input));
  assert.equal(result.storageSchemaVersion,4);
  const member = db.docs.get("enterpriseCensusMembersV4/12345678");
  assert.equal(member.catalog_samaj_id,"saiyad_id");
  assert.equal(member.catalog_cityVillage_id,"madhapar_id");
  assert.equal(member.custom_education_originalText,"Custom Education");
  assert.equal(member.custom_education_nameGu,"વિશિષ્ટ શિક્ષણ");
  assert.equal(member.custom_education_sourceLanguage,"en");
}));

test("V4 child surname must exactly match registrant surname", async () => useStaging(async () => {
  const {handler,db} = makeApp();
  const good = form({
    dependentIds:["52345678"],
    dependentNamesById:{"52345678":"Sameer Saiyad"},
    dependentGivenNamesById:{"52345678":"Sameer"},
    dependentSurnamesById:{"52345678":"Saiyad"},
    dependentRelationsById:{"52345678":"Son"},
    dependentBilingualNamesById:{},
    dependentBilingualGivenNamesById:{"52345678":bilingual("Sameer","સમિર")},
    dependentBilingualSurnamesById:{"52345678":bilingual("Saiyad","સૈયદ")}
  });
  assert.equal((await handler(request(good))).fieldWiseSaved,true);
  assert.equal(db.docs.get("enterpriseCensusMembersV4/12345678/dependents/52345678").surname,"Saiyad");
  const {handler:handler2,db:db2} = makeApp();
  const wrong = {...good,
    dependentNamesById:{"52345678":"Sameer Patel"},
    dependentSurnamesById:{"52345678":"Patel"},
    dependentBilingualSurnamesById:{"52345678":bilingual("Patel","પટેલ")}
  };
  await assert.rejects(handler2(request(wrong)),e => e.code === "invalid-argument");
  assert.equal(db2.docs.size,0);
}));

test("Live project needs explicit field-wise production opt-in; legacy V2 never unlocked", async () => {
  const keys = ["GCLOUD_PROJECT","KMC_CENSUS_PRODUCTION_PROJECT_ID",
    "KMC_ENABLE_CENSUS_INTAKE_V4_PRODUCTION","KMC_CENSUS_RATE_SALT",
    "KMC_ENABLE_CENSUS_INTAKE_V2","KMC_CENSUS_STAGING_PROJECT_ID"];
  const prior = keys.map(k => process.env[k]);
  try {
    Object.assign(process.env, {
      GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",
      KMC_CENSUS_PRODUCTION_PROJECT_ID:"kutchmuslimcommunity-12f45",
      KMC_ENABLE_CENSUS_INTAKE_V4_PRODUCTION:"true",
      KMC_CENSUS_RATE_SALT:"x".repeat(40),
      KMC_ENABLE_CENSUS_INTAKE_V2:"false",
      KMC_CENSUS_STAGING_PROJECT_ID:"some-staging"
    });
    const db = new TestDb();
    const enabled = makeApp(new TestStorage(), db);
    const result = await enabled.handler(request(form()));
    assert.equal(result.storageSchemaVersion,4);
    const oldHandler = createCensusSubmissionCallable({db:new TestDb(),storage:new TestStorage()});
    await assert.rejects(oldHandler(request(form())),e => e.code === "failed-precondition");
  } finally {
    keys.forEach((k,i) => prior[i] === undefined ? delete process.env[k] : process.env[k] = prior[i]);
  }
});

test("V4 duplicate check catches orphan V4 record without overwriting", async () => useStaging(async () => {
  const {handler,db} = makeApp();
  db.docs.set("enterpriseCensusMembersV4/12345678",{name:"Existing"});
  await assert.rejects(handler(request(form())),e => e.code === "already-exists");
  assert.equal(db.commitCount,0);
  assert.equal(db.docs.get("enterpriseCensusMembersV4/12345678").name,"Existing");
}));


test("V34.8 ordinary informed registration authorizes photo only when job seeking and photo supplied", async () => useStaging(async () => {
 for(const [version,job,photo,expected] of [[1,"Yes",true,true],[undefined,"Yes",true,undefined],[1,"No",true,undefined],[1,"Yes",false,undefined]]) {
  const {handler,db}=makeApp();
  const input=form({lookingForJob:job,...(version===1?{jobsPhotoDisclosureVersion:1}:{}),...(photo?{photoJpegBase64:jpeg.toString("base64")}:{})});
  await handler(request(input));
  for(const collection of ["enterpriseCensusMembersV2","enterpriseCensusMembersV4"]) assert.equal(db.docs.get(`${collection}/12345678`).jobsRegistrationPhotoAuthorized,expected);
 }
}));
