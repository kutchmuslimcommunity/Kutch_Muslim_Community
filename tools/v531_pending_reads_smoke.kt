package com.kutchmuslim.enterprise.features.shared

private class Pending(val issued: Long, var complete: Boolean = false)
fun main() {
    val slots = PendingReadSlots<String, Pending>()
    var calls = 0
    fun get(key: String) = slots.acquire(key, { !it.complete }) { Pending((++calls).toLong()) }
    val a = get("viewerA/batchA")
    val b = get("viewerA/batchA")
    check(!a.joined && b.joined && a.value === b.value && calls == 1 && b.value.issued == 1L)
    println("PASS exact overlap retains original issue time")
    check(!get("viewerB/batchA").joined && !get("viewerA/batchB").joined)
    println("PASS account and batch separation")
    a.value.complete = true
    val c = get("viewerA/batchA")
    check(!c.joined && c.value !== a.value && c.value.issued > a.value.issued)
    println("PASS completed results never replay")
    slots.release("viewerA/batchA", a.value)
    check(get("viewerA/batchA").value === c.value)
    println("PASS old completion cannot remove replacement")
    slots.release("viewerA/batchA", c.value)
    check(!get("viewerA/batchA").joined)
    println("PASS release removes matching slot")
}
