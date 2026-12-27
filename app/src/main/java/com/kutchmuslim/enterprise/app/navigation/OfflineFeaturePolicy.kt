package com.kutchmuslim.enterprise.app.navigation

/** Local lease grants only reviewed saved reads, never a verified server session. */
internal object OfflineFeaturePolicy {
    val routes = setOf("home", "profile", "masjid", "jobs", "careerDirectory", "matrimonialDirectory",
        "emergency", "assistance", "family", "members", "settings", "careerProfile", "matrimonialProfile", "updates", "publish")
    fun permits(route: String): Boolean = route in routes
}
