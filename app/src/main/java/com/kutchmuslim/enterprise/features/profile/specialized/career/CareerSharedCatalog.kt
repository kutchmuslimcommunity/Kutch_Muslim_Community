package com.kutchmuslim.enterprise.features.profile

import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

internal class CareerSharedCatalog(private val uid: String) {
    val entries = mutableStateMapOf<String, List<SpecialChoice>>()
    var loading by mutableStateOf(false); private set
    var issue by mutableStateOf<String?>(null); private set
    private fun current() = FirebaseAuth.getInstance().currentUser?.uid == uid
    private fun decode(raw: Any?): SpecialChoice? {
        val row = raw as? Map<*, *> ?: return null
        val id = row["id"] as? String ?: return null
        val en = row["en"] as? String ?: return null
        val gu = row["gu"] as? String ?: return null
        if (id.isBlank() || en.isBlank() || gu.isBlank()) return null
        return SpecialChoice(id, en, gu)
    }
    private fun code(e: Exception): String = (e as? FirebaseFunctionsException)?.code?.name ?: "UNAVAILABLE"
    fun refresh() {
        if (!current() || loading) return
        loading = true; issue = null
        FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("manageCareerCatalogV1")
            .call(mapOf("action" to "list")).addOnCompleteListener { task ->
                loading = false
                if (!current()) return@addOnCompleteListener
                val groups = (task.resultOrNull()?.data as? Map<*, *>)?.get("groups") as? Map<*, *>
                if (groups == null) issue = "CAREER_CATALOG_${task.exception?.let(::code) ?: "INVALID_RESPONSE"}"
                else groups.forEach { (key, rows) -> if (key is String && rows is List<*>) entries[key] = (rows.mapNotNull(::decode) + entries[key].orEmpty()).distinctBy { it.id } }
            }
    }
    fun add(group: String, en: String, gu: String, done: (SpecialChoice?, String?) -> Unit) {
        if (!current()) { done(null, "CAREER_CATALOG_SIGN_IN"); return }
        FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("manageCareerCatalogV1")
            .call(mapOf("action" to "add", "group" to group, "en" to en.trim(), "gu" to gu.trim()))
            .addOnCompleteListener { task ->
                if (!current()) { done(null, "CAREER_CATALOG_SIGN_IN"); return@addOnCompleteListener }
                val entry = decode((task.resultOrNull()?.data as? Map<*, *>)?.get("entry"))
                if (entry == null) done(null, "CAREER_CATALOG_${task.exception?.let(::code) ?: "INVALID_RESPONSE"}")
                else {
                    entries[group] = (entries[group].orEmpty() + entry).distinctBy { it.id }
                    done(entry, null)
                }
            }
    }
}
private fun <T> com.google.android.gms.tasks.Task<T>.resultOrNull(): T? = if (isSuccessful) result else null
