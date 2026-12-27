package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp

@Composable
internal fun MatrimonialChildrenContent(
    gu: Boolean, editing: Boolean, saved: Map<String, Any?>,
    recordDraft: Map<String, List<Map<String, String>>>,
    onRecordsChange: (String, List<Map<String, String>>) -> Unit
) {
    val children = recordsFor("matrimonial", "childrenDetails", saved, recordDraft)
    children.forEachIndexed { index, child ->
        HorizontalDivider(color = MainProfilePalette.Line)
        Text(if (gu) "સંતાન ${index + 1}" else "Child ${index + 1}", color = MainProfilePalette.Family, fontSize = 13.sp)
        if (editing) {
            MatrimonialChoiceField(if (gu) "લિંગ" else "Gender", child["gender"].orEmpty(), gu,
                listOf(SpecialChoice("Male", "Male", "પુરુષ"), SpecialChoice("Female", "Female", "સ્ત્રી"),
                    SpecialChoice("Other", "Other", "અન્ય"))) { next ->
                onRecordsChange("childrenDetails", children.toMutableList().apply { set(index, child + ("gender" to next)) })
            }
            MatrimonialChoiceField(if (gu) "ઉંમર (વર્ષ)" else "Age (years)", child["age"].orEmpty(), gu, matrimonialNumberChoices(0..60)) { next ->
                onRecordsChange("childrenDetails", children.toMutableList().apply { set(index, child + ("age" to next)) })
            }
            TextButton(onClick = { onRecordsChange("childrenDetails", children.filterIndexed { i, _ -> i != index }) }) {
                Text(if (gu) "દૂર કરો" else "Remove child", color = ErrorRed)
            }
        } else {
            val gender = when (child["gender"].orEmpty()) {
                "Male" -> if (gu) "પુરુષ" else "Male"
                "Female" -> if (gu) "સ્ત્રી" else "Female"
                "Other" -> if (gu) "અન્ય" else "Other"
                else -> child["gender"].orEmpty()
            }
            MainProfileReadLine(if (gu) "લિંગ" else "Gender", gender)
            MainProfileReadLine(if (gu) "ઉંમર (વર્ષ)" else "Age (years)", child["age"].orEmpty())
        }
    }
    if (editing && children.size < 20) {
        OutlinedButton(onClick = { onRecordsChange("childrenDetails", children + mapOf("gender" to "", "age" to "")) }) {
            Text(if (gu) "+ સંતાન ઉમેરો" else "+ Add child", color = Blue)
        }
    }
}
