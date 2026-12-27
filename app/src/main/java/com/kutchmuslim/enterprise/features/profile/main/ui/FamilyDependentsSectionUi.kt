package com.kutchmuslim.enterprise.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.BilingualText
import com.kutchmuslim.enterprise.features.registration.RegOption

/** Family-directory presentation only. Counts are supplied by Dependents alone. */
@Composable
internal fun FamilyDirectorySection(
    title: String, tone: MainProfileTone, countLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(color = Color.White, shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MainProfilePalette.Line), modifier = Modifier.fillMaxWidth()) {
        Column {
            Surface(color = tone.accent, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f), color = Color.White,
                        fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    if (countLabel != null) {
                        Text(countLabel, color = Color.White, fontSize = 12.sp,
                            fontWeight = FontWeight.Medium)
                    }
                }
            }
            Column(content = content)
        }
    }
}

@Composable
internal fun FamilyDirectoryDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = MainProfilePalette.Line)
}

@Composable
internal fun FamilyDirectoryDetails(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** Read mode is compact; existing full form appears inline in Edit mode. */
@Composable
internal fun FamilyDirectoryMember(
    gu: Boolean, editing: Boolean, role: String, name: String, memberId: String,
    tone: MainProfileTone, details: (@Composable ColumnScope.() -> Unit)? = null
) {
    var expanded by rememberSaveable(role) { mutableStateOf(false) }
    val canExpand = details != null && !editing
    val showDetails = details != null && (editing || expanded)
    val click = if (canExpand) Modifier.clickable { expanded = !expanded } else Modifier
    Row(Modifier.fillMaxWidth().then(click).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        Surface(color = tone.tint, shape = RoundedCornerShape(50)) {
            Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Person, contentDescription = null, tint = tone.accent,
                    modifier = Modifier.size(23.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name.ifBlank { if (gu) "નામ દાખલ કરેલું નથી" else "Name not entered" },
                color = MainProfilePalette.Navy, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(role.ifBlank { if (gu) "સંબંધ દાખલ કરેલો નથી" else "Relationship not entered" },
                color = tone.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            // Keep the ID string intact, including leading zeroes; it may wrap on narrow displays.
            Text((if (gu) "સભ્ય ID: " else "Member ID: ") + memberId.ifBlank { "—" },
                color = MainProfilePalette.Secondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
        if (canExpand) {
            Icon(if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                contentDescription = if (expanded) {
                    if (gu) "વિગતો બંધ કરો" else "Collapse details"
                } else {
                    if (gu) "વિગતો જુઓ" else "View details"
                }, tint = MainProfilePalette.Secondary, modifier = Modifier.size(21.dp))
        }
    }
    if (showDetails && details != null) {
        FamilyDirectoryDetails(content = details)
    }
}

@Composable
internal fun FamilyDependentsSectionUi(
    gu: Boolean,
    editing: Boolean,
    dependents: List<Dependent>,
    loadingDependentId: String?,
    relationOptions: List<RegOption>,
    canAddDependent: Boolean,
    memberSurname: String,
    onRelationChange: (Int, String) -> Unit,
    onIdChange: (Int, String) -> Unit,
    onChange: (Int, Dependent) -> Unit,
    onFetch: (Int, String) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit
) {
    fun label(en: String, guText: String) = if (gu) guText else en
    FamilyDirectorySection(label("Dependents", "આશ્રિત સભ્યો"), MainProfileTone.Dependents,
        countLabel = label(if (dependents.size == 1) "1 Member" else "${dependents.size} Members",
            if (dependents.size == 1) "1 સભ્ય" else "${dependents.size} સભ્યો")) {
        if (editing) {
            FamilyDirectoryDetails {
                Text(label("Choose the relationship, fetch the member by ID, then review the details.",
                    "સંબંધ પસંદ કરો, સભ્ય ID દ્વારા વિગતો મેળવો અને પછી વિગતો તપાસો."),
                    color = MainProfilePalette.Secondary, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        if (dependents.isEmpty()) {
            FamilyDirectoryDetails {
                Text(label("No dependents added.", "કોઈ આશ્રિત સભ્ય ઉમેરેલો નથી."),
                    color = MainProfilePalette.Secondary, fontSize = 13.sp)
            }
        }
        dependents.forEachIndexed { index, item ->
            if (index > 0) FamilyDirectoryDivider()
            FamilyDependentCardUi(
                gu, editing, index, item, loadingDependentId, relationOptions, memberSurname,
                onRelationChange = { onRelationChange(index, it) },
                onIdChange = { onIdChange(index, it) },
                onChange = { onChange(index, it) },
                onFetch = { onFetch(index, item.memberId) },
                onRemove = { onRemove(index) }
            )
        }
        if (editing) {
            FamilyDirectoryDetails {
                if (editing && canAddDependent && loadingDependentId == null && dependents.size < 20) {
                    OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MainProfilePalette.Family),
                        border = BorderStroke(1.dp, MainProfilePalette.Family), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(label("Add dependent", "આશ્રિત સભ્ય ઉમેરો"), fontWeight = FontWeight.SemiBold)
                    }
                }
                if (editing && !canAddDependent) {
                    Text(label("Adding dependents is available to eligible earning adults.",
                        "લાયક કમાતા પુખ્ત સભ્યો આશ્રિત સભ્યો ઉમેરી શકે છે."),
                        color = MainProfilePalette.Secondary, fontSize = 12.sp)
                }
                if (editing) {
                    Text(label("Father, mother or husband can also be dependents. Your own Member ID cannot.",
                        "પિતા, માતા અથવા પતિ પણ આશ્રિત હોઈ શકે છે. પોતાનો સભ્ય ID માન્ય નથી."),
                        color = MainProfilePalette.Secondary, fontSize = 11.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}

@Composable
internal fun FamilyDependentCardUi(
    gu: Boolean, editing: Boolean, index: Int, item: Dependent,
    loadingDependentId: String?, relationOptions: List<RegOption>, memberSurname: String,
    onRelationChange: (String) -> Unit, onIdChange: (String) -> Unit,
    onChange: (Dependent) -> Unit, onFetch: () -> Unit, onRemove: () -> Unit
) {
    fun label(en: String, guText: String) = if (gu) guText else en
    val language = if (gu) "gu" else "en"
    val relation = relationOptions.firstOrNull { it.id == item.relation }?.label(language) ?: item.relation
    val name = MemberProfileDependentLogic.displayName(item, language)
    val fetching = loadingDependentId != null && loadingDependentId == item.memberId
    val canFetch = loadingDependentId == null && item.memberId.matches(Regex("^[0-9]{8}$")) &&
        relationOptions.any { it.id == item.relation }
    if (!editing) {
        FamilyDirectoryMember(gu, false, relation, name, item.memberId, MainProfileTone.Dependents) {
            val (given, surname) = MemberProfileDependentLogic.nameParts(item)
            MainProfileReadLine(label("Name", "નામ"), item.givenDraft?.display(language)?.ifBlank { given } ?: given)
            if (item.relation != "Wife") {
                MainProfileReadLine(label("Surname", "અટક"),
                    item.surnameDraft?.display(language)?.ifBlank { surname } ?: surname)
            }
        }
    } else {
        FamilyDirectoryMember(gu, true,
            relation, "${label("Dependent", "આશ્રિત સભ્ય")} ${index + 1}", item.memberId,
            MainProfileTone.Dependents) {
            FamilyEditStep(label("1. Relationship", "1. સંબંધ"))
            SelectField(label("Relationship to you", "તમારી સાથે સંબંધ"), item.relation,
                relationOptions, language, onRelationChange)
            FamilyEditStep(label("2. Member lookup", "2. સભ્યની શોધ"))
            // Stack on narrow displays / large accessibility font sizes so the ID remains readable.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val wide = maxWidth >= 300.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.2f
                if (wide) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            EditField(label("Member ID", "સભ્ય ID"), item.memberId, onIdChange, numeric = true, limit = 8)
                        }
                        FamilyFetchButton(gu, canFetch, fetching, onFetch)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditField(label("Member ID", "સભ્ય ID"), item.memberId, onIdChange, numeric = true, limit = 8)
                        FamilyFetchButton(gu, canFetch, fetching, onFetch, Modifier.fillMaxWidth())
                    }
                }
            }
            Text(if (fetching) label("Fetching member details…", "સભ્યની વિગતો મેળવી રહ્યા છીએ…")
                 else label("Enter exactly 8 digits to fetch.", "વિગતો મેળવવા ચોક્કસ 8 અંક લખો."),
                 color = MainProfilePalette.Secondary, fontSize = 11.sp)
            HorizontalDivider(color = MainProfilePalette.Line)
            FamilyEditStep(label("3. Review member details", "3. સભ્યની વિગતો તપાસો"))
            val (given, last) = MemberProfileDependentLogic.nameParts(item)
            val inherited = MemberProfileDependentLogic.inheritsSurname(item.relation)
            val effectiveSurname = if (inherited) memberSurname else last
            val givenText = item.givenDraft?.takeIf { it.originalText == given.trim() } ?: BilingualText.fromInput(given)
            BilingualProfileInput(label("Name", "નામ"), given, givenText, language, false, 100,
                { onChange(MemberProfileDependentLogic.withName(item, it, effectiveSurname)) },
                { onChange(MemberProfileDependentLogic.withName(item, given, effectiveSurname).copy(givenDraft = givenText.withManualCounterpart(it))) })
            if (item.relation != "Wife") {
                if (inherited) {
                    MainProfileReadLine(label("Surname", "અટક"), effectiveSurname)
                    Text(label("Surname follows your profile.", "અટક તમારા પ્રોફાઇલ મુજબ છે."),
                        color = MainProfilePalette.Secondary, fontSize = 11.sp)
                } else {
                    val surnameText = item.surnameDraft?.takeIf { it.originalText == last.trim() } ?: BilingualText.fromInput(last)
                    BilingualProfileInput(label("Surname", "અટક"), last, surnameText, language, false, 100,
                        { onChange(MemberProfileDependentLogic.withName(item, given, it)) },
                        { onChange(MemberProfileDependentLogic.withName(item, given, last).copy(surnameDraft = surnameText.withManualCounterpart(it))) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onRemove, enabled = loadingDependentId == null,
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed)) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(label("Remove dependent", "આશ્રિત સભ્ય દૂર કરો"))
                }
            }
        }
    }
}

@Composable
private fun FamilyEditStep(title: String) {
    Text(title, color = MainProfilePalette.Family, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun FamilyFetchButton(gu: Boolean, enabled: Boolean, fetching: Boolean,
    onFetch: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onFetch, enabled = enabled, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MainProfilePalette.Family, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        if (fetching) {
            CircularProgressIndicator(Modifier.size(16.dp), color = MainProfilePalette.Family, strokeWidth = 2.dp)
        } else {
            Text(if (gu) "મેળવો" else "Fetch", fontWeight = FontWeight.SemiBold)
        }
    }
}
