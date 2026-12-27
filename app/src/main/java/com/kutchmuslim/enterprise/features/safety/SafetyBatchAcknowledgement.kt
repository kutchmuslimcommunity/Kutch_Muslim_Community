package com.kutchmuslim.enterprise.features.safety

/**
 * Pure contract for the encrypted location queue: a successful callable must
 * acknowledge every submitted sample exactly once. A partial, malformed or
 * unexpected acknowledgement cannot authorize deletion of private GPS data.
 */
internal object SafetyBatchAcknowledgement {
    fun matches(sentIds: List<String>, rawAcknowledgements: List<*>?): Boolean {
        if (sentIds.isEmpty() || rawAcknowledgements == null ||
            rawAcknowledgements.size != sentIds.size) return false
        if (sentIds.any { it.isBlank() } || sentIds.distinct().size != sentIds.size) return false
        val acknowledged = mutableSetOf<String>()
        for (item in rawAcknowledgements) {
            val id = item as? String ?: return false
            if (id.isBlank() || !acknowledged.add(id)) return false
        }
        return acknowledged == sentIds.toSet()
    }
}
