package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainProfileVisualUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allFourNavigationActionsRemainAvailable() {
        val tab = mutableStateOf(0)
        compose.setContent {
            MaterialTheme { MemberProfileBottomNavigationUi(false, tab.value) { tab.value = it } }
        }
        listOf("Personal", "Family", "Professional", "Specialized").forEachIndexed { index, title ->
            compose.onNodeWithText(title).performClick().assertIsSelected()
            compose.runOnIdle { assertEquals(index, tab.value) }
        }
    }

    @Test fun gujaratiNavigationRetainsSelection() {
        val tab = mutableStateOf(1)
        compose.setContent {
            MaterialTheme { MemberProfileBottomNavigationUi(true, tab.value) { tab.value = it } }
        }
        compose.onNodeWithText("પરિવાર").assertIsSelected()
        compose.onNodeWithText("વ્યવસાયિક").performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(2, tab.value) }
    }

    @Test fun identityPhotoActionAndCachedNoticeRemainAvailable() {
        var clicks = 0
        compose.setContent {
            MaterialTheme {
                MemberProfileIdentityUi(false, "Example Member", "01234567", null,
                    uploadingPhoto = false, cached = true, onPhotoClick = { clicks++ })
            }
        }
        compose.onNodeWithText("Example Member").assertIsDisplayed()
        compose.onNodeWithText("Member ID: 01234567").assertIsDisplayed()
        compose.onNodeWithText("Cached profile").assertIsDisplayed()
        compose.onNodeWithContentDescription("Change profile photo").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test fun sectionShowsFieldAndMissingValueWithoutChangingStoredData() {
        compose.setContent {
            MaterialTheme {
                MainProfileSection("Personal Details", MainProfileTone.Personal) {
                    MainProfileReadLine("Name", "Example")
                    MainProfileReadLine("Mobile", "")
                }
            }
        }
        compose.onNodeWithText("Personal Details").assertIsDisplayed()
        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("—").assertIsDisplayed()
    }

    @Test fun editActionsStillDispatchExactlyOnce() {
        var saves = 0
        var cancels = 0
        compose.setContent {
            MaterialTheme { MemberProfileEditActionsUi(false, false, { cancels++ }, { saves++ }) }
        }
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("✓ Save Changes").performClick()
        compose.runOnIdle {
            assertEquals(1, saves)
            assertEquals(1, cancels)
        }
    }
}
