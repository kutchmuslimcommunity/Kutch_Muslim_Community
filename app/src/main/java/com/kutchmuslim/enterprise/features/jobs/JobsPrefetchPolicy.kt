package com.kutchmuslim.enterprise.features.jobs

/** Optional first-screen prewarming only. Visible photos and their authorization never use this policy. */
internal object JobsPrefetchPolicy {
    enum class Decision { ALLOW, BATTERY_SAVER, THERMAL, METERED, UNKNOWN }

    fun decide(powerSaver: Boolean?, thermalStatus: Int?, thermalSupported: Boolean, metered: Boolean?): Decision = when {
        powerSaver == true -> Decision.BATTERY_SAVER
        thermalSupported && thermalStatus != null && thermalStatus >= 2 -> Decision.THERMAL
        metered == true -> Decision.METERED
        powerSaver == null || (thermalSupported && thermalStatus == null) || metered == null -> Decision.UNKNOWN
        else -> Decision.ALLOW
    }
}
