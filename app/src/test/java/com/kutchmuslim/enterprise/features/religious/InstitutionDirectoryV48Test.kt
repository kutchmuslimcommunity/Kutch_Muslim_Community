package com.kutchmuslim.enterprise.features.religious

import com.kutchmuslim.enterprise.features.shared.PublicRecord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class InstitutionDirectoryV48Test {
    private fun row(id: String, name: String, lat: Double? = null, lon: Double? = null) =
        PublicRecord(id, mapOf("name" to name, "latitude" to lat, "longitude" to lon))
    @Test fun nearestFirstAndMissingCoordinatesLast() {
        val records = listOf(row("u", "A"), row("f", "B", 24.0, 69.0), row("n", "C", 23.1, 69.0))
        assertEquals(listOf("n", "f", "u"), rankInstitutions(records, 23.0 to 69.0).map { it.record.id })
        assertEquals(listOf("u", "f", "n"), rankInstitutions(records, null).map { it.record.id })
        assertNull(rankInstitutions(records, 23.0 to 69.0).last().distance)
    }
    @Test fun invalidCoordinatesAndEnglishDistanceDigits() {
        assertNull(rankInstitutions(listOf(row("bad", "Bad", 91.0, 69.0)), 23.0 to 69.0).single().distance)
        assertEquals("1.2", institutionDistanceLabel(1234.0))
    }
    @Test fun emptyPageAndDuplicateIdsDoNotStopTraversal() = runBlocking {
        val visited = mutableListOf<String>()
        val rows = collectInstitutionPages(fetch = { cursor ->
            visited += cursor
            when (cursor) {
                "" -> listOf(row("a", "Old")) to "next"
                "next" -> emptyList<PublicRecord>() to "last"
                else -> listOf(row("a", "New"), row("b", "B")) to null
            }
        }, onProgress = {})
        assertEquals(listOf("", "next", "last"), visited)
        assertEquals(listOf("a", "b"), rows.map { it.id })
        assertEquals("New", rows.first().text("name"))
    }
    @Test fun cursorCyclesAndScanLimitFailRatherThanMarkComplete() = runBlocking {
        assertTrue(runCatching { collectInstitutionPages({ emptyList<PublicRecord>() to "repeat" }, {}) }.isFailure)
        assertTrue(runCatching { collectInstitutionPages({ emptyList<PublicRecord>() to "next" }, {}, maxPages = 1) }.isFailure)
    }
}
