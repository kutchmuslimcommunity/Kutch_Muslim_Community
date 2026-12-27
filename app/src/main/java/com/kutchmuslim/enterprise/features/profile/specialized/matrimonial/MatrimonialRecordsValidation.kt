package com.kutchmuslim.enterprise.features.profile

import java.util.Calendar

internal fun validateMatrimonialRecords(
    member: Map<String, Any?>, values: Map<String, String>,
    saved: Map<String, Any?>, drafts: Map<String, List<Map<String, String>>>
): String? {
    val children = recordsFor("matrimonial", "childrenDetails", saved, drafts)
    if (children.size > 20) return "Maximum 20 children"
    if (values["hasChildren"] == "Yes") {
        for ((index, child) in children.withIndex()) {
            val age = child["age"].orEmpty().toIntOrNull()
            if (age == null || age !in 0..60 || child["gender"] !in listOf("Male", "Female", "Other")) {
                return "Child ${index + 1}: select gender and valid age"
            }
        }
    }
    return null
}
