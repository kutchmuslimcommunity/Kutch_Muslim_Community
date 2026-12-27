package com.kutchmuslim.enterprise.features.feedback

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.bilingual.BilingualEntryUi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.kutchmuslim.enterprise.features.shared.*

/** Pure themed presentation; no Firebase or business-rule writes. */
@Composable
internal fun FeedbackPageUi(
    tab: Int, onTabChange: (Int) -> Unit,
    categoryOptions: List<String>, category: String, onCategoryChange: (String) -> Unit,
    message: String, messageTranslation: BilingualText,
    onMessageChange: (String) -> Unit, onCounterpartChange: (String) -> Unit,
    saving: Boolean, submitted: Boolean, submitError: Boolean,
    tickets: List<FeedbackTicket>, loading: Boolean, more: Boolean, error: String?,
    onRefresh: () -> Unit, onLoadMore: () -> Unit,
    onSubmit: () -> Unit, onBack: () -> Unit, onHome: () -> Unit
) {
    val gu = isGujarati()
    MemberScreen("Help & Feedback", "મદદ અને પ્રતિસાદ", onBack, onHome) {
        Tabs(listOf(
            bilingual(gu, "New Feedback", "નવો પ્રતિસાદ"),
            bilingual(gu, "My Tickets", "મારી ટિકિટો")
        ), tab, onTabChange)
        if (tab == 0) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Panel {
                    Heading(bilingual(gu, "Share your feedback", "તમારો પ્રતિસાદ આપો"))
                    FeedbackCategoryPicker(
                        category = category, options = categoryOptions,
                        onChange = onCategoryChange
                    )
                    BilingualEntryUi(
                        label = bilingual(gu, "Explain your concern", "તમારી ફરિયાદ કે સૂચન"),
                        value = message, draft = messageTranslation, gu = gu, maxLength = 2000,
                        multiline = true, onOriginalChange = onMessageChange,
                        onCounterpartChange = onCounterpartChange
                    )
                    if (submitError) Text(bilingual(gu,
                        "Please enter at least 10 characters, or retry your submission.",
                        "ઓછામાં ઓછા 10 અક્ષરો દાખલ કરો અથવા ફરી પ્રયાસ કરો."),
                        color = MaterialTheme.colorScheme.error)
                    if (submitted) Text(bilingual(gu,
                        "Feedback submitted successfully.", "પ્રતિસાદ સફળતાપૂર્વક મોકલાયો."), color = KmcBlue)
                    ActionButton(bilingual(gu, "Send Feedback", "પ્રતિસાદ મોકલો"),
                        onSubmit, enabled = !saving)
                    if (saving) LinearProgressIndicator(Modifier.fillMaxWidth(), color = KmcBlue)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item("refresh") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            bilingual(gu, "Loaded tickets: ${tickets.size}", "લોડ થયેલી ટિકિટો: ${tickets.size}"),
                            color = KmcMuted
                        )
                        TextButton(onClick = onRefresh, enabled = !loading) {
                            Text(bilingual(gu, "↻ Refresh", "↻ રિફ્રેશ"), color = KmcBlue)
                        }
                    }
                }
                if (error != null) item("error") {
                    PageNotice(bilingual(gu,
                        "Unable to load feedback. Try refreshing.",
                        "પ્રતિસાદ લોડ થઈ શક્યો નથી. ફરી રિફ્રેશ કરો."), onRefresh)
                }
                if (tickets.isEmpty() && !loading && error == null) item("empty") {
                    Panel {
                        Text(bilingual(gu,
                            "You have not submitted any feedback yet.",
                            "તમે હજુ સુધી કોઈ પ્રતિસાદ મોકલ્યો નથી."), color = KmcMuted)
                        OutlinedButton(onClick = { onTabChange(0) }) {
                            Text(bilingual(gu, "Write feedback", "પ્રતિસાદ લખો"))
                        }
                    }
                }
                items(tickets, key = { it.id }) { ticket ->
                    Panel {
                        Heading("📨  " + feedbackCategoryText(gu, ticket.category))
                        Detail(bilingual(gu, "Status", "સ્થિતિ"), feedbackStatusText(gu, ticket.status))
                        Text(ticket.bilingualMessage.display(if (gu) "gu" else "en"), color = KmcInk)
                        if (ticket.replies.isNotEmpty()) {
                            Detail(bilingual(gu, "Replies", "જવાબો"), ticket.replies.size.toString())
                            ticket.replies.forEach { reply ->
                                Text("↳ " + reply.bilingualMessage.display(if (gu) "gu" else "en"),
                                    color = KmcMuted)
                            }
                        }
                    }
                }
                if (loading) item("loading") {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = KmcBlue)
                }
                if (more && !loading) item("more") {
                    OutlinedButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                        Text(bilingual(gu, "Load more tickets", "વધુ ટિકિટો જુઓ"))
                    }
                }
            }
        }
    }
}


internal fun feedbackCategoryText(gu: Boolean, category: String): String = if (!gu) category else when (category) {
    "Complaint" -> "ફરિયાદ"
    "Complaint against an admin" -> "વહીવટદાર વિરુદ્ધ ફરિયાદ"
    "App problem" -> "એપ્લિકેશનની સમસ્યા"
    "Suggestion" -> "સૂચન"
    else -> category
}

/** Unknown statuses remain unchanged; never invent a translated decision. */
internal fun feedbackStatusText(gu: Boolean, status: String): String = if (!gu) status else when (status) {
    "New" -> "નવી"
    "Open" -> "ખુલ્લી"
    "Pending" -> "બાકી"
    "In Progress", "In progress" -> "કાર્ય ચાલુ છે"
    "Under Review", "Under review" -> "સમીક્ષા હેઠળ"
    "Resolved" -> "ઉકેલાયેલ"
    "Closed" -> "બંધ"
    "Rejected" -> "નામંજૂર"
    else -> status
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedbackCategoryPicker(
    category: String,
    options: List<String>,
    onChange: (String) -> Unit
) {
    val gu = isGujarati()
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = feedbackCategoryText(gu, category), onValueChange = {},
            readOnly = true, singleLine = true,
            label = { Text(bilingual(gu, "Category", "પ્રકાર")) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(feedbackCategoryText(gu, option)) },
                    onClick = { expanded = false; onChange(option) }
                )
            }
        }
    }
}
