package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

/** Strictly visual component; Location, Firebase, lifecycle and prayer calculation live outside. */
@Composable
internal fun NearbyMasjidUi(
    gu: Boolean,
    allowed: Boolean,
    loading: Boolean,
    issue: Boolean,
    name: String?,
    distanceText: String?,
    prayerText: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            localized(gu, "Nearby Masjid", "નજીકની મસ્જિદ") + (distanceText?.let { " $it" } ?: ""),
            color = Color(0xFF4C5362), fontSize = 12.sp, lineHeight = 15.sp,
            maxLines = 2, textAlign = TextAlign.End
        )
        when {
            !allowed -> Text(localized(gu, "Enable location", "સ્થાન ચાલુ કરો"),
                color = HomeBlue, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End)
            loading -> Text(localized(gu, "Loading…", "લોડ થઈ રહ્યું છે…"),
                color = HomeMuted, fontSize = 12.sp, textAlign = TextAlign.End)
            name != null -> {
                Text(name.ifBlank { localized(gu, "Masjid", "મસ્જિદ") },
                    color = HomeBlue, fontSize = 16.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End)
                if (prayerText != null) {
                    Text(prayerText,
                        color = HomeInk, fontSize = 13.sp, textAlign = TextAlign.End)
                } else {
                    Text(localized(gu, "Jamat time unavailable", "જમાતનો સમય ઉપલબ્ધ નથી"),
                        color = HomeMuted, fontSize = 11.sp, textAlign = TextAlign.End)
                }
            }
            else -> Text(
                if (issue) localized(gu, "Masjid unavailable", "મસ્જિદ ઉપલબ્ધ નથી")
                else localized(gu, "No nearby Masjid", "નજીકની મસ્જિદ નથી"),
                color = HomeMuted, fontSize = 12.sp, textAlign = TextAlign.End
            )
        }
    }
}
