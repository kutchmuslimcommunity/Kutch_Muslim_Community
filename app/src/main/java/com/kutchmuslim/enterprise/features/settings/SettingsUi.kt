package com.kutchmuslim.enterprise.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Account settings presentation. No client-side control can grant backend permissions. */
@Composable
internal fun SettingsUi(
    gu: Boolean,
    canOpenAdmin: Boolean,
    onAdminDesk: () -> Unit,
    notificationNotice: String,
    showLogoutConfirmation: Boolean,
    onProfile: () -> Unit,
    onSafety: () -> Unit,
    onNotifications: () -> Unit,
    onRequestLogout: () -> Unit,
    onCancelLogout: () -> Unit,
    onConfirmLogout: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    MemberScreen("Settings", "સેટિંગ્સ", onBack, onHome) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item("privacy") {
                Panel {
                    Heading(bilingual(gu, "My account and privacy", "મારું ખાતું અને ગોપનીયતા"))
                    Text(bilingual(gu,
                        "Review your main and specialized profiles, choose what can appear in community directories and manage your own details.",
                        "મુખ્ય અને વિશિષ્ટ પ્રોફાઇલ જુઓ, સમાજની યાદીમાં કઈ માહિતી દેખાય તે પસંદ કરો અને તમારી વિગતો સંભાળો."), color = KmcMuted)
                    ActionButton(bilingual(gu, "Open my profile", "મારી પ્રોફાઇલ ખોલો"), onProfile)
                }
            }
            item("safety") {
                Panel {
                    Heading(bilingual(gu, "Safety and notification consent", "સુરક્ષા અને સૂચના સંમતિ"))
                    Text(bilingual(gu,
                        "Manage who can view your manual safety status and opt in to generic safety push alerts. Live GPS tracking is not available.",
                        "તમારી મેન્યુઅલ સુરક્ષા સ્થિતિ કોણ જોઈ શકે તે સંભાળો અને સામાન્ય સુરક્ષા સૂચનાઓ માટે સંમતિ આપો. લાઇવ GPS ટ્રેકિંગ ઉપલબ્ધ નથી."),
                        color = KmcMuted)
                    OutlinedButton(onClick = onSafety, modifier = Modifier.fillMaxWidth()) {
                        Text(bilingual(gu, "Open Safety & SOS", "સુરક્ષા અને SOS ખોલો"), color = KmcBlue)
                    }
                    OutlinedButton(onClick = onNotifications, modifier = Modifier.fillMaxWidth()) {
                        Text(bilingual(gu, "Android notification permissions", "એન્ડ્રોઇડ સૂચના પરવાનગીઓ"), color = KmcBlue)
                    }
                    if (notificationNotice.isNotBlank()) Text(notificationNotice, color = KmcMuted)
                    Text(bilingual(gu,
                        "Android permissions and optional in-app Safety alert consent are separate settings.",
                        "એન્ડ્રોઇડ પરવાનગી અને એપની સુરક્ષા સૂચના સંમતિ અલગ સેટિંગ્સ છે."), color = KmcMuted)
                }
            }
            item("admin") {
                if (canOpenAdmin) Panel {
                    Heading(bilingual(gu, "Administration", "વહીવટ"))
                    Text(bilingual(gu,
                        "Review your assigned scope and pending administrator decisions. All writes require server authorization and OTP step-up.",
                        "તમારું કાર્યક્ષેત્ર અને બાકી વહીવટી નિર્ણયો જુઓ. દરેક ફેરફાર માટે સર્વર મંજૂરી અને OTP ચકાસણી જરૂરી છે."),
                        color = KmcMuted)
                    OutlinedButton(onClick = onAdminDesk, modifier = Modifier.fillMaxWidth()) {
                        Text(bilingual(gu, "Open Admin Desk", "એડમિન ડેસ્ક ખોલો"), color = KmcBlue)
                    }
                }
            }
            item("security") {
                Panel {
                    Heading(bilingual(gu, "Account security", "ખાતાની સુરક્ષા"))
                    Text(bilingual(gu,
                        "Password reset and self-service phone-number changes are not yet available. Never share your Member ID, password or OTP.",
                        "પાસવર્ડ રીસેટ અને જાતે ફોન નંબર બદલવાની સુવિધા હજી ઉપલબ્ધ નથી. સભ્ય નંબર, પાસવર્ડ અથવા OTP કોઈને ન આપો."),
                        color = KmcMuted)
                    OutlinedButton(onClick = onRequestLogout, modifier = Modifier.fillMaxWidth()) {
                        Text(bilingual(gu, "Sign out of this device", "આ ઉપકરણમાંથી લૉગઆઉટ કરો"), color = KmcBlue)
                    }
                }
            }
        }
    }
    if (showLogoutConfirmation) AlertDialog(
        onDismissRequest = onCancelLogout,
        title = { Text(bilingual(gu, "Sign out?", "લૉગઆઉટ કરવું છે?")) },
        text = { Text(bilingual(gu,
            "Your account session on this device will end. Cached public information may remain available.",
            "આ ઉપકરણ પર તમારા ખાતાનું સેશન બંધ થશે. કેશમાં રહેલી જાહેર માહિતી ઉપલબ્ધ રહી શકે છે.")) },
        confirmButton = { TextButton(onClick = onConfirmLogout) {
            Text(bilingual(gu, "Sign out", "લૉગઆઉટ"))
        } },
        dismissButton = { TextButton(onClick = onCancelLogout) {
            Text(bilingual(gu, "Cancel", "રદ કરો"))
        } }
    )
}

@Preview(showBackground = true, name = "Settings English")
@Composable
private fun SettingsEnglishPreview() = SettingsUi(false, true, {}, "", false,
    {}, {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, name = "Settings Gujarati")
@Composable
private fun SettingsGujaratiPreview() = SettingsUi(true, true, {}, "", false,
    {}, {}, {}, {}, {}, {}, {}, {})
