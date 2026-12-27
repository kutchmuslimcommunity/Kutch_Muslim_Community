package com.kutchmuslim.enterprise.features.jobs

import com.kutchmuslim.enterprise.features.shared.directoryBenchmarkTag

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.profile.careerQualifications
import com.kutchmuslim.enterprise.features.profile.careerWorkTypes
import com.kutchmuslim.enterprise.features.profile.careerRoles
import com.kutchmuslim.enterprise.features.profile.careerLocations
import com.kutchmuslim.enterprise.features.profile.careerPreferredLocations
import com.kutchmuslim.enterprise.features.profile.careerDepartmentChoices
import com.kutchmuslim.enterprise.features.profile.careerChoiceSelected
import com.kutchmuslim.enterprise.features.profile.careerSelection
import com.kutchmuslim.enterprise.features.profile.careerProfileSpecs

private val CandidateNavy = Color(0xFF142844)
private val CandidateBlue = Color(0xFF315CC4)
private val CandidateTeal = Color(0xFF087F75)
private val CandidateOrange = Color(0xFF9C5921)
private val CandidateMuted = Color(0xFF58687B)
private val CandidateBorder = Color(0xFFDCE5EF)
private val CandidateSurface = Color.White

/** Card renders phone and short-lived photo links returned by the verified directory. */
@Composable
internal fun CorporateCandidateCard(
    person: DirectoryProfile,
    gu: Boolean,
    onViewProfile: () -> Unit
) {
    val context = LocalContext.current
    val fullName = listOf(person.name, person.surname)
        .filter(String::isNotBlank).joinToString(" ").ifBlank {
            bilingual(gu, "Community Candidate", "સમુદાય ઉમેદવાર")
        }
    val specs = remember { careerProfileSpecs().associateBy { it.key } }
    fun localized(key: String, fallback: String = person.publicDetails[key].orEmpty()): String {
        val catalog = when (key) {
            "education" -> careerQualifications
            "jobTitle", "designation", "currentRole" -> careerRoles
            "preferredLocation" -> (careerPreferredLocations + careerLocations).distinctBy { it.id }
            "employerLocation" -> careerLocations
            "department" -> careerDepartmentChoices
            "careerTrack", "employerIndustry" -> careerWorkTypes
            else -> specs[key]?.choices.orEmpty()
        }
        if (catalog.isNotEmpty()) {
            val entries = careerSelection(fallback, key in setOf("jobTitle", "preferredLocation"))
            if (entries.isNotEmpty() && entries.all { item -> catalog.any { careerChoiceSelected(listOf(item), it) } })
                return entries.joinToString(", ") { item -> catalog.first { careerChoiceSelected(listOf(item), it) }.let { if (gu) it.gu else it.en } }
        }
        return person.publicDetails[key + (if (gu) "Gu" else "En")].orEmpty().ifBlank { fallback }
    }
    val occupation = person.publicDetails["occupation"].orEmpty()
        .ifBlank { person.title }
    // Only use a number that the verified directory endpoint explicitly returned.
    // Only a separate, bounded encrypted grant may supply an offline number.
    val phone = com.kutchmuslim.enterprise.features.shared.directoryContact("career", person.uid, verifiedDirectoryMobile(person.publicDetails["phone"]))
    val canCall = phone != null
    val photoUrl = person.publicDetails["photoUrl"].orEmpty()
    val hasExtendedProfile = person.publicDetails["careerProfileAvailable"] == "true" || listOf(
        "industry", "employmentType", "workMode", "locationScope"
    ).any { !person.publicDetails[it].isNullOrBlank() }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = CandidateSurface,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, CandidateBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFDCE8FC), Color(0xFFE7F4F3))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // A profile photo appears only after the server verifies owner
                    // activation and (for previously private photos) owner sharing permission.
                    val hasPhoto = CandidatePhotoImage(
                        candidateUid = person.uid,
                        signedUrl = photoUrl,
                        description = bilingual(gu, "Candidate photo", "ઉમેદવારનો ફોટો")
                    )
                    if (!hasPhoto) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = bilingual(
                                gu, "Candidate photo unavailable", "ઉમેદવારનો ફોટો ઉપલબ્ધ નથી"
                            ),
                            tint = CandidateBlue,
                            modifier = Modifier.size(39.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = fullName,
                        modifier = Modifier.directoryBenchmarkTag("kmc_offline_candidate".takeIf { person.name.isNotBlank() || person.surname.isNotBlank() }),
                        color = CandidateNavy,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 22.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val ageGender = listOfNotNull(
                        person.age.takeIf(String::isNotBlank)?.let {
                            "$it ${bilingual(gu, "years", "વર્ષ")}" 
                        },
                        person.gender.takeIf(String::isNotBlank)
                    ).joinToString("  •  ")
                    if (ageGender.isNotBlank()) {
                        Text(
                            text = ageGender,
                            color = CandidateMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Surface(
                        color = if (hasExtendedProfile) {
                            Color(0xFFE4F5EE)
                        } else {
                            Color(0xFFEEF3FD)
                        },
                        shape = CircleShape
                    ) {
                        Text(
                            text = bilingual(
                                gu,
                                if (hasExtendedProfile) "Career profile" else "Job candidate",
                                if (hasExtendedProfile) "કારકિર્દી પ્રોફાઇલ" else "નોકરીના ઉમેદવાર"
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            color = if (hasExtendedProfile) CandidateTeal else CandidateBlue,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFEDF1F6))

            CandidateInfoLine(
                icon = { Icon(Icons.Filled.LocationOn, null, Modifier.size(18.dp), tint = CandidateTeal) },
                label = bilingual(gu, "Location", "સ્થળ"),
                value = person.location,
                valueColor = CandidateNavy
            )
            CandidateInfoLine(
                icon = { Icon(Icons.Filled.Badge, null, Modifier.size(18.dp), tint = CandidateBlue) },
                label = bilingual(gu, "Occupation", "વ્યવસાય"),
                value = occupation,
                valueColor = CandidateBlue
            )
            CandidateInfoLine(
                icon = { Icon(Icons.Filled.School, null, Modifier.size(18.dp), tint = CandidateOrange) },
                label = bilingual(gu, "Education", "શિક્ષણ"),
                value = localized("education", person.education),
                valueColor = CandidateNavy
            )

            Surface(
                color = Color(0xFFF3F7FC),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            bilingual(gu, "Contact Number", "સંપર્ક નંબર"),
                            color = CandidateMuted,
                            fontSize = 11.sp
                        )
                        Text(
                            phone ?: bilingual(
                                gu, "Not shared", "શેર કરેલ નથી"
                            ),
                            modifier = com.kutchmuslim.enterprise.features.shared.contactTag("career", phone),
                            color = CandidateNavy,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            if (canCall) {
                                val dial = Intent(
                                    Intent.ACTION_DIAL,
                                    Uri.parse("tel:${Uri.encode(phone!!)}")
                                )
                                runCatching { context.startActivity(dial) }
                            }
                        },
                        enabled = canCall,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CandidateTeal,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(bilingual(gu, "Call Candidate", "ઉમેદવારને ફોન કરો"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            OutlinedButton(
                onClick = onViewProfile,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CandidateBlue),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CandidateBlue)
            ) {
                Text(
                    bilingual(gu, "View Profile", "પ્રોફાઇલ જુઓ"),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.ArrowForward, null, Modifier.size(16.dp))
            }
        }
    }

}

@Composable
private fun CandidateInfoLine(
    icon: @Composable () -> Unit,
    label: String,
    value: String,
    valueColor: Color
) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            icon()
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = CandidateMuted, fontSize = 11.sp)
            Text(
                value, color = valueColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 17.sp
            )
        }
    }
}
