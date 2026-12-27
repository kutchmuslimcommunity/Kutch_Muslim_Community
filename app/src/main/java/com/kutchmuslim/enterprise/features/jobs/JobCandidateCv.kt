package com.kutchmuslim.enterprise.features.jobs

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.features.shared.bilingual

/** Fetch a fresh short-lived URL only when a verified viewer requests an eligible candidate's CV. */
internal fun openJobCandidateCv(context: Context, candidateUid: String, gu: Boolean, done: (String?) -> Unit) {
    val viewer = FirebaseAuth.getInstance().currentUser?.uid
    if (viewer == null || !Regex("^(census|legacy)_[a-f0-9]{24}$").matches(candidateUid)) {
        done(bilingual(gu, "Sign in again [CV_AUTH_REQUIRED]", "ફરી સાઇન ઇન કરો [CV_AUTH_REQUIRED]")); return
    }
    FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("getJobCandidatePhotosV2")
        .call(mapOf("uids" to listOf(candidateUid), "kind" to "cv"))
        .addOnSuccessListener { response ->
            val body = response.data as? Map<*, *>
            val url = (body?.get("cvs") as? Map<*, *>)?.get(candidateUid) as? String
            val uri = url?.let { Uri.parse(it) }
            if (FirebaseAuth.getInstance().currentUser?.uid != viewer || uri?.scheme != "https" || uri?.host != "storage.googleapis.com") {
                done(bilingual(gu, "CV unavailable. Refresh Jobs and try again. [CV_NOT_AVAILABLE]", "CV ઉપલબ્ધ નથી. નોકરી યાદી તાજી કરીને ફરી પ્રયત્ન કરો. [CV_NOT_AVAILABLE]"))
            } else {
                val opened = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }.isSuccess
                done(if (opened) null else bilingual(gu, "No application can open the CV. [CV_OPEN_FAILED]", "CV ખોલવાની એપ નથી. [CV_OPEN_FAILED]"))
            }
        }.addOnFailureListener { error ->
            val code = (error as? FirebaseFunctionsException)?.code?.name ?: "UNKNOWN"
            done(bilingual(gu, "Could not open CV. Try again. [CV_$code]", "CV ખોલી શકાયું નથી. ફરી પ્રયત્ન કરો. [CV_$code]"))
        }
}
