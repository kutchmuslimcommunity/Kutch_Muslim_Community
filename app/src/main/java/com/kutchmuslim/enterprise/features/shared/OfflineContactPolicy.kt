package com.kutchmuslim.enterprise.features.shared

/** Previously disclosed directory contact: valid until withdrawal, not until a clock deadline. */
internal object OfflineContactPolicy {
    val features = setOf("career", "matrimonial", "blood")
    private val subject = Regex("^(census|legacy)_[a-f0-9]{24}$")
    fun eligible(feature: String, id: String) = feature in features && subject.matches(id)
    fun permits(session: Boolean, savedWall: Long, issued: Long): Boolean =
        session && savedWall > 0 && issued >= 0
}
