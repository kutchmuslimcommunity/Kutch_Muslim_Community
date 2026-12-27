package com.kutchmuslim.enterprise.features.shared
class PublicRecord(val id: String, val fields: Map<String, Any?> = emptyMap()) {
  fun text(key: String) = (fields[key] as? String).orEmpty()
  fun first(vararg keys: String) = keys.firstNotNullOfOrNull { (fields[it] as? String)?.takeIf(String::isNotBlank) }.orEmpty()
}
internal fun PublicRecord.localizedText(key: String, language: String) = text(key)
internal fun PublicRecord.localizedFirst(language: String, vararg keys: String) = first(*keys)
