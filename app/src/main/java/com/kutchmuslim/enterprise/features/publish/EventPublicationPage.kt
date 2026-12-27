package com.kutchmuslim.enterprise.features.publish

import androidx.compose.runtime.Composable
import androidx.compose.material3.*
import com.kutchmuslim.enterprise.features.shared.*

@Composable
internal fun EventPublicationPage(state: PublishUiState, actions: PublishUiActions, onHome: () -> Unit) {
    PublicationEditorPage(state, actions, "event", "Event", "કાર્યક્રમ", onHome) {
        PublicationSection(bilingual(state.gu, "Event details", "કાર્યક્રમની વિગતો")) {
            PublicationTextField(state, actions, "event", "title", "Event title *", "કાર્યક્રમનું શીર્ષક *", 120)
        }
        PublicationDateAndPhoto(state, actions)
    }
}
