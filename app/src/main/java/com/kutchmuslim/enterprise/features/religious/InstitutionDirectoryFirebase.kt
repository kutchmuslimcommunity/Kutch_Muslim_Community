package com.kutchmuslim.enterprise.features.religious

import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import com.kutchmuslim.enterprise.features.shared.DirectoryNetworkReads

/** Server-authorized page reads. No client Firestore queries or permission bypass. */
internal object InstitutionDirectoryFirebase {
    suspend fun page(uid: String, category: String, cursor: String, force: Boolean): Pair<List<PublicRecord>, String?> {
        check(InstitutionSubmissionRepository.isCurrentMember(uid))
        require(category in institutionCategories)
        val data = DirectoryNetworkReads.read(uid, "listCommunityInstitutionsV2",
            mapOf("category" to category, "cursor" to cursor, "limit" to 40),
            share = !force, metric = "institutions")
        check(InstitutionSubmissionRepository.isCurrentMember(uid))
        val raw = data["records"] as? List<*> ?: error("Invalid institution records")
        val records = raw.map { item ->
            val row = item as? Map<*, *> ?: error("Invalid institution record")
            val id = row["id"] as? String ?: error("Missing institution ID")
            PublicRecord(id, row.entries.mapNotNull { (k, v) -> if (k is String) k to v else null }.toMap())
        }
        return records to (data["cursor"] as? String)?.takeIf { it.isNotBlank() }
    }
    fun denied(e: Exception): Boolean = (e as? FirebaseFunctionsException)?.code in setOf(
        FirebaseFunctionsException.Code.PERMISSION_DENIED, FirebaseFunctionsException.Code.UNAUTHENTICATED)
}
