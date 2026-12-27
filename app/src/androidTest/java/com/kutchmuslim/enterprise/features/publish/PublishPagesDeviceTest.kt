package com.kutchmuslim.enterprise.features.publish

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.width
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.espresso.matcher.RootMatchers.isDialog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kutchmuslim.enterprise.core.designsystem.KutchTheme
import com.kutchmuslim.enterprise.core.localization.LocalKmcLanguage
import com.kutchmuslim.enterprise.features.shared.MigrationRules
import com.kutchmuslim.enterprise.features.shared.PublicRecord
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Actual rendered Compose components and Android wheel dialogs on the selected device.
 * No real account, submission, deletion, or Firebase mutation is used by these tests. */
@RunWith(AndroidJUnit4::class)
class PublishPagesDeviceTest {
    @get:Rule val compose = createComposeRule()
    private val tab = mutableIntStateOf(0)
    private val history = mutableStateOf(true)
    private val all = mutableStateOf(false)
    private val notice = mutableStateOf("")
    private val values = List(3) { mutableStateMapOf<String, String>() }
    private val noop: () -> Unit = {}
    private val submitted = mutableStateListOf<PublicRecord>()
    private val consent = mutableStateOf(false)
    private val photo = mutableStateOf(false)
    private val samples = listOf(
        PublicRecord("fixture-death", mapOf("kind" to "death", "nameOfDeceased" to "Test member", "status" to "Pending", "date" to "01/01/2020")),
        PublicRecord("fixture-job", mapOf("kind" to "job", "title" to "Test job", "status" to "Approved")),
        PublicRecord("fixture-event", mapOf("kind" to "event", "title" to "Test event", "status" to "Pending")))

    private fun render(gu: Boolean = false) {
        compose.setContent {
            KutchTheme {
                CompositionLocalProvider(LocalKmcLanguage provides if (gu) "gu" else "en") {
                    val context = LocalContext.current
                    val index = tab.intValue
                    val draft = values[index]
                    PublishUi(PublishUiState(gu = gu, tab = index, history = history.value, showAll = all.value,
                        canReview = false, contactConsent = consent.value, busy = false, fetching = false,
                        notice = notice.value, values = draft, bilingualFields = emptyMap(), isEditing = false,
                        hasPhoto = photo.value, records = (if (all.value) samples else listOf(samples[index])) + submitted.filter { all.value || it.text("kind") == listOf("death", "job", "event")[index] }, loading = false, more = false, error = null),
                        PublishUiActions(onReview = noop, onTab = { tab.intValue = it; all.value = false },
                            onHistory = { history.value = it; notice.value = "" }, onShowAll = { all.value = !all.value },
                            onEdit = {}, onDelete = {}, onRefresh = noop, onLoadMore = noop,
                            onField = { key, value -> draft[key] = value }, onCounterpart = { _, _ -> },
                            onLookupMember = { if (draft["aadhaar"] == "12345678") draft["nameOfDeceased"] = "Synthetic fixture member" }, onContactConsent = { consent.value = it },
                            onDate = { showPublicationDatePicker(context, index == 0, draft["date"].orEmpty(), gu) { draft["date"] = it } },
                            onPhoto = { photo.value = true }, onCancelEdit = noop,
                            onSubmit = {
                                val error = PublicationFormLogic.validate(index, draft, gu)
                                if (error != null) notice.value = error else {
                                    val payload = PublicationFormLogic.payload(index, draft, emptyMap(), consent.value)
                                    val fields = PublicationFormLogic.fields(draft).mapValues { it.value as Any }
                                    submitted.add(PublicRecord("synthetic-${submitted.size}", fields + mapOf(
                                        "kind" to payload.getValue("kind"), "status" to (if (index == 1) "Approved" else "Pending"), "publicationMode" to (if (index == 1) "direct" else ""), "imageAttached" to photo.value)))
                                    draft.clear(); history.value = true; notice.value = "Fixture submitted"; photo.value = false
                                }
                            }),
                        onBack = noop, onHome = noop)
                }
            }
        }
    }
    private fun screenshot(name: String, waitForCompose: Boolean = true) {
        if (waitForCompose) compose.waitForIdle()
        val inst = InstrumentationRegistry.getInstrumentation()
        val dir = File(checkNotNull(inst.targetContext.getExternalFilesDir(null)), "publish-audit").apply { mkdirs() }
        inst.waitForIdleSync()
        val bitmap = checkNotNull(inst.uiAutomation.takeScreenshot())
        try {
            File(dir, "$name.png").outputStream().use { assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
            if (name == "01_dashboard_en") {
                // Verify that each approved category background is actually rendered on device.
                val expected = listOf(0xFFE4EEE8.toInt(), 0xFFE3EDFC.toInt(), 0xFFE4F3EA.toInt())
                val counts = IntArray(expected.size)
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                for (i in pixels.indices step 13) {
                    val pixel = pixels[i]
                    expected.forEachIndexed { index, target ->
                        if (kotlin.math.abs(android.graphics.Color.red(pixel) - android.graphics.Color.red(target)) <= 2 &&
                            kotlin.math.abs(android.graphics.Color.green(pixel) - android.graphics.Color.green(target)) <= 2 &&
                            kotlin.math.abs(android.graphics.Color.blue(pixel) - android.graphics.Color.blue(target)) <= 2) counts[index]++
                    }
                }
                counts.forEachIndexed { index, count -> assertTrue("Category background $index not visible ($count sampled pixels)", count >= 30) }
            }
        }
        finally { bitmap.recycle() }
    }
    @Test fun tabsOpenSeparateEditorsAndReturn() {
        render()
        compose.onNodeWithText("Test member").assertIsDisplayed()
        compose.onNodeWithText("Test job").assertDoesNotExist()
        compose.onNodeWithText("View All").performClick()
        compose.onNodeWithText("Test job").assertIsDisplayed()
        compose.onNodeWithText("By category").performClick()
        assertBlueButton("publish_add")
        screenshot("01_dashboard_en")
        val labels = listOf("Death News", "Job", "Event")
        val keys = listOf("death", "job", "event")
        labels.forEachIndexed { index, label ->
            compose.onNodeWithTag("publish_tab_$index").performClick().assertIsSelected()
            compose.onNodeWithTag("publish_add_label", useUnmergedTree = true).assertTextContains(label)
            compose.onNodeWithTag("publish_add").performClick()
            compose.onNodeWithTag("publish_editor_${keys[index]}").assertIsDisplayed()
            compose.onNodeWithTag("publish_tab_$index").assertDoesNotExist()
            if (index == 0) {
                val fetch = compose.onNodeWithTag("publish_fetch_member")
                fetch.performScrollTo().assertIsNotEnabled().assertIsDisplayed()
                val image = fetch.captureToImage().toPixelMap()
                var blue = 0
                var white = 0
                for (y in 0 until image.height) for (x in 0 until image.width) {
                    val color = image[x, y].toArgb()
                    if (color == 0xFF5969B8.toInt()) blue++
                    if (color == android.graphics.Color.WHITE && x > image.width / 4 && x < image.width * 3 / 4 && y > image.height / 4 && y < image.height * 3 / 4) white++
                }
                assertTrue("Disabled fetch button background not visible", blue > image.width * image.height / 4)
                assertTrue("Disabled fetch button white label not visible", white > 5)
            }
            screenshot("02_editor_${keys[index]}")
            compose.onNodeWithContentDescription("Back").performClick()
            compose.onNodeWithTag("publish_tab_$index").assertIsSelected()
        }
    }
    @Test fun wheelDialogsAndValidationUseRealUi() {
        render()
        for (index in listOf(0, 2)) {
            compose.onNodeWithTag("publish_tab_$index").performClick()
            compose.onNodeWithTag("publish_add").performClick()
            compose.onNodeWithTag("publish_date", useUnmergedTree = true).performScrollTo().performClick()
            onView(withContentDescription("Day")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withContentDescription("Month")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withContentDescription("Year")).inRoot(isDialog()).check(matches(isDisplayed()))
            screenshot("03_wheel_$index", false)
            onView(withText("Select")).inRoot(isDialog()).perform(click())
            compose.runOnIdle {
                val date = values[index]["date"].orEmpty()
                assertTrue(Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}").matches(date))
                assertTrue(if(index == 0) MigrationRules.validDate(date) else MigrationRules.validEventDate(date))
            }
            compose.onNodeWithTag("publish_submit").performScrollTo().performClick()
            compose.onNodeWithText("Description is required").assertExists()
            compose.onNodeWithContentDescription("Back").performClick()
        }
    }
    @Test fun gujaratiTabsAndEditor() {
        render(true)
        compose.onNodeWithTag("publish_tab_0").assertTextContains("અવસાન સમાચાર")
        compose.onNodeWithTag("publish_tab_1").assertTextContains("નોકરી")
        compose.onNodeWithTag("publish_tab_2").assertTextContains("કાર્યક્રમ")
        screenshot("04_dashboard_gu")
        compose.onNodeWithTag("publish_tab_2").performClick()
        compose.onNodeWithTag("publish_add_label", useUnmergedTree = true).assertTextContains("કાર્યક્રમ")
        compose.onNodeWithTag("publish_add").performClick()
        compose.onNodeWithTag("publish_editor_event").assertIsDisplayed()
        screenshot("05_event_gu")
    }
    private fun enter(key: String, value: String) {
        compose.onNodeWithTag("publish_field_$key").performScrollTo().performTextReplacement(value)
        compose.waitForIdle()
    }
    // A touch-based submission of an empty form is already covered in
    // wheelDialogsAndValidationUseRealUi. Use the accessibility click action for
    // the filled-form path after the IME has been dismissed; the same UI onClick
    // runs, without racing moving scroll coordinates or native dialog animations.
    private fun clickFormControl(tag: String) {
        closeSoftKeyboard()
        compose.waitForIdle()
        compose.onNodeWithTag(tag, useUnmergedTree = tag == "publish_date").performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag(tag, useUnmergedTree = tag == "publish_date").assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick) { action ->
                assertTrue("Click action rejected: $tag", action())
            }
        compose.waitForIdle()
    }

    private fun syntheticSubmission(index: Int) {
        render()
        val kinds = listOf("death", "job", "event")
        compose.onNodeWithTag("publish_tab_$index").performClick().assertIsSelected()
        compose.onNodeWithTag("publish_add").performClick()
        compose.onNodeWithTag("publish_editor_${kinds[index]}").assertExists()
        when (index) {
            0 -> {
                enter("aadhaar", "12345678")
                closeSoftKeyboard()
                compose.waitForIdle()
                assertBlueButton("publish_fetch_member")
                compose.onNodeWithTag("publish_fetch_member").performScrollTo().assertIsEnabled()
                    .performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
                compose.runOnIdle { assertEquals("Synthetic fixture member", values[index]["nameOfDeceased"]) }
            }
            1 -> {
                enter("title", "Synthetic driver vacancy")
                enter("company", "Synthetic company")
                enter("location", "Bhuj fixture")
                enter("qualification", "Graduate")
                enter("salary", "25000")
                enter("contact", "9876543210")
                clickFormControl("publish_contact_consent")
                compose.runOnIdle { assertTrue("Contact consent not selected", consent.value) }
            }
            2 -> enter("title", "Synthetic community event")
        }
        if (index != 1) {
            clickFormControl("publish_date")
            onView(withText("Select")).inRoot(isDialog()).perform(click())
            compose.runOnIdle {
                val date = values[index]["date"].orEmpty()
                assertTrue("Date not committed: $date", Regex("[0-9]{2}/[0-9]{2}/[0-9]{4}").matches(date))
                assertTrue("Date violates category rules: $date",
                    if (index == 0) MigrationRules.validDate(date) else MigrationRules.validEventDate(date))
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertBlueButton("publish_photo")
            clickFormControl("publish_photo")
            compose.onNodeWithText("Photo selected — change").assertExists()
            compose.runOnIdle { assertTrue("Photo fixture not selected", photo.value) }
        }
        enter("description", "Synthetic publication for isolated device test")
        closeSoftKeyboard()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("Description lost", "Synthetic publication for isolated device test", values[index]["description"])
            assertEquals("Form failed validation: ${values[index].keys}", null,
                PublicationFormLogic.validate(index, values[index], false))
        }
        assertBlueButton("publish_submit")
        compose.onNodeWithTag("publish_submit").assertTextContains(if (index == 1) "Publish Job" else "Submit for approval")
        screenshot("06_filled_${kinds[index]}")
        clickFormControl("publish_submit")
        compose.runOnIdle {
            assertTrue("Still in editor after submission; notice=${notice.value}", history.value)
            assertEquals("Submission not recorded; notice=${notice.value}", 1, submitted.size)
            assertEquals(if (index == 1) "Approved" else "Pending", submitted.single().text("status"))
            if (index == 1) assertEquals("direct", submitted.single().text("publicationMode"))
            assertEquals(kinds[index], submitted.single().text("kind"))
            assertEquals("Synthetic publication for isolated device test", submitted.single().text("description"))
            assertEquals(index != 1, submitted.single().fields["imageAttached"])
            assertTrue("Draft not cleared after submission", values[index].isEmpty())
        }
        compose.onNodeWithTag("publish_tab_$index").assertIsSelected()
        val title = listOf("Synthetic fixture member", "Synthetic driver vacancy", "Synthetic community event")[index]
        compose.onNodeWithText(title).assertExists()
        if (index == 1) compose.onNodeWithText("Published").assertExists()
        screenshot("07_saved_${kinds[index]}")
    }

    private fun assertBlueButton(tag: String) {
        closeSoftKeyboard()
        compose.waitForIdle()
        val node = compose.onNodeWithTag(tag)
        // Dashboard FAB is not in a scrollable container.
        if (tag != "publish_add") node.performScrollTo()
        node.assertIsEnabled().assertIsDisplayed()
        val pixels = node.captureToImage().toPixelMap()
        var blue = 0
        var white = 0
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val c = pixels[x, y].toArgb()
            if (c == 0xFF3F51B5.toInt()) blue++
            if (c == android.graphics.Color.WHITE && x > pixels.width / 4 && x < pixels.width * 3 / 4 && y > pixels.height / 4 && y < pixels.height * 3 / 4) white++
        }
        assertTrue("$tag does not show Registration blue", blue > pixels.width * pixels.height / 4)
        assertTrue("$tag has no visible white foreground", white > 5)
    }

    @Test fun manualDateEntryAndWheelStayInSync() {
        render()
        val today = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(java.util.Date())
        for (index in listOf(0, 2)) {
            compose.onNodeWithTag("publish_tab_$index").performClick()
            compose.onNodeWithTag("publish_add").performClick()
            enter("date", "31022024")
            compose.onNodeWithText("Enter a valid date within the allowed range").assertExists()
            enter("date", today.replace("/", ""))
            compose.runOnIdle { assertEquals(today, values[index]["date"]) }
            compose.onNodeWithText("Enter a valid date within the allowed range").assertDoesNotExist()
            val calendar = compose.onNodeWithTag("publish_date", useUnmergedTree = true)
            calendar.performScrollTo().assertIsEnabled().assertIsDisplayed()
            val iconBounds = calendar.getUnclippedBoundsInRoot()
            val fieldBounds = compose.onNodeWithTag("publish_field_date").getUnclippedBoundsInRoot()
            assertTrue("Calendar is not compact", iconBounds.width.value <= 56f)
            assertTrue("Calendar must be inside the right side of date field",
                iconBounds.left.value >= fieldBounds.left.value + fieldBounds.width.value / 2 &&
                iconBounds.right.value <= fieldBounds.right.value + 1f &&
                iconBounds.top.value >= fieldBounds.top.value - 1f &&
                iconBounds.bottom.value <= fieldBounds.bottom.value + 1f)
            val iconPixels = calendar.captureToImage().toPixelMap()
            var blue = 0
            for (y in 0 until iconPixels.height) for (x in 0 until iconPixels.width) {
                if (iconPixels[x, y].toArgb() == 0xFF3F51B5.toInt()) blue++
            }
            assertTrue("Calendar icon is not Registration blue", blue > 5)
            screenshot("08_manual_date_$index")
            clickFormControl("publish_date")
            onView(withText("Select")).inRoot(isDialog()).perform(click())
            compose.runOnIdle { assertEquals(today, values[index]["date"]) }
            enter("date", "")
            compose.runOnIdle { assertEquals("", values[index]["date"]) }
            closeSoftKeyboard()
            compose.onNodeWithContentDescription("Back").performClick()
        }
    }

    @Test fun deathSyntheticSubmissionAndReadBack() = syntheticSubmission(0)
    @Test fun jobSyntheticSubmissionAndReadBack() = syntheticSubmission(1)
    @Test fun eventSyntheticSubmissionAndReadBack() = syntheticSubmission(2)
}
