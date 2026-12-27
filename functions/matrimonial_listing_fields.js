"use strict";
const faithChoices = Object.freeze({
  "selfNamaz": [
    "Five daily prayers",
    "Regularly",
    "Sometimes",
    "Not currently",
    "Prefer not to say"
  ],
  "selfIslamicEducation": [
    "No formal education",
    "Basic Islamic studies",
    "Maktab / Madresa",
    "Hafiz / Hafiza",
    "Alim / Alima",
    "Other",
    "Prefer not to say"
  ],
  "selfIslamicKnowledge": [
    "Learning",
    "Basic",
    "Intermediate",
    "Advanced",
    "Prefer not to say"
  ],
  "selfBeard": [
    "Full beard",
    "Trimmed beard",
    "Clean-shaven",
    "Prefer not to say"
  ],
  "selfSalwarKurta": [
    "Usually",
    "Sometimes",
    "Not usually",
    "Prefer not to say"
  ],
  "selfHijab": [
    "Usually",
    "Sometimes",
    "Not usually",
    "Prefer not to say"
  ],
  "selfBurqa": [
    "Usually",
    "Sometimes",
    "Not usually",
    "Prefer not to say"
  ],
  "partnerNamaz": [
    "Any",
    "Five daily prayers",
    "Regularly",
    "Sometimes",
    "Not currently",
    "Prefer not to say"
  ],
  "partnerIslamicEducation": [
    "Any",
    "No formal education",
    "Basic Islamic studies",
    "Maktab / Madresa",
    "Hafiz / Hafiza",
    "Alim / Alima",
    "Other",
    "Prefer not to say"
  ],
  "partnerIslamicKnowledge": [
    "Any",
    "Learning",
    "Basic",
    "Intermediate",
    "Advanced",
    "Prefer not to say"
  ],
  "partnerBeard": [
    "Any",
    "Full beard",
    "Trimmed beard",
    "Clean-shaven",
    "Prefer not to say"
  ],
  "partnerSalwarKurta": [
    "Any",
    "Usually",
    "Sometimes",
    "Not usually",
    "Prefer not to say"
  ],
  "partnerHijab": [
    "Any",
    "Usually",
    "Sometimes",
    "Not usually",
    "Prefer not to say"
  ],
  "partnerBurqa": [
    "Any",
    "Usually",
    "Sometimes",
    "Not usually",
    "Prefer not to say"
  ]
});
const choices = Object.freeze({
  partnerEmployment:["Any","Employed","Self-employed","Student","Not employed"],
  partnerChildrenPreference:["Any","Yes","No","Discuss"],
  willingToRelocate:["Yes","No","Discuss"],
  partnerEducation:["Any","Secondary","Higher Secondary","Graduate","Postgraduate","Professional","Islamic Education","Other"],
  partnerLocationScope:["Kutch","Gujarat","Anywhere in India","Overseas","Any"],
  partnerMaritalStatus:["Any","Single","Divorced","Widowed","Widower"]
});
const textKeys = ["publicAbout","publicExpectations"];
function safeListingText(value) {
  if (typeof value !== "string" || value.length > 400) return false;
  // Block common contact/ID patterns, including Gujarati digits and spaced numbers.
  const normalized = value.normalize("NFKC").replace(/[૦-૯]/g,c=>String(c.charCodeAt(0)-0xAE6)).replace(/[٠-٩]/g,c=>String(c.charCodeAt(0)-0x660));
  return !/(?:\d[\s().+\-]*){7,}|@|https?:|www\.|\b(?:wa\.me|t\.me)\b/i.test(normalized);
}
function faithFieldApplicable(key, gender) {
  if (["selfBeard","selfSalwarKurta","partnerHijab","partnerBurqa"].includes(key)) return gender === "Male";
  if (["selfHijab","selfBurqa","partnerBeard","partnerSalwarKurta"].includes(key)) return gender === "Female";
  return true;
}
function validFaithFields(values, gender) {
  return Object.entries(faithChoices).every(([key, options]) => values[key] === undefined || values[key] === "" ||
    (options.includes(values[key]) && faithFieldApplicable(key, gender)));
}
function validNewListingFields(values) {
  for (const key of ["partnerEmployment","partnerChildrenPreference","willingToRelocate"]) {
    if (values[key] !== undefined && values[key] !== "" && !choices[key].includes(values[key])) return false;
  }
  for (const key of textKeys) {
    if (values[key] !== undefined && !safeListingText(values[key])) return false;
    const translation = values.bilingualFields?.[key];
    if (translation && !["originalText","nameEn","nameGu"].every(k=>safeListingText(translation[k]))) return false;
  }
  return true;
}
function listingExtras(special, gender) {
  const out = {};
  for (const [key, options] of Object.entries(choices)) {
    if (options.includes(special[key])) out[key] = special[key];
  }
  if (special.publicationMode === "ownerSaveV34" && special.faithListingVersion === "V34.4") for (const [key, options] of Object.entries(faithChoices)) {
    if (faithFieldApplicable(key, gender) && options.includes(special[key]) && special[key] !== "Prefer not to say") out[key] = special[key];
  }
  // Never project text from older private-profile fields or stale translations.
  if (special.publicationMode === "ownerSaveV34") for (const key of textKeys) {
    const value = special[key];
    if (!value || !safeListingText(value)) continue;
    out[key] = value;
    const translation = special.bilingualFields?.[key];
    if (translation?.originalText === value) for (const [suffix,k] of [["En","nameEn"],["Gu","nameGu"]]) {
      if (translation[k] && safeListingText(translation[k])) out[key+suffix] = translation[k];
    }
  }
  return out;
}
module.exports={faithChoices,validFaithFields,choices,safeListingText,validNewListingFields,listingExtras};
