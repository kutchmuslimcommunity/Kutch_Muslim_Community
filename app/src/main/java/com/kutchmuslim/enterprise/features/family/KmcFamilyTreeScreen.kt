package com.kutchmuslim.enterprise.features.family

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.*

@Composable
fun KmcFamilyTreeScreen(
    uid: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    cachedReadOnly: Boolean = false,
    stillAllowed: () -> Boolean = { true }
) {
    val gu = isGujarati()
    val context = LocalContext.current
    val repository = remember(uid) { FamilyRepository() }
    var root by remember(uid) { mutableStateOf("") }
    var selfId by remember(uid) { mutableStateOf("") }
    var search by remember(uid) { mutableStateOf("") }
    var graph by remember(uid) { mutableStateOf<FamilyGraph?>(null) }
    var busy by remember(uid) { mutableStateOf(true) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var notice by remember(uid) { mutableStateOf<String?>(null) }
    var reload by remember(uid) { mutableIntStateOf(0) }

    LaunchedEffect(uid, reload, cachedReadOnly) {
        busy = graph == null
        error = null
        notice = null
        if (FirebaseAuth.getInstance().currentUser?.uid != uid ||
            (cachedReadOnly && !stillAllowed())) {
            graph = null
            error = bilingual(gu, "Sign in again", "ફરી લૉગિન કરો")
            busy = false
        } else {
            repository.load(context = context, done = { result, ownerId, message ->
                if (FirebaseAuth.getInstance().currentUser?.uid == uid &&
                    (!cachedReadOnly || stillAllowed())) {
                    graph = result
                    if (ownerId != null) {
                        selfId = ownerId
                        if (root.isBlank() || result?.people?.get(root)?.registered != true) root = ownerId
                    }
                    if (result == null) error = bilingual(
                        gu, message ?: "Family Tree is unavailable. Please retry.",
                        if (cachedReadOnly) "સાચવેલું પરિવાર વૃક્ષ ઉપલબ્ધ નથી. ઇન્ટરનેટ સાથે એકવાર ખોલો."
                        else "પરિવાર વૃક્ષ ઉપલબ્ધ નથી. ફરી પ્રયત્ન કરો."
                    )
                    else if (message != null) notice = bilingual(
                        gu, message,
                        if (cachedReadOnly) "અગાઉ અધિકૃત કરેલું સાચવેલું પરિવાર વૃક્ષ ઑફલાઇન બતાવવામાં આવે છે."
                        else if (message.contains("review", ignoreCase = true))
                            "કેટલાક પારિવારિક સંબંધોની વધુ તપાસ જરૂરી છે."
                        else "સાચવેલું પરિવાર વૃક્ષ બતાવવામાં આવે છે; નવા ફેરફારો ઉપલબ્ધ થતા અપડેટ થશે."
                    ) else notice = null
                    busy = false
                }
            }, force = reload > 0, localOnly = cachedReadOnly)
        }
    }

    fun selectRelative(id: String) {
        val person = graph?.people?.get(id)
        if (person?.registered == true) {
            root = id
            notice = null
        } else {
            notice = if (person?.referenceOnly == true) bilingual(
                gu,
                "This is a name-only reference. An eight-digit Member ID is required to connect another family branch.",
                "આ માત્ર નામ પરથી દર્શાવાયેલ સંદર્ભ છે. બીજી પરિવાર શાખા જોડવા માટે આઠ અંકનું સભ્ય ID જરૂરી છે."
            ) else bilingual(
                gu,
                "This relative has no available shared Member record.",
                "આ સંબંધીનો શેર કરેલો સભ્ય રેકોર્ડ ઉપલબ્ધ નથી."
            )
        }
    }

    FamilyTreeUi(
        gu = gu,
        root = root,
        selfId = selfId,
        search = search,
        graph = graph,
        busy = busy,
        error = error,
        notice = notice,
        onSearchChange = { search = it },
        onSearch = { selectRelative(search) },
        onMyFamily = { root = selfId },
        onRefresh = { reload++ },
        onSelectRelative = ::selectRelative,
        onBack = onBack,
        onHome = onHome
    )
}
