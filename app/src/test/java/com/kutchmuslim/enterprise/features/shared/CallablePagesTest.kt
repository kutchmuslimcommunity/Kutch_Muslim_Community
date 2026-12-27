package com.kutchmuslim.enterprise.features.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Exercises cache/live callback order without Firebase, a device or production data. */
class CallablePagesTest {
    private class Harness(localOnly: Boolean = false) {
        val requests = mutableListOf<CallablePageRequest>()
        var current = true
        val pages = CallablePages(
            callable = "listCommunityPublicListingsV2",
            arguments = { mapOf("category" to "job", "location" to "Bhuj") },
            localOnly = localOnly,
            requestPage = { requests.add(it) },
            isCurrent = { current }
        )

        fun start(): CallablePageRequest {
            pages.load()
            return requests.last()
        }

        fun ids(): List<String> = pages.rows.map { it.id }
    }

    private fun CallablePageRequest.deliver(vararg ids: String, cursor: String? = null) {
        onSuccess(mapOf("records" to ids.map { mapOf("id" to it, "title" to "Title $it") }, "cursor" to cursor))
    }

    @Test fun cacheRowsRenderImmediatelyButPaginationWaitsUntilRequestSettles() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "page2")

        assertEquals(listOf("a"), h.ids())
        assertTrue(h.pages.loading)
        h.pages.load()
        assertEquals(1, h.requests.size)

        first.onSettled()
        assertFalse(h.pages.loading)
        val second = h.start()
        assertEquals("page2", second.args["cursor"])
        assertEquals(20, second.args["limit"])
        assertEquals("job", second.args["category"])
        assertEquals("Bhuj", second.args["location"])
    }

    @Test fun liveNextPageReplacesProvisionalRowsAndUpdatesDuplicateRecords() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "page2")
        first.onSettled()
        val second = h.start()
        second.deliver("withdrawn", "changed", cursor = "cachePage3")
        assertEquals(listOf("a", "withdrawn", "changed"), h.ids())

        second.onSuccess(mapOf(
            "records" to listOf(
                mapOf("id" to "changed", "title" to "Updated title"),
                mapOf("id" to "new", "title" to "New title"),
                mapOf("id" to "new", "title" to "New title")
            ),
            "cursor" to "livePage3"
        ))
        assertEquals(listOf("a", "changed", "new"), h.ids())
        assertEquals("Updated title", h.pages.rows.first { it.id == "changed" }.text("title"))
        assertTrue(h.pages.loading)
        second.onSettled()

        assertEquals("livePage3", h.start().args["cursor"])
    }

    @Test fun emptyLiveNextPageRemovesCachedPageAndEndsPagination() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "page2")
        first.onSettled()
        val second = h.start()
        second.deliver("withdrawn", cursor = "page3")
        second.deliver()
        second.onSettled()

        assertEquals(listOf("a"), h.ids())
        assertFalse(h.pages.more)
        h.pages.load()
        assertEquals(2, h.requests.size)
    }

    @Test fun transientNextPageFailureKeepsVisibleRowsAndRetriesSameCursor() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "page2")
        first.onSettled()
        val second = h.start()
        second.onFailure("Network unavailable")

        assertEquals(listOf("a"), h.ids())
        assertEquals("Network unavailable", h.pages.error)
        assertTrue(h.pages.loading)
        second.onSettled()
        assertFalse(h.pages.loading)
        assertEquals("page2", h.start().args["cursor"])
    }

    @Test fun failedRefreshRetainsRowsAndRetryBeginsAtFirstPage() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "page2")
        first.onSettled()
        h.pages.refresh()
        val refresh = h.requests.last()

        assertTrue(refresh.force)
        assertNull(refresh.args["cursor"])
        assertEquals(listOf("a"), h.ids())
        refresh.onFailure("Network unavailable")
        refresh.onSettled()
        assertEquals(listOf("a"), h.ids())
        val retry = h.start()
        assertNull(retry.args["cursor"])
        retry.deliver("replacement")
        retry.onSettled()
        assertEquals(listOf("replacement"), h.ids())
        assertFalse(h.pages.more)
    }

    @Test fun newerRefreshIgnoresAllCallbacksFromSupersededRequest() {
        val h = Harness()
        val obsolete = h.start()
        h.pages.refresh()
        val active = h.requests.last()
        active.deliver("current", cursor = "next")

        obsolete.deliver("obsolete")
        obsolete.onFailure("Obsolete failure")
        obsolete.onAccessRevoked()
        obsolete.onSettled()
        assertEquals(listOf("current"), h.ids())
        assertNull(h.pages.error)
        assertTrue(h.pages.loading)

        active.onSettled()
        assertFalse(h.pages.loading)
        assertTrue(h.pages.more)
    }

    @Test fun permissionDenialClearsAllPagesAndBlocksFurtherPagination() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "page2")
        first.onSettled()
        val second = h.start()
        second.deliver("b", cursor = "page3")
        second.onAccessRevoked()
        second.onFailure("Directory access is no longer permitted")
        second.onSettled()

        assertTrue(h.pages.rows.isEmpty())
        assertFalse(h.pages.more)
        assertFalse(h.pages.loading)
        assertEquals("Directory access is no longer permitted", h.pages.error)
        h.pages.load()
        assertEquals(2, h.requests.size)
        h.pages.refresh()
        assertNull(h.requests.last().args["cursor"])
    }

    @Test fun malformedResponseDoesNotEraseExistingRowsOrUnlockRequestEarly() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "next")
        first.onSettled()
        h.pages.refresh()
        val refresh = h.requests.last()
        refresh.onSuccess(mapOf("records" to "invalid"))

        assertEquals(listOf("a"), h.ids())
        assertEquals("Invalid directory response", h.pages.error)
        assertTrue(h.pages.loading)
        refresh.onSettled()
        assertFalse(h.pages.loading)
    }

    @Test fun callbacksAndNewRequestsAreIgnoredWhenOwnerIsNoLongerCurrent() {
        val h = Harness()
        val first = h.start()
        h.current = false
        first.deliver("wrong-account", cursor = "next")
        first.onFailure("Wrong-account failure")
        first.onSettled()
        assertTrue(h.pages.rows.isEmpty())
        assertNull(h.pages.error)
        h.pages.load()
        h.pages.refresh()
        assertEquals(1, h.requests.size)
    }

    @Test fun localOnlyRequestsKeepOfflinePolicyAndRepeatedCursorCannotLoop() {
        val h = Harness(localOnly = true)
        val first = h.start()
        assertTrue(first.localOnly)
        assertFalse(first.force)
        first.deliver("a", cursor = "same")
        first.onSettled()
        val second = h.start()
        second.deliver("b", cursor = "same")
        second.onSettled()

        assertEquals(listOf("a", "b"), h.ids())
        assertFalse(h.pages.more)
        h.pages.load()
        assertEquals(2, h.requests.size)
    }

    @Test fun freshnessTracksOriginalSyncTimeAndStaleRequestCannotOverwriteIt() {
        val h = Harness()
        val obsolete = h.start()
        obsolete.onReadState(DirectoryReadState(DirectoryReadOrigin.SAVED, 100))
        assertEquals(100L, h.pages.readState?.savedAtMillis)
        h.pages.refresh()
        val active = h.requests.last()
        // Starting a refresh must not invent a new successful sync time.
        assertEquals(100L, h.pages.readState?.savedAtMillis)
        active.onReadState(DirectoryReadState(DirectoryReadOrigin.SERVER, 200))
        obsolete.onReadState(DirectoryReadState(DirectoryReadOrigin.SAVED, 50))

        assertEquals(DirectoryReadState(DirectoryReadOrigin.SERVER, 200), h.pages.readState)
    }

    @Test fun deniedRequestCannotRestoreRowsOrFreshnessWithLaterCallbacks() {
        val h = Harness()
        val first = h.start()
        first.deliver("a", cursor = "next")
        first.onReadState(DirectoryReadState(DirectoryReadOrigin.SAVED, 100))
        first.onAccessRevoked()
        first.deliver("no-longer-authorized", cursor = "next")
        first.onReadState(DirectoryReadState(DirectoryReadOrigin.SERVER, 200))
        first.onSettled()

        assertTrue(h.pages.rows.isEmpty())
        assertNull(h.pages.readState)
        assertFalse(h.pages.more)
        assertFalse(h.pages.loading)
    }

    @Test fun overlappingIdentityUpdatesEarlierRowWithoutMovingItOrRetainingProvisionalRows() {
        val h = Harness()
        val first = h.start()
        first.onSuccess(mapOf("records" to listOf(mapOf("id" to "a", "title" to "Old title")), "cursor" to "next"))
        first.onSettled()
        val second = h.start()
        second.onSuccess(mapOf("records" to listOf(
            mapOf("id" to "a", "title" to "Cached update"),
            mapOf("id" to "b", "title" to "Provisional row")
        ), "cursor" to "later"))
        assertEquals(listOf("a", "b"), h.ids())
        assertEquals("Cached update", h.pages.rows.first().text("title"))

        second.onSuccess(mapOf("records" to listOf(
            mapOf("id" to "a", "title" to "Live update"),
            mapOf("id" to "c", "title" to "Live row")
        ), "cursor" to null))
        second.onSettled()

        assertEquals(listOf("a", "c"), h.ids())
        assertEquals("Live update", h.pages.rows.first().text("title"))
        assertFalse(h.pages.more)
    }
}
