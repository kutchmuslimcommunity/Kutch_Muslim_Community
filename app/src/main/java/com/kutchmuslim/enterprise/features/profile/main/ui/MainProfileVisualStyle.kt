package com.kutchmuslim.enterprise.features.profile

import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Main Profile visual tokens; shared profile and app themes remain untouched. */
internal object MainProfilePalette {
    val Canvas = Color(0xFFF1F5F9)
    val Navy = Color(0xFF142C4C)
    val Ocean = Color(0xFF285A87)
    val Text = Color(0xFF172B43)
    val Secondary = Color(0xFF47596E)
    val Line = Color(0xFFDCE5EE)
    val Personal = Color(0xFF2358A2)
    val Family = Color(0xFF146B62)
    val Profession = Color(0xFF78551B)
    val Specialized = Color(0xFF63529C)
}

internal enum class MainProfileTone(val accent: Color, val tint: Color, val icon: ImageVector) {
    Personal(MainProfilePalette.Personal, Color(0xFFEDF3FD), Icons.Default.Person),
    Health(Color(0xFF9A4354), Color(0xFFFFF1F3), Icons.Default.Favorite),
    Location(Color(0xFF32647D), Color(0xFFEDF5F8), Icons.Default.LocationOn),
    Family(MainProfilePalette.Family, Color(0xFFE8F5F1), Icons.Default.Group),
    Mother(Color(0xFF765084), Color(0xFFF5EEF8), Icons.Default.Person),
    Spouse(Color(0xFF9A4354), Color(0xFFFFF1F3), Icons.Default.Favorite),
    Dependents(MainProfilePalette.Family, Color(0xFFE8F5F1), Icons.Default.Group),
    Community(Color(0xFF32647D), Color(0xFFEDF5F8), Icons.Default.Home),
    Education(MainProfilePalette.Profession, Color(0xFFFAF3E6), Icons.Default.School),
    About(MainProfilePalette.Personal, Color(0xFFEDF3FD), Icons.Default.Info),
    Position(MainProfilePalette.Specialized, Color(0xFFF1EFFA), Icons.Default.AccountBalance),
    Preferences(MainProfilePalette.Family, Color(0xFFE8F5F1), Icons.Default.Settings)
}

/** A restrained colour band, consistent spacing, and a single accessible heading. */
@Composable
internal fun MainProfileSection(
    title: String,
    tone: MainProfileTone,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MainProfilePalette.Line)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().background(tone.tint).padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(color = Color.White, shape = RoundedCornerShape(10.dp)) {
                    Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                        Icon(tone.icon, contentDescription = null, tint = tone.accent, modifier = Modifier.size(20.dp))
                    }
                }
                Text(title, modifier = Modifier.weight(1f), color = tone.accent,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
    }
}

/** Long names and Gujarati text wrap rather than truncate. */
@Composable
internal fun MainProfileReadLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top) {
            Text(asciiDisplayDigits(label), modifier = Modifier.weight(1f), color = MainProfilePalette.Secondary,
                fontSize = 13.sp, lineHeight = 19.sp)
            Text(asciiDisplayDigits(value).ifBlank { "—" }, modifier = Modifier.weight(1.35f).directoryBenchmarkTag(
                "kmc_offline_profile_dob".takeIf { label in setOf("Date of Birth", "જન્મ તારીખ") && value.isNotBlank() && value != "—" }),
                color = MainProfilePalette.Text, fontSize = 14.sp, lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold)
        }
        HorizontalDivider(color = MainProfilePalette.Line, thickness = 0.5.dp)
    }
}

@Composable
internal fun MainProfileTabBanner(title: String, subtitle: String, tone: MainProfileTone) {
    Surface(shape = RoundedCornerShape(18.dp), color = tone.accent, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(MainProfilePalette.Navy, tone.accent)))
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(color = Color.White.copy(alpha = 0.14f), shape = RoundedCornerShape(14.dp)) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(tone.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(27.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color.White, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
    }
}
