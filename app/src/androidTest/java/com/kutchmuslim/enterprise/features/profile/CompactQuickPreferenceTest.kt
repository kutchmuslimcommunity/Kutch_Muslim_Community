package com.kutchmuslim.enterprise.features.profile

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
class CompactQuickPreferenceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun yesAndNoAreMutuallyExclusive() {
        val saved = mutableStateOf("")
        compose.setContent {
            MaterialTheme {
                CompactQuickPreference("Are you a Politician?", "", saved.value,
                    false, true, false, { saved.value = it })
            }
        }
        compose.onNodeWithText("Yes").assertIsNotSelected().performClick().assertIsSelected()
        compose.onNodeWithText("No").assertIsNotSelected().performClick().assertIsSelected()
        compose.onNodeWithText("Yes").assertIsNotSelected()
        compose.runOnIdle { assertEquals("No", saved.value) }
    }

    @Test fun eligibilityDisablesOnlyYesInGujarati() {
        val saved = mutableStateOf("Yes")
        compose.setContent {
            MaterialTheme {
                CompactQuickPreference("શું તમે ડૉક્ટર છો?", "", saved.value,
                    true, true, false, { saved.value = it }, yesAllowed = false)
            }
        }
        compose.onNodeWithText("હા").assertIsSelected().assertIsNotEnabled()
        compose.onNodeWithText("ના").assertIsEnabled().performClick().assertIsSelected()
        compose.runOnIdle { assertEquals("No", saved.value) }
    }

    @Test fun pendingSaveDisablesBothChoices() {
        compose.setContent {
            MaterialTheme {
                CompactQuickPreference("Looking for Job", "", "No",
                    false, true, true, { error("Pending choice must not write") })
            }
        }
        compose.onNodeWithText("Yes").assertIsNotEnabled()
        compose.onNodeWithText("No").assertIsNotEnabled().assertIsSelected()
    }
}
