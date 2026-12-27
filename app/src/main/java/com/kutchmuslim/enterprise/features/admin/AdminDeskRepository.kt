package com.kutchmuslim.enterprise.features.admin

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions

/** Firebase-only layer. Never reads private administrator collections from Android. */
internal object AdminDeskRepository {
    data class Assignment(
        val memberId: String,
        val role: String,
        val level: String,
        val samaj: String,
        val taluka: String,
        val village: String,
        val protectedFounder: Boolean
    )

    data class Page(val scope: Assignment, val rows: List<Assignment>, val cursor: String?)

    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun load(verifiedUid: String, cursor: String?, done: (Page?, Boolean) -> Unit) {
        if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) {
            done(null, false)
            return
        }
        val request = mutableMapOf<String, Any>("limit" to 20)
        if (!cursor.isNullOrEmpty()) request["cursor"] = cursor
        functions.getHttpsCallable("listMyScopedAdminsV2").call(request)
            .addOnSuccessListener { response ->
                if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) {
                    done(null, false)
                    return@addOnSuccessListener
                }
                val payload = response.data as? Map<*, *>
                val scope = parse(payload?.get("scope"))
                val rawRows = payload?.get("records") as? List<*>
                if (scope == null || rawRows == null) {
                    done(null, false)
                } else {
                    val rows = rawRows.mapNotNull(::parse)
                    done(Page(scope, rows, payload?.get("cursor") as? String), true)
                }
            }
            .addOnFailureListener { done(null, false) }
    }

    private fun parse(data: Any?): Assignment? {
        val map = data as? Map<*, *> ?: return null
        val memberId = map["memberId"] as? String ?: return null
        val role = map["role"] as? String ?: return null
        val level = map["level"] as? String ?: return null
        if (!Regex("[0-9]{8}").matches(memberId) || role !in setOf("master", "admin", "subadmin") ||
            level !in setOf("community", "samaj", "taluka", "village")) return null
        fun text(field: String) = map[field] as? String ?: ""
        return Assignment(memberId, role, level, text("samaj"), text("taluka"),
            text("cityVillage"), map["protectedFounder"] == true)
    }
}
