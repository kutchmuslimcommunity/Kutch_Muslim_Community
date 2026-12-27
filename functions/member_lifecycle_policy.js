"use strict";

/** One canonical life/access eligibility rule across member-facing services.
 * A verified death changes current eligibility, never historical family identity.
 * Check both the canonical census record (when available) and the linked user.
 * A missing life marker means unknown, NOT deceased; avoid inventing deaths.
 */
const normalize = (value) => typeof value === "string"
  ? value.normalize("NFKC").trim().replace(/\s+/g, " ").toLocaleLowerCase("en") : "";
const DEAD = new Set(["no", "false", "deceased", "dead", "expired", "passed away", "મૃત", "અવસાન પામેલ"]);
const DEAD_STATUS = new Set(["deceased", "dead", "expired", "passed away", "મૃત", "અવસાન પામેલ"]);
const ACCOUNT_BLOCKS = new Set(["disabled", "suspended", "blocked", "inactive", "deactivated", "banned", "deleted", "revoked"]);

function isLivingPerson(member) {
  if (!member || typeof member !== "object" || Array.isArray(member)) return false;
  if (member.isAlive === false || member.isDeceased === true) return false;
  if (DEAD.has(normalize(member.isAlive))) return false;
  if (["lifeStatus", "accountStatus", "status"].some(key => DEAD_STATUS.has(normalize(member[key])))) return false;
  if (["deathDate", "dateOfDeath"].some(key => typeof member[key] === "string" && member[key].trim())) return false;
  if (member.deceasedAt != null || member.deathRecordedAt != null) return false;
  return true;
}

function isUsableMemberAccount(member) {
  return isLivingPerson(member) &&
    !["disabled", "suspended", "deleted", "isDeleted"].some(key => member[key] === true) &&
    !ACCOUNT_BLOCKS.has(normalize(member.accountStatus)) &&
    !ACCOUNT_BLOCKS.has(normalize(member.status));
}

module.exports = { isLivingPerson, isUsableMemberAccount };
