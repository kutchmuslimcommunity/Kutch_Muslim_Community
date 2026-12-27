
"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");

const {
  censusDiscovery,
  parseDirectoryRequest,
  directoryOutput
} = require("./census_directory_policy");

const member = {
  memberId: "12345678",
  discoveryId: "0123456789abcdef01234567",
  status: "approved",
  accountStatus: "censusOnly",
  accountActivated: false,
  phoneOwnershipVerified: false,
  directoryPermissionConfirmed: true,
  name: "Test",
  surname: "Member",
  dob: "01/01/1995",
  mobile: "9876543210",
  gender: "Female",
  bloodGroup: "B+",
  samaj: "Community",
  taluka: "Bhuj",
  cityVillage: "Bhuj",
  occupation: "Teacher",
  education: "Graduate",
  maritalStatus: "Single",
  contactForBloodDonation: "Yes",
  interestedInMarriage: "Yes",
  lookingForJob: "Yes",
  fatherMobile: "9123456789",
  monthlyIncome: "Private"
};

const today = new Date(
  "2026-11-16T00:00:00Z"
);

test(
  "All Yes choices work before account activation",
  () => {
    for (
      const type of [
        "blood",
        "career",
        "matrimonial"
      ]
    ) {
      const record =
        censusDiscovery(
          member,
          type,
          today
        );

      assert.ok(record);
      assert.equal(
        record.phone,
        member.mobile
      );

      assert.equal(
        record.verified,
        false
      );

      const safe =
        directoryOutput(record);

      assert.ok(safe);

      assert.equal(
        Object.hasOwn(
          safe,
          "sourceMemberId"
        ),
        false
      );

      for (
        const key of [
          "fatherMobile",
          "monthlyIncome",
          "dob",
          "fatherAadhaar"
        ]
      ) {
        assert.equal(
          Object.hasOwn(
            record,
            key
          ),
          false
        );
      }
    }
  }
);

test(
  "No, withdrawn declaration and blocked records are excluded",
  () => {
    assert.equal(
      censusDiscovery(
        {
          ...member,
          contactForBloodDonation: "No"
        },
        "blood",
        today
      ),
      null
    );

    assert.equal(
      censusDiscovery(
        {
          ...member,
          lookingForJob: "No"
        },
        "career",
        today
      ),
      null
    );

    assert.equal(
      censusDiscovery(
        {
          ...member,
          interestedInMarriage: "No"
        },
        "matrimonial",
        today
      ),
      null
    );

    assert.equal(
      censusDiscovery(
        {
          ...member,
          directoryPermissionConfirmed: false
        },
        "career",
        today
      ),
      null
    );

    assert.equal(
      censusDiscovery(
        {
          ...member,
          deleted: true
        },
        "career",
        today
      ),
      null
    );

    assert.equal(
      censusDiscovery(
        {
          ...member,
          dob: "01/01/2012"
        },
        "matrimonial",
        today
      ),
      null
    );
  }
);

test(
  "Pagination requests remain bounded",
  () => {
    assert.deepEqual(
      parseDirectoryRequest({
        type: "career"
      }),
      {
        type: "career",
        limit: 15,
        cursor: "",
        bloodGroup: "",
        taluka: ""
      }
    );

    for (
      const input of [
        {
          type: "career",
          limit: 1000
        },
        {
          type: "marriage"
        },
        {
          type: "career",
          cursor: "blood_12345678"
        },
        {
          type: "blood",
          bloodGroup: "bad"
        }
      ]
    ) {
      assert.equal(
        parseDirectoryRequest(input),
        null
      );
    }
  }
);
