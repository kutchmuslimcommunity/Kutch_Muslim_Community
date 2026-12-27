"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {discoverFamilyComponent} = require("./family_tree_discovery");

const docs = {
  "31415926": {memberId:"31415926",gender:"Male",status:"approved",
    fatherAadhaar:"98765432", wifeAadhaar:"27182818",
    dependentsPendingMemberIds:["16180339"],dependentRelationsById:{"16180339":"Son"}},
  "27182818": {memberId:"27182818",gender:"Female",status:"approved",husbandAadhaar:"31415926",
    fatherAadhaar:"44443333",motherName:"Only a name"},
  "16180339": {memberId:"16180339",gender:"Male",status:"approved",fatherAadhaar:"31415926"},
  "98765432": {memberId:"98765432",gender:"Male",status:"approved"},
  "44443333": {memberId:"44443333",gender:"Male",status:"approved"},
  "11112222": {memberId:"11112222",gender:"Male",status:"approved",fatherAadhaar:"98765432"},
  "33334444": {memberId:"33334444",gender:"Female",status:"approved",fatherAadhaar:"11112222"},
  "55556666": {memberId:"55556666",gender:"Female",status:"approved",motherAadhaar:"33334444"}
};

function fake(overrides = {}) {
  const reads = [];
  const records = {...docs, ...overrides};
  return {
    reads,
    root: records["31415926"],
    findRelative: async memberId => { reads.push(memberId); return records[memberId] || null; },
    reverseConnections: async memberId => Object.values(records)
      .filter(row => row.memberId !== memberId &&
        [row.fatherAadhaar,row.motherAadhaar,row.husbandAadhaar,row.wifeAadhaar].includes(memberId))
      .map(row => row.memberId)
  };
}

test("discovers a connected multi-generation branch via forward and reverse ID links", async () => {
  const f = fake();
  const result = await discoverFamilyComponent(f);
  assert.equal(result.truncated,false);
  assert.deepEqual(result.records.map(row => row.memberId).sort(), Object.keys(docs).sort());
  assert.equal(result.records.find(row => row.memberId === "31415926").wifeAadhaar,"27182818");
  assert.equal(f.reads.length, 7);
});

test("same names never create family links without IDs", async () => {
  const f = fake({"33334444":{memberId:"33334444",name:"Duplicate name",status:"approved"},
    "99998888":{memberId:"99998888",name:"Duplicate name",status:"approved"}});
  const result = await discoverFamilyComponent(f);
  assert.equal(result.records.some(row => row.memberId === "99998888"),false);
});

test("privacy-opted-out record is not expanded as a parent or bridge", async () => {
  const f = fake({"11112222":{...docs["11112222"],familyTreeSharingConsent:"No"}});
  const result = await discoverFamilyComponent(f);
  assert.equal(result.records.some(row => row.memberId === "11112222"),false);
  assert.equal(result.records.some(row => row.memberId === "33334444"),false);
});

test("bounded family response clearly reports truncation instead of silently losing relatives", async () => {
  const f = fake();
  const result = await discoverFamilyComponent(f,{maxRecords:3,reverseBudget:4});
  assert.equal(result.truncated,true);
  assert.ok(result.records.length <= 3);
});

test("reverse indexed query caps are explicitly reported as incomplete", async () => {
  const f = fake();
  f.reverseConnections = async memberId => memberId === f.root.memberId
    ? {ids:[],incomplete:true} : {ids:[],incomplete:false};
  const result = await discoverFamilyComponent(f);
  assert.equal(result.truncated,true);
});

test("does not accept a returned record under the wrong Member ID", async () => {
  const f = fake();
  f.findRelative = async () => ({memberId:"99998888",status:"approved"});
  const result = await discoverFamilyComponent(f);
  assert.deepEqual(result.records.map(row => row.memberId),[f.root.memberId]);
});

test("multi-pass discovery loads an ID chain substantially beyond the old 30-record limit", async () => {
  const ids = Array.from({length: 75}, (_,n) => String(81000000+n));
  const records = Object.fromEntries(ids.map((key, i) => [key, {
    memberId:key, status:"approved", ...(i + 1 < ids.length ? {fatherAadhaar: ids[i+1]} : {})
  }]));
  const result = await discoverFamilyComponent({
    root: records[ids[0]],
    findRelative: async key => records[key] || null,
    reverseConnections: async key => ids.filter(other => records[other].fatherAadhaar === key)
  });
  assert.equal(result.records.length, ids.length);
  assert.ok(result.records.every(row => /^[0-9]{8}$/.test(row.memberId)));
});
