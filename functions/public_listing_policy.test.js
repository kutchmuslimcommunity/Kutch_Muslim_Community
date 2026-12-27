"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const {parsePageRequest, publicListing, matchesFilters, bookingPayload, validBookingTime, bookingTimeMs, pageBudgetDecision, stagingAllowed} = require("./public_listing_policy");
const owner = {uid: "memberuid_1234", memberId: "12345678", accountStatus: "active", accountActivated: true,
  phoneOwnershipVerified: true, bloodGroup: "O+", dob: "01/01/1990", mobile: "9876543210",
  contactForBloodDonation: "Yes",
  bloodDonorListingConsent: "Yes", professionalListingConsent: "Yes",
  bloodDonorPhoneConsent: "Yes", professionalPhoneConsent: "Yes"};
const blood = {category: "blood", status: "active", approved: true, publicListingConsent: true,
  ownerUid: owner.uid, memberId: owner.memberId, name: "Test Person", bloodGroup: "O+", taluka: "Bhuj",
  phone: "9876543210", publicPhoneConsent: true, dob: "01/01/1990", documentPath: "secret"};

test("pagination requires recognized category and bounded cursor", () => {
  assert.equal(parsePageRequest({category: "blood", limit: 20}).category, "blood");
  for (const x of [{category: "users"}, {category: "job", limit: 500},
    {category: "job", cursor: "a/b"}, {category: "job", injected: true},
    {category: "job", bloodGroup: "O+"}]) assert.equal(parsePageRequest(x), null);
});
test("only approved, active and explicitly opted-in records are available", () => {
  assert.ok(publicListing(blood, "listing_123", "blood", owner));
  assert.equal(publicListing({...blood, approved: false}, "listing_123", "blood", owner), null);
  assert.equal(publicListing({...blood, status: "pending"}, "listing_123", "blood", owner), null);
  assert.equal(publicListing({...blood, publicListingConsent: false}, "listing_123", "blood", owner), null);
  assert.equal(publicListing({...blood, ownerUid: "different"}, "listing_123", "blood", owner), null);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, bloodDonorListingConsent: "No"}), null);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, suspended: true}), null);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, accountActivated: false}), null);
});
test("blood directory returns allowlisted fields, never private profile data", () => {
  const out = publicListing(blood, "listing_123", "blood", owner);
  assert.equal(out.name, "Test Person");
  assert.equal(out.bloodGroup, "O+");
  assert.ok(!Object.hasOwn(out, "dob"));
  assert.ok(!Object.hasOwn(out, "documentPath"));
  assert.ok(!Object.hasOwn(out, "memberId"));
  assert.ok(!Object.hasOwn(out, "ownerUid"));
});
test("contact phone requires both owner and projection consent", () => {
  assert.equal(publicListing({...blood, publicPhoneConsent: false}, "listing_123", "blood", owner).phone, undefined);
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, bloodDonorPhoneConsent: "No"}).phone, undefined);
  assert.equal(publicListing(blood, "listing_123", "blood", owner).phone, "9876543210");
});
test("curated ambulance and job records do not expose arbitrary fields", () => {
  const ambulance = {category: "ambulance", approved: true, status: "active", publicListingConsent: true,
    serviceName: "Emergency Ambulance", publicPhoneConsent: true, phone: "9876543210", privateNotes: "secret"};
  const x = publicListing(ambulance, "vehicle_1", "ambulance");
  assert.equal(x.serviceName, "Emergency Ambulance");
  assert.equal(x.privateNotes, undefined);
  const job = {...ambulance, category: "job", title: "Driver", type: "Full-time"};
  assert.equal(publicListing(job, "job_1", "job").title, "Driver");
});
test("filters match exact fields", () => {
  assert.equal(matchesFilters({taluka: "Bhuj", bloodGroup: "O+"}, {taluka: "Bhuj", bloodGroup: "O+"}), true);
  assert.equal(matchesFilters({taluka: "Bhuj"}, {taluka: "Anjar"}), false);
});
test("booking payload rejects missing fields, invalid times and injected owner/status", () => {
  const requested = new Date(Date.now() + 330 * 60000 + 3600000).toISOString().slice(0,16).replace("T", " ");
  const x = {serviceId: "ambulance_1", requestId: "12345678-1234-1234-1234-123456789abc", patientName: "A",
    mobile: "9876543210", pickupLocation: "Bhuj", dropLocation: "Hospital", requiredDateTime: requested};
  assert.equal(bookingPayload(x).serviceId, "ambulance_1");
  for (const bad of [{...x, uid: "hijack"}, {...x, serviceId: "abc/xyz"},
    {...x, mobile: "1111111111"}, {...x, pickupLocation: ""}, {...x, requestId: "guess"},
    {...x, requiredDateTime: "tomorrow"}, {...x, requiredDateTime: "2099-01-01 00:00"}]) {
    assert.equal(bookingPayload(bad), null);
  }
});
test("production project remains forbidden even with feature flag", () => {
  const prod = {GCLOUD_PROJECT: "kutchmuslimcommunity-12f45", KMC_ENABLE_PUBLIC_LISTINGS_V2: "true",
    KMC_LISTINGS_STAGING_PROJECT_ID: "kutchmuslimcommunity-12f45"};
  assert.equal(stagingAllowed(prod), false);
  assert.equal(stagingAllowed({...prod, GCLOUD_PROJECT: "kmc-stage", KMC_LISTINGS_STAGING_PROJECT_ID: "kmc-stage"}), true);
});

test("bounded read budget protects directory costs", () => {
  assert.deepEqual(pageBudgetDecision({}, 1_000_000), {startMs:1_000_000,count:1});
  assert.equal(pageBudgetDecision({startMs:1_000_000,count:60},1_000_010),null);
  assert.equal(pageBudgetDecision({startMs:1_000_000,count:60},2_000_000).count,1);
});

test("blood donors must be adults and shared phone must be canonical", () => {
  assert.equal(publicListing(blood, "listing_123", "blood", {...owner, dob:"01/01/2012"}), null);
  assert.equal(publicListing({...blood, phone:"9999999999"}, "listing_123", "blood", owner).phone, undefined);
  assert.ok(publicListing(blood, "listing_123", "blood", owner).age >= 18);
});

test("lawyer and legal-aid listings have distinct exact categories and owner consent", () => {
  const base={...blood,category:"lawyer",bloodGroup:undefined,
    specialization:"Civil Law",organisation:"Approved law office",privateNotes:"secret"};
  const lawyer=publicListing(base,"lawyer_1","lawyer",owner);
  assert.equal(parsePageRequest({category:"lawyer",limit:20}).category,"lawyer");
  assert.equal(lawyer.category,"lawyer");
  assert.equal(lawyer.specialization,"Civil Law");
  assert.equal(lawyer.privateNotes,undefined);
  assert.equal(publicListing(base,"lawyer_1","legal",owner),null);
  assert.equal(publicListing({...base,category:"legal"},"legal_1","lawyer",owner),null);
  assert.equal(publicListing(base,"lawyer_1","lawyer",{...owner,professionalListingConsent:"No"}),null);
  assert.equal(publicListing({...base,approved:false},"lawyer_1","lawyer",owner),null);
});
test("professional phone only displays when matching owner verified registered phone and two consents", () => {
  const pro={...blood,category:"lawyer",bloodGroup:undefined};
  assert.equal(publicListing(pro,"lawyer_1","lawyer",owner).phone,owner.mobile);
  assert.equal(publicListing({...pro,phone:"9999999999"},"lawyer_1","lawyer",owner).phone,undefined);
  assert.equal(publicListing({...pro,publicPhoneConsent:false},"lawyer_1","lawyer",owner).phone,undefined);
  assert.equal(publicListing(pro,"lawyer_1","lawyer",{...owner,professionalPhoneConsent:"No"}).phone,undefined);
});

// Dates are always real calendar dates in Indian Standard Time. These checks
// prevent an "approved" UI result based on an ambiguous or expired booking.
test("strict India-local appointment time rejects impossible and stale dates", () => {
  const now = Date.UTC(2026, 10, 15, 6, 0); // 15 Nov 2026, 11:30 IST
  assert.equal(validBookingTime("2026-11-15 12:00", now), true);
  assert.equal(bookingTimeMs("2026-11-15 11:30"), now);
  for (const value of ["tomorrow", "15/11/2026", "2026-02-29 12:00",
    "2026-11-31 12:00", "2026-11-15 24:00", "2026-11-15 11:60",
    "2026-11-15T12:00", "2026-11-15 10:30", "2027-01-01 12:00"]) {
    assert.equal(validBookingTime(value, now), false, value);
  }
  assert.equal(validBookingTime("2024-02-29 12:00", Date.UTC(2024,1,29,5,0)), true);
});
test("booking rejects hidden metadata and accidental truncation changes", () => {
  const now = Date.UTC(2026,10,15,6,0);
  const good = {serviceId:"ambulance_1",requestId:"12345678-1234-1234-1234-123456789abc",
    patientName:"Patient",mobile:"9876543210",pickupLocation:"Bhuj",
    dropLocation:"Hospital",requiredDateTime:"2026-11-15 12:00"};
  assert.ok(bookingPayload(good,now));
  assert.equal(bookingPayload({...good,requiredDateTime:"2026-11-14 12:00"},now),null);
  assert.equal(bookingPayload({...good,uid:"admin"},now),null);
  assert.equal(bookingPayload({...good,patientName:"a".repeat(121)},now),null);
  assert.equal(bookingPayload({...good,pickupLocation:"A\u0000B"},now),null);
  assert.equal(bookingPayload({...good,notes:"a".repeat(301)},now),null);
});
