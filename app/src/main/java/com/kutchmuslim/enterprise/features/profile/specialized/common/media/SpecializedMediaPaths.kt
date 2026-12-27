package com.kutchmuslim.enterprise.features.profile

/** Pure path validator. Private media must never be addressed by a download URL. */
internal object SpecializedMediaPaths {
    private val uidPattern = Regex("^[A-Za-z0-9_-]{8,128}$")
    private val objectPattern = Regex("^[A-Za-z0-9_-]{1,80}$")

    private fun valid(uid: String, path: String, prefix: String, suffix: String): Boolean {
        if (!uidPattern.matches(uid) || !path.startsWith(prefix) || !path.endsWith(suffix)) {
            return false
        }
        val filePart = path.substring(prefix.length, path.length - suffix.length)
        return objectPattern.matches(filePart)
    }

    fun cv(uid: String, path: String): Boolean = valid(
        uid, path, "specialized_profiles/$uid/career/resume_", ".pdf"
    )

    fun careerPhoto(uid: String, path: String): Boolean = valid(uid, path, "specialized_photos/$uid/photo_career_", ".jpg")

    fun photo(uid: String, path: String): Boolean = !careerPhoto(uid, path) && valid(
        uid, path, "specialized_photos/$uid/photo_", ".jpg"
    )
}
