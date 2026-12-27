package com.kutchmuslim.enterprise.features.publish

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.features.shared.*

@Composable
internal fun PublicationEditorPage(state: PublishUiState, actions: PublishUiActions,
                                   kind: String, titleEn: String, titleGu: String,
                                   onHome: () -> Unit,
                                   fields: @Composable ColumnScope.() -> Unit) {
    val gu = state.gu
    val enabled = !state.busy && !state.fetching
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val (icon, tint) = when(kind) {
        "death" -> R.drawable.publish_janazah_3d to PublicationTints[0]
        "job" -> R.drawable.publish_job_3d to PublicationTints[1]
        else -> R.drawable.publish_event_3d to PublicationTints[2]
    }
    MemberScreen(titleEn, titleGu, { if (enabled) actions.onHistory(true) }, { if (enabled) onHome() }) {
        Column(Modifier.fillMaxSize().testTag("publish_editor_$kind").verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = tint, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(painterResource(icon), null, Modifier.size(65.dp).clip(RoundedCornerShape(12.dp)))
                    Column(Modifier.weight(1f)) {
                        Text(bilingual(gu, if (state.isEditing) "Edit publication" else "New publication",
                            if (state.isEditing) "પ્રકાશન સુધારો" else "નવું પ્રકાશન"), color = PublicationInk, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(bilingual(gu, titleEn, titleGu), color = PublicationMuted, fontSize = 13.sp)
                    }
                }
            }
            if (state.isEditing) TextButton(enabled = enabled, onClick = actions.onCancelEdit) {
                Text(bilingual(gu, "Cancel editing", "સુધારો રદ કરો"))
            }
            fields()
            PublicationSection(bilingual(gu, "Additional details", "વધારાની વિગતો")) {
                PublicationTextField(state, actions, kind, "description", "Description *", "વિગતો *", 1500, multiline = true)
            }
            Panel {
                Heading(bilingual(gu, "Before submitting", "મોકલતાં પહેલાં"))
                Text(if (kind == "job") bilingual(gu, "Valid jobs are published directly in Jobs and community updates. No approval is required.", "માન્ય નોકરીની જાહેરાત સીધી નોકરી અને સમાજના સમાચારમાં પ્રકાશિત થાય છે. મંજૂરી જરૂરી નથી.") else bilingual(gu,
                    "Submissions remain private while pending. Only independently approved items appear in community updates.",
                    "વિનંતી બાકી હોય ત્યાં સુધી માહિતી ખાનગી રહે છે. અલગ મંજૂરી પછી જ સમાજના સમાચારમાં દેખાય છે."),
                    color = PublicationMuted, fontSize = 13.sp)
                Text(bilingual(gu, "* Required fields", "* ફરજિયાત વિગતો"), color = PublicationMuted, fontSize = 12.sp)
            }
            if (state.notice.isNotBlank()) Panel { Text(state.notice, color = PublicationInk) }
            if (state.busy || state.fetching) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = { focus.clearFocus(); keyboard?.hide(); actions.onSubmit() }, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("publish_submit"),
                shape = RoundedCornerShape(14.dp), colors = publicationActionColors()) {
                Text(bilingual(gu, if (state.busy) "Submitting…" else if (kind == "job") "Publish Job" else "Submit for approval",
                    if (state.busy) "મોકલાઈ રહ્યું છે…" else if (kind == "job") "નોકરી પ્રકાશિત કરો" else "મંજૂરી માટે મોકલો"), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
internal fun PublicationSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Panel { Heading(title); content() }
}

@Composable
internal fun PublicationDateAndPhoto(state: PublishUiState, actions: PublishUiActions) {
    val gu = state.gu
    val enabled = !state.busy && !state.fetching
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    PublicationSection(bilingual(gu, "Date and attachment", "તારીખ અને ફોટો")) {
        val dateLabel = if (state.tab == 0) bilingual(gu, "Death date *", "અવસાનની તારીખ *") else bilingual(gu, "Event date *", "કાર્યક્રમની તારીખ *")
        PublicationDateEntry(state, actions, dateLabel, enabled)
        Text(if (state.tab == 0) bilingual(gu, "Today or an earlier date", "આજની અથવા અગાઉની તારીખ") else bilingual(gu, "Today or a future date", "આજની અથવા ભવિષ્યની તારીખ"), color = PublicationMuted, fontSize = 12.sp)
        Button(enabled = enabled, onClick = { focus.clearFocus(); keyboard?.hide(); actions.onPhoto() }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("publish_photo"), shape = RoundedCornerShape(12.dp),
            colors = publicationActionColors()) {
            Icon(Icons.Filled.Add, null); Spacer(Modifier.width(8.dp))
            Text(bilingual(gu, if (!state.hasPhoto) "Select optional photo" else "Photo selected — change",
                if (!state.hasPhoto) "વૈકલ્પિક ફોટો પસંદ કરો" else "ફોટો પસંદ કર્યો — બદલો"))
        }
        Text(bilingual(gu, "JPEG, up to 3 MB", "JPEG, મહત્તમ 3 MB"), color = PublicationMuted, fontSize = 12.sp)
    }
}
