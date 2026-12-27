package com.kutchmuslim.enterprise.features.profile

import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException

internal object ProfileSaveFirebaseDataSource {
    private const val TAG = "KMCProfileSave"
    private val safeReasons = setOf(
        "Invalid family details or saving is disabled.", "Check family relationship and duplicate IDs.",
        "Check family details, relationship and saved records.",
        "Profile editing is not enabled.", "Sign in again.", "Profile update is too large.",
        "Verified account is required.", "Profile was changed elsewhere. Reload and retry.",
        "Spouse correction is not enabled or invalid.", "Parent correction is not enabled or invalid.",
        "Verified census ownership is required.", "Existing spouse records need reconciliation.",
        "Existing spouse identity is ambiguous.", "Spouse correction requires record reconciliation or review.",
        "Existing parent records need reconciliation.", "Parent correction requires record reconciliation or review.",
        "Unsupported or invalid profile change.", "Dependent editing is not enabled.",
        "This change needs a separate verified workflow.", "Existing dependent records need reconciliation.",
        "Dependent identity is ambiguous.", "Check dependent details or reconcile existing records.",
        "Specialized profile changed. Reload and retry.", "Specialized profile ownership mismatch."
    )
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun saveProfile(
        mainChanges: Map<String, Any>,
        bilingualChanges: Map<String, Map<String, String>>,
        specializedChanges: List<Map<String, Any?>>,
        revision: Long?,
        finished: (Boolean) -> Unit
    ) {
        val operation = when {
            mainChanges.containsKey("familyReferenceEdit") -> "familyReferenceEdit"
            mainChanges.containsKey("spouseCorrection") -> "spouseCorrection"
            mainChanges.containsKey("parentCorrection") -> "parentCorrection"
            else -> "ordinaryProfile"
        }
        Log.i(TAG, "Save requested: operation=$operation")
        functions.getHttpsCallable("saveMyProfileV2")
            .call(mapOf(
                "main" to mainChanges,
                "bilingualFields" to bilingualChanges,
                "specialized" to specializedChanges,
                "revision" to revision
            ))
            .addOnSuccessListener { result ->
                val saved = (result.data as? Map<*, *>)?.get("saved") == true
                Log.i(TAG, "Save confirmed: operation=$operation saved=$saved")
                finished(saved)
            }
            .addOnFailureListener { error ->
                val exception = error as? FirebaseFunctionsException
                val reason = exception?.message?.takeIf { it in safeReasons } ?: "Unclassified save rejection"
                Log.w(TAG, "Save rejected: operation=$operation code=${exception?.code} reason=$reason")
                finished(false)
            }
    }
}
