package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JobsAccessPolicyTest {
    private fun candidate(details: Map<String, String> = emptyMap()) = DirectoryProfile(
        uid = "candidate-test", memberId = "test-member", name = "Test", surname = "Candidate",
        gender = "Male", age = "30", location = "Bhuj / Bhuj", samaj = "Test community",
        title = "Engineer", detail = "Full time", education = "Degree", type = "career",
        publicDetails = details,
        careerRecords = mapOf("educationRecords" to listOf(mapOf("course" to "Test course")))
    )

    @Test fun refreshingRowsRemoveAllLiveOnlyGrantsAndNestedRecords() {
        val person = candidate(mapOf(
            "phone" to "synthetic-phone", "careerEmail" to "test@example.invalid",
            "careerCvAvailable" to "true", "photoUrl" to "synthetic-photo-reference"
        ))
        val sanitized = person.withoutLiveJobsAccess()

        assertEquals("", sanitized.memberId)
        assertTrue(sanitized.publicDetails.isEmpty())
        assertTrue(sanitized.careerRecords.isEmpty())
    }

    @Test fun previouslyVisibleIdentityAndFilterFieldsRemainAvailableDuringRefresh() {
        val safeDetails = mapOf(
            "isOwnProfile" to "true", "skills" to "Engineering", "workMode" to "Office",
            "employmentType" to "Full time", "preferredLocation" to "Bhuj", "availability" to "Available"
        )
        val person = candidate(safeDetails + mapOf("phone" to "synthetic-phone"))
        val sanitized = person.withoutLiveJobsAccess()

        assertEquals(person.copy(memberId = "", publicDetails = safeDetails, careerRecords = emptyMap()), sanitized)
        assertEquals(person.uid, sanitized.uid)
        assertEquals(person.name, sanitized.name)
        assertEquals(person.title, sanitized.title)
        assertEquals(person.education, sanitized.education)
    }

    @Test fun sanitizingDoesNotMutateTheAuthorizedSourceSnapshot() {
        val person = candidate(mapOf("phone" to "synthetic-phone", "skills" to "Engineering"))
        person.withoutLiveJobsAccess()

        assertEquals("test-member", person.memberId)
        assertEquals("synthetic-phone", person.publicDetails["phone"])
        assertTrue(person.careerRecords.isNotEmpty())
    }

    @Test fun repeatedSanitizingIsIdempotentAndDoesNotRestoreGrants() {
        val sanitized = candidate(mapOf("skills" to "Engineering", "photoUrl" to "synthetic-photo-reference"))
            .withoutLiveJobsAccess()
        assertEquals(sanitized, sanitized.withoutLiveJobsAccess())
        assertEquals(mapOf("skills" to "Engineering"), sanitized.publicDetails)
    }
}
