package com.kutchmuslim.enterprise.features.shared

/** Host-JVM behavior checks for the shared cache; no Android or Firebase dependencies. */
fun main() {
    var active = "account-A"
    val repo = LocalDirectoryRepository<String, List<String>>(2) { active }
    fun checkTest(name: String, block: () -> Unit) { block(); println("PASS: $name") }
    val rows = listOf("second", "first")
    checkTest("exact snapshot and original row order") {
        repo.remember(active, "page", "json-A", rows)
        check(repo.lookup(active, "page", "json-A") === rows)
        check(repo.lookup(active, "page", "json-A") == listOf("second", "first"))
    }
    checkTest("changed content and different page miss") {
        check(repo.lookup(active, "page", "json-B") == null)
        check(repo.lookup(active, "other", "json-A") == null)
    }
    checkTest("bounded LRU eviction") {
        repo.remember(active, "p2", "B", listOf("B"))
        check(repo.lookup(active, "page", "json-A") === rows)
        repo.remember(active, "p3", "C", listOf("C"))
        check(repo.lookup(active, "p2", "B") == null)
        check(repo.lookup(active, "page", "json-A") === rows)
    }
    checkTest("denial invalidation") {
        repo.remove(active, "page")
        check(repo.lookup(active, "page", "json-A") == null)
    }
    checkTest("account switch rejects old reads and writes") {
        active = "account-B"
        check(repo.lookup("account-A", "p3", "C") == null)
        repo.remember("account-A", "p3", "C", rows)
        check(repo.lookup(active, "p3", "C") == null)
        repo.remember(active, "p3", "C", listOf("new"))
        repo.remove("account-A", "p3")
        check(repo.lookup(active, "p3", "C") == listOf("new"))
    }
    checkTest("sign-out clears data even on same account return") {
        active = ""
        repo.accountChanged()
        check(repo.lookup("", "p3", "C") == null)
        active = "account-B"
        check(repo.lookup(active, "p3", "C") == null)
    }
    checkTest("independent repository budgets") {
        val disk = LocalDirectoryRepository<String, List<String>>(1) { active }
        disk.remember(active, "same", "snapshot", rows)
        repo.remember(active, "same", "snapshot", listOf("different"))
        check(disk.lookup(active, "same", "snapshot") === rows)
        check(repo.lookup(active, "same", "snapshot") == listOf("different"))
    }
    checkTest("empty snapshots are distinguishable from misses") {
        repo.remember(active, "empty", "[]", emptyList())
        check(repo.lookup(active, "empty", "[]") == emptyList<String>())
        check(repo.lookup(active, "empty", "[changed]") == null)
    }
}
