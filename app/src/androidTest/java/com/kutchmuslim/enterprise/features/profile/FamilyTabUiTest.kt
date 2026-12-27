package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kutchmuslim.enterprise.features.registration.RegOption
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FamilyTabUiTest {
    @get:Rule val compose = createComposeRule()
    private val options = listOf(RegOption("Son", "Son", "પુત્ર"))
    private val row = Dependent(memberId = "01234567", name = "Example", relation = "Son")

    @Test fun readModeShowsNameRelationAndIdWithoutEditActions() {
        compose.setContent {
            MaterialTheme {
                FamilyDependentCardUi(false, false, 0, row, null, options, "",
                    {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Example").assertIsDisplayed()
        compose.onNodeWithText("Son").assertIsDisplayed()
        compose.onNodeWithText("Member ID: 01234567").assertIsDisplayed()
        compose.onNodeWithText("Fetch").assertDoesNotExist()
        compose.onNodeWithText("Remove dependent").assertDoesNotExist()
    }

    @Test fun fetchDispatchesOnceWithValidExistingId() {
        var fetched = 0
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FamilyDependentCardUi(false, true, 0, row, null, options, "Example surname",
                        {}, {}, {}, { fetched++ }, {})
                }
            }
        }
        compose.onNodeWithText("Fetch").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, fetched) }
    }

    @Test fun incompleteIdDisablesFetch() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    FamilyDependentCardUi(false, true, 0, row.copy(memberId = "0123"), null,
                        options, "", {}, {}, {}, {}, {})
                }
            }
        }
        compose.onNodeWithText("Fetch").assertIsNotEnabled()
    }

    @Test fun emptyGujaratiViewDisplaysEmptyState() {
        compose.setContent {
            MaterialTheme {
                FamilyDependentsSectionUi(true, false, emptyList(), null, options, true, "",
                    { _, _ -> }, { _, _ -> }, { _, _ -> }, { _, _ -> }, {}, {})
            }
        }
        compose.onNodeWithText("કોઈ આશ્રિત સભ્ય ઉમેરેલો નથી.").assertIsDisplayed()
        compose.onNodeWithText("આશ્રિત સભ્ય ઉમેરો").assertDoesNotExist()
    }

    @Test fun onlyDependentsHasMemberCountAndReadDetailsExpand() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MemberProfileFamilyTabUi(
                        gu = false, gender = "Female", maritalStatus = "Married", editing = false,
                        dependents = listOf(row), loadingDependentId = null, relationOptions = options,
                        canAddDependent = true, memberSurname = "",
                        displayValue = { key -> when (key) {
                            "fatherName" -> "Example father"
                            "husbandName" -> "Example spouse"
                            else -> ""
                        } },
                        onDependentRelationChange = { _, _ -> }, onDependentIdChange = { _, _ -> },
                        onDependentChange = { _, _ -> }, onDependentFetch = { _, _ -> },
                        onDependentRemove = {}, onAddDependent = {},
                        renderField = { _, en, _, _, _, _ -> androidx.compose.material3.Text(en) },
                        renderSelect = { _, en, _, _, _ -> androidx.compose.material3.Text(en) }
                    )
                }
            }
        }
        compose.onAllNodesWithText("1 Member").assertCountEquals(1)
        compose.onAllNodesWithText("2 Members").assertCountEquals(0)
        compose.onNodeWithText("Parents").assertExists()
        compose.onNodeWithText("Spouse").assertExists()
        compose.onNodeWithText("Father Living").assertDoesNotExist()
        compose.onNodeWithText("Example father").performClick()
        compose.onNodeWithText("Father Living").assertIsDisplayed()
        compose.onNodeWithText("Example father").performClick()
        compose.onNodeWithText("Father Living").assertDoesNotExist()
    }

    @Test fun editModeShowsFieldsWithoutExpanding() {
        compose.setContent {
            MaterialTheme {
                FamilyDirectoryMember(false, true, "Father", "Example father", "01234567", MainProfileTone.Personal) {
                    androidx.compose.material3.Text("Father Living")
                }
            }
        }
        compose.onNodeWithText("Father Living").assertIsDisplayed()
    }

    @Test fun marriedMaleShowsWifeWithoutSpouseCount() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MemberProfileFamilyTabUi(
                        gu = false, gender = "Male", maritalStatus = "Married", editing = false,
                        dependents = listOf(row), loadingDependentId = null, relationOptions = options,
                        canAddDependent = true, memberSurname = "",
                        displayValue = { key -> when (key) {
                            "wifeName" -> "Example wife"
                            "wifeAadhaar" -> "02345678"
                            else -> ""
                        } },
                        onDependentRelationChange = { _, _ -> }, onDependentIdChange = { _, _ -> },
                        onDependentChange = { _, _ -> }, onDependentFetch = { _, _ -> },
                        onDependentRemove = {}, onAddDependent = {},
                        renderField = { _, en, _, _, _, _ -> androidx.compose.material3.Text(en) },
                        renderSelect = { _, en, _, _, _ -> androidx.compose.material3.Text(en) }
                    )
                }
            }
        }
        compose.onNodeWithText("Spouse").assertExists()
        compose.onNodeWithText("Wife").assertExists()
        compose.onNodeWithText("Example wife").assertExists()
        compose.onNodeWithText("Member ID: 02345678").assertExists()
        compose.onAllNodesWithText("1 Member").assertCountEquals(1)
    }

    @Test fun spouseCorrectionAvailableInMarriedMaleEditMode() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MemberProfileFamilyTabUi(
                        gu = false, gender = "Male", maritalStatus = "Married", editing = true,
                        dependents = emptyList(), loadingDependentId = null, relationOptions = options,
                        canAddDependent = true, memberSurname = "Example",
                        displayValue = { if (it == "wifeAadhaar") "02345678" else "" },
                        onDependentRelationChange = { _, _ -> }, onDependentIdChange = { _, _ -> },
                        onDependentChange = { _, _ -> }, onDependentFetch = { _, _ -> },
                        onDependentRemove = {}, onAddDependent = {},
                        renderField = { _, en, _, _, _, _ -> androidx.compose.material3.Text(en) },
                        renderSelect = { _, en, _, _, _ -> androidx.compose.material3.Text(en) },
                        renderSpouseCorrection = { role, id -> androidx.compose.material3.Text("Correct $role $id") }
                    )
                }
            }
        }
        compose.onNodeWithText("Correct Wife 02345678").assertExists()
    }

    @Test fun editingDelegatesBothParentLookupRows() {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    MemberProfileFamilyTabUi(
                        gu = false, gender = "Male", maritalStatus = "Married", editing = true,
                        dependents = emptyList(), loadingDependentId = null, relationOptions = options,
                        canAddDependent = true, memberSurname = "Example",
                        displayValue = { when(it) { "fatherAadhaar" -> "01234567"; "motherAadhaar" -> "02345678"; else -> "" } },
                        onDependentRelationChange = { _, _ -> }, onDependentIdChange = { _, _ -> },
                        onDependentChange = { _, _ -> }, onDependentFetch = { _, _ -> },
                        onDependentRemove = {}, onAddDependent = {},
                        renderField = { _, en, _, _, _, _ -> androidx.compose.material3.Text(en) },
                        renderSelect = { _, en, _, _, _ -> androidx.compose.material3.Text(en) },
                        renderParentCorrection = { role, id -> androidx.compose.material3.Text("Lookup $role $id") }
                    )
                }
            }
        }
        compose.onNodeWithText("Lookup Father 01234567").assertExists()
        compose.onNodeWithText("Lookup Mother 02345678").assertExists()
    }
}
