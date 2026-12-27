package com.kutchmuslim.enterprise.features.publish

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import com.kutchmuslim.enterprise.features.shared.*

@Composable
internal fun DeathPublicationPage(state: PublishUiState, actions: PublishUiActions, onHome: () -> Unit) {
    val gu = state.gu
    PublicationEditorPage(state, actions, "death", "Death News", "અવસાન સમાચાર", onHome) {
        PublicationSection(bilingual(gu, "Deceased member", "અવસાન પામેલ સભ્ય")) {
        PublicationEntryField(bilingual(gu, "Deceased Member ID *", "અવસાન પામેલ સભ્ય ID *"),
            state.value("aadhaar"), { actions.onField("aadhaar", it) }, 8, number = true, tag = "publish_field_aadhaar")
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        Button(enabled = !state.busy && !state.fetching && MigrationRules.memberId(state.value("aadhaar")),
            onClick = { focus.clearFocus(); keyboard?.hide(); actions.onLookupMember() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("publish_fetch_member"),
            shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(
                containerColor = PublicationBlue, contentColor = Color.White,
                disabledContainerColor = Color(0xFF5969B8), disabledContentColor = Color.White)) {
            Text(bilingual(gu, "Fetch Member", "સભ્ય શોધો"), fontWeight = FontWeight.SemiBold)
        }
        PublicationTextField(state, actions, "death", "nameOfDeceased",
            "Deceased name *", "અવસાન પામેલનું નામ *", 120)
        }
        PublicationDateAndPhoto(state, actions)
    }
}
