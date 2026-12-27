package com.kutchmuslim.enterprise.features.profile

internal fun Map<String, Any?>.str(key: String): String =
    this[key]?.toString().orEmpty()
