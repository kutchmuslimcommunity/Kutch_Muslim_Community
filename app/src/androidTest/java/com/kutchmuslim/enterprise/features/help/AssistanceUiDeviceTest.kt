package com.kutchmuslim.enterprise.features.help

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.core.designsystem.KutchTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import android.graphics.Bitmap
import java.io.File

@RunWith(AndroidJUnit4::class)
class AssistanceUiDeviceTest {
    @get:Rule val compose = createComposeRule()
    private val active = mutableIntStateOf(0)
    private fun render(gu: Boolean = false, empty: Boolean = false, error: String? = null) {
        compose.setContent {
            KutchTheme(darkTheme = false) {
                Scaffold { padding ->
                    Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                val index = active.intValue
                val record = HelpDirectoryItem("fixture-$index", name = (if (gu) listOf("નમૂના ડૉક્ટર", "નમૂના વકીલ", "નમૂના કાનૂની સેવા") else listOf("Fixture Doctor", "Fixture Lawyer", "Fixture Legal"))[index],
                    specialization = (if (gu) listOf("તબીબી સેવા", "દીવાની કાયદો", "કાનૂની સહાય") else listOf("Medical care", "Civil law", "Legal aid"))[index], location = if (gu) "ભુજ" else "Bhuj", organisation = if (gu) "કાર્યાલય ૧૨" else "Fixture office", phone = "9000000000")
                AssistanceUi(gu, index, listOf(if (gu) "૨૪+" else "24+", "18", "8"), if (empty) emptyList() else listOf(record), false, false, error,
                    { active.intValue = it }, {}, {}, {}, {})
                    }
                }
            }
        }
    }
    private fun screenshot(name: String) {
        compose.waitForIdle()
        val inst = InstrumentationRegistry.getInstrumentation()
        val dir = File(inst.targetContext.getExternalFilesDir(null), "assistance-ui-audit").apply { mkdirs() }
        val bmp = requireNotNull(inst.uiAutomation.takeScreenshot())
        File(dir, "$name.png").outputStream().use { check(bmp.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bmp.recycle()
    }
    @Test fun categoriesAndCards() {
        render()
        compose.onNodeWithTag("assistance_category_0").assertIsSelected()
        compose.onNodeWithTag("assistance_category_1").assertIsNotSelected()
        compose.onNodeWithTag("assistance_category_2").assertIsNotSelected()
        (0..2).forEach {
            compose.onNodeWithTag("assistance_category_art_$it", useUnmergedTree = true)
                .assertWidthIsEqualTo(64.dp).assertHeightIsEqualTo(64.dp)
            compose.onNodeWithTag("assistance_category_$it").assertHeightIsAtLeast(100.dp)
        }
        val heights = (0..2).map { compose.onNodeWithTag("assistance_category_$it").fetchSemanticsNode().boundsInRoot.height }
        check(heights.maxOrNull()!! - heights.minOrNull()!! <= 1f) { "Category tabs must have equal height" }
        compose.onNodeWithText("Legal Aid & Services · 8").assertExists()
        compose.onNodeWithText("Fixture Doctor").assertExists()
        screenshot("01-doctors")
        compose.onNodeWithTag("assistance_category_1").performClick().assertIsSelected()
        compose.onNodeWithTag("assistance_category_0").assertIsNotSelected()
        compose.onNodeWithTag("assistance_category_2").assertIsNotSelected()
        compose.onNodeWithText("Fixture Lawyer").assertExists()
        screenshot("02-lawyers")
        compose.onNodeWithTag("assistance_category_2").performClick().assertIsSelected()
        compose.onNodeWithTag("assistance_category_0").assertIsNotSelected()
        compose.onNodeWithTag("assistance_category_1").assertIsNotSelected()
        compose.onNodeWithText("Fixture Legal").assertExists()
        screenshot("03-legal")
    }
    @Test fun gujaratiAndAsciiCounts() {
        render(gu = true)
        compose.onNodeWithText("સહાય").assertExists()
        compose.onNodeWithText("24+", substring = true).assertExists()
        compose.onNodeWithText("કાનૂની સહાય અને સેવાઓ · 8").assertExists()
        compose.onNodeWithText("કાર્યાલય 12").assertExists()
        compose.onNodeWithText("નમૂના ડૉક્ટર").assertExists()
        screenshot("04-gujarati")
    }
    @Test fun specificErrorPresentation() {
        render(empty = true, error = "Invalid directory response")
        compose.onNodeWithText("The directory response was invalid. Retry loading. [ASSISTANCE_INVALID_RESPONSE]").assertExists()
        compose.onNodeWithText("Retry").assertHasClickAction()
        screenshot("06-error")
    }
    @Test fun deferredFiltersAndEmptyState() {
        render(empty = true)
        compose.onNodeWithText("Search and filters will be enabled in the next phase.").assertExists()
        compose.onNodeWithText("No approved listings available.").assertExists()
        screenshot("05-empty")
    }
}
