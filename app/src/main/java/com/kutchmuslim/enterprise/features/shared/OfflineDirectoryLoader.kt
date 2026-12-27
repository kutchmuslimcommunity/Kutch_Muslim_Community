package com.kutchmuslim.enterprise.features.shared

import android.content.Context
import android.net.ConnectivityManager
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctionsException
import com.kutchmuslim.enterprise.core.database.CachedDirectoryPage
import com.kutchmuslim.enterprise.core.database.KmcDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Single read-through path for privacy-reviewed, paginated public projections.
 * Pages are strictly scoped to the currently signed-in account. No writes or
 * sensitive/administrative endpoints are cached. A refresh always uses the server.
 * Phone, email, owner identity, Aadhaar, address and private contact fields are
 * deliberately excluded from the persisted subset (online results remain intact).
 */
internal object OfflineDirectoryLoader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val networkScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Only short-lived authorized matrimonial pages in process memory. Never persist phones.
    private val matrimonialMemory = android.util.LruCache<String, Saved>(8)
    private var matrimonialViewer = ""
    // Reuse sanitized rows, not age/cursor metadata. Always reread Room and
    // validate its current contents before looking up the exact JSON snapshot.
    private data class PageIdentity(val json: String, val field: String)
    private val localPages = LocalDirectoryRepository<PageIdentity, List<Map<String, Any?>>>(4) {
        FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
    }
    private const val MAX_DECODED_JSON_CHARS = 64_000
    private val matrimonialAuthListener = FirebaseAuth.AuthStateListener { auth ->
        val uid = auth.currentUser?.uid.orEmpty()
        if (uid != matrimonialViewer) { matrimonialMemory.evictAll(); matrimonialViewer = uid }
        localPages.accountChanged()
    }
    init {
        FirebaseAuth.getInstance().addAuthStateListener(matrimonialAuthListener)
        OptionalCachePressure.register("public_rows", MemoryPressurePolicy.CacheKind.DECODED_ROWS, localPages::trim)
    }
    private fun matrimonialKey(uid: String, callable: String, args: Map<String, Any>): String? {
        if (callable != "listCommunityCensusDiscoveriesV3" || args["type"] != "matrimonial") return null
        if (matrimonialViewer != uid) { matrimonialMemory.evictAll(); matrimonialViewer = uid }
        return key(uid, callable, args)
    }
    private const val MAX_JSON_CHARS = 180_000
    private const val MAX_ROWS = 40
    private const val FRESH_MS = 15L * 60 * 1000
    private val approvedEndpoints = setOf(
        "listCommunityPublicListingsV2",
        "listCommunityInstitutionsV2",
        "listCommunityCensusDiscoveriesV3",
        "listCommunityLeadershipV2"
    )
    private val publicFields = setOf(
        "id", "uid", "status", "category", "name", "surname", "gender", "age",
        "samaj", "taluka", "cityVillage", "location", "area", "nameEn", "nameGu",
        "title", "jobTitle", "company", "companyName", "employer", "description",
        "text", "type", "jobType", "employmentType", "workMode", "industry",
        "salary", "salaryRange", "qualification", "education", "occupation",
        "bloodGroup", "serviceType", "availability", "services", "specialization",
        "latitude", "longitude", "revision", "maritalStatus", "heightCm",
        "partnerAgeMin", "partnerAgeMax", "partnerLocation", "locationScope",
        "capacity", "totalStudents", "registrationNo", "fajrAzan", "fajrJamat",
        "zuhrAzan", "zuhrJamat", "asrAzan", "asrJamat", "maghribAzan",
        "maghribJamat", "ishaAzan", "ishaJamat", "jumaAzan", "jumaJamat",
        "bilingualFields", "address", "role", "position", "ambulanceType",
        "serviceName", "trustName", "yearEstablished", "registeredNo"
    )
    private val careerPublicFields = setOf(
        "employerIndustry", "employerIndustryEn", "employerIndustryGu", "educationEn", "educationGu", "employerIndustryOther", "employerLocation", "employerStartDate", "employerEndDate", "employerDurationMonths", "jobTitleEn", "jobTitleGu", "preferredLocationEn", "preferredLocationGu", "currentEmployerEn", "currentEmployerGu", "departmentEn", "departmentGu", "designationEn", "designationGu", "currentRoleEn", "currentRoleGu", "employerLocationEn", "employerLocationGu", "employerIndustryOtherEn", "employerIndustryOtherGu", "professionalIntroductionEn", "professionalIntroductionGu",
        "careerProfileAvailable", "isOwnProfile", "careerTrack", "preferredLocation", "preferredContract", "preferredShift",
        "currentEmployer", "department", "designation", "currentRole", "professionalIntroduction", "skills",
        "qualifications", "certifications", "languagesKnown", "expectedPay", "careerExperience", "careerEmployment",
        "careerProjects", "careerITSkills", "careerEducation", "careerLanguages"
    )
    private val bloodPublicFields = setOf("nameEn", "nameGu", "surnameEn", "surnameGu")
    private val matrimonialPublicFields = setOf("isOwnProfile", "matrimonialProfileAvailable", "surnameEn", "surnameGu", "partnerEducation", "partnerLocationScope", "partnerMaritalStatus", "partnerEmployment", "partnerChildrenPreference", "willingToRelocate")
    // Never persist street addresses from people listings; census UID is retained
    // only where the contact-request flow needs the target's directory identifier.
    private val peopleExcluded = setOf("address", "locationScope")

    private fun eligible(callable: String, args: Map<String, Any>): Boolean = when (callable) {
        "listCommunityPublicListingsV2" -> args["category"] in setOf(
            "job", "blood", "ambulance", "doctor", "lawyer", "legal"
        )
        "listCommunityInstitutionsV2" -> args["category"] in setOf("masjids", "madresas", "trusts")
        "listCommunityCensusDiscoveriesV3" -> args["type"] in setOf("career", "matrimonial", "blood")
        "listCommunityLeadershipV2" -> true
        else -> false
    }

    private val hex = "0123456789abcdef"
    private fun key(uid: String, callable: String, args: Map<String, Any>): String {
        val request = args.toSortedMap().entries.joinToString("&") { "${it.key}=${it.value}" }
        val raw = "public-v2:$uid:$callable:$request"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xff
                append(hex[value ushr 4]); append(hex[value and 15])
            }
        }
    }

    private fun context(): Context = FirebaseApp.getInstance().applicationContext

    private fun hasConnection(): Boolean = runCatching {
        val manager = context().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        manager.activeNetwork != null
    }.getOrDefault(true)

    private fun current(uid: String): Boolean =
        uid.isNotBlank() && FirebaseAuth.getInstance().currentUser?.uid == uid

    private fun cacheFields(callable: String, fields: Map<String, Any?>): Map<String, Any?> {
        val people = callable == "listCommunityCensusDiscoveriesV3" ||
                callable == "listCommunityLeadershipV2"
        val safe = LinkedHashMap<String, Any?>()
        val career = callable == "listCommunityCensusDiscoveriesV3" && fields["type"] == "career"
        val blood = callable == "listCommunityCensusDiscoveriesV3" && fields["type"] == "blood"
        val matrimonial = callable == "listCommunityCensusDiscoveriesV3" && fields["type"] == "matrimonial"
        for ((name, value) in fields) {
            if ((name !in publicFields && !(career && name in careerPublicFields) && !(matrimonial && name in matrimonialPublicFields) && !(blood && name in bloodPublicFields)) || (people && name in peopleExcluded) ||
                (name == "address" && callable != "listCommunityInstitutionsV2") ||
                (name == "uid" && callable != "listCommunityCensusDiscoveriesV3")) continue
            if (name == "bilingualFields") {
                // Retain reviewed translation text only; never copy arbitrary nested objects.
                val translations = value as? Map<*, *> ?: continue
                val selected = translations.entries.mapNotNull { (key, nested) ->
                    val field = key as? String ?: return@mapNotNull null
                    if (field !in publicFields || (people && field in peopleExcluded) ||
                        (field == "address" && callable != "listCommunityInstitutionsV2")) {
                        return@mapNotNull null
                    }
                    val inner = nested as? Map<*, *> ?: return@mapNotNull null
                    val texts = inner.entries.mapNotNull { (locale, text) ->
                        val label = locale as? String ?: return@mapNotNull null
                        val str = text as? String ?: return@mapNotNull null
                        if (label in setOf("en", "gu", "nameEn", "nameGu", "originalText",
                                "sourceLanguage", "counterpart", "counterpartStatus") && str.length <= 350) {
                            label to str
                        } else null
                    }.toMap()
                    if (texts.isEmpty()) null else field to texts
                }.toMap()
                if (selected.isNotEmpty()) safe[name] = selected
            } else if (value is String && value.length <= 1500) {
                safe[name] = value
            } else if (value is Number || value is Boolean) {
                safe[name] = value
            }
        }
        return safe
    }

    private data class Saved(val payload: Map<String, Any?>, val savedAt: Long)

    private suspend fun fetchOnce(
        uid: String, callable: String, args: Map<String, Any>, recordsField: String
    ): Map<*, *> {
        try {
            val response = DirectoryNetworkReads.read(uid, callable, args,
                share = eligible(callable, args))
            val count = (response[recordsField] as? List<*>)?.size ?: -1
            OfflinePerf.diagnostic(callable, args, "network", "success", count)
            return response
        } catch (failure: Exception) {
            OfflinePerf.diagnostic(callable, args, "network", OfflinePerf.failureType(failure))
            throw failure
        }
    }

    private fun permissionDenied(failure: Exception): Boolean {
        val functionsError = failure as? FirebaseFunctionsException ?: return false
        return functionsError.code == FirebaseFunctionsException.Code.PERMISSION_DENIED ||
                functionsError.code == FirebaseFunctionsException.Code.UNAUTHENTICATED
    }

    private suspend fun invalidate(uid: String, callable: String, args: Map<String, Any>) {
        withContext(Dispatchers.IO) {
            val cacheKey = key(uid, callable, args)
            localPages.remove(uid, cacheKey)
            KmcDatabase.getInstance(context()).directoryPageDao().delete(cacheKey)
        }
    }

    private suspend fun read(uid: String, callable: String, args: Map<String, Any>, field: String): Saved? =
        withContext(Dispatchers.IO) {
            val started = android.os.SystemClock.elapsedRealtime()
            var source = "miss"
            var failureStage = "read_prepare"
            val result = runCatching {
                if (!current(uid)) return@runCatching null
                val cacheKey = key(uid, callable, args)
                failureStage = "read_open"
                val database = KmcDatabase.getInstance(context())
                failureStage = "read_dao"
                val dao = database.directoryPageDao()
                failureStage = "read_query"
                val record = dao.find(cacheKey) ?: run {
                    OfflinePerf.diagnostic(callable, args, "read", "missing")
                    return@runCatching null
                }
                if (!DirectoryCachePolicy.retained(record.refreshedAtMillis,
                        System.currentTimeMillis(), DirectoryCachePolicy.retentionMillis(callable, args))) {
                    localPages.remove(uid, cacheKey)
                    dao.deleteObserved(cacheKey, record.refreshedAtMillis)
                    OfflinePerf.diagnostic(callable, args, "read", "expired")
                    return@runCatching null
                }
                failureStage = "read_decode"
                if (record.refreshedAtMillis <= 0 || record.recordsJson.length > MAX_JSON_CHARS || !current(uid)) {
                    OfflinePerf.diagnostic(callable, args, "read",
                        if (!current(uid)) "account_changed" else if (record.refreshedAtMillis <= 0) "invalid_snapshot" else "oversized")
                    return@runCatching null
                }
                val identity = PageIdentity(record.recordsJson, field)
                val reused = localPages.lookup(uid, cacheKey, identity)
                if (reused != null && current(uid)) {
                    source = "decoded"
                    // Metadata belongs to the current Room record, not the decoded cache.
                    return@runCatching Saved(mapOf(field to reused, "cursor" to record.nextCursor), record.refreshedAtMillis)
                }
                val data = JSONObject(record.recordsJson)
                val entries = data.getJSONArray("records")
                if (entries.length() > MAX_ROWS) return@runCatching null
                val rows = (0 until entries.length()).map { i ->
                    val item = entries.getJSONObject(i)
                    item.keys().asSequence().associateWith { k -> jsonValue(item.get(k)) }
                }
                val saved = Saved(mapOf(field to rows, "cursor" to record.nextCursor), record.refreshedAtMillis)
                if (!current(uid)) return@runCatching null
                if (record.recordsJson.length <= MAX_DECODED_JSON_CHARS) {
                    localPages.remember(uid, cacheKey, identity, rows)
                }
                source = "room"
                saved
            }.onFailure {
                OfflinePerf.diagnostic(callable, args, "read", OfflinePerf.failureType(it))
                OfflinePerf.diagnostic(callable, args, failureStage, OfflinePerf.failureType(it))
            }.getOrNull()?.takeIf { current(uid) }
            OfflinePerf.read(callable, args, if (result == null) "miss" else source,
                android.os.SystemClock.elapsedRealtime() - started,
                (result?.payload?.get(field) as? List<*>)?.size ?: 0)
            result
        }

    private fun jsonValue(raw: Any?): Any? = when (raw) {
        JSONObject.NULL -> null
        is JSONObject -> raw.keys().asSequence().associateWith { jsonValue(raw.get(it)) }
        is JSONArray -> (0 until raw.length()).map { jsonValue(raw.get(it)) }
        else -> raw
    }

    private suspend fun save(
        uid: String, callable: String, args: Map<String, Any>, field: String,
        payload: Map<*, *>
    ) = withContext(Dispatchers.IO) {
        var failureStage = "save_prepare"
        runCatching {
            if (!current(uid)) return@runCatching
            val input = payload[field] as? List<*> ?: run {
                OfflinePerf.diagnostic(callable, args, "save", "missing_list")
                return@runCatching
            }
            if (input.size > MAX_ROWS) {
                OfflinePerf.diagnostic(callable, args, "save", "row_limit", input.size)
                return@runCatching
            }
            val array = JSONArray()
            for (raw in input) {
                val item = raw as? Map<*, *> ?: return@runCatching
                val fields = item.entries.mapNotNull { (k, v) ->
                    (k as? String)?.let { it to v }
                }.toMap()
                array.put(JSONObject(cacheFields(callable, fields)))
            }
            val json = JSONObject().put("records", array).toString()
            if (json.length > MAX_JSON_CHARS) {
                OfflinePerf.diagnostic(callable, args, "save", "size_limit", input.size)
                return@runCatching
            }
            failureStage = "save_open"
            val database = KmcDatabase.getInstance(context())
            failureStage = "save_dao"
            val dao = database.directoryPageDao()
            failureStage = "save_upsert"
            dao.storeBounded(CachedDirectoryPage(
                key(uid, callable, args), json, payload["cursor"] as? String,
                System.currentTimeMillis()
            ))
            OfflinePerf.diagnostic(callable, args, "save", "success", input.size)
        }.onFailure {
            OfflinePerf.diagnostic(callable, args, "save", OfflinePerf.failureType(it))
            OfflinePerf.diagnostic(callable, args, failureStage, OfflinePerf.failureType(it))
        }
    }

    /** Warm the previously visited directory after Home has rendered; no request for new users. */
    fun warmMatrimonialIfVisited(uid: String) {
        if (!current(uid) || !hasConnection()) return
        val callable = "listCommunityCensusDiscoveriesV3"
        val args = mapOf<String, Any>("type" to "matrimonial", "limit" to 15)
        scope.launch {
            val cacheKey = matrimonialKey(uid, callable, args) ?: return@launch
            if (matrimonialMemory.get(cacheKey)?.let { System.currentTimeMillis() - it.savedAt in 0..90_000L } == true) return@launch
            val page = read(uid, callable, args, "members") ?: return@launch
            if (!current(uid)) return@launch
            // Matrimonial only: authorize previously seen default-tab covers concurrently
            // with directory refresh. Disk bytes are not shown without live authorization.
            val ids = (page.payload["members"] as? List<*>).orEmpty().mapNotNull { row ->
                val record = row as? Map<*, *> ?: return@mapNotNull null
                if (record["gender"] == "Male" || record["isOwnProfile"] == true) record["uid"] as? String else null
            }.distinct().take(15)
            if (ids.isNotEmpty()) scope.launch {
                com.kutchmuslim.enterprise.features.matrimonial.MatrimonialPhotoRepository.warmCovers(uid, ids)
            }
            request(callable, args, "members", reportCacheEmission = false, onSuccess = {}, onFailure = {})
        }
    }

    /** Calls onSuccess with offline data immediately, and network data only if needed. */
    fun request(
        callable: String,
        args: Map<String, Any>,
        recordsField: String = "records",
        force: Boolean = false,
        onSettled: () -> Unit = {},
        onAccessRevoked: () -> Unit = {},
        reportCacheEmission: Boolean = true,
        localOnly: Boolean = false,
        onReadState: (DirectoryReadState) -> Unit = {},
        onSuccess: (Map<*, *>) -> Unit,
        onFailure: (String) -> Unit
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (!current(uid)) {
            onFailure("Please sign in to view this directory")
            onSettled()
            return
        }
        val requestedAt = android.os.SystemClock.elapsedRealtime()
        // Measures delivery to the callback, not pixel rendering or UI readiness.
        fun deliverCached(payload: Map<*, *>, source: String, connected: Boolean, savedAt: Long) {
            if (!current(uid)) return
            val count = (payload[recordsField] as? List<*>)?.size ?: 0
            val deliveredAt = android.os.SystemClock.elapsedRealtime()
            onReadState(DirectoryReadState(DirectoryReadOrigin.SAVED, savedAt))
            onSuccess(payload)
            if (reportCacheEmission) OfflinePerf.delivery(callable, args, source, connected, count,
                deliveredAt - requestedAt, android.os.SystemClock.elapsedRealtime() - deliveredAt)
        }
        scope.launch {
            try {
                val allowed = callable in approvedEndpoints && eligible(callable, args)
                if (localOnly) {
                    val saved = if (allowed) read(uid, callable, args, recordsField) else null
                    if (current(uid)) {
                        if (saved != null) deliverCached(saved.payload, "sanitized_cache", false, saved.savedAt)
                        else onFailure("No saved directory. Connect once to load this page.")
                    }
                    return@launch
                }
                val memoryKey = matrimonialKey(uid, callable, args)
                if (force && memoryKey != null) matrimonialMemory.remove(memoryKey)
                // Full live-memory payloads may contain phones. Never replay them on an
                // offline entry; use the existing sanitized Room policy instead.
                val memory = memoryKey?.let { matrimonialMemory.get(it) }?.takeIf {
                    hasConnection() && System.currentTimeMillis() - it.savedAt in 0..90_000L
                }
                if (memory != null && current(uid)) deliverCached(memory.payload, "live_memory", true, memory.savedAt)
                // A just-prefetched page already completed server authorization. Do not
                // immediately repeat the same request when Home opens the directory.
                if (!force && memory != null && System.currentTimeMillis() - memory.savedAt in 0..10_000L && hasConnection()) return@launch
                // These directories already require a live refresh online for contact fields.
                // Start it concurrently with the authorized Room read, including Career.
                val needsLivePhone = callable == "listCommunityCensusDiscoveriesV3" &&
                        args["type"] in setOf("career", "matrimonial", "blood") ||
                        (callable == "listCommunityPublicListingsV2" && args["category"] == "job")
                val parallelLive = if (needsLivePhone && hasConnection()) networkScope.async {
                    fetchOnce(uid, callable, args, recordsField)
                } else null
                val prior = if (allowed) read(uid, callable, args, recordsField) else null
                if (!current(uid)) return@launch
                if (prior != null) {
                    if (memory == null) {
                        val connected = hasConnection()
                        if (reportCacheEmission) OfflinePerf.emit(callable, args, connected, (prior.payload[recordsField] as? List<*>)?.size ?: 0)
                        deliverCached(prior.payload, "sanitized_cache", connected, prior.savedAt)
                    }
                    // Career phone numbers are intentionally excluded from Room. Always
                    // refresh the live listing when connected, even if the offline page
                    // is fresh; otherwise the candidate Call button stays empty for 15 min.
                    if (!force && !needsLivePhone &&
                        System.currentTimeMillis() - prior.savedAt < FRESH_MS) return@launch
                }
                if (!hasConnection()) {
                    if (memory != null) {
                        if (prior != null && reportCacheEmission) OfflinePerf.emit(callable, args, false, (prior.payload[recordsField] as? List<*>)?.size ?: 0)
                        if (prior != null) deliverCached(prior.payload, "sanitized_cache", false, prior.savedAt)
                        else onSuccess(mapOf(recordsField to emptyList<Map<String, Any?>>(), "cursor" to null))
                    }
                    if (prior == null) onFailure("Connect to the internet once to load this directory")
                    return@launch
                }
                try {
                    val result = parallelLive?.await() ?: fetchOnce(uid, callable, args, recordsField)
                    if (!current(uid)) return@launch
                    if (result[recordsField] !is List<*>) {
                        onFailure("Invalid directory response")
                        return@launch
                    }
                    if (memoryKey != null) {
                        val copy = result.entries.mapNotNull { (k, v) -> (k as? String)?.let { it to v } }.toMap()
                        matrimonialMemory.put(memoryKey, Saved(copy, System.currentTimeMillis()))
                    }
                    if (allowed) save(uid, callable, args, recordsField, result)
                    if (current(uid)) {
                        onReadState(DirectoryReadState(DirectoryReadOrigin.SERVER, System.currentTimeMillis()))
                        onSuccess(result)
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (failure: Exception) {
                    if (!current(uid)) return@launch
                    if (permissionDenied(failure)) {
                        // Remove denied pages immediately; never replay them on a later visit.
                        if (memoryKey != null) matrimonialMemory.evictAll()
                        if (allowed) runCatching { invalidate(uid, callable, args) }
                        onSuccess(mapOf(recordsField to emptyList<Map<String, Any?>>(), "cursor" to null))
                        onAccessRevoked()
                        onFailure("Directory access is no longer permitted")
                    } else {
                        if (memory != null) {
                            if (memoryKey != null) matrimonialMemory.remove(memoryKey)
                            onSuccess(prior?.payload ?: mapOf(recordsField to emptyList<Map<String, Any?>>(), "cursor" to null))
                        }
                        val jobsRead = (callable == "listCommunityPublicListingsV2" && args["category"] == "job") ||
                            (callable == "listCommunityCensusDiscoveriesV3" && args["type"] == "career")
                        if (prior == null || memoryKey != null || jobsRead || (callable == "listCommunityCensusDiscoveriesV3" && args["type"] == "blood")) {
                            onFailure(if (jobsRead) (failure as? FirebaseFunctionsException)?.code?.name
                                ?: "JOBS_DIRECTORY_UNAVAILABLE" else failure.localizedMessage ?: "Directory unavailable")
                        }
                    }
                }
            } finally {
                if (current(uid)) onSettled()
            }
        }
    }

    /** Suspend variant for coroutine-based directories. */
    suspend fun awaitPage(
        callable: String, args: Map<String, Any>, recordsField: String,
        force: Boolean = false, localOnly: Boolean = false
    ): Map<*, *> {
        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        check(current(uid)) { "Sign in required" }
        val allowed = callable in approvedEndpoints && eligible(callable, args)
        val cached = if (allowed) read(uid, callable, args, recordsField) else null
        if (localOnly) {
            check(current(uid)) { "Account changed" }
            return cached?.payload ?: throw IllegalStateException("No saved directory. Connect once to load this page.")
        }
        val needsLivePhone = callable == "listCommunityCensusDiscoveriesV3" &&
                args["type"] in setOf("career", "matrimonial", "blood") ||
                (callable == "listCommunityPublicListingsV2" && args["category"] == "job")
        if (!force && !needsLivePhone && cached != null &&
            System.currentTimeMillis() - cached.savedAt < FRESH_MS) {
            return cached.payload
        }
        if (!hasConnection()) return cached?.payload
            ?: throw IllegalStateException("Connect once to load this directory")
        return try {
            val online = fetchOnce(uid, callable, args, recordsField)
            check(current(uid)) { "Account changed" }
            if (allowed) save(uid, callable, args, recordsField, online)
            online
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            if (!current(uid)) throw failure // Never serve another account's cached data.
            if (permissionDenied(failure)) {
                if (allowed) runCatching { invalidate(uid, callable, args) }
                throw failure // Denied permission is not a network outage.
            }
            cached?.payload ?: throw failure
        }
    }
}
