package com.kutchmuslim.enterprise.features.shared

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PersistentPhotoFilesTest {
    @Test fun movesOldFileWithoutAgeExpiryAndDoesNotOverwriteNewerTarget() {
        val root = Files.createTempDirectory("kmc-photo-test").toFile()
        try {
            val legacy = File(root, "old.jpg").apply { writeText("saved photo"); setLastModified(1000L) }
            val target = File(root, "persistent/old.jpg")
            assertEquals(target, PersistentPhotoFiles.promote(target, legacy, 256L))
            assertFalse(legacy.exists())
            assertEquals("saved photo", target.readText())
            legacy.writeText("stale copy")
            assertEquals("saved photo", PersistentPhotoFiles.promote(target, legacy, 256L).readText())
        } finally { root.deleteRecursively() }
    }
    @Test fun retainsOriginalIfMigrationCannotWrite() {
        val root = Files.createTempDirectory("kmc-photo-test").toFile()
        try {
            val legacy = File(root, "old.jpg").apply { writeText("saved photo") }
            val blocker = File(root, "not-directory").apply { writeText("block") }
            assertEquals(legacy, PersistentPhotoFiles.promote(File(blocker, "old.jpg"), legacy, 256L))
            assertTrue(legacy.exists())
        } finally { root.deleteRecursively() }
    }
}
