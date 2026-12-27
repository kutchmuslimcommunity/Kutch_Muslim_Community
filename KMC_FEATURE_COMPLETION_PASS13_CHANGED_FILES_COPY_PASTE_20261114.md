# KMC Feature Completion Pass 13 — Full changed file code

Baseline: Pass 12 complete ZIP. Each section contains an **entire replacement file** and its project-relative path.

No production Firebase deployment was performed.

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.directory

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

private val Blue = Color(0xFF3F51B5)
private val Ink = Color(0xFF17223B)
private val Muted = Color(0xFF44516B)
private val Border = Color(0xFFDDE3F2)
private val White = Color.White
private val SurfaceColor = Color(0xFFF2F6FF)

/** Simple modal, consistent with the main Profile fields and dropdown palette. */
@Composable
internal fun SpecializedContactRequestsDialog(
    type: String,
    gu: Boolean,
    repository: SpecializedContactRepository,
    onDismiss: () -> Unit
) {
    fun tr(en: String, guText: String) = if (gu) guText else en

    var direction by remember { mutableStateOf("incoming") }
    var results by remember { mutableStateOf<List<ContactRequestRecord>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var approving by remember { mutableStateOf<ContactRequestRecord?>(null) }
    var preview by remember { mutableStateOf<List<ApprovedPhoto>?>(null) }

    LaunchedEffect(type, direction, revision) {
        busy = true
        issue = null
        repository.list(type, direction) { loaded, problem ->
            busy = false
            if (loaded != null) results = loaded else issue = problem
        }
    }

    fun change(id: String, action: String) {
        if (busy) return
        busy = true
        issue = null
        repository.respond(id, action) { problem ->
            busy = false
            if (problem == null) revision++ else issue = problem
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        titleContentColor = Ink,
        textContentColor = Ink,
        title = { Text(tr("Contact Requests", "સંપર્ક વિનંતીઓ"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "incoming" to tr("Received", "મળેલી"),
                        "outgoing" to tr("Sent", "મોકલેલી")
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = direction == key,
                            onClick = { direction = key; results = emptyList() },
                            label = { Text(label, color = Ink) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = White,
                                selectedContainerColor = Color(0xFFEAF0FF),
                                labelColor = Ink,
                                selectedLabelColor = Ink
                            )
                        )
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blue)
                if (issue != null) Text(issue.orEmpty(), color = Color(0xFFAE2535), fontSize = 12.sp)
                Column(
                    Modifier.heightIn(max = 410.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (results.isEmpty() && !busy && issue == null) {
                        Text(tr("No contact requests", "કોઈ સંપર્ક વિનંતી નથી"), color = Muted)
                    }
                    results.forEach { record ->
                        Surface(
                            color = SurfaceColor,
                            border = BorderStroke(1.dp, Border),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(record.name.ifBlank { tr("Member", "સભ્ય") },
                                    color = Ink, fontWeight = FontWeight.Bold)
                                Text(record.status.replaceFirstChar { it.uppercase() },
                                    color = Muted, fontSize = 12.sp)
                                if (direction == "outgoing" && record.mobile.isNotBlank()) {
                                    Text(tr("Shared contact: ", "મંજૂર સંપર્ક: ") + record.mobile,
                                        color = Blue, fontWeight = FontWeight.SemiBold)
                                }
                                if (direction == "outgoing" && record.status == "approved" && record.mobile.isBlank()) {
                                    Text(tr("Contact hidden: current account or sharing consent must be verified.",
                                        "સંપર્ક છુપાયેલો છે: હાલનું એકાઉન્ટ અથવા શેરિંગની મંજૂરી ચકાસવી જરૂરી છે."),
                                        color = Muted, fontSize = 11.sp)
                                }
                                when {
                                    direction == "incoming" && record.status == "pending" -> {
                                        Text(tr("Approving shares your registered phone number with this person.",
                                            "મંજૂરી આપવાથી તમારો નોંધાયેલો મોબાઇલ નંબર આ સભ્ય સાથે શેર થશે."),
                                            color = Muted, fontSize = 11.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { approving = record },
                                                enabled = !busy,
                                                colors = ButtonDefaults.buttonColors(containerColor = Blue)
                                            ) { Text(tr("Approve", "મંજૂર કરો")) }
                                            OutlinedButton(
                                                onClick = { change(record.id, "decline") },
                                                enabled = !busy
                                            ) { Text(tr("Decline", "નકારો"), color = Ink) }
                                        }
                                    }
                                    direction == "incoming" && record.status == "approved" -> {
                                        OutlinedButton(onClick = { change(record.id, "revoke") }, enabled = !busy) {
                                            Text(tr("Revoke permission", "મંજૂરી પાછી લો"), color = Ink)
                                        }
                                    }
                                    direction == "outgoing" && record.status == "pending" -> {
                                        OutlinedButton(onClick = { change(record.id, "withdraw") }, enabled = !busy) {
                                            Text(tr("Withdraw", "વિનંતી પાછી લો"), color = Ink)
                                        }
                                    }
                                }
                                if (direction == "outgoing" && type == "matrimonial" &&
                                    record.status == "approved" && record.canViewPhotos) {
                                    OutlinedButton(
                                        onClick = {
                                            busy = true
                                            repository.approvedPhotosForRequest(record.id) { photos, failure ->
                                                busy = false
                                                if (photos != null) preview = photos else issue = failure
                                            }
                                        },
                                        enabled = !busy
                                    ) {
                                        Text(tr("View approved photos", "મંજૂર ફોટા જુઓ"), color = Blue)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Close", "બંધ કરો"), color = Blue) }
        }
    )

    approving?.let { record ->
        AlertDialog(
            onDismissRequest = { approving = null },
            containerColor = White,
            title = { Text(tr("Share your phone number?", "મોબાઇલ નંબર શેર કરશો?"), color = Ink) },
            text = {
                Text(tr("This will give ${record.name} your registered mobile number. You can revoke access later, but they may have saved it.",
                    "આ સભ્ય સાથે તમારો નોંધાયેલો મોબાઇલ નંબર શેર થશે. બાદમાં મંજૂરી પાછી ખેંચી શકશો, પરંતુ તેઓ નંબર સાચવી શકે છે."), color = Ink)
            },
            confirmButton = {
                Button(onClick = { approving = null; change(record.id, "approve") },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                    Text(tr("Approve & share", "મંજૂર અને શેર કરો"))
                }
            },
            dismissButton = { TextButton(onClick = { approving = null }) {
                Text(tr("Cancel", "રદ કરો"), color = Ink)
            } }
        )
    }

    preview?.let { photos ->
        Dialog(onDismissRequest = { preview = null }) {
            Surface(color = White, shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(tr("Approved Matrimonial Photos", "મંજૂર લગ્નના ફોટા"),
                        color = Ink, fontWeight = FontWeight.Bold)
                    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (photos.isEmpty()) Text(tr("No photos shared", "કોઈ ફોટા શેર નથી"), color = Muted)
                        photos.forEach { photo -> SignedPhoto(photo) }
                    }
                    Text(tr("Access expires after one minute. Do not share without permission.",
                        "આ લિંક એક મિનિટમાં બંધ થશે. મંજૂરી વિના શેર ન કરો."), color = Muted, fontSize = 11.sp)
                    TextButton(onClick = { preview = null }) { Text(tr("Close", "બંધ કરો"), color = Blue) }
                }
            }
        }
    }
}

@Composable
private fun SignedPhoto(photo: ApprovedPhoto) {
    var image by remember(photo.url) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(photo.url) { mutableStateOf(false) }
    LaunchedEffect(photo.url) {
        image = withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(photo.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 7000
                    readTimeout = 10000
                    instanceFollowRedirects = false
                }
                try {
                    if (connection.responseCode != 200) throw IllegalStateException("Image unavailable")
                    val bytes = ByteArrayOutputStream()
                    connection.inputStream.use { stream ->
                        val buffer = ByteArray(8192)
                        var count = 0
                        while (true) {
                            val length = stream.read(buffer)
                            if (length < 0) break
                            count += length
                            if (count > 6 * 1024 * 1024) throw IllegalStateException("Image too large")
                            bytes.write(buffer, 0, length)
                        }
                    }
                    val encoded = bytes.toByteArray()
                    BitmapFactory.decodeByteArray(encoded, 0, encoded.size)
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
        failed = image == null
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(photo.title, color = Ink, fontWeight = FontWeight.SemiBold)
        when {
            image != null -> Image(
                bitmap = image!!.asImageBitmap(),
                contentDescription = photo.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)
            )
            failed -> Text("Photo unavailable", color = Muted)
            else -> CircularProgressIndicator(color = Blue)
        }
    }
}
```

---

## `functions/specialized_contact.js`

```javascript
"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { getAuth } = require("firebase-admin/auth");
const { getStorage } = require("firebase-admin/storage");
const {
  eligibleContactActor, contactPermitted, approvedContactNumber,
  approvedPhotoAccess, contactStagingAllowed, requestId, safePhotoPath,
  safeMobile, validUid
} = require("./specialized_contact_policy");

const REGION = "asia-south1";
const SETTINGS = { region: REGION, memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 10, enforceAppCheck: true };
const TYPES = new Set(["career", "matrimonial"]);
const REQUESTS = "enterprise_contact_requests";
const RATE = "enterprise_contact_request_limits";
const DAYS = 14 * 24 * 60 * 60 * 1000;

function signedIn(request) {
  // This feature is deliberately unavailable in production until staged and tested.
  if (!contactStagingAllowed(process.env)) {
    throw new HttpsError("failed-precondition", "Private contacts are not enabled in this environment.");
  }
  const uid = request.auth?.uid;
  if (!validUid(uid)) throw new HttpsError("unauthenticated", "Please sign in.");
  return uid;
}
function kind(value) {
  if (!TYPES.has(value)) throw new HttpsError("invalid-argument", "Invalid profile type.");
  return value;
}
function target(value) {
  if (!validUid(value)) throw new HttpsError("invalid-argument", "Invalid member.");
  return value;
}
async function authUser(uid) {
  try { return await getAuth().getUser(uid); }
  catch (_) { throw new HttpsError("permission-denied", "Verified account required."); }
}
function requireActor(uid, member, auth, message = "Active verified adult membership required.") {
  if (!eligibleContactActor(uid, member, auth)) {
    throw new HttpsError("permission-denied", message);
  }
}

exports.requestEnterpriseContact = onCall(SETTINGS, async (request) => {
  const requesterUid = signedIn(request);
  const type = kind(request.data?.type);
  const ownerUid = target(request.data?.targetUid);
  if (ownerUid === requesterUid) throw new HttpsError("failed-precondition", "Cannot contact yourself.");
  const [requesterAuth, ownerAuth] = await Promise.all([
    authUser(requesterUid), authUser(ownerUid)
  ]);
  const db = getFirestore();
  const requesterRef = db.collection("users").doc(requesterUid);
  const ownerRef = db.collection("users").doc(ownerUid);
  const profileRef = ownerRef.collection("specializedProfiles").doc(type);
  const ref = db.collection(REQUESTS).doc(requestId(type, requesterUid, ownerUid));
  const day = new Date().toISOString().substring(0, 10);
  const quotaRef = db.collection(RATE).doc(`${requesterUid}_${day}`);
  return db.runTransaction(async (tx) => {
    const [requesterSnap, ownerSnap, profileSnap, existingSnap, quotaSnap] = await Promise.all([
      tx.get(requesterRef), tx.get(ownerRef), tx.get(profileRef), tx.get(ref), tx.get(quotaRef)
    ]);
    const requester = requesterSnap.data();
    const owner = ownerSnap.data();
    const specialized = profileSnap.data();
    requireActor(requesterUid, requester, requesterAuth);
    requireActor(ownerUid, owner, ownerAuth, "The profile is not available.");
    if (!contactPermitted(type, owner, specialized, requester, ownerUid)) {
      throw new HttpsError("permission-denied", "This profile does not accept contact requests.");
    }
    const existing = existingSnap.data();
    if (existing && ["pending", "approved"].includes(existing.status)) {
      return { id: ref.id, status: existing.status, created: false };
    }
    if (existing?.updatedAt?.toMillis && Date.now() - existing.updatedAt.toMillis() < DAYS) {
      throw new HttpsError("resource-exhausted", "Please wait before sending another request.");
    }
    const total = Number(quotaSnap.get("count") || 0);
    if (total >= 10) throw new HttpsError("resource-exhausted", "Daily request limit reached.");
    const time = FieldValue.serverTimestamp();
    tx.set(quotaRef, { requesterUid, day, count: total + 1, updatedAt: time }, { merge: true });
    tx.set(ref, {
      requesterUid, ownerUid, type, status: "pending",
      requesterName: [requester?.name, requester?.surname].filter(Boolean).join(" ").slice(0, 120),
      ownerName: [owner?.name, owner?.surname].filter(Boolean).join(" ").slice(0, 120),
      approvedMobile: "", createdAt: time, updatedAt: time
    });
    return { id: ref.id, status: "pending", created: true };
  });
});

exports.respondEnterpriseContact = onCall(SETTINGS, async (request) => {
  const uid = signedIn(request);
  const id = String(request.data?.requestId ?? "");
  const action = String(request.data?.action ?? "");
  if (!/^(career|matrimonial)_[a-f0-9]{64}$/.test(id) ||
      !["approve", "decline", "revoke", "withdraw"].includes(action)) {
    throw new HttpsError("invalid-argument", "Invalid response.");
  }
  const db = getFirestore();
  const ref = db.collection(REQUESTS).doc(id);
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) throw new HttpsError("not-found", "Request not found.");
    const data = snap.data();
    if ((action === "withdraw" ? data.requesterUid : data.ownerUid) !== uid) {
      throw new HttpsError("permission-denied", "Not authorized.");
    }
    if (["approve", "decline"].includes(action) && data.status !== "pending") {
      throw new HttpsError("failed-precondition", "Request is no longer pending.");
    }
    if (action === "revoke" && data.status !== "approved") {
      throw new HttpsError("failed-precondition", "Contact is not approved.");
    }
    if (action === "withdraw" && data.status !== "pending") {
      throw new HttpsError("failed-precondition", "Request is not pending.");
    }
    let mobile = "";
    if (action === "approve") {
      if (!TYPES.has(data.type) || !validUid(data.ownerUid) || !validUid(data.requesterUid)) {
        throw new HttpsError("failed-precondition", "Invalid contact participants.");
      }
      const ownerRef = db.collection("users").doc(data.ownerUid);
      const requesterRef = db.collection("users").doc(data.requesterUid);
      const profileRef = ownerRef.collection("specializedProfiles").doc(data.type);
      const [ownerSnap, requesterSnap, profileSnap, ownerAuth, requesterAuth] = await Promise.all([
        tx.get(ownerRef), tx.get(requesterRef), tx.get(profileRef),
        authUser(data.ownerUid), authUser(data.requesterUid)
      ]);
      const owner = ownerSnap.data();
      const requester = requesterSnap.data();
      requireActor(data.ownerUid, owner, ownerAuth);
      requireActor(data.requesterUid, requester, requesterAuth);
      if (!contactPermitted(data.type, owner, profileSnap.data(), requester, data.ownerUid)) {
        throw new HttpsError("failed-precondition", "Profile can no longer accept requests.");
      }
      mobile = safeMobile(owner.mobile);
      if (!mobile || ownerAuth.phoneNumber !== `+91${mobile}`) {
        throw new HttpsError("failed-precondition", "Verified contact number required.");
      }
    }
    const status = { approve: "approved", decline: "declined", revoke: "revoked", withdraw: "withdrawn" }[action];
    tx.update(ref, {
      status, approvedMobile: action === "approve" ? mobile : "",
      updatedAt: FieldValue.serverTimestamp()
    });
    return { id, status };
  });
});

exports.listEnterpriseContactRequests = onCall(SETTINGS, async (request) => {
  const uid = signedIn(request);
  const type = kind(request.data?.type);
  const direction = String(request.data?.direction ?? "incoming");
  if (!["incoming", "outgoing"].includes(direction)) {
    throw new HttpsError("invalid-argument", "Invalid direction.");
  }
  const db = getFirestore();
  const selfRef = db.collection("users").doc(uid);
  const [selfSnap, selfAuth] = await Promise.all([selfRef.get(), authUser(uid)]);
  const self = selfSnap.data();
  requireActor(uid, self, selfAuth);
  const key = direction === "incoming" ? "ownerUid" : "requesterUid";
  const snapshot = await db.collection(REQUESTS)
    .where(key, "==", uid).where("type", "==", type)
    .orderBy("updatedAt", "desc").limit(50).get();
  const records = snapshot.docs.map((doc) => ({ id: doc.id, ...doc.data() }));
  const outgoing = direction === "outgoing";
  const approved = outgoing ? records.filter(r => r.status === "approved" && validUid(r.ownerUid)) : [];
  const uniqueOwners = [...new Set(approved.map(r => r.ownerUid))];
  const refs = uniqueOwners.flatMap(ownerUid => {
    const ownerRef = db.collection("users").doc(ownerUid);
    return [ownerRef, ownerRef.collection("specializedProfiles").doc(type)];
  });
  const [current, authRecords] = await Promise.all([
    refs.length ? db.getAll(...refs) : Promise.resolve([]),
    uniqueOwners.length ? getAuth().getUsers(uniqueOwners.map(uid => ({ uid }))) : Promise.resolve({ users: [] })
  ]);
  const authByUid = new Map(authRecords.users.map(user => [user.uid, user]));
  const liveByUid = new Map(uniqueOwners.map((ownerUid, i) => [ownerUid, {
    owner: current[i * 2]?.data(), special: current[i * 2 + 1]?.data(),
    auth: authByUid.get(ownerUid)
  }]));
  return { requests: records.map(r => {
    const live = liveByUid.get(r.ownerUid);
    const mobile = outgoing && live ? approvedContactNumber(
      r, r.ownerUid, live.owner, live.auth, live.special, uid, self, selfAuth
    ) : "";
    return {
      id: r.id, type: r.type, status: r.status,
      name: outgoing ? r.ownerName : r.requesterName,
      updatedAt: r.updatedAt?.toMillis?.() || 0,
      mobile,
      canViewPhotos: Boolean(mobile && live &&
        approvedPhotoAccess(live.owner, live.special, self, r.ownerUid, r))
    };
  }) };
});

exports.getEnterpriseApprovedMatrimonialPhotos = onCall(SETTINGS, async (request) => {
  const requesterUid = signedIn(request);
  const id = String(request.data?.requestId ?? "");
  if (!/^matrimonial_[a-f0-9]{64}$/.test(id)) {
    throw new HttpsError("invalid-argument", "Invalid request.");
  }
  const db = getFirestore();
  const reqSnap = await db.collection(REQUESTS).doc(id).get();
  const req = reqSnap.data();
  if (!req || req.requesterUid !== requesterUid || !validUid(req.ownerUid)) {
    throw new HttpsError("permission-denied", "Photo access not approved.");
  }
  const ownerUid = req.ownerUid;
  const ownerRef = db.collection("users").doc(ownerUid);
  const [requesterSnap, ownerSnap, specialSnap, requesterAuth, ownerAuth] = await Promise.all([
    db.collection("users").doc(requesterUid).get(), ownerRef.get(),
    ownerRef.collection("specializedProfiles").doc("matrimonial").get(),
    authUser(requesterUid), authUser(ownerUid)
  ]);
  const member = ownerSnap.data();
  const special = specialSnap.data();
  if (!approvedContactNumber(req, ownerUid, member, ownerAuth, special,
    requesterUid, requesterSnap.data(), requesterAuth) ||
      !approvedPhotoAccess(member, special, requesterSnap.data(), ownerUid, req)) {
    throw new HttpsError("permission-denied", "Photo access requires current approval and consent.");
  }
  const additional = (Array.isArray(special.photoUrls) ? special.photoUrls : [])
    .filter(p => safePhotoPath(ownerUid, p)).slice(0, 3);
  const primary = member.showPhotoInMatrimonial === "Yes"
    ? [`member_profile_photos/${ownerUid}/profile.jpg`] : [];
  const candidates = [...primary, ...additional];
  const bucket = getStorage().bucket();
  const photos = [];
  for (const [index, path] of candidates.entries()) {
    const file = bucket.file(path);
    const [exists] = await file.exists();
    if (!exists) continue;
    try {
      // Already-issued signed URLs cannot be revoked; keep lifetime short.
      const [url] = await file.getSignedUrl({ version: "v4", action: "read", expires: Date.now() + 60 * 1000 });
      photos.push({ title: index === 0 && primary.length ? "Primary" : `Photo ${index + 1}`, url });
    } catch (_) {
      throw new HttpsError("unavailable", "Temporary photo access is unavailable.");
    }
  }
  return { photos, expiresInSeconds: 60 };
});

// Automatic persistent revocation after phone/activation or publication-consent
// changes. The read callables ALSO recheck live data, since triggers are async.
async function revokeApprovedOwnerContacts(ownerUid, type = null) {
  if (!validUid(ownerUid)) return;
  const db = getFirestore();
  for (let page = 0; page < 50; page++) {
    let query = db.collection(REQUESTS)
      .where("ownerUid", "==", ownerUid).where("status", "==", "approved");
    if (type) query = query.where("type", "==", type);
    const snapshot = await query.limit(100).get();
    if (snapshot.empty) return;
    const batch = db.batch();
    for (const doc of snapshot.docs) {
      batch.update(doc.ref, {
        status: "revoked", approvedMobile: "",
        updatedAt: FieldValue.serverTimestamp()
      });
    }
    await batch.commit();
  }
  // Fail, retry, and continue until all grants have been invalidated.
  throw new Error("Contact revocation backlog exceeds single invocation limit");
}

exports.onEnterpriseContactMemberChanged = onDocumentWritten({
  document: "users/{uid}", region: REGION, retry: true, timeoutSeconds: 120
}, async (event) => {
  if (!contactStagingAllowed(process.env)) return;
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!before || !after) return;
  const sensitive = ["mobile", "accountStatus", "accountActivated",
    "phoneOwnershipVerified", "disabled", "suspended", "isAlive",
    "interestedInMarriage", "lookingForJob"];
  if (sensitive.some(key => before[key] !== after[key])) {
    await revokeApprovedOwnerContacts(event.params.uid);
  }
});

exports.onEnterpriseContactProfileChanged = onDocumentWritten({
  document: "users/{uid}/specializedProfiles/{type}", region: REGION,
  retry: true, timeoutSeconds: 120
}, async (event) => {
  if (!contactStagingAllowed(process.env) || !TYPES.has(event.params.type)) return;
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!before || !after) return;
  const sensitive = ["contactVisibility", "status", "photoConsent"];
  if (sensitive.some(key => before[key] !== after[key])) {
    await revokeApprovedOwnerContacts(event.params.uid, event.params.type);
  }
});
```

---

## `functions/specialized_contact_policy.js`

```javascript
"use strict";

const crypto = require("node:crypto");
const { publicSpecializedProfile, ageFromDob } = require("./specialized_projection");
const { eligibleSpecializedViewer } = require("./specialized_directory_policy");

const TYPES = new Set(["career", "matrimonial"]);
const AVAILABLE = new Set(["After Approval", "Verified Members"]);
const validUid = (uid) => typeof uid === "string" && /^[A-Za-z0-9_-]{1,128}$/.test(uid);
const verified = (user) => user?.isVerifiedMember === true ||
  user?.verificationStatus === "verified" || user?.memberVerificationStatus === "verified";
const active = (user) => Boolean(user && user.accountStatus === "active" &&
  user.accountActivated === true && user.phoneOwnershipVerified === true &&
  !user.disabled && !user.suspended && !user.deleted && !user.isDeleted &&
  user.isAlive !== false && !["No", "no", "false", "Deceased"].includes(user.isAlive));
const adult = (user, now = new Date()) => active(user) &&
  /^\d{8}$/.test(String(user?.memberId ?? "")) &&
  (ageFromDob(user?.dob, now) ?? -1) >= 18;

/** Private contacts cannot be exercised on the live community Firebase project. */
function contactStagingAllowed(env) {
  const project = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return Boolean(project && project !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SPECIALIZED_CONTACT_V2 === "true" &&
    env.KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID === project);
}

/** Check current Auth ownership, canonical activation and verified phone binding. */
function eligibleContactActor(uid, member, authUser, now = new Date()) {
  return validUid(uid) && eligibleSpecializedViewer(uid, member, authUser, now) &&
    adult(member, now);
}

function contactPermitted(type, owner, specialized, requester, ownerUid, now = new Date()) {
  if (!TYPES.has(type) || !validUid(ownerUid) || !adult(owner, now) || !adult(requester, now)) return false;
  if (!publicSpecializedProfile(owner, specialized, ownerUid, type, now)) return false;
  const visibility = specialized?.contactVisibility;
  return AVAILABLE.has(visibility) &&
    (visibility !== "Verified Members" || verified(requester));
}

/** Revocation, deactivation, phone change or withdrawn publication hides old grants. */
function approvedContactNumber(request, ownerUid, owner, ownerAuth, specialized,
  requesterUid, requester, requesterAuth, now = new Date()) {
  if (request?.status !== "approved" || request.ownerUid !== ownerUid ||
      request.requesterUid !== requesterUid || !TYPES.has(request.type) ||
      !eligibleContactActor(ownerUid, owner, ownerAuth, now) ||
      !eligibleContactActor(requesterUid, requester, requesterAuth, now) ||
      !contactPermitted(request.type, owner, specialized, requester, ownerUid, now)) return "";
  const current = safeMobile(owner.mobile);
  // Legacy approvals without a stored number cannot grant new contact access.
  return current && request.approvedMobile === current ? current : "";
}

function approvedPhotoAccess(owner, specialized, requester, ownerUid, request, now = new Date()) {
  return Boolean(request?.type === "matrimonial" && request?.status === "approved" &&
    request?.ownerUid === ownerUid && validUid(request?.requesterUid) &&
    contactPermitted("matrimonial", owner, specialized, requester, ownerUid, now) &&
    specialized?.photoConsent === "Yes");
}
function requestId(type, requesterUid, ownerUid) {
  if (!TYPES.has(type) || !validUid(requesterUid) || !validUid(ownerUid)) throw new Error("Invalid request key");
  return `${type}_${crypto.createHash("sha256").update(`${requesterUid}:${ownerUid}`).digest("hex")}`;
}
function safePhotoPath(uid, path) {
  if (!validUid(uid) || typeof path !== "string") return false;
  return new RegExp(`^specialized_photos/${uid}/photo_[a-f0-9-]{1,60}\\.jpg$`).test(path);
}
function safeMobile(value) { return /^\d{10}$/.test(String(value ?? "")) ? String(value) : ""; }

module.exports = {
  active, adult, verified, contactPermitted, approvedPhotoAccess,
  approvedContactNumber, eligibleContactActor, contactStagingAllowed,
  requestId, safePhotoPath, safeMobile, validUid
};
```

---

## `functions/specialized_contact_policy.test.js`

```javascript
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { active, adult, verified, contactPermitted, approvedPhotoAccess,
  approvedContactNumber, eligibleContactActor, contactStagingAllowed,
  requestId, safePhotoPath, safeMobile } = require("./specialized_contact_policy");
const now = new Date("2026-11-10T00:00:00Z");
const owner = { memberId: "12345678", name: "Member", dob: "15/02/1995", gender: "Female", maritalStatus: "Single", interestedInMarriage: "Yes", lookingForJob: "Yes", isVerifiedMember: true, accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const applicant = { memberId: "87654321", name: "Applicant", dob: "15/02/1995", gender: "Male",
  accountStatus: "active", accountActivated: true, phoneOwnershipVerified: true };
const match = { status: "published", photoConsent: "Yes", contactVisibility: "After Approval" };
const job = { status: "published", jobTitle: "Engineer", contactVisibility: "After Approval" };
const agreement = { requesterUid: "requester", ownerUid: "owner", type: "matrimonial", status: "approved" };
test("only active adults can make or receive requests", () => {
  assert.equal(adult(owner, now), true);
  assert.equal(adult({ ...owner, dob: "15/02/2012" }, now), false);
  assert.equal(active({ ...owner, suspended: true }), false);
  assert.equal(contactPermitted("career", owner, job, applicant, "owner", now), true);
  assert.equal(contactPermitted("career", { ...owner, suspended: true }, job, applicant, "owner", now), false);
});
test("private and unpublished profiles cannot receive requests", () => {
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Private" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("career", owner, { ...job, status: "draft" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("matrimonial", { ...owner, interestedInMarriage: "No" }, match, applicant, "owner", now), false);
});
test("verified-member restriction is enforced", () => {
  assert.equal(verified(applicant), false);
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Verified Members" }, applicant, "owner", now), false);
  assert.equal(contactPermitted("career", owner, { ...job, contactVisibility: "Verified Members" }, { ...applicant, verificationStatus: "verified" }, "owner", now), true);
});
test("approved photos require live consent, publication, and matching parties", () => {
  assert.equal(approvedPhotoAccess(owner, match, applicant, "owner", agreement, now), true);
  assert.equal(approvedPhotoAccess(owner, { ...match, photoConsent: "No" }, applicant, "owner", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, { ...match, status: "hidden" }, applicant, "owner", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, match, applicant, "other", agreement, now), false);
  assert.equal(approvedPhotoAccess(owner, match, applicant, "owner", { ...agreement, status: "revoked" }, now), false);
});
test("request IDs are deterministic, not guessable contact details", () => {
  assert.equal(requestId("career", "requester", "owner"), requestId("career", "requester", "owner"));
  assert.notEqual(requestId("career", "requester", "owner"), requestId("matrimonial", "requester", "owner"));
});
test("only owner-scoped image paths and valid contact numbers pass", () => {
  assert.equal(safePhotoPath("owner", "specialized_photos/owner/photo_a1234.jpg"), true);
  assert.equal(safePhotoPath("owner", "specialized_photos/other/photo_a1234.jpg"), false);
  assert.equal(safePhotoPath("owner", "https://example.com/private.jpg"), false);
  assert.equal(safeMobile("1234567890"), "1234567890");
  assert.equal(safeMobile("+91 12345"), "");
});

const ownerUid = "ownerAccount123";
const requesterUid = "requesterAccount123";
const activeOwner = { ...owner, mobile: "9876543210" };
const activeRequester = { ...applicant, mobile: "9123456780" };
const ownerAuth = { uid: ownerUid, disabled: false,
  email: "12345678@kutchmuslim.com", phoneNumber: "+919876543210" };
const requesterAuth = { uid: requesterUid, disabled: false,
  email: "87654321@kutchmuslim.com", phoneNumber: "+919123456780" };
const grant = { status: "approved", type: "career", ownerUid,
  requesterUid, approvedMobile: activeOwner.mobile };
const phone = (record = grant, ownerData = activeOwner, auth = ownerAuth,
  special = job, requesting = activeRequester, requestAuth = requesterAuth) =>
  approvedContactNumber(record, ownerUid, ownerData, auth, special,
    requesterUid, requesting, requestAuth, now);

test("contact feature is enabled only in named non-production staging", () => {
  const env = { GCLOUD_PROJECT: "kmc-test-stage", KMC_ENABLE_SPECIALIZED_CONTACT_V2: "true",
    KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID: "kmc-test-stage" };
  assert.equal(contactStagingAllowed(env), true);
  assert.equal(contactStagingAllowed({ ...env, GCLOUD_PROJECT: "kutchmuslimcommunity-12f45" }), false);
  assert.equal(contactStagingAllowed({ ...env, KMC_ENABLE_SPECIALIZED_CONTACT_V2: "false" }), false);
  assert.equal(contactStagingAllowed({ ...env, KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID: "other" }), false);
  assert.equal(contactStagingAllowed({}), false);
});
test("contacts require current Auth linkage and activated membership", () => {
  assert.equal(eligibleContactActor(ownerUid, activeOwner, ownerAuth, now), true);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, disabled: true }, now), false);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, phoneNumber: "+918888888888" }, now), false);
  assert.equal(eligibleContactActor(ownerUid, activeOwner, { ...ownerAuth, email: "wrong@email.com" }, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, accountActivated: false }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, phoneOwnershipVerified: false }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, accountStatus: "suspended" }, ownerAuth, now), false);
  assert.equal(eligibleContactActor(ownerUid, { ...activeOwner, dob: "01/01/2015" }, ownerAuth, now), false);
});
test("approved contact is live and unavailable after revocation", () => {
  assert.equal(phone(), "9876543210");
  for (const status of ["revoked", "declined", "withdrawn", "pending"]) {
    assert.equal(phone({ ...grant, status }), "");
  }
  assert.equal(phone({ ...grant, ownerUid: requesterUid }), "");
  assert.equal(phone({ ...grant, requesterUid: ownerUid }), "");
  assert.equal(phone({ ...grant, approvedMobile: "" }), "");
});
test("approved contact disappears after phone, identity, consent or publication change", () => {
  assert.equal(phone(grant, { ...activeOwner, mobile: "9999999999" }), "");
  assert.equal(phone(grant, activeOwner, { ...ownerAuth, phoneNumber: "+919999999999" }), "");
  assert.equal(phone(grant, { ...activeOwner, accountStatus: "inactive" }), "");
  assert.equal(phone(grant, { ...activeOwner, phoneOwnershipVerified: false }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, { ...job, contactVisibility: "Private" }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, { ...job, status: "draft" }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, job, { ...activeRequester, suspended: true }), "");
  assert.equal(phone(grant, activeOwner, ownerAuth, job, activeRequester,
    { ...requesterAuth, disabled: true }), "");
});
test("contact policy rejects census-only and unverified adult callers", () => {
  assert.equal(adult({ ...applicant, accountActivated: false }, now), false);
  assert.equal(adult({ ...applicant, phoneOwnershipVerified: false }, now), false);
  assert.equal(contactPermitted("career", owner, job, { ...applicant, accountActivated: false }, ownerUid, now), false);
  assert.equal(contactPermitted("career", owner, job, { ...applicant, accountStatus: "inactive" }, ownerUid, now), false);
});
```

---

## `security/staging/firestore.rules`

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // COMPLETE, ISOLATED STAGING RULESET — NEVER merge fragments into live rules.
    // Firebase Admin SDK bypasses client rules; privileged callables must still
    // authenticate/authorize every caller and be protected by IAM/App Check.

    function signedIn() {
      return request.auth != null;
    }

    function activeProfile(profile) {
      return profile.get('accountStatus', '') == 'active'
        && profile.get('accountActivated', false) == true
        && profile.get('phoneOwnershipVerified', false) == true
        && profile.get('suspended', false) != true
        && profile.get('disabled', false) != true
        && profile.get('mobile', '') is string
        // Phone OTP activation tokens have phone_number. Later email/password
        // sessions may carry email rather than phone_number. Both are bound
        // to the same already-activated Firebase UID and server-owned profile.
        && (request.auth.token.get('phone_number', '') == '+91' + profile.get('mobile', '')
          || request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com');
    }

    function activeOwner(uid) {
      return signedIn() && request.auth.uid == uid
        && exists(/databases/$(database)/documents/users/$(uid))
        && activeProfile(get(/databases/$(database)/documents/users/$(uid)).data);
    }

    function activeMember() {
      return signedIn() && activeOwner(request.auth.uid);
    }

    function selfEditOnly() {
      return request.resource.data.diff(resource.data).affectedKeys().hasOnly([
        // Identity, consent, discovery and statistics edits need server checks.
        'bio', 'profilePhotoUrl', 'updatedAt'
      ]);
    }

    match /users/{uid} {
      // A Phone Auth UID alone is not an active community account.
      // NOTE: encrypted/PIN-protected data require a separate solution;
      // a guessed mobile-number password is still a high-risk credential.
      allow get: if activeOwner(uid);
      allow list, create, delete: if false;
      allow update: if activeOwner(uid) && selfEditOnly()
        && request.resource.data.get('bio', '') is string
        && request.resource.data.get('bio', '').size() <= 2000;

      match /specializedProfiles/{type} {
        // All specialized records are PRIVATE. Search uses a server-generated
        // allowlisted projection, not a client query of these documents.
        allow get, list: if activeOwner(uid);
        // ALL mutations are server-controlled. Profile Save, attachment
        // metadata and Matrimonial visibility use separately authorized
        // callables. Owner-only reads remain permitted.
        allow create, update, delete: if false;
      }
    }

    match /news/{id} {
      // Client queries must include whereEqualTo('status','Approved').
      // Firestore rules do not filter out pending records automatically.
      allow get, list: if activeMember() && resource.data.status == 'Approved';
      allow create, update, delete: if false;
    }

    match /feedback_tickets/{id} {
      // Server-owned identity, assignee, replies and status. A client must not
      // forge moderator routing, member details, or admin responses.
      // submitMyFeedbackV2/listMyFeedbackV2 expose only owner-approved fields.
      allow read, write: if false;
    }
    match /enterpriseMemberFeedbackLimitsV2/{uid} { allow read, write: if false; }


    // Admin SDK/Cloud Functions ONLY. Client-created submissions are NEVER
    // accepted; unauthenticated intake is restricted to the callable.
    // Server-approved opt-in leadership projections + lookup throttling state.
    // Step 11: all consent changes and appointment approvals are server-owned.
    match /enterpriseMemberPrivacyAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSpecializedMediaAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMatrimonialVisibilityAuditV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipAppointmentsV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipPublicationAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicLeadershipV2/{id} { allow read, write: if false; }
    match /enterpriseMemberDirectoryRateLimitsV2/{id} { allow read, write: if false; }
    // Step 16: poll publishing scopes, poll identities, ballots, aggregates and
    // rate budgets are server-owned. No client may enumerate vote/identity docs.
    match /enterpriseCommunityPollsV2/{pollId} {
      allow read, write: if false;
      match /votes/{uid} { allow read, write: if false; }
      match /voteShards/{shard} { allow read, write: if false; }
    }
    match /enterprisePollPublisherScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePollPublishingAuditV2/{id} { allow read, write: if false; }
    match /enterprisePollRequestLimitsV2/{uid} { allow read, write: if false; }
    match /enterpriseCensusSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusMembersV2/{id} { allow read, write: if false; }
    match /enterpriseMemberIdClaimsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusSubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusReviewAuditV2/{id} { allow read, write: if false; }
    match /enterpriseCensusActivationAuditV2/{id} { allow read, write: if false; }
    match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }
    match /enterpriseRecoveryLimitsV2/{id} { allow read, write: if false; }
    match /enterprise_specialized_directory/{id} { allow read, write: if false; }
    // Contact grants and quotas are private; only authorized callables expose them.
    match /enterprise_contact_requests/{id} { allow read, write: if false; }
    match /enterprise_contact_request_limits/{id} { allow read, write: if false; }
    // Defensive legacy collection guard.
    match /enterprise_specialized_contact_requests/{id} { allow read, write: if false; }
    match /community_statistics_member_index_v2/{id} { allow read, write: if false; }
    match /community_statistics_rollups_v2/{id}/shards/{shard} { allow read, write: if false; }
    match /community_statistics_config_v2/{id} { allow read, write: if false; }

    // Step 20: moderated public listings, booking requests and catalogs are
    // Admin SDK-only. Only allowlisted Cloud Functions return approved fields.
    match /enterpriseCommunitySubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCommunitySubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingRateLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestLimitsV2/{id} { allow read, write: if false; }
    // Step 36: private moderation and audit documents. Legacy institution
    // collections stay closed; authorized callables serve approved projections.
    match /enterpriseInstitutionSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewAuditV2/{id} { allow read, write: if false; }
    match /masjids/{id} { allow read, write: if false; }
    match /madresas/{id} { allow read, write: if false; }
    // Step 41: reviewed Trusts are returned only by authenticated, allowlisted callables.
    match /trusts/{id} { allow read, write: if false; }
    match /registration_catalogs/{id} { allow read, write: if false; }
    match /catalogs/{id} { allow read, write: if false; }

    // Administration source is backend-only. No mobile client can self-appoint.
    match /enterpriseAdminAuthorityV2/{uid} { allow read, write: if false; }
    match /enterpriseAdminProposalsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminAuditV2/{id} { allow read, write: if false; }
    match /enterpriseAdminRequestLimitsV2/{id} { allow read, write: if false; }

    // Safety consent and check-in signals: only callable APIs perform authorization.
    // Do not expose UID pairs, emergency status, or tracking relationships through Firestore.
    match /enterpriseSafetyRelationshipsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyLimitsV2/{id} { allow read, write: if false; }

    // All other collections (including old public directories and admin_roles)
    // remain closed until explicit, privacy-reviewed contracts are implemented.
    match /{document=**} { allow read, write: if false; }
  }
}
```

---

## `security/staging/firestore.indexes.json`

```json
{
  "indexes": [
    {
      "collectionGroup": "enterprisePublicLeadershipV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprisePublicLeadershipV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprisePublicLeadershipV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprisePublicListingsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseCommunitySubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "uid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "kind",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseCommunitySubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "kind",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "news",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "timestamp",
          "order": "DESCENDING"
        }
      ]
    },
    {
      "collectionGroup": "news",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "type",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "timestamp",
          "order": "DESCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "values.taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "values.taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "values.cityVillage",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseInstitutionSubmissionsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "uid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "category",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseAdminAuthorityV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseAdminAuthorityV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseAdminAuthorityV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseAdminAuthorityV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "samaj",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "taluka",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "cityVillage",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterpriseAdminProposalsV2",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "__name__",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprise_contact_requests",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "ownerUid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprise_contact_requests",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "ownerUid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "type",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        }
      ]
    }
  ],
  "fieldOverrides": []
}
```

---

## `FIRESTORE_CONTACT_INDEXES_MERGE.json`

```json
{
  "indexes": [
    {
      "collectionGroup": "enterprise_contact_requests",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "ownerUid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "type",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "updatedAt",
          "order": "DESCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprise_contact_requests",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "requesterUid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "type",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "updatedAt",
          "order": "DESCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprise_contact_requests",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "ownerUid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        }
      ]
    },
    {
      "collectionGroup": "enterprise_contact_requests",
      "queryScope": "COLLECTION",
      "fields": [
        {
          "fieldPath": "ownerUid",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "type",
          "order": "ASCENDING"
        },
        {
          "fieldPath": "status",
          "order": "ASCENDING"
        }
      ]
    }
  ],
  "fieldOverrides": []
}
```

---

## `tools/pass13_contact_security_contract.test.cjs`

```javascript
"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = p => fs.readFileSync(path.join(root, p), "utf8");
const server = read("functions/specialized_contact.js");
const policy = read("functions/specialized_contact_policy.js");
const rules = read("security/staging/firestore.rules");
const ui = read("app/src/main/java/com/kutchmuslim/enterprise/features/directory/SpecializedContactUi.kt");
const index = read("functions/index.js");

test("all four private contact functions require App Check", () => {
  assert.match(server, /enforceAppCheck:\s*true/);
  assert.doesNotMatch(server, /enforceAppCheck:\s*false/);
  for (const name of ["requestEnterpriseContact", "respondEnterpriseContact",
    "listEnterpriseContactRequests", "getEnterpriseApprovedMatrimonialPhotos"]) {
    assert.match(server, new RegExp(`exports\\.${name} = onCall\\(SETTINGS,`));
    assert.match(index, /require\("\.\/specialized_contact"\)/);
  }
});
test("private contact functions have explicit staging production lockout", () => {
  assert.match(server, /contactStagingAllowed\(process\.env\)/);
  assert.match(policy, /project !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy, /KMC_ENABLE_SPECIALIZED_CONTACT_V2/);
  assert.match(policy, /KMC_SPECIALIZED_CONTACT_STAGING_PROJECT_ID/);
});
test("Firestore rules explicitly deny actual contact and quota collections", () => {
  assert.match(server, /const REQUESTS = "enterprise_contact_requests"/);
  assert.match(server, /const RATE = "enterprise_contact_request_limits"/);
  assert.match(rules, /match \/enterprise_contact_requests\/\{id\} \{ allow read, write: if false; \}/);
  assert.match(rules, /match \/enterprise_contact_request_limits\/\{id\} \{ allow read, write: if false; \}/);
});
test("all contact entry points check current member and Auth identity", () => {
  assert.match(server, /requireActor\(requesterUid, requester, requesterAuth\)/);
  assert.match(server, /requireActor\(ownerUid, owner, ownerAuth/);
  assert.match(server, /requireActor\(uid, self, selfAuth\)/);
  assert.match(server, /approvedContactNumber\(/);
  assert.match(policy, /eligibleSpecializedViewer\(uid, member, authUser, now\)/);
});
test("outgoing phone cannot be returned from stored request without live consent", () => {
  assert.match(server, /const mobile = outgoing && live \? approvedContactNumber/);
  assert.match(policy, /request\.approvedMobile === current/);
  assert.match(policy, /contactPermitted\(request\.type/);
  assert.doesNotMatch(server, /mobile = safeMobile\(r\.approvedMobile\)/);
});
test("photo tokens require renewed permission and expire after one minute", () => {
  assert.match(server, /approvedContactNumber\(req, ownerUid/);
  assert.match(server, /expires: Date\.now\(\) \+ 60 \* 1000/);
  assert.match(server, /expiresInSeconds: 60/);
  assert.match(ui, /Access expires after one minute/);
});

test("approved grants are permanently revoked on member phone and consent changes", () => {
  assert.match(server, /exports\.onEnterpriseContactMemberChanged = onDocumentWritten/);
  assert.match(server, /exports\.onEnterpriseContactProfileChanged = onDocumentWritten/);
  assert.match(server, /revokeApprovedOwnerContacts\(event\.params\.uid/);
  assert.match(server, /status: "revoked", approvedMobile: ""/);
  assert.match(server, /const sensitive = \["mobile", "accountStatus", "accountActivated"/);
  assert.match(server, /const sensitive = \["contactVisibility", "status", "photoConsent"\]/);
  const indexes = JSON.parse(read("security/staging/firestore.indexes.json"));
  for (const fields of ["ownerUid,status", "ownerUid,type,status"]) {
    assert.ok(indexes.indexes.some(idx => idx.collectionGroup === "enterprise_contact_requests" &&
      idx.fields.map(f => f.fieldPath).join(",") === fields));
  }
});
```
