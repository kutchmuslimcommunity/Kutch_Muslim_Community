package com.kutchmuslim.enterprise.features.admin

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import java.util.UUID

/** Backend transport only. All authority checks live in staging Cloud Functions. */
internal object AdminRoleRepository {
    data class Proposal(
        val requestId: String, val kind: String, val memberId: String,
        val role: String, val level: String, val samaj: String,
        val taluka: String, val village: String
    )
    data class Page(val rows: List<Proposal>, val cursor: String?)
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private fun current(uid: String) = FirebaseAuth.getInstance().currentUser?.uid == uid

    fun propose(uid: String, kind: String, memberId: String, role: String,
        level: String, samaj: String, taluka: String, village: String,
        proof: AdminOtpStepUpRepository.Proof,
        callback: (Boolean) -> Unit
    ) {
        if (!current(uid) || kind !in setOf("grant", "revoke") ||
            !Regex("[0-9]{8}").matches(memberId) || memberId == "10527658") {
            callback(false); return
        }
        val payload = mapOf("requestId" to UUID.randomUUID().toString(),
            "stepUp" to proof.payload(),
            "kind" to kind, "targetMemberId" to memberId, "role" to role,
            "scope" to mapOf("level" to level, "samaj" to samaj,
                "taluka" to taluka, "cityVillage" to village))
        functions.getHttpsCallable("proposeAdminRoleChangeV2").call(payload)
            .addOnSuccessListener { callback(current(uid)) }
            .addOnFailureListener { callback(false) }
    }

    fun pending(uid: String, cursor: String?, callback: (Page?, Boolean) -> Unit) {
        if (!current(uid)) { callback(null, false); return }
        val args = mutableMapOf<String, Any>("limit" to 10)
        if (!cursor.isNullOrBlank()) args["cursor"] = cursor
        functions.getHttpsCallable("listPendingAdminRoleChangesV2").call(args)
            .addOnSuccessListener { response ->
                if (!current(uid)) { callback(null, false); return@addOnSuccessListener }
                val map = response.data as? Map<*, *>
                val list = map?.get("records") as? List<*>
                if (list == null) { callback(null, false); return@addOnSuccessListener }
                val rows = list.mapNotNull { entry ->
                    val value = entry as? Map<*, *> ?: return@mapNotNull null
                    fun text(k: String) = value[k] as? String ?: ""
                    if (!Regex("[0-9]{8}").matches(text("targetMemberId")) ||
                        text("requestId").isBlank()) return@mapNotNull null
                    Proposal(text("requestId"), text("kind"), text("targetMemberId"),
                        text("role"), text("level"), text("samaj"),
                        text("taluka"), text("cityVillage"))
                }
                callback(Page(rows, map["cursor"] as? String), true)
            }.addOnFailureListener { callback(null, false) }
    }

    fun decide(uid: String, requestId: String, approve: Boolean,
        proof: AdminOtpStepUpRepository.Proof,
        callback: (Boolean, String) -> Unit
    ) {
        if (!current(uid) || requestId.isBlank()) { callback(false, ""); return }
        functions.getHttpsCallable("decideAdminRoleChangeV2")
            .call(mapOf("requestId" to requestId, "decision" to if (approve) "approve" else "reject",
                "stepUp" to proof.payload()))
            .addOnSuccessListener { result ->
                val response = result.data as? Map<*, *>
                callback(current(uid), response?.get("status") as? String ?: "")
            }.addOnFailureListener { callback(false, "") }
    }
}
