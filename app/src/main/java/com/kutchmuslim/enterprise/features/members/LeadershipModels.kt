package com.kutchmuslim.enterprise.features.members

internal data class LeadershipScope(val tab: String, val level: String, val taluka: String = "", val cityVillage: String = "") {
    fun args(cursor: String?) = buildMap<String, Any> {
        put("tab", tab); put("level", level)
        if (level != "district") put("taluka", taluka)
        if (level == "city") put("cityVillage", cityVillage)
        if (cursor != null) put("cursor", cursor)
    }
    val ready: Boolean get() = level == "district" || taluka.isNotBlank() && (level != "city" || cityVillage.isNotBlank())
}
internal data class LeadershipMember(val id: String, val name: String, val nameGu: String, val role: String,
    val samaj: String, val age: Int?, val taluka: String, val cityVillage: String, val selfDeclared: Boolean = false, val photoVersion: String = "")
internal data class LeadershipPage(val members: List<LeadershipMember>, val cursor: String?)
internal fun roleRank(role: String) = when(role) { "President" -> 0; "Vice President" -> 1; "Treasurer" -> 2; else -> 3 }
