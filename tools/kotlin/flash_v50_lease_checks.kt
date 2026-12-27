package com.kutchmuslim.enterprise.app.startup
import com.kutchmuslim.enterprise.features.shared.OfflineContactPolicy
import com.kutchmuslim.enterprise.features.shared.PersistentPhotoFiles
import java.io.File
import java.nio.file.Files

fun main() {
    val old = OfflineHomeLease("a", 1000000L, 5000L, 1)
    val id = "census_" + "a".repeat(24)
    val cases = listOf(
        old.permits("a"), old.copy(boot = -1).permits("a"), old.copy(boot = 10).permits("a"),
        !old.permits("b"), !old.copy(account = "").permits(""), !old.copy(wallMs = 0).permits("a"),
        !old.copy(elapsedMs = -1).permits("a"), OfflineHomeLease.permitsSnapshot(true, 1),
        !OfflineHomeLease.permitsSnapshot(false, 1), !OfflineHomeLease.permitsSnapshot(true, 0),
        OfflineContactPolicy.permits(true, 1, 0), OfflineContactPolicy.permits(true, 1000, 2000),
        !OfflineContactPolicy.permits(false, 1000, 2000), !OfflineContactPolicy.permits(true, 0, 2000),
        !OfflineContactPolicy.permits(true, 1000, -1), OfflineContactPolicy.eligible("career", id),
        OfflineContactPolicy.eligible("matrimonial", id), OfflineContactPolicy.eligible("blood", id),
        !OfflineContactPolicy.eligible("members", id), !OfflineContactPolicy.eligible("blood", "12345678")
    )
    cases.forEachIndexed { i, ok -> check(ok) { "policy case ${i+1}" } }
    val root = Files.createTempDirectory("kmc-photo-promotion").toFile()
    try {
        val legacy = File(root, "cache/old.jpg").apply { parentFile.mkdirs(); writeText("old photo"); setLastModified(1000L) }
        val target = File(root, "persistent/old.jpg")
        check(PersistentPhotoFiles.promote(target, legacy, 256) == target)
        check(target.readText() == "old photo" && !legacy.exists())
        legacy.writeText("outdated copy")
        check(PersistentPhotoFiles.promote(target, legacy, 256).readText() == "old photo")
        val oversized = File(root, "large.jpg").apply { writeText("x".repeat(300)) }
        val absent = File(root, "persistent/large.jpg")
        check(PersistentPhotoFiles.promote(absent, oversized, 256) == absent && oversized.exists() && !absent.exists())
        val missing = File(root, "missing.jpg")
        check(PersistentPhotoFiles.promote(absent, missing, 256) == absent && !absent.exists())
        val blocker = File(root, "not-a-directory").apply { writeText("block") }
        val impossible = File(blocker, "old.jpg")
        check(PersistentPhotoFiles.promote(impossible, legacy, 256) == legacy && legacy.exists())
    } finally { root.deleteRecursively() }
    println("${cases.size + 6}/${cases.size + 6} host Kotlin policy and file migration assertions passed")
}
