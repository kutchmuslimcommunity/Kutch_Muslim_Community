package com.kutchmuslim.enterprise.features.directory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

private val Blue = Color(0xFF3F51B5)
private val Ink = Color(0xFF17223B)
private val Muted = Color(0xFF44516B)
private val Border = Color(0xFFDDE3F2)
private val White = Color.White
private val SurfaceColor = Color(0xFFF2F6FF)

/** Immutable presentation snapshot: no Firestore, network or state mutations. */
internal data class ContactRequestsUiState(
    val direction: String,
    val results: List<ContactRequestRecord>,
    val busy: Boolean,
    val issue: String?,
    val hasMore: Boolean,
    val approving: ContactRequestRecord?,
    val preview: List<ApprovedPhoto>?
)

/** Presentation only. All commands are delegated to the contact controller. */
@Composable
internal fun SpecializedContactRequestsUi(
    type: String,
    gu: Boolean,
    state: ContactRequestsUiState,
    onDirection: (String) -> Unit,
    onMore: () -> Unit,
    onChange: (String, String) -> Unit,
    onRequestApproval: (ContactRequestRecord) -> Unit,
    onConfirmApproval: () -> Unit,
    onCancelApproval: () -> Unit,
    onRequestPhotos: (String) -> Unit,
    onClosePhotos: () -> Unit,
    onDismiss: () -> Unit
) {
    fun tr(en: String, guText: String) = if (gu) guText else en
    val direction = state.direction
    val results = state.results
    val busy = state.busy
    val issue = state.issue
    val approving = state.approving
    val preview = state.preview
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        titleContentColor = Ink,
        textContentColor = Ink,
        title = { Text(tr("Contact Requests", "સંપર્ક વિનંતીઓ"), fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "incoming" to tr("Received", "મળેલી"),
                        "outgoing" to tr("Sent", "મોકલેલી")
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = direction == key,
                            onClick = { onDirection(key) },
                            label = { Text(label, color = Ink) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = White,
                                selectedContainerColor = Color(0xFFEAF0FF),
                                labelColor = Ink,
                                selectedLabelColor = Ink
                            )
                        )
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blue)
                if (issue != null) Text(issue.orEmpty(), color = Color(0xFFAE2535), fontSize = 12.sp)
                Column(
                    Modifier.heightIn(max = 410.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (results.isEmpty() && !busy && issue == null) {
                        Text(tr("No contact requests", "કોઈ સંપર્ક વિનંતી નથી"), color = Muted)
                    }
                    results.forEach { record ->
                        Surface(
                            color = SurfaceColor,
                            border = BorderStroke(1.dp, Border),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(record.name.ifBlank { tr("Member", "સભ્ય") },
                                    color = Ink, fontWeight = FontWeight.Bold)
                                Text(record.status.replaceFirstChar { it.uppercase() },
                                    color = Muted, fontSize = 12.sp)
                                if (direction == "outgoing" && record.mobile.isNotBlank()) {
                                    Text(tr("Shared contact: ", "મંજૂર સંપર્ક: ") + record.mobile,
                                        color = Blue, fontWeight = FontWeight.SemiBold)
                                }
                                if (direction == "outgoing" && record.status == "approved" && record.mobile.isBlank()) {
                                    Text(tr("Contact hidden: current account or sharing consent must be verified.",
                                        "સંપર્ક છુપાયેલો છે: હાલનું એકાઉન્ટ અથવા શેરિંગની મંજૂરી ચકાસવી જરૂરી છે."),
                                        color = Muted, fontSize = 11.sp)
                                }
                                when {
                                    direction == "incoming" && record.status == "pending" -> {
                                        Text(tr("Approving shares your registered phone number with this person.",
                                            "મંજૂરી આપવાથી તમારો નોંધાયેલો મોબાઇલ નંબર આ સભ્ય સાથે શેર થશે."),
                                            color = Muted, fontSize = 11.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onRequestApproval(record) },
                                                enabled = !busy,
                                                colors = ButtonDefaults.buttonColors(containerColor = Blue)
                                            ) { Text(tr("Approve", "મંજૂર કરો")) }
                                            OutlinedButton(
                                                onClick = { onChange(record.id, "decline") },
                                                enabled = !busy
                                            ) { Text(tr("Decline", "નકારો"), color = Ink) }
                                        }
                                    }
                                    direction == "incoming" && record.status == "approved" -> {
                                        OutlinedButton(onClick = { onChange(record.id, "revoke") }, enabled = !busy) {
                                            Text(tr("Revoke permission", "મંજૂરી પાછી લો"), color = Ink)
                                        }
                                    }
                                    direction == "outgoing" && record.status == "pending" -> {
                                        OutlinedButton(onClick = { onChange(record.id, "withdraw") }, enabled = !busy) {
                                            Text(tr("Withdraw", "વિનંતી પાછી લો"), color = Ink)
                                        }
                                    }
                                }
                                if (direction == "outgoing" && type == "matrimonial" &&
                                    record.status == "approved" && record.canViewPhotos) {
                                    OutlinedButton(
                                        onClick = { onRequestPhotos(record.id) },
                                        enabled = !busy
                                    ) {
                                        Text(tr("View approved photos", "મંજૂર ફોટા જુઓ"), color = Blue)
                                    }
                                }
                            }
                        }
                    }
                    if (state.hasMore) {
                        OutlinedButton(
                            onClick = onMore,
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr("Load older requests", "જૂની વિનંતીઓ લોડ કરો"), color = Blue)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Close", "બંધ કરો"), color = Blue) }
        }
    )

    approving?.let { record ->
        AlertDialog(
            onDismissRequest = onCancelApproval,
            containerColor = White,
            title = { Text(tr("Share your phone number?", "મોબાઇલ નંબર શેર કરશો?"), color = Ink) },
            text = {
                Text(tr("This will give ${record.name} your registered mobile number. You can revoke access later, but they may have saved it.",
                    "આ સભ્ય સાથે તમારો નોંધાયેલો મોબાઇલ નંબર શેર થશે. બાદમાં મંજૂરી પાછી ખેંચી શકશો, પરંતુ તેઓ નંબર સાચવી શકે છે."), color = Ink)
            },
            confirmButton = {
                Button(onClick = onConfirmApproval,
                    colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                    Text(tr("Approve & share", "મંજૂર અને શેર કરો"))
                }
            },
            dismissButton = { TextButton(onClick = onCancelApproval) {
                Text(tr("Cancel", "રદ કરો"), color = Ink)
            } }
        )
    }

    preview?.let { photos ->
        Dialog(onDismissRequest = onClosePhotos) {
            Surface(color = White, shape = RoundedCornerShape(18.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(tr("Approved Matrimonial Photos", "મંજૂર લગ્નના ફોટા"),
                        color = Ink, fontWeight = FontWeight.Bold)
                    Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (photos.isEmpty()) Text(tr("No photos shared", "કોઈ ફોટા શેર નથી"), color = Muted)
                        photos.forEach { photo -> SignedPhoto(photo) }
                    }
                    Text(tr("Access expires after one minute. Do not share without permission.",
                        "આ લિંક એક મિનિટમાં બંધ થશે. મંજૂરી વિના શેર ન કરો."), color = Muted, fontSize = 11.sp)
                    TextButton(onClick = onClosePhotos) { Text(tr("Close", "બંધ કરો"), color = Blue) }
                }
            }
        }
    }
}
