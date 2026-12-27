
package com.kutchmuslim.enterprise.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.kutchmuslim.enterprise.core.designsystem.KutchTheme
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.content.CommunityUpdate
import com.kutchmuslim.enterprise.features.content.UpdatesPageUi
import com.kutchmuslim.enterprise.features.help.HelpPageUi
import com.kutchmuslim.enterprise.features.help.HelpDirectoryItem
import com.kutchmuslim.enterprise.features.help.KmcHelpSection
import com.kutchmuslim.enterprise.features.help.AmbulanceRequestDraft
import com.kutchmuslim.enterprise.features.feedback.FeedbackReply
import com.kutchmuslim.enterprise.features.feedback.FeedbackPageUi
import com.kutchmuslim.enterprise.features.feedback.FeedbackTicket
import com.kutchmuslim.enterprise.features.jobs.JobListing
import com.kutchmuslim.enterprise.features.jobs.JobsFilters
import com.kutchmuslim.enterprise.features.jobs.JobsPageUi
import com.kutchmuslim.enterprise.features.members.LeadershipMember
import com.kutchmuslim.enterprise.features.members.LeadershipPageUi
import com.kutchmuslim.enterprise.features.polls.PollQuestion
import com.kutchmuslim.enterprise.features.polls.PollsPageUi

// Design-time previews only. No sample records enter production.
private val noop: () -> Unit = {}

@Preview(
    name = "Jobs - Flutter-style Android",
    widthDp = 360,
    heightDp = 780,
    showBackground = true
)
@Composable
private fun JobsPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "en") {
            JobsPageUi(
                filters = JobsFilters(),
                onFiltersChange = {},
                listings = listOf(
                    JobListing(
                        id = "design-only-job",
                        title = "Sample vacancy",
                        company = "Example business",
                        location = "Bhuj",
                        type = "Full-time",
                        salary = "Not specified",
                        qualification = "Not specified",
                        description = "Design preview only.",
                        contact = ""
                    )
                ),
                jobsLoading = false,
                jobsMore = false,
                jobsError = null,
                candidates = emptyList(),
                candidatesLoading = false,
                candidatesMore = false,
                candidatesError = null,
                onRefreshJobs = noop,
                onLoadMoreJobs = noop,
                onRefreshCandidates = noop,
                onLoadMoreCandidates = noop,
                onBack = noop,
                onHome = noop,
                onCandidates = noop,
                onPublish = noop
            )
        }
    }
}

@Preview(
    name = "Polls - compact Android",
    widthDp = 360,
    heightDp = 780,
    showBackground = true
)
@Composable
private fun PollsPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "gu") {
            PollsPageUi(
                polls = listOf(
                    PollQuestion(
                        id = "design-only-poll",
                        question = "Design preview poll",
                        options = listOf("Option 1", "Option 2"),
                        status = "active",
                        canVote = true,
                        hasVoted = false,
                        anonymous = true,
                        resultsVisible = false
                    )
                ),
                loading = false,
                more = false,
                error = null,
                voting = emptyMap(),
                loadingResults = emptyMap(),
                results = emptyMap(),
                actionErrors = emptyMap(),
                onRefresh = noop,
                onLoadMore = noop,
                onVote = { _, _ -> },
                onResults = {},
                onBack = noop,
                onHome = noop
            )
        }
    }
}

@Preview(
    name = "Updates - compact Android",
    widthDp = 360,
    heightDp = 780,
    showBackground = true
)
@Composable
private fun UpdatesPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "en") {
            UpdatesPageUi(
                tab = 0,
                onTabChanged = {},
                updates = listOf(
                    CommunityUpdate(
                        id = "design-only-update",
                        type = "event",
                        title = "Sample community event",
                        date = "",
                        description = "Design preview only.",
                        imageUrl = "",
                        location = "Bhuj"
                    )
                ),
                loading = false,
                more = false,
                error = null,
                onRefresh = noop,
                onLoadMore = noop,
                onOpenImage = {},
                onBack = noop,
                onHome = noop
            )
        }
    }
}

@Preview(
    name = "Members - compact Android",
    widthDp = 360,
    heightDp = 780,
    showBackground = true
)
@Composable
private fun LeadershipPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "en") {
            LeadershipPageUi(
                tab = "akhil",
                onTab = {},
                level = "district",
                onLevel = {},
                taluka = "",
                onTaluka = {},
                village = "",
                onVillage = {},
                members = listOf(
                    LeadershipMember(
                        id = "design-only-member",
                        name = "Sample name",
                        nameGu = "નમૂનાનું નામ",
                        role = "President",
                        samaj = "Akhil Kutch Muslim Samaj",
                        age = 45,
                        taluka = "",
                        cityVillage = ""
                    )
                ),
                loading = false,
                loaded = true,
                error = null,
                more = false,
                onRefresh = noop,
                onMore = noop,
                onView = {},
                onBack = noop,
                onHome = noop
            )
        }
    }
}

@Preview(
    name = "Help - budget device",
    widthDp = 360,
    heightDp = 780,
    showBackground = true
)
@Composable
private fun HelpPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "gu") {
            HelpPageUi(
                section = KmcHelpSection.ALL,
                tab = 2,
                backendTab = 2,
                onTabChange = {},
                bloodGroup = "",
                onBloodGroupChange = {},
                taluka = "",
                onTalukaChange = {},
                talukaOptions = listOf("", "Bhuj"),
                records = listOf(
                    HelpDirectoryItem(
                        id = "preview-doctor",
                        name = "Example Doctor",
                        specialization = "General Medicine",
                        organisation = "Preview Clinic",
                        location = "Bhuj",
                        verified = false
                    )
                ),
                loading = false,
                more = false,
                error = null,
                onRefresh = noop,
                onLoadMore = noop,
                bookingService = null,
                bookingBusy = false,
                bookingDone = false,
                bookingError = false,
                bookingDraft = AmbulanceRequestDraft(),
                bookingBilingual = emptyMap(),
                onBookingValueChange = { _, _ -> },
                onBookingCounterpartChange = { _, _ -> },
                onOpenBooking = {},
                onCloseBooking = noop,
                onSubmitBooking = {},
                onBack = noop,
                onHome = noop
            )
        }
    }
}

@Preview(
    name = "Feedback - budget device",
    widthDp = 360,
    heightDp = 780,
    showBackground = true
)
@Composable
private fun FeedbackPreview() {
    KutchTheme {
        CompositionLocalProvider(LocalKmcLanguage provides "en") {
            FeedbackPageUi(
                tab = 1,
                onTabChange = {},
                categoryOptions = listOf("Suggestion"),
                category = "Suggestion",
                onCategoryChange = {},
                message = "",
                messageTranslation = BilingualText.fromInput(""),
                onMessageChange = {},
                onCounterpartChange = {},
                saving = false,
                submitted = false,
                submitError = false,
                tickets = listOf(
                    FeedbackTicket(
                        id = "preview-ticket",
                        category = "Suggestion",
                        status = "New",
                        message = "This is only a design preview.",
                        replies = listOf(
                            FeedbackReply(
                                BilingualText.fromInput("Preview response")
                            )
                        )
                    )
                ),
                loading = false,
                more = false,
                error = null,
                onRefresh = noop,
                onLoadMore = noop,
                onSubmit = noop,
                onBack = noop,
                onHome = noop
            )
        }
    }
}
