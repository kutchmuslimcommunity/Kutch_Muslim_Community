package com.kutchmuslim.enterprise.features.shared
internal data class PublicRecord(val id: String, val fields: Map<String, Any?>) {
    fun text(key: String): String = fields[key]?.toString().orEmpty()
}
