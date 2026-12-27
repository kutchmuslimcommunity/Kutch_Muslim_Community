package com.kutchmuslim.enterprise.features.jobs

fun main() {
    val values = listOf<Boolean?>(false, true, null)
    val temperatures = listOf<Int?>(0, 1, 2, 3, 4, 5, 6, null)
    var count = 0
    for (saver in values) for (thermal in temperatures) for (supported in listOf(false, true)) for (metered in values) {
        val actual = JobsPrefetchPolicy.decide(saver, thermal, supported, metered)
        val expectedAllow = saver == false && metered == false && (!supported || thermal in 0..1)
        check((actual == JobsPrefetchPolicy.Decision.ALLOW) == expectedAllow)
        if (saver == true) check(actual == JobsPrefetchPolicy.Decision.BATTERY_SAVER)
        if (saver != true && supported && thermal != null && thermal >= 2) check(actual == JobsPrefetchPolicy.Decision.THERMAL)
        if (saver != true && (!supported || thermal == null || thermal < 2) && metered == true) check(actual == JobsPrefetchPolicy.Decision.METERED)
        count++
    }
    println("Passed $count adaptive policy combinations")
}
