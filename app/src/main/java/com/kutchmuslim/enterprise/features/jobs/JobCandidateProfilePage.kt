package com.kutchmuslim.enterprise.features.jobs

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.core.common.bilingual.asciiDisplayDigits
import com.kutchmuslim.enterprise.features.directory.DirectoryProfile
import com.kutchmuslim.enterprise.features.profile.*
import com.kutchmuslim.enterprise.features.registration.RegistrationCatalog
import com.kutchmuslim.enterprise.features.registration.RegOption

private val Navy = Color(0xFF142844)
private val Blue = Color(0xFF315CC4)
private val Teal = Color(0xFF087F75)
private val Pale = Color(0xFFF0F5FC)
private val Muted = Color(0xFF526176)
private val Edge = Color(0xFFDCE5EF)

/** Read-only Jobs projection; never opens another member's private profile document. */
@Composable
internal fun JobCandidateProfilePage(person: DirectoryProfile, gu: Boolean, onBack: () -> Unit,
    onHome: () -> Unit, onEditOwn: () -> Unit) {
    val context = LocalContext.current
    val details = person.publicDetails
    val specs = remember { careerProfileSpecs().associateBy { it.key } }
    val phone = com.kutchmuslim.enterprise.features.shared.directoryContact("career", person.uid, verifiedDirectoryMobile(details["phone"]))
    val email = details["careerEmail"].orEmpty().takeIf { it.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) }
    var cvBusy by remember(person.uid) { mutableStateOf(false) }
    var actionError by remember(person.uid) { mutableStateOf<String?>(null) }
    var refreshedPhoto by remember(person.uid) { mutableStateOf<String?>(null) }
    LaunchedEffect(person.uid) {
        val response = suspendCancellableCoroutine<JobCandidatePhotoRepository.Result> { continuation ->
            JobCandidatePhotoRepository.load(listOf(person.uid), mayContinue = { continuation.isActive }) { result ->
                if (continuation.isActive) continuation.resume(result)
            }
        }
        refreshedPhoto = response.urls[person.uid].orEmpty()
    }
    fun tr(en: String, gj: String) = if (gu) gj else en
    fun reg(value: String, options: List<RegOption>): String = options.firstOrNull {
        RegistrationCatalog.normalized(it.id) == RegistrationCatalog.normalized(value) || it.gu == value
    }?.label(if (gu) "gu" else "en") ?: value
    fun v(key: String, raw: String = details[key].orEmpty()): String {
        val catalog = when (key) {
            "education" -> careerQualifications
            "jobTitle", "designation", "currentRole", "role" -> careerRoles
            "preferredLocation" -> (careerPreferredLocations + careerLocations).distinctBy { it.id }
            "employerLocation" -> careerLocations
            "department" -> careerDepartmentChoices
            "careerTrack", "employerIndustry" -> careerWorkTypes
            "course" -> careerCourseChoices
            else -> specs[key]?.choices.orEmpty()
        }
        val entries = careerSelection(raw, key in setOf("jobTitle", "preferredLocation"))
        val matches = entries.map { entry -> catalog.firstOrNull { careerChoiceSelected(listOf(entry), it) } }
        val text = if (matches.isNotEmpty() && matches.all { it != null }) matches.filterNotNull().joinToString(", ") { if (gu) it.gu else it.en }
        else if (raw == details[key].orEmpty() || key in setOf("education", "jobTitle")) details[key + (if (gu) "Gu" else "En")].orEmpty().ifBlank { raw } else raw
        return asciiDisplayDigits(text.removePrefix("Custom: "))
    }
    fun field(key: String): Pair<String,String> = (specs[key]?.let { tr(it.en,it.gu) } ?: key) to v(key)
    fun explicit(en: String, gj: String, value: String) = tr(en, gj) to value
    val name = listOf(person.name,person.surname).filter(String::isNotBlank).joinToString(" ").ifBlank { tr("Candidate", "ઉમેદવાર") }
    val role = v("designation").ifBlank { v("jobTitle",person.title) }.ifBlank { reg(details["occupation"].orEmpty(),RegistrationCatalog.occupation) }
    val locationParts = person.location.split(" / ")
    val taluka = locationParts.lastOrNull().orEmpty()
    val location = if (locationParts.size == 2) listOf(reg(locationParts.first(), RegistrationCatalog.villages(taluka)), reg(taluka,RegistrationCatalog.taluka)).joinToString(" / ") else reg(person.location,RegistrationCatalog.taluka)
    val experience = if (details["isFresher"] == "Yes") tr("Fresher", "નવા ઉમેદવાર") else if (details["experienceYears"].orEmpty().isNotBlank() || details["experienceMonths"].orEmpty().isNotBlank()) {
        val years = details["experienceYears"]?.toIntOrNull() ?: 0
        val months = details["experienceMonths"]?.toIntOrNull() ?: 0
        durationLabel(years * 12 + months, gu)
    } else details["careerExperience"].orEmpty().let { if (it == "Fresher") tr("Fresher", "નવા ઉમેદવાર") else it }.ifBlank { v("experience") }
    fun open(intent: Intent, code: String) {
        actionError = if (runCatching { context.startActivity(intent) }.isSuccess) null else tr("No compatible application found. [$code]", "યોગ્ય એપ મળી નથી. [$code]")
    }
    Column(Modifier.fillMaxSize().background(Pale)) {
        Surface(color = Blue) {
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack,tr("Back","પાછા"), tint = Color.White) }
                Text(tr("Career Profile","કારકિર્દી પ્રોફાઇલ"), Modifier.weight(1f), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onHome) { Icon(Icons.Filled.Home,tr("Home","હોમ"), tint = Color.White) }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("header") {
                Surface(color = Color.White, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Edge), shadowElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(112.dp).clip(CircleShape).background(Pale), contentAlignment = Alignment.Center) {
                            if (!CandidatePhotoImage(person.uid, refreshedPhoto ?: details["photoUrl"].orEmpty(), tr("Candidate photo","ઉમેદવારનો ફોટો"))) Icon(Icons.Filled.Person,null,Modifier.size(58.dp),tint = Blue)
                        }
                        Text(asciiDisplayDigits(name),color = Navy,fontSize = 24.sp,fontWeight = FontWeight.Bold)
                        if (role.isNotBlank()) Text(role,color = Blue,fontSize = 16.sp,fontWeight = FontWeight.SemiBold)
                        v("currentEmployer").takeIf(String::isNotBlank)?.let { Text(it,color = Navy,fontSize = 14.sp) }
                        if (location.isNotBlank()) Text(location,color = Muted,fontSize = 13.sp)
                        if (experience.isNotBlank()) Text(experience,color = Teal,fontWeight = FontWeight.SemiBold)
                        if (details["isOwnProfile"] == "true") {
                            Text(tr("Your published candidate profile", "તમારી પ્રકાશિત ઉમેદવાર પ્રોફાઇલ"),color = Teal,fontSize = 12.sp)
                            OutlinedButton(onClick = onEditOwn, modifier = Modifier.fillMaxWidth()) { Text(tr("Edit My Career Profile","મારી કારકિર્દી પ્રોફાઇલ સુધારો")) }
                        }
                    }
                }
            }
            item("contact") {
                ProfilePanel(tr("Contact & Resume","સંપર્ક અને રિઝ્યૂમે")) {
                    ProfileLine(tr("Mobile number","મોબાઇલ નંબર"),phone ?: tr("Not available","ઉપલબ્ધ નથી"))
                    ProfileLine(tr("Email ID","ઈમેલ આઈડી"),email ?: tr("Not available","ઉપલબ્ધ નથી"))
                    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { phone?.let { open(Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",it,null)),"JOBS_CALL_FAILED") } }, enabled = phone != null, modifier = Modifier.weight(1f),colors = ButtonDefaults.buttonColors(containerColor = Teal)) {
                            Icon(Icons.Filled.Call,null,Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text(tr("Call","ફોન કરો"))
                        }
                        Button(onClick = { email?.let { open(Intent(Intent.ACTION_SENDTO,Uri.fromParts("mailto",it,null)),"JOBS_MAIL_FAILED") } }, enabled = email != null,modifier = Modifier.weight(1f),colors = ButtonDefaults.buttonColors(containerColor = Blue)) {
                            Icon(Icons.Filled.Email,null,Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text(tr("Mail","ઈમેલ કરો"))
                        }
                    }
                    OutlinedButton(enabled = details["careerCvAvailable"] == "true" && !cvBusy, modifier = Modifier.fillMaxWidth(), onClick = {
                        cvBusy = true; actionError = null
                        openJobCandidateCv(context,person.uid,gu) { error -> cvBusy = false; actionError = error }
                    }) { Text(if (cvBusy) tr("Opening CV…","CV ખોલી રહ્યા છીએ…") else if (details["careerCvAvailable"] == "true") tr("View CV / Resume (PDF)","CV / રિઝ્યૂમે જુઓ (PDF)") else tr("CV not available","CV ઉપલબ્ધ નથી")) }
                    actionError?.let { Text(it,color = Color(0xFFB42338),fontSize = 13.sp) }
                }
            }
            item("personal") { ProfileFields(tr("Personal Details","વ્યક્તિગત વિગતો"), listOf(
                explicit("Age","ઉંમર",person.age), explicit("Gender","લિંગ",reg(person.gender,RegistrationCatalog.gender)), explicit("Location","સ્થળ",location), explicit("Samaj","સમાજ",reg(person.samaj,RegistrationCatalog.samaj)), explicit("Occupation","વ્યવસાય",reg(details["occupation"].orEmpty(),RegistrationCatalog.occupation)), explicit("Education","શિક્ષણ",reg(v("education",person.education),RegistrationCatalog.education)))) }
            item("about") { ProfileFields(tr("About Me","મારા વિશે"),listOf(field("professionalIntroduction"),field("careerObjective"))) }
            item("career") { ProfileFields(tr("Professional Details","વ્યાવસાયિક વિગતો"),listOf(field("employmentStatus"),field("designation"),field("currentEmployer"),field("department"),field("currentRole"),field("employerIndustry"),field("employerIndustryOther"),field("employerLocation"),explicit("Joining date","જોડાયાની તારીખ",careerMonthYearLabel(v("employerStartDate"),gu).takeIf { v("employerStartDate").isNotBlank() }.orEmpty()),explicit("Leaving date","છોડ્યાની તારીખ", if (v("employerEndDate").isNotBlank()) careerMonthYearLabel(v("employerEndDate"),gu) else if (details["employmentStatus"] in setOf("Employed","Self-employed")) tr("Present","હાલ") else ""),explicit("Experience","અનુભવ",experience))) }
            item("preferences") { ProfileFields(tr("Career Preferences","કારકિર્દીની પસંદગીઓ"),listOf(explicit("Preferred roles","પસંદગીનાં પદ",v("jobTitle",person.title)),field("careerTrack"),field("careerTrackOther"),field("industry"),field("industryOther"),field("preferredLocation"),field("locationScope"),field("preferredContract"),field("employmentType"),field("workMode"),field("preferredShift"),field("availability"),explicit("Expected pay","અપેક્ષિત પગાર",details["expectedPay"].orEmpty().let { pay -> if (!gu) pay else pay.replace("Annual","વાર્ષિક").replace("Monthly","માસિક").replace("Daily","દૈનિક").replace("Hourly","કલાકદીઠ").replace("Weekly","સાપ્તાહિક").replace("Per job","કામદીઠ").replace("Negotiable","વાતચીત મુજબ") }))) }
            item("skills") { ProfileFields(tr("Skills & Qualifications","કુશળતા અને લાયકાત"),listOf(field("skills"),field("qualifications"),field("certifications"),field("languagesKnown"),field("portfolio"))) }
            val sections = listOf(Triple("employmentRecords","careerEmployment",tr("Employment History","નોકરીનો ઇતિહાસ")),Triple("educationRecords","careerEducation",tr("Education History","શિક્ષણનો ઇતિહાસ")),Triple("projectRecords","careerProjects",tr("Projects","પ્રોજેક્ટ")),Triple("itSkillRecords","careerITSkills",tr("IT Skills","આઈટી કુશળતા")),Triple("languageRecords","careerLanguages",tr("Languages","ભાષાઓ")))
            sections.forEach { (key, summary, title) ->
                val rows = person.careerRecords[key].orEmpty()
                if (rows.isNotEmpty() || !details[summary].isNullOrBlank()) item(key) {
                    ProfilePanel(title) {
                        if (rows.isEmpty()) {
                            Text(asciiDisplayDigits(details[summary].orEmpty()),color = Navy,fontSize = 14.sp)
                            Text(tr("Summary only. Full published records require an online refresh.","માત્ર સારાંશ. સંપૂર્ણ પ્રકાશિત વિગતો માટે ઓનલાઇન રિફ્રેશ કરો."),color = Muted,fontSize = 12.sp)
                        }
                        rows.forEachIndexed { index, row ->
                            if (index > 0) HorizontalDivider(color = Edge)
                            Text("${index + 1}.",fontWeight = FontWeight.Bold,color = Blue)
                            recordLabels(key).forEach { (field,en,gj) ->
                                val raw = row[field].orEmpty()
                                val value = when {
                                    raw.isBlank() -> ""
                                    field in setOf("startDate","endDate") -> careerMonthYearLabel(raw,gu)
                                    raw in setOf("Yes","No") -> reg(raw,RegistrationCatalog.yesNo)
                                    field == "qualification" -> careerQualifications.firstOrNull { careerChoiceSelected(listOf(raw),it) }?.let { tr(it.en,it.gu) } ?: when(raw) { "10th" -> tr("10th","ધોરણ 10"); "12th" -> tr("12th","ધોરણ 12"); else -> raw }
                                    field == "name" && key in setOf("languageRecords","itSkillRecords") -> (if (key == "languageRecords") careerLanguageChoices else careerComputerChoices).firstOrNull { careerChoiceSelected(listOf(raw),it) }?.let { tr(it.en,it.gu) } ?: raw
                                    field == "proficiency" -> when(raw) { "Basic" -> tr("Basic","મૂળભૂત"); "Intermediate" -> tr("Intermediate","મધ્યમ"); "Advanced" -> tr("Advanced","અદ્યતન"); "Expert" -> tr("Expert","નિષ્ણાત"); else -> raw }
                                    field == "status" -> when(raw) { "Completed" -> tr("Completed","પૂર્ણ"); "In Progress" -> tr("In Progress","ચાલુ"); else -> raw }
                                    field == "courseType" -> when(raw) { "Full-time" -> tr("Full-time","પૂર્ણ સમય"); "Part-time" -> tr("Part-time","અર્ધ સમય"); "Distance" -> tr("Distance","દૂરશિક્ષણ"); "Apprenticeship" -> tr("Apprenticeship","તાલીમ"); else -> raw }
                                    else -> v(field,raw)
                                }
                                ProfileLine(tr(en,gj),value)
                            }
                        }
                    }
                }
            }
            if (details["careerProfileAvailable"] != "true") item("basic") { Text(tr("Basic registration listing. Additional Career details appear after the member saves their Career Profile.","મૂળ નોંધણીની માહિતી. સભ્ય કારકિર્દી પ્રોફાઇલ સાચવે ત્યારે વધુ વિગતો દેખાશે."),color = Muted,fontSize = 13.sp) }
        }
    }
}

@Composable private fun ProfilePanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp),color = Color.White,border = BorderStroke(1.dp,Edge),modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title,color = Blue,fontSize = 18.sp,fontWeight = FontWeight.Bold)
            HorizontalDivider(color = Edge)
            content()
        }
    }
}
@Composable private fun ProfileFields(title: String, fields: List<Pair<String,String>>) {
    if (fields.none { it.second.isNotBlank() }) return
    ProfilePanel(title) { fields.forEach { (label,value) -> ProfileLine(label,value) } }
}
@Composable private fun ProfileLine(label: String,value: String) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label,color = Muted,fontSize = 12.sp,fontWeight = FontWeight.Medium)
        Text(asciiDisplayDigits(value),color = Navy,fontSize = 15.sp,lineHeight = 21.sp)
    }
}
private fun recordLabels(key: String): List<Triple<String,String,String>> = when(key) {
    "employmentRecords" -> listOf(Triple("employer","Employer","સંસ્થા"),Triple("role","Role","હોદ્દો"),Triple("startDate","Joining","જોડાયા"),Triple("endDate","Leaving","છોડ્યું"),Triple("currentlyWorkingHere","Currently working here","હાલ અહીં કાર્યરત"),Triple("responsibilities","Responsibilities","જવાબદારીઓ"))
    "educationRecords" -> listOf(Triple("qualification","Qualification","લાયકાત"),Triple("course","Course","અભ્યાસક્રમ"),Triple("institution","Institution","સંસ્થા"),Triple("specialization","Specialization","વિશેષતા"),Triple("startYear","Start year","શરૂઆતનું વર્ષ"),Triple("passingYear","Passing year","પાસ થવાનું વર્ષ"),Triple("grade","Grade / percentage / CGPA","ગ્રેડ / ટકા / CGPA"),Triple("courseType","Course type","અભ્યાસ પ્રકાર"))
    "projectRecords" -> listOf(Triple("name","Project name","પ્રોજેક્ટનું નામ"),Triple("client","Client / organization","ગ્રાહક / સંસ્થા"),Triple("role","Role","ભૂમિકા"),Triple("description","Description","વર્ણન"),Triple("status","Status","સ્થિતિ"),Triple("startDate","Start","શરૂઆત"),Triple("endDate","End","અંત"),Triple("skillsUsed","Skills used","વાપરેલી કુશળતા"))
    "itSkillRecords" -> listOf(Triple("name","Software / skill","સોફ્ટવેર / કુશળતા"),Triple("version","Version","વર્ઝન"),Triple("lastUsedYear","Last used year","છેલ્લે વાપરેલું વર્ષ"),Triple("years","Experience years","અનુભવનાં વર્ષ"),Triple("months","Experience months","અનુભવનાં મહિના"),Triple("proficiency","Proficiency","કુશળતા સ્તર"))
    else -> listOf(Triple("name","Language","ભાષા"),Triple("proficiency","Proficiency","કુશળતા સ્તર"),Triple("read","Read","વાંચી શકે"),Triple("write","Write","લખી શકે"),Triple("speak","Speak","બોલી શકે"))
}
