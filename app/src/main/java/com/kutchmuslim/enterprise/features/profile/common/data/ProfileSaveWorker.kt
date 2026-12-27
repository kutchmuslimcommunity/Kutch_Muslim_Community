package com.kutchmuslim.enterprise.features.profile

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** A single owner-bound sender, independent of the Profile composable's lifetime. */
class ProfileSaveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        ProfileSaveWork.gate.withLock {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@withLock failure("account")
            val token = inputData.getString("token") ?: return@withLock failure("invalid")
            if (inputData.getString("account") != PrivateProfileSaveOutbox.accountKey(uid)) return@withLock failure("account")
            val request = try { PrivateProfileSaveOutbox.read(applicationContext, uid) }
                catch (e: Exception) { return@withLock failure("storage") }
            if (request == null || request.token != token) return@withLock Result.success(workDataOf("status" to "empty"))
            if (FirebaseAuth.getInstance().currentUser?.uid != uid) return@withLock failure("account")
            // Once the network call starts, hold the send/discard gate through acknowledgement.
            // Process death can still interrupt the acknowledgement; the original revision is retained.
            withContext(NonCancellable) {
                try {
                    val key = request.main["quickPreferenceKey"] as? String
                    val value = request.main["quickPreferenceValue"] as? String
                    val result = if (key != null) {
                        val payload = QuickPreferenceSaveContract.payload(key, value.orEmpty(), requireNotNull(request.baseline.revision))
                            ?: return@withContext failure("invalid")
                        FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("setMyQuickPreferenceV2")
                            .call(payload + (if (key == "contactForBloodDonation" && value == "Yes" && (request.main["bloodPhotoDisclosureVersion"] as? Number)?.toInt() == 1) mapOf("bloodPhotoDisclosureVersion" to 1) else emptyMap()) + mapOf("queuedOwnerUid" to uid, "requestToken" to token)).await()
                    } else FirebaseFunctions.getInstance("asia-south1").getHttpsCallable("saveMyProfileV2").call(mapOf(
                        "main" to request.main, "bilingualFields" to request.bilingual,
                        "specialized" to request.specialized, "revision" to requireNotNull(request.baseline.revision),
                        "queuedOwnerUid" to uid, "requestToken" to token
                    )).await()
                    if ((result.data as? Map<*, *>)?.get("saved") != true || (result.data as? Map<*, *>)?.get("requestToken") != token ||
                        (key != null && !QuickPreferenceSaveContract.acknowledges(result.data, key, value.orEmpty()))) return@withContext failure("unconfirmed")
                    PrivateProfileSaveOutbox.remove(applicationContext, uid, token)
                    Log.i("KMCProfileSync", "Server save acknowledged")
                    Result.success(workDataOf("status" to "saved"))
                } catch (e: CancellationException) { throw e }
                catch (e: FirebaseFunctionsException) {
                    val code = e.code.name
                    val careerReason = e.message?.takeIf { careerIssueText(it, false) != null || matrimonialIssueText(it, false) != null }
                    Log.w("KMCProfileSync", "Save rejected: $code")
                    if (ProfileSaveRetryPolicy.shouldRetry(code, runAttemptCount)) Result.retry()
                    else failure(if (code == "UNAUTHENTICATED" || FirebaseAuth.getInstance().currentUser?.uid != uid) "account" else careerReason ?: code)
                } catch (_: Exception) { failure("unconfirmed") }
            }
        }
    }

    private fun failure(status: String) = Result.failure(workDataOf("status" to status))
}
