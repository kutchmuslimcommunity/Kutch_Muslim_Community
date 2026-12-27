"use strict";

/** Pure validation and distance policy; coordinates are never stored or logged. */
function parseNearbyRequest(value) {
  if (!value || typeof value !== "object" || Array.isArray(value) ||
      Object.keys(value).some(k => !["latitude", "longitude"].includes(k))) return null;
  if (typeof value.latitude !== "number" || typeof value.longitude !== "number" ||
      !Number.isFinite(value.latitude) || !Number.isFinite(value.longitude) ||
      value.latitude < -90 || value.latitude > 90 ||
      value.longitude < -180 || value.longitude > 180) return null;
  return {latitude: value.latitude, longitude: value.longitude};
}

function geoBounds(latitude, longitude, radiusKm) {
  if (!Number.isFinite(radiusKm) || radiusKm <= 0 || radiusKm > 200) return null;
  const latDelta = radiusKm / 110.574;
  const lonDelta = Math.min(180, radiusKm / (111.32 * Math.max(0.02, Math.cos(latitude * Math.PI / 180))));
  return {
    minLat: Math.max(-90, latitude - latDelta),
    maxLat: Math.min(90, latitude + latDelta),
    minLon: Math.max(-180, longitude - lonDelta),
    maxLon: Math.min(180, longitude + lonDelta)
  };
}

function distanceMeters(lat1, lon1, lat2, lon2) {
  const toRad = x => x * Math.PI / 180;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(lat1)) *
    Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
  return 6371000 * 2 * Math.asin(Math.sqrt(Math.max(0, Math.min(1, h))));
}

module.exports = {parseNearbyRequest, geoBounds, distanceMeters};
