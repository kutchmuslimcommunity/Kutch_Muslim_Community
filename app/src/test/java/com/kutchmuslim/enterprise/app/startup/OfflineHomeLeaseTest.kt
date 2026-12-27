package com.kutchmuslim.enterprise.app.startup

import org.junit.Assert.*
import org.junit.Test

class OfflineHomeLeaseTest {
    private val old = OfflineHomeLease("account-a", 1000000L, 5000L, 10)
    @Test fun historicalGrantDoesNotExpire() = assertTrue(old.permits("account-a"))
    @Test fun originalBootIsOnlyMetadata() {
        assertTrue(old.copy(boot = -1).permits("account-a"))
        assertTrue(old.copy(boot = 1).permits("account-a"))
    }
    @Test fun wrongOrMissingAccountCannotRead() {
        assertFalse(old.permits("account-b"))
        assertFalse(old.copy(account = "").permits(""))
    }
    @Test fun malformedGrantCannotRead() {
        assertFalse(old.copy(wallMs = 0).permits("account-a"))
        assertFalse(old.copy(elapsedMs = -1).permits("account-a"))
    }
    @Test fun oldSnapshotDoesNotExpire() = assertTrue(OfflineHomeLease.permitsSnapshot(true, 1L))
    @Test fun cacheCannotCreateAuthority() {
        assertFalse(OfflineHomeLease.permitsSnapshot(false, 1L))
        assertFalse(OfflineHomeLease.permitsSnapshot(true, 0L))
    }
}
