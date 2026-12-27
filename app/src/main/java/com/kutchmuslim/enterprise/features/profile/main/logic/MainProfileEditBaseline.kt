package com.kutchmuslim.enterprise.features.profile

/** The version originally displayed to the editor, not the latest listener version. */
internal class MainProfileEditBaseline private constructor(
    val revision: Long?,
    private val values: Map<String, Any?>?
) {
    fun matches(latest: Map<String, Any?>, latestRevision: Long?): Boolean =
        revision == latestRevision && (values == null || values == latest)

    companion object {
        fun restore(revision: Long): MainProfileEditBaseline = MainProfileEditBaseline(revision, null)

        fun capture(values: Map<String, Any?>, revision: Long?): MainProfileEditBaseline =
            MainProfileEditBaseline(revision, values.toMap())
    }
}
