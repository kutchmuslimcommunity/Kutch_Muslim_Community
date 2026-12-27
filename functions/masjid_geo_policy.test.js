"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const {parseNearbyRequest, geoBounds, distanceMeters} = require("./masjid_geo_policy");

test("rejects malformed, out-of-range or extra-field locations", () => {
  assert.equal(parseNearbyRequest({latitude: "23.2", longitude: 69.7}), null);
  assert.equal(parseNearbyRequest({latitude: 93, longitude: 69.7}), null);
  assert.equal(parseNearbyRequest({latitude: 23.2, longitude: 69.7, uid: "secret"}), null);
  assert.deepEqual(parseNearbyRequest({latitude: 23.2, longitude: 69.7}),
    {latitude: 23.2, longitude: 69.7});
});

test("bounds contain nearby coordinates and distance is nonnegative", () => {
  const b = geoBounds(23.25, 69.66, 12);
  assert.ok(b.minLat < 23.25 && b.maxLat > 23.25);
  assert.ok(b.minLon < 69.66 && b.maxLon > 69.66);
  assert.equal(distanceMeters(23.25, 69.66, 23.25, 69.66), 0);
  assert.ok(distanceMeters(23.25, 69.66, 23.30, 69.68) > 1000);
});
