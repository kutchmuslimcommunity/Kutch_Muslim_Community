package com.kutchmuslim.enterprise.features.profile

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R

/** Presentation-only profile components. No Firebase, repository, navigation or write logic. */
@Composable
internal fun MemberProfileTopBarUi(
    gu: Boolean,
    loading: Boolean,
    hasError: Boolean,
    editing: Boolean,
    canEdit: Boolean,
    onToggleEdit: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    title: String? = null
) {
    Surface(color = MainProfilePalette.Navy, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .background(Brush.horizontalGradient(listOf(MainProfilePalette.Navy, MainProfilePalette.Ocean))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_kmc_back),
                    contentDescription = if (gu) "પાછળ" else "Back", tint = White)
            }
            Text(
                title ?: (if (gu) "મારી પ્રોફાઇલ" else "My Profile"),
                modifier = Modifier.weight(1f),
                color = White,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
            if (!loading && !hasError) {
                TextButton(onClick = onToggleEdit, enabled = canEdit) {
                    Text(
                        if (editing) (if (gu) "રદ કરો" else "Cancel")
                        else (if (gu) "સુધારો" else "Edit"),
                        color = if (canEdit) White else Color(0xFFAFBDCE),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
            IconButton(onClick = onHome) {
                Icon(painterResource(R.drawable.ic_kmc_home),
                    contentDescription = if (gu) "હોમ" else "Home", tint = White)
            }
        }
    }
}

@Composable
internal fun MemberProfileSpecializedTabsUi(
    gu: Boolean,
    categories: List<SpecialCategory>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    Surface(color = White, shadowElevation = 2.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 9.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            categories.forEach { category ->
                val active = selectedId == category.id
                Surface(
                    onClick = { onSelect(category.id) },
                    color = if (active) Blue else Color(0xFFEAF0FB),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        "${specialTabIcon(category.id)}  ${if (gu) category.gu else category.en}",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        color = if (active) White else Ink,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun MemberProfileIdentityUi(
    gu: Boolean,
    name: String,
    memberId: String,
    avatar: Bitmap?,
    uploadingPhoto: Boolean,
    cached: Boolean,
    onPhotoClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MainProfilePalette.Navy
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(MainProfilePalette.Navy, MainProfilePalette.Ocean)))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier.size(86.dp).semantics {
                        contentDescription = if (gu) "પ્રોફાઇલ ફોટો બદલો" else "Change profile photo"
                    }.clickable(
                        enabled = !uploadingPhoto,
                        onClickLabel = if (gu) "પ્રોફાઇલ ફોટો બદલો" else "Change profile photo",
                        role = Role.Button,
                        onClick = onPhotoClick
                    ),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(), shape = CircleShape,
                        color = Color(0xFFE3EDF7), border = BorderStroke(2.dp, Color.White)
                    ) {
                        if (avatar != null) {
                            Image(bitmap = avatar.asImageBitmap(), contentDescription = if (gu) "પ્રોફાઇલ ફોટો" else "Profile photo", modifier = com.kutchmuslim.enterprise.features.shared.renderedPortraitTag("owner"),
                                contentScale = ContentScale.Crop)
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, contentDescription = null,
                                    tint = MainProfilePalette.Ocean, modifier = Modifier.size(42.dp))
                            }
                        }
                    }
                    Surface(modifier = Modifier.size(30.dp), shape = CircleShape,
                        color = Color.White, border = BorderStroke(1.dp, Color(0xFFDCE5EE))) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null,
                                tint = MainProfilePalette.Navy, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (gu) "સભ્ય ઓળખ" else "MEMBER PROFILE", color = Color(0xFFD7E5F4),
                        fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
                    Text(name, color = White, fontSize = 21.sp, lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.13f)) {
                        Text("${if (gu) "સભ્ય ID" else "Member ID"}: $memberId",
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            color = White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (uploadingPhoto) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f))
            }
            if (cached) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFD7E5F4),
                        modifier = Modifier.size(16.dp))
                    Text(if (gu) "સાચવેલી પ્રોફાઇલ" else "Cached profile", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
internal fun MemberProfileEditActionsUi(
    gu: Boolean,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Surface(color = White, shadowElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            OutlinedButton(onClick = onCancel, enabled = !saving,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MainProfilePalette.Line)) {
                Text(if (gu) "રદ કરો" else "Cancel", color = Ink)
            }
            Button(
                onClick = onSave,
                enabled = !saving,
                modifier = Modifier.weight(1.65f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MainProfilePalette.Navy)
            ) {
                if (saving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp),
                        color = White, strokeWidth = 2.dp)
                } else {
                    Text(if (gu) "✓ ફેરફારો સાચવો" else "✓ Save Changes",
                        color = White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun MemberProfileBottomNavigationUi(
    gu: Boolean,
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    val tabs = listOf(
        Triple(Icons.Default.Person, "Personal", "વ્યક્તિગત"),
        Triple(Icons.Default.Group, "Family", "પરિવાર"),
        Triple(Icons.Default.Work, "Professional", "વ્યવસાયિક"),
        Triple(Icons.Default.Star, "Specialized", "વિશિષ્ટ")
    )
    val accents = listOf(MainProfilePalette.Personal, MainProfilePalette.Family,
        MainProfilePalette.Profession, MainProfilePalette.Specialized)
    Surface(color = White, shadowElevation = 5.dp) {
        NavigationBar(containerColor = White, tonalElevation = 0.dp) {
            tabs.forEachIndexed { index, tab ->
                val accent = accents[index]
                NavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { onSelect(index) },
                    icon = { Icon(tab.first, contentDescription = null, modifier = Modifier.size(23.dp)) },
                    label = { Text(if (gu) tab.third else tab.second,
                        fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2,
                        textAlign = TextAlign.Center,
                        fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = accent, selectedTextColor = accent,
                        unselectedIconColor = MainProfilePalette.Secondary,
                        unselectedTextColor = MainProfilePalette.Secondary,
                        indicatorColor = accent.copy(alpha = 0.12f)
                    )
                )
            }
        }
    }
}

@Preview(name = "Member profile — English", showBackground = true)
@Composable
private fun MemberProfileEnglishPreview() {
    Column {
        MemberProfileTopBarUi(false, false, false, false, true, {}, {}, {})
        MemberProfileIdentityUi(false, "Example Member", "12345678", null, false, true, {})
        MemberProfileSpecializedTabsUi(false, specialCategories.take(3), "career", {})
        MemberProfileEditActionsUi(false, false, {}, {})
        MemberProfileBottomNavigationUi(false, 0, {})
    }
}

@Preview(name = "Member profile — Gujarati", showBackground = true)
@Composable
private fun MemberProfileGujaratiPreview() {
    Column {
        MemberProfileTopBarUi(true, false, false, true, true, {}, {}, {})
        MemberProfileIdentityUi(true, "ઉદાહરણ સભ્ય", "12345678", null, false, false, {})
        MemberProfileSpecializedTabsUi(true, specialCategories.take(3), "samajik", {})
        MemberProfileEditActionsUi(true, false, {}, {})
        MemberProfileBottomNavigationUi(true, 3, {})
    }
}
