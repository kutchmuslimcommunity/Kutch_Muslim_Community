"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {validateBilingualEntry, validateBilingualMap} = require("./bilingual_entry_policy");
const {feedbackRequest, ownerTicket} = require("./member_feedback_policy");
const {bookingPayload} = require("./public_listing_policy");
const {validPollCreation, publicPoll, pollState} = require("./polls_policy");

const en = (text, gu) => ({originalText: text, nameEn: text, nameGu: gu,
  sourceLanguage: "en", counterpartStatus: "manual"});
const gu = (text, english) => ({originalText: text, nameEn: english, nameGu: text,
  sourceLanguage: "gu", counterpartStatus: "suggested"});

const futureIndiaTime = new Date(Date.now() + 330 * 60000 + 3600000)
  .toISOString().slice(0,16).replace("T", " ");
const booking = {serviceId:"ambulance_1", requestId:"12345678-1234-1234-1234-123456789abc",
  patientName:"Patient One", mobile:"9876543210", pickupLocation:"Bhuj",
  dropLocation:"Hospital", requiredDateTime:futureIndiaTime, notes:"Needs help"};

test("private bilingual validator accepts both scripts with unchanged original", () => {
  assert.deepEqual(validateBilingualEntry(en("Patient One", "પેશન્ટ વન"),"Patient One",120),
    en("Patient One", "પેશન્ટ વન"));
  assert.deepEqual(validateBilingualEntry(gu("ભુજ", "Bhuj"),"ભુજ",120), gu("ભુજ", "Bhuj"));
});
test("rejects forged keys and a counterpart in the wrong language", () => {
  assert.equal(validateBilingualEntry({...en("Bhuj", "ભુજ"), role:"Admin"},"Bhuj",120),null);
  assert.equal(validateBilingualEntry(en("Bhuj", "Bhuj"),"Bhuj",120),null);
  assert.equal(validateBilingualEntry(en("Bhuj", "ભુજ"),"Other",120),null);
  assert.equal(validateBilingualEntry({...en("Bhuj", "ભુજ"), counterpartStatus:"verified"},"Bhuj",120),null);
  assert.equal(validateBilingualMap({phone:en("Phone", "ફોન")},{phone:"Phone"},{message:120}),null);
});
test("legacy feedback request remains unchanged and spoofed identity is rejected", () => {
  assert.deepEqual(feedbackRequest({category:"Suggestion",message:"Please improve help"}),
    {category:"Suggestion",message:"Please improve help"});
  assert.equal(feedbackRequest({category:"Suggestion",message:"Please improve help",uid:"someone"}),null);
});
test("feedback accepts a reviewed Gujarati counterpart and preserves original", () => {
  const message="Please improve the help directory";
  const bilingualFields={message:en(message,"મદદની યાદી સુધારો")};
  const parsed=feedbackRequest({category:"Suggestion",message,bilingualFields});
  assert.deepEqual(parsed.bilingualFields,bilingualFields);
  assert.equal(feedbackRequest({category:"Suggestion",message,
    bilingualFields:{message:en("Different", "અલગ")}}),null);
});
test("private feedback history safely returns only matching multilingual owner message", () => {
  const message="Please improve the help directory";
  const record={userId:"owner",category:"Suggestion",status:"New",message,
    bilingualFields:{message:en(message,"મદદની યાદી સુધારો")},internalNotes:"private"};
  const ticket=ownerTicket(record,"ticket-01","owner");
  assert.deepEqual(ticket.bilingualFields,record.bilingualFields);
  assert.equal(ticket.internalNotes,undefined);
  assert.equal(ownerTicket({...record,message:"CHANGED"},"ticket-01","owner").bilingualFields,undefined);
});
test("ambulance booking preserves canonical contact and private bilingual fields", () => {
  const data=bookingPayload({...booking,bilingualFields:{patientName:en("Patient One","દર્દી એક"),
    pickupLocation:en("Bhuj","ભુજ")}});
  assert.ok(data);
  assert.equal(data.mobile,"9876543210");
  assert.equal(data.bilingualFields.patientName.nameGu,"દર્દી એક");
  assert.equal(bookingPayload({...booking,bilingualFields:{mobile:en("9876543210","ફોન")}}),null);
  assert.equal(bookingPayload({...booking,bilingualFields:{patientName:en("Wrong","ખોટું")}}),null);
});
test("polls use original option keys for voting even with Gujarati display metadata", () => {
  const now=Date.now();
  const input={question:"Which location?",options:["Bhuj","Anjar"],
    audienceType:"everyone",audienceValue:"", startAtMs:now,
    endAtMs:now+86400000, anonymous:true,showResultsBeforeClose:false,
    bilingualFields:{question:en("Which location?","કયું સ્થળ?")},
    optionTranslations:{Bhuj:en("Bhuj","ભુજ"),Anjar:en("Anjar","અંજાર")}};
  const created=validPollCreation(input,now);
  assert.ok(created);
  const state=pollState(created,{uid:"someone"},false,now+100);
  const displayed=publicPoll("poll01",created,state);
  assert.equal(displayed.optionTranslations.Bhuj.nameGu,"ભુજ");
  assert.deepEqual(displayed.options,["Bhuj","Anjar"]);
  assert.equal(validPollCreation({...input,optionTranslations:{Other:en("Other","બીજું")}},now),null);
});
test("legacy polls remain valid and invalid stored translation metadata is omitted", () => {
  const now=Date.now();
  const created=validPollCreation({question:"Choose",options:["Yes","No"],
    audienceType:"everyone",audienceValue:"",startAtMs:now,endAtMs:now+99999,
    anonymous:false,showResultsBeforeClose:false},now);
  const state=pollState(created,{},false,now+100);
  assert.ok(publicPoll("poll02",created,state));
  assert.equal(publicPoll("poll02",{...created,optionTranslations:{Yes:en("Wrong","ખોટું")}},state).optionTranslations,undefined);
});

test("multiline feedback remains valid in both language variants", () => {
  const message = "First line\nSecond line";
  const value = en(message, "પ્રથમ પંક્તિ\nબીજી પંક્તિ");
  assert.deepEqual(validateBilingualEntry(value, message, 2000), value);
});
