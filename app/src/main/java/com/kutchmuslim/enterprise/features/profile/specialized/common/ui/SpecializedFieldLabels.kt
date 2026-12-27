package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits

internal fun specialGroupLabel(group: String, gu: Boolean): String =
    if (!gu) when (group) {
        "intro" -> "Profile overview"
        "work" -> "Work preferences"
        "details" -> "Personal details"
        "match" -> "Partner preferences"
        "community" -> "Community involvement"
        "role" -> "Role and responsibility"
        "services" -> "Services and availability"
        "privacy" -> "Privacy and review"
        else -> "Additional details"
    } else when (group) {
        "intro" -> "પ્રોફાઇલ પરિચય"
        "work" -> "કામની પસંદગી"
        "details" -> "વ્યક્તિગત વિગતો"
        "match" -> "જીવનસાથીની પસંદગી"
        "community" -> "સમાજસેવા"
        "role" -> "હોદ્દો અને જવાબદારી"
        "services" -> "સેવાઓ અને ઉપલબ્ધતા"
        "privacy" -> "ગોપનીયતા અને ચકાસણી"
        else -> "વધારાની વિગતો"
    }

internal fun specialChoiceLabel(spec: SpecialSpec, value: String, gu: Boolean): String =
    asciiDisplayDigits(spec.choices.firstOrNull { it.id == value }?.let { if (gu) it.gu else it.en } ?: value)
