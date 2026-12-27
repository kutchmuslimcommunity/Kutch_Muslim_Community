package com.kutchmuslim.enterprise.features.help

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.shared.KmcBlue
import com.kutchmuslim.enterprise.features.shared.KmcInk

private val categoryArt = listOf(R.drawable.ic_assistance_doctors,
    R.drawable.ic_assistance_lawyers, R.drawable.ic_assistance_legal_aid)

/** Publish selector geometry; retain Assistance's approved unified blue/white palette,
 * existing category indexes, real counts and bundled untinted artwork. */
@Composable
internal fun AssistanceCategoryStats(gu: Boolean, tab: Int, counts: List<String>,
    labels: List<Pair<String, String>>, onTab: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
        .clip(RoundedCornerShape(22.dp)).background(Color(0xFFF0F0F0))
        .height(IntrinsicSize.Min).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        labels.forEachIndexed { index, label ->
            val active = tab == index
            val fg = if (active) Color.White else KmcInk
            val title = if (index == 2) {
                if (gu) "કાનૂની સહાય અને સેવાઓ" else "Legal Aid & Services"
            } else if (gu) label.second else label.first
            val count = asciiDisplayDigits(counts.getOrElse(index) { "—" })
            Column(Modifier.weight(1f).heightIn(min = 100.dp).fillMaxHeight()
                .clip(RoundedCornerShape(20.dp))
                .background(if (active) KmcBlue else Color.White)
                .border(if (active) 2.dp else 1.dp, if (active) KmcBlue else Color.Transparent, RoundedCornerShape(20.dp))
                .testTag("assistance_category_$index")
                .selectable(selected = active, role = Role.Tab, onClick = { onTab(index) })
                .padding(horizontal = 3.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                Image(painterResource(categoryArt[index]), contentDescription = null,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                        .testTag("assistance_category_art_$index"),
                    contentScale = ContentScale.Fit)
                Spacer(Modifier.height(4.dp))
                // Keep counts inside the compact Publish-style caption, not a separate large statistics row.
                Text("$title · $count", color = fg, fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
