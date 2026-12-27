package com.kutchmuslim.enterprise.features.religious

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import com.kutchmuslim.enterprise.R
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.shared.*

/** Approved compact list row: no prayer, contact or action buttons. */
@Composable
internal fun InstitutionListRow(record: PublicRecord, tab: Int, gu: Boolean, distance: Double?, onClick: () -> Unit) {
    val lang = if (gu) "gu" else "en"
    val tint = when (tab) { 0 -> Color(0xFF11836B); 1 -> InstitutionBlue; else -> Color(0xFF8547C4) }
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        color = Color.White, border = BorderStroke(1.dp, InstitutionEdge), shadowElevation = 1.dp) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(tint.copy(alpha = 0.10f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                if (tab == 0) Icon(painterResource(R.drawable.ic_institution_masjid_v48), null, tint = tint, modifier = Modifier.size(27.dp))
                else Icon(if (tab == 1) Icons.Filled.MenuBook else Icons.Filled.AccountBalance, null, tint = tint, modifier = Modifier.size(27.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(asciiDisplayDigits(record.localizedText("name", lang)), color = InstitutionNavy, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                val city = record.localizedText("cityVillage", lang)
                val taluka = record.localizedText("taluka", lang)
                val location = listOf(city, taluka.takeIf { it.isNotBlank() }?.let { "$it ${bilingual(gu, "Taluka", "તાલુકો")}" }.orEmpty()).filter { it.isNotBlank() }.joinToString(", ")
                if (location.isNotBlank()) Text(asciiDisplayDigits(location), color = InstitutionInk, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(distance?.let { institutionDistanceLabel(it) + " " + bilingual(gu, "km", "કિમી") } ?: "—", color = Color(0xFF11836B), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Icon(Icons.Filled.ChevronRight, null, tint = InstitutionInk, modifier = Modifier.size(18.dp))
            }
        }
    }
}
