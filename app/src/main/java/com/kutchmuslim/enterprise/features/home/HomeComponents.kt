
package com.kutchmuslim.enterprise.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.features.registration.RegOption
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val HomeBlue = Color(0xFF4054B5)
internal val HomeDeepBlue = Color(0xFF4054B5)
internal val HomeBg = Color.White
internal val HomeInk = Color(0xFF16171B)
internal val HomeMuted = Color(0xFF777E8D)
internal val HomeBorder = Color(0xFFE8E8EA)
internal val HomeWhite = Color.White

internal fun localized(
    gu: Boolean,
    en: String,
    guValue: String
) = if (gu) guValue else en

// Welcome and Nearby Masjid
@Composable
internal fun HomeWelcome(
    gu: Boolean,
    name: String,
    surname: String,
    refreshToken: Int,
    cachedOnly: Boolean = false,
    onMasjid: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = HomeWhite,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, HomeBorder),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .padding(
                    horizontal = 15.dp,
                    vertical = 14.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    localized(gu, "Welcome", "સ્વાગત"),
                    color = Color(0xFF4C5362),
                    fontSize = 13.sp
                )

                Text(
                    "$name $surname".trim().ifBlank {
                        localized(gu, "Member", "સભ્ય")
                    },
                    fontSize = 21.sp,
                    lineHeight = 24.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = HomeInk,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
            ) {
                NearbyMasjid(gu, refreshToken, onMasjid, localOnly = cachedOnly)
            }
        }
    }
}

// Latest Updates
@Composable
internal fun HomeNewsSection(
    gu: Boolean,
    updates: List<HomeUpdate>,
    loading: Boolean,
    cache: Boolean,
    error: String?,
    onOpen: (HomeUpdate) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = HomeWhite,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, HomeBorder),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "▤",
                    color = HomeBlue,
                    fontSize = 29.sp,
                    lineHeight = 32.sp
                )

                Spacer(Modifier.width(9.dp))

                Text(
                    localized(
                        gu,
                        "Latest Updates",
                        "તાજેતરના સમાચાર"
                    ),
                    color = HomeInk,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )

                if (cache && updates.isNotEmpty()) {
                    Text(
                        localized(gu, "Saved", "સંગ્રહિત"),
                        color = HomeMuted,
                        fontSize = 10.sp
                    )
                }
            }

            when {
                loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = HomeBlue,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }

                error != null && updates.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            localized(
                                gu,
                                "Updates unavailable",
                                "સમાચાર ઉપલબ્ધ નથી"
                            ),
                            color = HomeMuted,
                            fontSize = 14.sp
                        )
                    }
                }

                updates.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            localized(
                                gu,
                                "No updates available",
                                "હાલ કોઈ સમાચાર નથી"
                            ),
                            color = HomeMuted,
                            fontSize = 15.sp
                        )
                    }
                }

                else -> {
                    Spacer(Modifier.height(14.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = updates,
                            key = { it.id }
                        ) { item ->
                            Surface(
                                onClick = { onOpen(item) },
                                modifier = Modifier
                                    .width(255.dp)
                                    .heightIn(min = 140.dp),
                                color = Color(0xFFF9FAFE),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    HomeBorder
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement =
                                        Arrangement.spacedBy(9.dp)
                                ) {
                                    Text(
                                        text = when (
                                            item.type.lowercase(Locale.ROOT)
                                        ) {
                                            "death", "deathnews" -> "🕊️"
                                            "event" -> "📅"
                                            "job" -> "💼"
                                            else -> "📰"
                                        } + "  " + localizedHomeUpdateType(
                                            item.type,
                                            if (gu) "gu" else "en"
                                        ),
                                        color = HomeBlue,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        text = item.displayText(
                                            if (gu) "gu" else "en"
                                        ),
                                        color = HomeInk,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (item.publishedMillis > 0) {
                                        Text(
                                            SimpleDateFormat(
                                                "dd MMM yyyy",
                                                Locale.Builder().setLocale(Locale.getDefault()).setUnicodeLocaleKeyword("nu", "latn").build()
                                            ).format(
                                                Date(item.publishedMillis)
                                            ),
                                            color = HomeMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

// Community Statistics - Realistic 3D
@Composable
internal fun HomeStatisticsSection(
    gu: Boolean,
    numbers: CommunityNumbers?,
    loading: Boolean,
    error: String?,
    filters: CommunityFilters,
    onFilters: () -> Unit,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = HomeWhite,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, HomeBorder),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 15.dp,
                    vertical = 20.dp
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = localized(
                        gu,
                        "Community Statistics",
                        "સમુદાયના આંકડા"
                    ),
                    color = HomeInk,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = onFilters,
                    modifier = Modifier.size(40.dp)
                ) {
                    HomeStatIcon(
                        type = "filter",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            if (filters.callableData().isNotEmpty()) {
                Text(
                    text = filters.callableData()
                        .values.joinToString(" · "),
                    fontSize = 11.sp,
                    color = HomeMuted,
                    maxLines = 2
                )
            }

            Spacer(Modifier.height(12.dp))

            when {
                loading && numbers == null -> {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = HomeBlue
                    )
                }

                numbers != null -> {
                    if (loading || error != null) {
                        Text(
                            localized(gu, "Saved statistics — not live", "સંગ્રહિત આંકડા — વર્તમાન નહીં"),
                            color = HomeMuted, fontSize = 11.sp
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    // Community Population
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HomeStatIcon(
                            type = "members",
                            modifier = Modifier.size(37.dp)
                        )

                        Spacer(Modifier.width(12.dp))

                        Text(
                            text = localized(
                                gu,
                                "Community Population",
                                "સમુદાયની વસ્તી"
                            ),
                            color = HomeInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            text = numbers.total.toString(),
                            color = Color(0xFF4B5261),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(Modifier.height(17.dp))

                    val rows = listOf(
                        StatLine(
                            "poor",
                            localized(gu, "Poor", "ગરીબ"),
                            numbers.poor,
                            Color(0xFFEC393B)
                        ),
                        StatLine(
                            "unemployed",
                            localized(
                                gu,
                                "Unemployed",
                                "બેરોજગાર"
                            ),
                            numbers.unemployed,
                            Color(0xFFFF9800)
                        ),
                        StatLine(
                            "uneducated",
                            localized(
                                gu,
                                "Uneducated",
                                "અશિક્ષિત"
                            ),
                            numbers.uneducated,
                            Color(0xFF208AE6)
                        ),
                        StatLine(
                            "unmarried",
                            localized(
                                gu,
                                "Unmarried/Widow/Divorced",
                                "અપરિણીત/વિધવા/છૂટાછેડા"
                            ),
                            numbers.unmarriedWidowDivorced,
                            Color(0xFF743CBD)
                        ),
                        StatLine(
                            "disabled",
                            localized(
                                gu,
                                "Disabled",
                                "દિવ્યાંગ"
                            ),
                            numbers.disabled,
                            Color(0xFF009C8D)
                        ),
                        StatLine(
                            "islamic",
                            localized(
                                gu,
                                "Islamic Education",
                                "ઇસ્લામિક શિક્ષણ"
                            ),
                            numbers.islamicEducation,
                            Color(0xFF43A047)
                        )
                    )

                    rows.forEachIndexed { index, line ->
                        HomeStatsLine(
                            line = line,
                            total = numbers.total
                        )

                        if (index != rows.lastIndex) {
                            Spacer(Modifier.height(13.dp))
                        }
                    }
                }

                else -> {
                    Text(
                        text = localized(
                            gu,
                            "Statistics unavailable",
                            "આંકડા ઉપલબ્ધ નથી"
                        ),
                        color = HomeMuted,
                        fontSize = 13.sp
                    )

                    if (!error.isNullOrBlank()) {
                        Text(
                            text = error,
                            color = HomeMuted,
                            fontSize = 11.sp
                        )
                    }

                    TextButton(onClick = onRetry) {
                        Text(
                            localized(
                                gu,
                                "Retry",
                                "ફરી પ્રયાસ કરો"
                            ),
                            color = HomeBlue
                        )
                    }
                }
            }
        }
    }
}

// Statistics row model
private data class StatLine(
    val icon: String,
    val label: String,
    val count: Long?,
    val color: Color
)

// Statistics row with progress bar
@Composable
private fun HomeStatsLine(
    line: StatLine,
    total: Long
) {
    val proportion =
        if (line.count != null && total > 0) {
            (line.count.toFloat() / total)
                .coerceIn(0f, 1f)
        } else {
            0f
        }

    val percent =
        if (line.count != null) {
            if (total > 0L) {
                (
                        line.count.toDouble() * 100 / total
                        ).toInt().toString() + "%"
            } else {
                "0%"
            }
        } else {
            null
        }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeStatIcon(
                type = line.icon,
                modifier = Modifier.size(34.dp)
            )

            Spacer(Modifier.width(12.dp))

            Text(
                text = line.label,
                color = HomeInk,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = line.count?.toString() ?: "—",
                color = Color(0xFF4A4F5B),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            if (percent != null) {
                Spacer(Modifier.width(4.dp))

                Text(
                    text = "($percent)",
                    color = Color(0xFFA2A2A5),
                    fontSize = 12.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(
                    line.color.copy(alpha = 0.10f)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(proportion)
                    .fillMaxHeight()
                    .background(line.color)
            )
        }
    }
}

// Direct PNG rendering - no extra gradients
@Composable
private fun HomeStatIcon(
    type: String,
    modifier: Modifier = Modifier
) {
    val drawableId = when (type) {
        "members" ->
            R.drawable.stat_population_realistic

        "poor" ->
            R.drawable.stat_poor_realistic

        "unemployed" ->
            R.drawable.stat_unemployed_realistic

        "uneducated" ->
            R.drawable.stat_uneducated_realistic

        "unmarried" ->
            R.drawable.stat_unmarried_realistic

        "disabled" ->
            R.drawable.stat_disabled_realistic

        "islamic" ->
            R.drawable.stat_islamic_realistic

        "filter" ->
            R.drawable.stat_filter_realistic

        else ->
            R.drawable.stat_population_realistic
    }

    Image(
        painter = painterResource(id = drawableId),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit
    )
}

// Community Statistics Filters
@Composable
internal fun HomeFiltersDialog(
    gu: Boolean,
    current: CommunityFilters,
    onCancel: () -> Unit,
    onApply: (CommunityFilters) -> Unit
) {
    var taluka by remember(current) {
        mutableStateOf(current.taluka)
    }

    var city by remember(current) {
        mutableStateOf(current.city)
    }

    var samaj by remember(current) {
        mutableStateOf(current.samaj)
    }

    var gender by remember(current) {
        mutableStateOf(current.gender)
    }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = HomeWhite,
        title = {
            Text(
                localized(
                    gu,
                    "Statistics Filters",
                    "આંકડાના ફિલ્ટર"
                ),
                color = HomeInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 410.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HomeFilterSelect(
                    title = localized(
                        gu,
                        "Taluka",
                        "તાલુકો"
                    ),
                    selected = taluka,
                    choices = RegistrationCatalog.taluka,
                    gu = gu
                ) {
                    taluka = it
                    city = ""
                }

                HomeFilterSelect(
                    title = localized(
                        gu,
                        "City / Village",
                        "શહેર / ગામ"
                    ),
                    selected = city,
                    choices = if (taluka.isNotBlank()) {
                        RegistrationCatalog.category(
                            "cityVillage",
                            taluka
                        )
                    } else {
                        emptyList()
                    },
                    gu = gu
                ) {
                    city = it
                }

                HomeFilterSelect(
                    title = localized(
                        gu,
                        "Samaj",
                        "સમાજ"
                    ),
                    selected = samaj,
                    choices = RegistrationCatalog.samaj,
                    gu = gu
                ) {
                    samaj = it
                }

                HomeFilterSelect(
                    title = localized(
                        gu,
                        "Gender",
                        "લિંગ"
                    ),
                    selected = gender,
                    choices = RegistrationCatalog.gender,
                    gu = gu
                ) {
                    gender = it
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onApply(
                        CommunityFilters(
                            taluka,
                            city,
                            samaj,
                            gender
                        )
                    )
                }
            ) {
                Text(
                    localized(gu, "Apply", "લાગુ કરો"),
                    color = HomeBlue
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onApply(CommunityFilters())
                }
            ) {
                Text(
                    localized(gu, "Reset", "રીસેટ"),
                    color = HomeMuted
                )
            }
        }
    )
}

// Filter dropdown
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeFilterSelect(
    title: String,
    selected: String,
    choices: List<RegOption>,
    gu: Boolean,
    onChange: (String) -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            if (choices.isNotEmpty()) {
                expanded = !expanded
            }
        }
    ) {
        OutlinedTextField(
            value = if (selected.isBlank()) {
                localized(gu, "All", "બધા")
            } else {
                choices.firstOrNull {
                    it.id == selected
                }?.label(
                    if (gu) "gu" else "en"
                ) ?: selected
            },
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = {
                Text(title)
            },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    ExposedDropdownMenuAnchorType.PrimaryNotEditable
                ),
            shape = RoundedCornerShape(12.dp)
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            },
            modifier = Modifier.heightIn(max = 250.dp)
        ) {
            (
                    listOf(
                        RegOption("", "All", "બધા")
                    ) + choices
                    ).forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                option.label(
                                    if (gu) "gu" else "en"
                                )
                            )
                        },
                        onClick = {
                            expanded = false
                            onChange(option.id)
                        }
                    )
                }
        }
    }
}
