package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText

/** A presentation contract: the screen coordinates validation, Firebase and Android pickers. */
internal data class PublishUiState(
    val gu: Boolean,
    val tab: Int,
    val history: Boolean,
    val showAll: Boolean,
    val canReview: Boolean,
    val contactConsent: Boolean,
    val busy: Boolean,
    val fetching: Boolean,
    val notice: String,
    val values: Map<String, String>,
    val bilingualFields: Map<String, BilingualText>,
    val isEditing: Boolean,
    val hasPhoto: Boolean,
    val records: List<PublicRecord>,
    val loading: Boolean,
    val more: Boolean,
    val error: String?
)

internal class PublishUiActions(
    val onReview: () -> Unit,
    val onTab: (Int) -> Unit,
    val onHistory: (Boolean) -> Unit,
    val onShowAll: () -> Unit,
    val onEdit: (PublicRecord) -> Unit,
    val onDelete: (PublicRecord) -> Unit,
    val onRefresh: () -> Unit,
    val onLoadMore: () -> Unit,
    val onField: (String, String) -> Unit,
    val onCounterpart: (String, String) -> Unit,
    val onLookupMember: () -> Unit,
    val onContactConsent: (Boolean) -> Unit,
    val onDate: () -> Unit,
    val onPhoto: () -> Unit,
    val onCancelEdit: () -> Unit,
    val onSubmit: () -> Unit,
    val loadCachedPhoto: suspend (PublicRecord) -> ByteArray? = { null }
)

@Composable
internal fun PublishUi(state: PublishUiState, actions: PublishUiActions,
                       onBack: () -> Unit, onHome: () -> Unit) {
    val dashboardState = rememberSaveableStateHolder()
    if (state.history) {
        dashboardState.SaveableStateProvider("publish_dashboard") {
            PublishDashboardUi(state, actions, onBack, onHome)
        }
        return
    }
    // Dedicated category routes: no tab strip or category switching inside an editor.
    BackHandler { if (!state.busy && !state.fetching) actions.onHistory(true) }
    when (state.tab) {
        0 -> DeathPublicationPage(state, actions, onHome)
        1 -> JobPublicationPage(state, actions, onHome)
        2 -> EventPublicationPage(state, actions, onHome)
    }
}

internal fun PublishUiState.value(key: String): String = values[key].orEmpty()

@Composable
internal fun PublicationTextField(state: PublishUiState, actions: PublishUiActions,
                                  kind: String, key: String, en: String, guLabel: String,
                                  maxLength: Int, multiline: Boolean = false) {
    if (PublicationBilingualFields.allows(kind, key)) {
        PublicationBilingualInputUi(
            label = bilingual(state.gu, en, guLabel), value = state.value(key),
            draft = state.bilingualFields[key], gu = state.gu,
            maxLength = maxLength, multiline = multiline,
            onOriginalChange = { actions.onField(key, it) },
            onCounterpartChange = { actions.onCounterpart(key, it) },
            fieldTag = "publish_field_$key"
        )
    } else {
        PublicationEntryField(bilingual(state.gu, en, guLabel), state.value(key),
            { actions.onField(key, it) }, maxLength, multiline = multiline, tag = "publish_field_$key")
    }
}

@Composable
internal fun PublishDeleteDialogUi(record: PublicRecord, gu: Boolean, busy: Boolean,
                                   onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(bilingual(gu, "Delete this submission?", "આ નોંધ દૂર કરવી છે?")) },
        text = { Text(record.first("title", "nameOfDeceased", "text")) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = onConfirm) {
                Text(bilingual(gu, "Delete", "દૂર કરો"))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(bilingual(gu, "Cancel", "રદ કરો"))
            }
        }
    )
}
