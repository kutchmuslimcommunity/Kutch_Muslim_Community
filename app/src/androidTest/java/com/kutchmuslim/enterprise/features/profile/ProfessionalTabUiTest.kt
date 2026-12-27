package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfessionalTabUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun englishAdultShowsOnlyEducationAndWork() {
        compose.setContent {
            MaterialTheme { Column {
                MemberProfileEducationTabUi(false, 30) { _, en, _, _, _ -> Text(en) }
            } }
        }
        listOf("Education", "Islamic Education", "Occupation", "Monthly Income").forEach {
            compose.onNodeWithText(it).assertExists()
        }
        listOf("About Me", "Bio / About Me", "Additional Positions", "Samajik Position", "Political Position").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
    }

    @Test fun gujaratiAdultShowsOnlyEducationAndWork() {
        compose.setContent {
            MaterialTheme { Column {
                MemberProfileEducationTabUi(true, 30) { _, _, gu, _, _ -> Text(gu) }
            } }
        }
        listOf("શિક્ષણ", "ઇસ્લામિક શિક્ષણ", "વ્યવસાય", "માસિક આવક").forEach {
            compose.onNodeWithText(it).assertExists()
        }
        listOf("મારા વિશે", "મારો પરિચય", "વધારાના હોદ્દા", "સામાજિક હોદ્દો", "રાજકીય હોદ્દો").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
    }
}
