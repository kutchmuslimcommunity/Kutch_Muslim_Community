
package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

@Composable
internal fun HomeFeatureGrid(
    gu: Boolean,
    onClick: (HomeFeature) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        HomeFeatureHeading(gu)
        HomeFeatureCatalog.rows.forEach { HomeFeatureRow(it, gu, onClick) }
    }
}

@Composable
internal fun HomeFeatureHeading(gu: Boolean, modifier: Modifier = Modifier) {
    Text(
        text = localized(gu, "Feature", "સુવિધાઓ"),
        color = Color(0xFF243047),
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier.padding(start = 6.dp, bottom = 3.dp)
    )
}

@Composable
internal fun HomeFeatureRow(
    rowItems: List<HomeFeature>,
    gu: Boolean,
    onClick: (HomeFeature) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        rowItems.forEach { feature ->
            RealisticFeatureCard(
                modifier = Modifier.weight(1f),
                feature = feature,
                gu = gu,
                onClick = { onClick(feature) }
            )
        }
        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun RealisticFeatureCard(
    modifier: Modifier,
    feature: HomeFeature,
    gu: Boolean,
    onClick: () -> Unit
) {
    val title = localized(
        gu,
        feature.en,
        feature.gu
    )

    val subtitle = localized(
        gu,
        feature.subtitleEn,
        feature.subtitleGu
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(94.dp)
            .directoryBenchmarkTag(if (feature.id == "members") "kmc_home_feature_members" else null)
            .semantics {
                contentDescription = buildString {
                    append(title)

                    if (subtitle.isNotBlank()) {
                        append(". ")
                        append(subtitle)
                    }

                    if (feature.deferred) {
                        append(
                            if (gu) {
                                ". પછી ઉપલબ્ધ થશે"
                            } else {
                                ". Coming later"
                            }
                        )
                    }
                }
            },
        color = HomeWhite,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = HomeBorder
        ),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = 7.dp,
                    vertical = 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {

            // Original realistic 3D image - no additional background
            Image(
                painter = painterResource(
                    id = realisticFeatureIcon(feature.id)
                ),
                contentDescription = null,
                modifier = Modifier.size(60.dp),
                contentScale = ContentScale.Fit
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    color = HomeInk,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = HomeMuted,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (feature.deferred) {
                    Text(
                        text = localized(
                            gu,
                            "Later",
                            "પછી"
                        ),
                        color = Color(0xFF64748B),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun realisticFeatureIcon(id: String): Int {
    return when (id) {
        "jobs", "job" ->
            R.drawable.feature_jobs_realistic

        "matrimonial" ->
            R.drawable.feature_matrimonial_realistic

        "emergency" ->
            R.drawable.feature_emergency_realistic

        "assistance" ->
            R.drawable.feature_assistance_realistic

        "family", "familytree" ->
            R.drawable.feature_family_realistic

        "publish" ->
            R.drawable.feature_publish_realistic

        "masjid", "masjidmadresa" ->
            R.drawable.feature_masjid_realistic

        "members" ->
            R.drawable.feature_members_realistic

        "loans", "loan" ->
            R.drawable.feature_loans_realistic

        "donation", "donations" ->
            R.drawable.feature_donation_realistic

        else ->
            R.drawable.feature_jobs_realistic
    }
}

@Preview(
    name = "Realistic 3D Features English",
    showBackground = true,
    widthDp = 360,
    heightDp = 760
)
@Composable
private fun HomeFeatureGridEnglishPreview() {
    Surface(color = HomeBg) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            HomeFeatureGrid(
                gu = false,
                onClick = {}
            )
        }
    }
}

@Preview(
    name = "Realistic 3D Features Gujarati",
    showBackground = true,
    widthDp = 360,
    heightDp = 760
)
@Composable
private fun HomeFeatureGridGujaratiPreview() {
    Surface(color = HomeBg) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            HomeFeatureGrid(
                gu = true,
                onClick = {}
            )
        }
    }
}
