package com.kutchmuslim.enterprise.app.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineFamilyFeaturePolicyTest {
    @Test fun familyTreeReadRouteIsAuthorizedUnderExistingLocalLease() {
        assertTrue(OfflineFeaturePolicy.permits("family"))
    }
    @Test fun offlineLeasePermitsLocalPublishQueueButNotAdmin() {
        assertTrue(OfflineFeaturePolicy.permits("publish"))
        assertFalse(OfflineFeaturePolicy.permits("admin"))
    }
}
