
package com.kutchmuslim.enterprise.features.emergency.blood

import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions

/**
 * Displays census-confirmed Blood Donors automatically.
 *
 * No account activation is required for the DONOR.
 * No separate Blood listing approval is required.
 */
internal class BloodRepository(
    private val verifiedUid: String,
    private val filters: BloodFilters,
    private val localOnly: Boolean = false,
    private val functions: FirebaseFunctions =
        FirebaseFunctions.getInstance(
            "asia-south1"
        )
) {
    val donors = mutableStateListOf<BloodDonor>()

    var loading by mutableStateOf(false)
        private set

    var loaded by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    var hasMore by mutableStateOf(true)
        private set

    private var cursor: String? = null
    private var generation = 0
    private var forceNext = false

    private fun signedIn(): Boolean =
        verifiedUid.isNotBlank() &&
                FirebaseAuth.getInstance()
                    .currentUser
                    ?.uid == verifiedUid

    fun refresh() {
        if (!localOnly) BloodPhotoRepository.clear(revokeOffline = false)
        val withoutPhone = donors.map { it.copy(phone = "") }
        donors.clear(); donors.addAll(withoutPhone)
        forceNext = true
        generation++
        cursor = null
        hasMore = true
        loaded = false
        loading = false
        error = null
        load()
    }

    fun load() {
        if (
            loading ||
            !hasMore
        ) return

        if (!signedIn()) {
            loaded = true
            hasMore = false
            error = "BLOOD_SIGN_IN"
            return
        }

        loading = true
        error = null

        val serial = ++generation
        val oldCursor = cursor
        val previous = if (oldCursor == null) emptyList() else donors.toList()

        val request =
            buildMap<String, Any> {
                put("type", "blood")
                put("limit", 20)

                if (
                    filters.bloodGroup.isNotBlank()
                ) {
                    put(
                        "bloodGroup",
                        filters.bloodGroup
                    )
                }

                if (
                    filters.taluka.isNotBlank()
                ) {
                    put(
                        "taluka",
                        filters.taluka
                    )
                }

                if (filters.cityVillage.isNotBlank()) put("cityVillage", filters.cityVillage)

                if (
                    !oldCursor.isNullOrBlank()
                ) {
                    put(
                        "cursor",
                        oldCursor
                    )
                }
            }

        val force = forceNext
        forceNext = false
        com.kutchmuslim.enterprise.features.shared.OfflineDirectoryLoader.request(
            callable = "listCommunityCensusDiscoveriesV3",
            args = request,
            force = force,
            localOnly = localOnly,
            onSettled = { if (serial == generation && signedIn()) { loading = false; loaded = true } },
            onAccessRevoked = { if (serial == generation && signedIn()) { donors.clear(); hasMore = false; BloodPhotoRepository.clear() } },
            onSuccess = success@{ result ->
                if (
                    serial != generation ||
                    !signedIn()
                ) {
                    return@success
                }

                loaded = true

                val records =
                    result["records"] as? List<*>

                if (records == null) {
                    error =
                        "BLOOD_BAD_RESPONSE"
                    return@success
                }

                val fresh = previous.toMutableList()
                val existing = previous.map { it.id }.toHashSet()

                records.forEach { item ->
                    val fields =
                        item as? Map<*, *>
                            ?: return@forEach

                    fun value(
                        key: String
                    ): String =
                        fields[key]
                            ?.toString()
                            ?.trim()
                            .orEmpty()

                    if (
                        value("category") != "blood" ||
                        !Regex("^(census|legacy)_[a-f0-9]{24}$").matches(value("uid"))
                    ) {
                        return@forEach
                    }

                    val id = value("id")

                    if (
                        id.isBlank() ||
                        !existing.add(id)
                    ) {
                        return@forEach
                    }

                    fresh.add(
                        BloodDonor(
                            id = id,
                            uid = value("uid"),
                            nameEn = listOf(value("nameEn"), value("surnameEn")).filter(String::isNotBlank).joinToString(" "),
                            nameGu = listOf(value("nameGu"), value("surnameGu")).filter(String::isNotBlank).joinToString(" "),
                            name = listOf(
                                value("name"),
                                value("surname")
                            )
                                .filter {
                                    it.isNotBlank()
                                }
                                .joinToString(" "),
                            bloodGroup =
                                value("bloodGroup"),
                            gender =
                                value("gender"),
                            age =
                                value("age"),
                            taluka =
                                value("taluka"),
                            village =
                                value("cityVillage"),
                            phone =
                                value("phone")
                        )
                    )
                }

                // Avoid invalidating the list when a refresh returns identical rows.
                if (donors.toList() != fresh) { donors.clear(); donors.addAll(fresh) }
                val next =
                    result["cursor"] as? String

                hasMore =
                    !next.isNullOrBlank() &&
                            next != oldCursor

                cursor = next
                error = null
            },
            onFailure = { message ->
                if (serial == generation && signedIn()) {
                    loading = false
                    loaded = true
                    error = if (message.contains("no longer permitted", true)) "BLOOD_ACCESS_REVOKED" else "BLOOD_DIRECTORY_UNAVAILABLE"
                }
            }
        )
    }
}
