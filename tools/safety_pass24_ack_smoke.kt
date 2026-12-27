package com.kutchmuslim.enterprise.features.safety

/** JVM-only regression harness: no Android SDK, Firebase, or network needed. */
fun main() {
    val first = "6b267678-82df-46f0-a5a2-aaebcf117ecd"
    val second = "16e9ec71-2f65-46b0-a93d-7c49e857558e"
    val expected = listOf(first, second)
    val cases = listOf(
        "complete batch" to (expected to listOf(first, second)),
        "reordered complete batch" to (expected to listOf(second, first)),
        "partial acknowledgement" to (expected to listOf(first)),
        "duplicated acknowledgement" to (expected to listOf(first, first)),
        "unexpected acknowledgement" to (expected to listOf(first, "other-id")),
        "non-string acknowledgement" to (expected to listOf(first, 4)),
        "missing acknowledgement" to (expected to null),
        "empty submitted batch" to (emptyList<String>() to emptyList<String>()),
        "duplicate submitted IDs" to (listOf(first, first) to listOf(first, first)),
        "blank acknowledgement" to (expected to listOf(first, ""))
    )
    for ((index, item) in cases.withIndex()) {
        val (label, parts) = item
        val (sent, received) = parts
        val shouldPass = index <= 1
        val actual = SafetyBatchAcknowledgement.matches(sent, received)
        check(actual == shouldPass) { "$label: expected $shouldPass but got $actual" }
        println("PASS: $label")
    }
}
