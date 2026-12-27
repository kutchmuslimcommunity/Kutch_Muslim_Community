"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {
  memberMetrics, ageAt, nextBirthdayDate, dimensionsOf, rollupsFor,
  rollupKey, shardFor, parseFilters, deltaFor, sanitizeStats
} = require("./community_statistics_policy");
const today = new Date("2026-11-10T06:00:00Z");
const adult = { memberId:"12345678", name:"Person", dob:"10/11/1990",
  taluka:"Bhuj", cityVillage:"Madhapar", samaj:"Saiyad", gender:"Female",
  occupation:"Unemployed", education:"B.A.", maritalStatus:"Divorced",
  monthlyIncome:"Do Not Want to Disclose", incomeDisclosureStatus:"undisclosed",
  hasDisability:"No", islamicQualification:"No", lookingForJob:"Yes"};
const child = {...adult, dob:"11/11/2010", maritalStatus:"Single", occupation:"Student", monthlyIncome:"No Income"};

test("India-local exact birthdays, leap years, invalid dates", () => {
  assert.equal(ageAt("10/11/2008",today),18);
  assert.equal(ageAt("11/11/2008",today),17);
  assert.equal(ageAt("31/02/1998",today),null);
  assert.equal(ageAt("2020-02-29",today),6);
  assert.equal(nextBirthdayDate("10/11/2008",today),"2027-11-10");
  assert.equal(nextBirthdayDate("29/02/2000",today),"2027-03-01");
});
test("no-income children are not poor or unemployed adults", () => {
  const m=memberMetrics(child,today);
  assert.equal(m.under18,1);
  assert.equal(m.unemployed,0);
  assert.equal(m.lowReportedIncome,0);
  assert.equal(m.noIncomeAdult,0);
  assert.equal(m.singleAdult,0);
  assert.equal(m.unmarriedWidowDivorced,0);
});
test("income undisclosed never becomes above-30k or poor", () => {
  const m=memberMetrics(adult,today);
  assert.equal(m.incomeUndisclosedAdult,1);
  assert.equal(m.lowReportedIncome,0);
  assert.equal(m.above10kIncomeAdult,0);
  assert.equal(m.unemployed,1);
  assert.equal(m.jobSeeking,1);
});
test("low-income tally is a reported bracket, not no personal income", () => {
  assert.equal(memberMetrics({...adult, monthlyIncome:"₹6,000 - ₹10,000", incomeDisclosureStatus:"disclosed"},today).lowReportedIncome,1);
  assert.equal(memberMetrics({...adult, monthlyIncome:"No Income", incomeDisclosureStatus:"disclosed"},today).lowReportedIncome,0);
});
test("unknown education stays unknown, never uneducated", () => {
  const metrics = memberMetrics({...adult, education:""},today);
  assert.equal(metrics.educationUnknown,1);
  assert.equal(metrics.uneducated,0);
  const reported = memberMetrics({...adult, education:"Uneducated"},today);
  assert.equal(reported.uneducated,1);
});
test("widowed, divorced and single are only counted for adults", () => {
  const m=memberMetrics(adult,today);
  assert.equal(m.divorced,1);
  assert.equal(m.unmarriedWidowDivorced,1);
  assert.equal(memberMetrics(child,today).unmarriedWidowDivorced,0);
});
test("islamic qualification no/unknown/other without custom is not an education count", () => {
  assert.equal(memberMetrics({...adult, islamicQualification:"No"},today).islamicEducation,0);
  assert.equal(memberMetrics({...adult, islamicQualification:"Other"},today).islamicEducation,0);
  assert.equal(memberMetrics({...adult, islamicQualification:"Hafiz / Hafiza (حافظ / حافظة)"},today).islamicEducation,1);
});
test("suspended deleted blocked or deceased records excluded", () => {
  for (const change of [{suspended:true},{deleted:true},{isAlive:"No"},{accountStatus:"blocked"},{memberId:"bad"}]) {
    assert.equal(memberMetrics({...adult,...change},today),null);
  }
});
test("deceased never count in Community Population or any demographic", () => {
  const before = {dimensions:dimensionsOf(adult), metrics:memberMetrics(adult, today)};
  assert.equal(before.metrics.total, 1);
  for (const change of [
    {isAlive:false}, {isDeceased:true}, {lifeStatus:"deceased"},
    {accountStatus:"deceased"}, {deathDate:"10/11/2026"},
    {dateOfDeath:"2026-11-10"}, {deceasedAt:today}, {isAlive:"અવસાન પામેલ"}
  ]) {
    assert.equal(memberMetrics({...adult,...change}, today), null);
  }
  const after = memberMetrics({...adult, isAlive:false, deathDate:"10/11/2026"}, today);
  assert.equal(after, null);
  const changes = deltaFor(before, null);
  assert.equal(changes.get(rollupKey({})).total, -1);
  assert.equal(changes.get(rollupKey({taluka:"bhuj"})).female, -1);
  const restored = deltaFor(null, before);
  assert.equal(restored.get(rollupKey({})).total, 1);
  // Family status refers to relatives, not the registered member's own life.
  assert.equal(memberMetrics({...adult, isFatherAlive:"No"}, today).total, 1);
});

test("filters must include taluka if city chosen", () => {
  assert.deepEqual(parseFilters({taluka:"Bhuj",city:"Madhapar",samaj:" Saiyad ",gender:"Female"}),
    {taluka:"bhuj",city:"madhapar",samaj:"saiyad",gender:"female"});
  assert.throws(()=>parseFilters({city:"Madhapar"}));
  assert.throws(()=>parseFilters({taluka:"x".repeat(125)}));
});
test("all 16 filter combinations use consistent hashes", () => {
  const dimensions=dimensionsOf(adult);
  assert.equal(rollupsFor(dimensions).length,16);
  const keys=rollupsFor(dimensions);
  assert.ok(keys.includes(rollupKey({taluka:"bhuj",city:"madhapar"})));
  assert.ok(keys.includes(rollupKey({})));
  assert.equal(shardFor("userA"),shardFor("userA"));
});
test("dimension change reverses old counters and adds new with no double counting", () => {
  const previous = {dimensions:dimensionsOf(adult),metrics:memberMetrics(adult,today)};
  const nextData={...adult, cityVillage:"Bhuj"};
  const next={dimensions:dimensionsOf(nextData),metrics:memberMetrics(nextData,today)};
  const diffs=deltaFor(previous,next);
  assert.ok(diffs.get(rollupKey({taluka:"bhuj",city:"madhapar"})).total===-1);
  assert.ok(diffs.get(rollupKey({taluka:"bhuj",city:"bhuj"})).total===1);
  assert.equal(diffs.has(rollupKey({})),false);
  assert.equal(deltaFor(previous,previous).size,0);
});
test("small group and rare sensitive counts are withheld, never published as zero", () => {
  const hidden=sanitizeStats({total:12, disabled:1, male:7});
  assert.equal(hidden.total,12);
  assert.equal(hidden.disabled,null);
  assert.equal(hidden.male,null);
  const shown=sanitizeStats({total:100,disabled:1, unemployed:8, male:80});
  assert.equal(shown.disabled,null);
  assert.equal(shown.unemployed,8);
  assert.equal(shown.male,80);
});
