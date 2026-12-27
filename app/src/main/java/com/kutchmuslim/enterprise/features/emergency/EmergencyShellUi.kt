
package com.kutchmuslim.enterprise.features.emergency

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Blue = Color(0xFF4358B8)
private val Purple = Color(0xFF6E47FF)
private val Bg = Color(0xFFE7F0FC)
private val White = Color.White
private val Ink = Color(0xFF505662)
private val Navy = Color(0xFF2D3D98)
private val TabGray = Color(0xFFF0F0F0)

private fun tr(gu: Boolean, en: String, guText: String) =
    if (gu) guText else en

@Composable
internal fun EmergencyShellUi(
    gu: Boolean,
    tab: Int,
    onTabChange: (Int) -> Unit,
    donorCount: Int,
    donorsLoaded: Boolean,
    donorError: String?,
    donorsMore: Boolean,
    ambulanceCount: Int,
    ambulancesLoaded: Boolean,
    ambulanceError: String?,
    ambulancesMore: Boolean,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRefresh: () -> Unit,
    refreshEnabled: Boolean,
    content: @Composable (LazyListScope.() -> Unit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
    ) {
        // Same AppBar layout as Jobs and Matrimonial.
        Surface(
            color = Blue,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        modifier = Modifier.size(30.dp),
                        contentDescription = tr(
                            gu, "Back", "પાછા"
                        ),
                        tint = White
                    )
                }

                Text(
                    text = tr(gu, "Emergency", "કટોકટી"),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )

                IconButton(
                    onClick = onRefresh,
                    enabled = refreshEnabled,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = tr(gu, "Refresh", "રિફ્રેશ"),
                        tint = if (refreshEnabled) White else White.copy(alpha = 0.45f),
                        modifier = Modifier.size(27.dp)
                    )
                }

                IconButton(
                    onClick = onHome,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        modifier = Modifier.size(28.dp),
                        contentDescription = tr(
                            gu, "Home", "હોમ"
                        ),
                        tint = White
                    )
                }
            }
        }

        content {
        item("emergency_statistics") {
            // Same visual specifications as Jobs and Matrimonial statistics.
            Surface(
                modifier = Modifier.fillMaxWidth().padding(start = 15.dp, end = 15.dp, top = 10.dp),
                color = White, shape = RoundedCornerShape(16.dp), shadowElevation = 5.dp
            ) {
                Column(Modifier.padding(horizontal = 17.dp, vertical = 19.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.BarChart, null, tint = Blue, modifier = Modifier.size(27.dp))
                        Spacer(Modifier.width(11.dp))
                        Text(tr(gu, "Emergency Statistics", "કટોકટીના આંકડા"),
                            color = Navy, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    }
                    EmergencyCountRow(tr(gu, "Blood Donors loaded", "લોડ થયેલા રક્તદાતાઓ"),
                        formatCount(donorCount, donorsLoaded, donorError, donorsMore))
                    EmergencyCountRow(tr(gu, "Ambulances loaded", "લોડ થયેલી એમ્બ્યુલન્સ"),
                        formatCount(ambulanceCount, ambulancesLoaded, ambulanceError, ambulancesMore))
                }
            }
        }
        item("emergency_tabs") {

        // Connected Flutter-style purple tabs.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp)
                .padding(top = 3.dp)
                .height(49.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(TabGray)
        ) {
            EmergencySegment(
                tr(gu, "Blood Donors", "રક્તદાતાઓ"),
                selected = tab == 0,
                modifier = Modifier.weight(1f)
            ) {
                onTabChange(0)
            }

            EmergencySegment(
                tr(gu, "Ambulance", "એમ્બ્યુલન્સ"),
                selected = tab == 1,
                modifier = Modifier.weight(1f)
            ) {
                onTabChange(1)
            }
        }

        }
        }
    }
}

private fun formatCount(
    count: Int,
    loaded: Boolean,
    error: String?,
    more: Boolean
): String {
    if (!loaded || (error != null && count == 0)) {
        return "—"
    }

    return count.toString() + if (more) "+" else ""
}

@Composable
private fun EmergencyCountRow(title: String, count: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f), color = Ink,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Text(count, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmergencySegment(
    title: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.horizontalGradient(if (selected) listOf(Purple, Color(0xFF754AFF)) else listOf(TabGray, TabGray))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            title,
            color = if (selected) White else Navy,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}
