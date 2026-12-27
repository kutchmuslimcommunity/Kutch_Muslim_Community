package com.kutchmuslim.enterprise.features.registration

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kutchmuslim.enterprise.R
import com.kutchmuslim.enterprise.features.bilingual.BilingualNameInput
import com.kutchmuslim.enterprise.core.localization.kmcStringResource
import com.kutchmuslim.enterprise.core.localization.R as LR

/**
 * Visual-only registration view. It receives the live form and screen state,
 * and emits actions to the registration controller. No Firebase/Repository
 * instances are constructed here. Keep UI redesigns confined to this file.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RegistrationUi(
    form: RegForm,
    state: RegistrationScreenState,
    language: String,
    age: Int?,
    scroll: androidx.compose.foundation.ScrollState,
    keyboardOpen: Boolean,
    localizedContext: Context,
    invalid: Set<String>,
    actions: RegistrationUiActions
) {
    var step by state.step
    var busy by state.busy
    val lookupBusy by state.lookupBusy
    var errorId by state.errorId
    var externalError by state.externalError
    var validationStep by state.validationStep
    var accepted by state.accepted
    var success by state.success
    var showPhotoChoices by state.showPhotoChoices
    var editingPhoto by state.editingPhoto
    var photoError by state.photoError
    var showDobWheel by state.showDobWheel
    var centerMessage by state.centerMessage
    var messageSuccess by state.messageSuccess

    val onBack = actions.onBack
    val onRegistered = actions.onRegistered
    val onLanguageChange = actions.onLanguageChange
    val capturePhoto = actions.onCapturePhoto
    val onChoosePhoto = actions.onChoosePhoto
    val fetchRelative = actions.onFetchRelative
    val fetchDependent = actions.onFetchDependent
    val submit = actions.onSubmit

    fun options(key: String, taluka: String = ""): List<RegOption> =
        actions.options(key, taluka)

    fun displayChoice(key: String, taluka: String = ""): String =
        actions.displayChoice(key, taluka)

    fun flash(message: String, success: Boolean = false) =
        actions.onFlash(message, success)

    fun localizedName(key: String, raw: String): String =
        form.bilingualFields[key]?.takeIf { it.originalText == raw.trim() }
            ?.display(language) ?: raw

    CompositionLocalProvider(InvalidLabels provides invalid) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CanvasBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                Surface(color = Blue) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(49.dp)
                            .padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            enabled = !busy,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    R.drawable.ic_kmc_back
                                ),
                                contentDescription = "Back",
                                tint = White
                            )
                        }
                        Text(
                            kmcStringResource(
                                LR.string.kmc_reg_title
                            ),
                            color = White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        listOf(
                            "en" to "EN",
                            "gu" to "ગુ"
                        ).forEach { (code, label) ->
                            Surface(
                                onClick = {
                                    if (!busy)
                                        onLanguageChange(code)
                                },
                                enabled = !busy,
                                color = if (language == code)
                                    White else White.copy(alpha = .16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    label,
                                    color = if (language == code)
                                        Blue else White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(
                                        horizontal = 8.dp,
                                        vertical = 7.dp
                                    )
                                )
                            }
                            Spacer(Modifier.width(3.dp))
                        }
                        IconButton(
                            onClick = onBack,
                            enabled = !busy,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                painterResource(
                                    R.drawable.ic_kmc_home
                                ),
                                contentDescription = "Home",
                                tint = White
                            )
                        }
                    }
                }

                if (!keyboardOpen) {
                    Surface(
                        color = White,
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 8.dp,
                                    vertical = 6.dp
                                )
                        ) {
                            val titles = listOf(
                                LR.string.kmc_reg_identity,
                                LR.string.kmc_reg_family,
                                LR.string.kmc_reg_location,
                                LR.string.kmc_reg_career,
                                LR.string.kmc_reg_review
                            )
                            titles.forEachIndexed { index, id ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                    verticalArrangement =
                                        Arrangement.spacedBy(3.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(25.dp),
                                        color = if (index <= step)
                                            Blue else Color(0xFFE8EEF8),
                                        shape = CircleShape
                                    ) {
                                        Box(
                                            contentAlignment =
                                                Alignment.Center
                                        ) {
                                            Text(
                                                if (index < step) "✓"
                                                else "${index + 1}",
                                                color = if (index <= step)
                                                    White else Muted,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                    Text(
                                        kmcStringResource(id),
                                        color = if (index == step)
                                            Blue else Muted,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow =
                                            TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scroll)
                        .padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = White,
                        shape = RoundedCornerShape(17.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(11.dp)
                        ) {
                            when (step) {
                                0 -> {
                                    RegSection(
                                        kmcStringResource(
                                            LR.string.kmc_reg_personal
                                        ),
                                        kmcStringResource(
                                            LR.string.kmc_reg_personal_hint
                                        )
                                    ) {
                                        Column(
                                            modifier =
                                                Modifier.fillMaxWidth(),
                                            horizontalAlignment =
                                                Alignment.CenterHorizontally
                                        ) {
                                            val photo = remember(
                                                form.photoJpeg
                                            ) {
                                                form.photoJpeg?.let(
                                                    ::decodeAvatar
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(94.dp)
                                                    .clickable {
                                                        showPhotoChoices = true
                                                    },
                                                contentAlignment =
                                                    Alignment.BottomEnd
                                            ) {
                                                Surface(
                                                    modifier =
                                                        Modifier.fillMaxSize(),
                                                    color =
                                                        Color(0xFFEDF2FF),
                                                    shape = CircleShape,
                                                    border = BorderStroke(
                                                        2.dp, Blue
                                                    )
                                                ) {
                                                    if (photo != null) {
                                                        Image(
                                                            bitmap =
                                                                photo.asImageBitmap(),
                                                            contentDescription =
                                                                null,
                                                            contentScale =
                                                                ContentScale.Crop
                                                        )
                                                    } else {
                                                        Box(
                                                            contentAlignment =
                                                                Alignment.Center
                                                        ) {
                                                            Text(
                                                                "👤",
                                                                fontSize = 40.sp
                                                            )
                                                        }
                                                    }
                                                }
                                                Surface(
                                                    modifier =
                                                        Modifier.size(29.dp),
                                                    color = Blue,
                                                    shape = CircleShape
                                                ) {
                                                    Box(
                                                        contentAlignment =
                                                            Alignment.Center
                                                    ) {
                                                        Text("📷")
                                                    }
                                                }
                                            }
                                            TextButton(
                                                onClick = {
                                                    showPhotoChoices = true
                                                }
                                            ) {
                                                Text(
                                                    if (language == "gu")
                                                        "ફોટો ઉમેરો / બદલો"
                                                    else "Add / change photo",
                                                    color = Blue
                                                )
                                            }
                                        }

                                        if (photoError) {
                                            Text(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_invalid_photo
                                                ),
                                                color = ErrorRed
                                            )
                                        }

                                        RegInput(
                                            kmcStringResource(
                                                LR.string.kmc_reg_member_id
                                            ),
                                            form.memberId,
                                            { form.memberId = it },
                                            keyboard =
                                                KeyboardType.Number,
                                            digits = 8
                                        )
                                        Text(
                                            kmcStringResource(
                                                LR.string.kmc_reg_member_help
                                            ),
                                            color = Muted,
                                            fontSize = 12.sp
                                        )
                                        BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_first_name),
                                            value = form.name,
                                            draft = form.bilingualFields["name"],
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("name", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("name", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_first_name) in InvalidLabels.current
                                        )
                                        BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_surname),
                                            value = form.surname,
                                            draft = form.bilingualFields["surname"],
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("surname", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("surname", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_surname) in InvalidLabels.current
                                        )
                                        RegDobInput(
                                            value = form.dob,
                                            language = language,
                                            onChange = { form.dob = it },
                                            onPicker = {
                                                showDobWheel = true
                                            }
                                        )
                                        if (age != null) {
                                            Surface(
                                                color =
                                                    Color(0xFFECF3FF),
                                                shape =
                                                    RoundedCornerShape(
                                                        12.dp
                                                    )
                                            ) {
                                                Text(
                                                    if (language == "gu")
                                                        "હાલની ઉંમર: $age વર્ષ"
                                                    else "Age today: $age years",
                                                    color = Blue,
                                                    fontWeight =
                                                        FontWeight.Bold,
                                                    modifier = Modifier
                                                        .padding(10.dp)
                                                )
                                            }
                                        }
                                        RegInput(
                                            kmcStringResource(
                                                LR.string.kmc_reg_mobile
                                            ),
                                            form.mobile,
                                            { form.mobile = it },
                                            keyboard =
                                                KeyboardType.Phone,
                                            digits = 10
                                        )
                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_gender
                                            ),
                                            RegistrationCatalog.gender,
                                            form.selected("gender"),
                                            language,
                                            { form.choose("gender", it) }
                                        )
                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_blood
                                            ),
                                            RegistrationCatalog.blood,
                                            form.selected("bloodGroup"),
                                            language,
                                            {
                                                form.choose(
                                                    "bloodGroup", it
                                                )
                                            }
                                        )

                                        if ((age ?: 0) >= 18 &&
                                            form.selected("gender") == "Male" &&
                                            form.selected("bloodGroup")
                                                .isNotBlank() &&
                                            form.selected("bloodGroup") !=
                                            "Don't Know"
                                        ) {
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_donor
                                                ),
                                                RegistrationCatalog.yesNo,
                                                form.selected(
                                                    "contactForBloodDonation"
                                                ),
                                                language,
                                                {
                                                    form.choose(
                                                        "contactForBloodDonation",
                                                        it
                                                    )
                                                }
                                            )
                                            Text(if (language == "gu") "હા કરતાં પાત્ર લૉગિન સભ્યોને રક્તદાતા યાદીમાં તમારી મૂળભૂત વિગતો, મોબાઇલ નંબર અને આપેલો ફોટો દેખાશે. ના કરતાં યાદી છુપાશે." else "Yes shares your basic details, mobile number and supplied photo with eligible signed-in members in Blood Donors. No hides the listing.", color = Color(0xFF25364B), fontSize = 12.sp)
                                        }

                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_disability
                                            ),
                                            RegistrationCatalog.yesNo,
                                            form.selected("hasDisability"),
                                            language,
                                            {
                                                form.choose(
                                                    "hasDisability", it
                                                )
                                            }
                                        )
                                        if (form.selected(
                                                "hasDisability"
                                            ) == "Yes"
                                        ) {
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_disability_type
                                                ),
                                                options("disabilityType"),
                                                form.selected(
                                                    "disabilityType"
                                                ),
                                                language,
                                                {
                                                    form.choose(
                                                        "disabilityType", it
                                                    )
                                                }
                                            )
                                            RegOther(
                                                form,
                                                "disabilityType",
                                                language,
                                                options("disabilityType")
                                            )
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_disability_pct
                                                ),
                                                RegistrationCatalog
                                                    .disabilityPercent,
                                                form.selected(
                                                    "disabilityPercentage"
                                                ),
                                                language,
                                                {
                                                    form.choose(
                                                        "disabilityPercentage",
                                                        it
                                                    )
                                                }
                                            )
                                        }

                                        if ((age ?: 0) >= 18) {
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_marital
                                                ),
                                                if (
                                                    form.selected("gender") ==
                                                    "Male"
                                                ) RegistrationCatalog.maleStatus
                                                else RegistrationCatalog
                                                    .femaleStatus,
                                                form.selected("maritalStatus"),
                                                language,
                                                {
                                                    form.choose(
                                                        "maritalStatus", it
                                                    )
                                                }
                                            )
                                            if (form.selected(
                                                    "maritalStatus"
                                                ).isNotBlank() &&
                                                (form.selected("gender") ==
                                                        "Male" ||
                                                        form.selected(
                                                            "maritalStatus"
                                                        ) != "Married")
                                            ) {
                                                RegSelect(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_marriage
                                                    ),
                                                    RegistrationCatalog.yesNo,
                                                    form.selected(
                                                        "interestedInMarriage"
                                                    ),
                                                    language,
                                                    {
                                                        form.choose(
                                                            "interestedInMarriage",
                                                            it
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    RegSection(
                                        kmcStringResource(
                                            LR.string.kmc_reg_family
                                        ),
                                        kmcStringResource(
                                            LR.string.kmc_reg_family_hint
                                        )
                                    ) {
                                        RegLookup(
                                            kmcStringResource(
                                                LR.string.kmc_reg_father_id
                                            ),
                                            form.fatherId,
                                            { form.fatherId = it },
                                            {
                                                fetchRelative(
                                                    form.fatherId, "father"
                                                )
                                            },
                                            lookupBusy
                                        )
                                        BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_father_name),
                                            value = form.fatherName,
                                            draft = form.bilingualFields["fatherName"],
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("fatherName", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("fatherName", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_father_name) in InvalidLabels.current
                                        )
                                        BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_father_surname),
                                            value = form.effectiveFatherSurname(),
                                            draft = form.familySurnameDraft(),
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("fatherSurname", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("fatherSurname", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_father_surname) in InvalidLabels.current,
                                            readOnlyOriginal = !form.needsFatherSurnameInput(),
                                            readOnlyCounterpart = !form.needsFatherSurnameInput()
                                        )
                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_father_alive
                                            ),
                                            RegistrationCatalog.yesNo,
                                            form.selected("fatherAlive"),
                                            language,
                                            {
                                                form.choose(
                                                    "fatherAlive", it
                                                )
                                            }
                                        )
                                        RegLookup(
                                            kmcStringResource(
                                                LR.string.kmc_reg_mother_id
                                            ),
                                            form.motherId,
                                            { form.motherId = it },
                                            {
                                                fetchRelative(
                                                    form.motherId, "mother"
                                                )
                                            },
                                            lookupBusy
                                        )
                                        BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_mother_name),
                                            value = form.motherName,
                                            draft = form.bilingualFields["motherName"],
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("motherName", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("motherName", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_mother_name) in InvalidLabels.current
                                        )
                                        BilingualNameInput(
                                            label = if (language == "gu") "માતાની અટક" else "Mother surname",
                                            value = form.effectiveFatherSurname(),
                                            draft = form.familySurnameDraft(),
                                            language = language,
                                            onOriginalChanged = {},
                                            onCounterpartChanged = {},
                                            readOnlyOriginal = true,
                                            readOnlyCounterpart = true
                                        )
                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_mother_alive
                                            ),
                                            RegistrationCatalog.yesNo,
                                            form.selected("motherAlive"),
                                            language,
                                            {
                                                form.choose(
                                                    "motherAlive", it
                                                )
                                            }
                                        )

                                        if (form.selected("gender") == "Male" &&
                                            form.selected("maritalStatus") == "Married"
                                        ) {
                                            RegLookup(
                                                if (language == "gu") "પત્નીનો સભ્ય ID" else "Wife Member ID",
                                                form.wifeId,
                                                { form.wifeId = it },
                                                { fetchRelative(form.wifeId, "wife") },
                                                lookupBusy
                                            )
                                            BilingualNameInput(
                                                label = if (language == "gu") "પત્નીનું નામ" else "Wife name",
                                                value = form.wifeName,
                                                draft = form.bilingualFields["wifeName"],
                                                language = language,
                                                onOriginalChanged = { actions.onBilingualTextChanged("wifeName", it) },
                                                onCounterpartChanged = { actions.onBilingualCounterpartChanged("wifeName", it) }
                                            )
                                            BilingualNameInput(
                                                label = if (language == "gu") "પત્નીની અટક" else "Wife surname",
                                                value = form.surname,
                                                draft = form.bilingualFields["surname"],
                                                language = language,
                                                onOriginalChanged = {},
                                                onCounterpartChanged = {},
                                                readOnlyOriginal = true,
                                                readOnlyCounterpart = true
                                            )
                                        }

                                        if (form.selected("gender") ==
                                            "Female" &&
                                            form.selected("maritalStatus") in
                                            setOf("Married", "Widowed")
                                        ) {
                                            RegLookup(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_husband_id
                                                ),
                                                form.husbandId,
                                                { form.husbandId = it },
                                                {
                                                    fetchRelative(
                                                        form.husbandId,
                                                        "husband"
                                                    )
                                                },
                                                lookupBusy
                                            )
                                            BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_husband_name),
                                            value = form.husbandName,
                                            draft = form.bilingualFields["husbandName"],
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("husbandName", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("husbandName", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_husband_name) in InvalidLabels.current
                                        )
                                            BilingualNameInput(
                                                label = kmcStringResource(LR.string.kmc_reg_husband_surname),
                                                value = form.husbandSurname,
                                                draft = form.bilingualFields["husbandSurname"],
                                                language = language,
                                                onOriginalChanged = { actions.onBilingualTextChanged("husbandSurname", it) },
                                                onCounterpartChanged = { actions.onBilingualCounterpartChanged("husbandSurname", it) },
                                                invalid = kmcStringResource(LR.string.kmc_reg_husband_surname) in InvalidLabels.current
                                            )
                                            if (form.surname.isNotBlank()) {
                                                TextButton(
                                                    onClick = {
                                                        actions.onBilingualTextChanged("husbandSurname", form.surname)
                                                        val exact = form.bilingualFields["surname"]
                                                            ?.takeIf { it.originalText == form.surname.trim() }
                                                        if (exact != null) {
                                                            actions.onBilingualCounterpartChanged(
                                                                "husbandSurname", exact.counterpart
                                                            )
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        if (language == "gu")
                                                            "તમારી અટક વાપરો: ${form.surname}"
                                                        else "Use your surname: ${form.surname}",
                                                        color = Ink
                                                    )
                                                }
                                            }
                                        }

                                        if (form.selected("gender") ==
                                            "Female" &&
                                            form.selected(
                                                "interestedInMarriage"
                                            ) == "Yes"
                                        ) {
                                            if (form.selected(
                                                    "fatherAlive"
                                                ) == "Yes"
                                            ) {
                                                RegInput(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_father_mobile
                                                    ),
                                                    form.fatherMobile,
                                                    {
                                                        form.fatherMobile = it
                                                    },
                                                    keyboard =
                                                        KeyboardType.Phone,
                                                    digits = 10
                                                )
                                            } else if (form.selected(
                                                    "fatherAlive"
                                                ) == "No"
                                            ) {
                                                BilingualNameInput(
                                            label = kmcStringResource(LR.string.kmc_reg_brother_name),
                                            value = form.brotherName,
                                            draft = form.bilingualFields["brotherName"],
                                            language = language,
                                            onOriginalChanged = { actions.onBilingualTextChanged("brotherName", it) },
                                            onCounterpartChanged = { actions.onBilingualCounterpartChanged("brotherName", it) },
                                            invalid = kmcStringResource(LR.string.kmc_reg_brother_name) in InvalidLabels.current
                                        )
                                                RegInput(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_brother_mobile
                                                    ),
                                                    form.brotherMobile,
                                                    {
                                                        form.brotherMobile = it
                                                    },
                                                    keyboard =
                                                        KeyboardType.Phone,
                                                    digits = 10
                                                )
                                            }
                                        }
                                    }
                                }

                                2 -> {
                                    RegSection(
                                        kmcStringResource(
                                            LR.string.kmc_reg_community
                                        ),
                                        kmcStringResource(
                                            LR.string.kmc_reg_community_hint
                                        )
                                    ) {
                                        Surface(
                                            color = Color(0xFFEEF1FD),
                                            shape =
                                                RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_district
                                                ),
                                                color = Blue,
                                                modifier =
                                                    Modifier.padding(12.dp)
                                            )
                                        }
                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_taluka
                                            ),
                                            RegistrationCatalog.taluka,
                                            form.selected("taluka"),
                                            language,
                                            {
                                                form.choose("taluka", it)
                                            }
                                        )
                                        if (form.selected("taluka")
                                                .isNotBlank()
                                        ) {
                                            val villages = options(
                                                "cityVillage",
                                                form.selected("taluka")
                                            )
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_village
                                                ),
                                                villages,
                                                form.selected(
                                                    "cityVillage"
                                                ),
                                                language,
                                                {
                                                    form.choose(
                                                        "cityVillage", it
                                                    )
                                                }
                                            )
                                            RegOther(
                                                form, "cityVillage",
                                                language, villages
                                            )
                                        }
                                        RegSelect(
                                            kmcStringResource(
                                                LR.string.kmc_reg_samaj
                                            ),
                                            options("samaj"),
                                            form.selected("samaj"),
                                            language,
                                            {
                                                form.choose("samaj", it)
                                            }
                                        )
                                        RegOther(
                                            form, "samaj", language,
                                            options("samaj")
                                        )
                                    }
                                }

                                3 -> {
                                    RegSection(
                                        kmcStringResource(
                                            LR.string.kmc_reg_education_work
                                        ),
                                        kmcStringResource(
                                            LR.string.kmc_reg_work_hint
                                        )
                                    ) {
                                        if ((age ?: -1) >= 3) {
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_education
                                                ),
                                                options("education"),
                                                form.selected("education"),
                                                language,
                                                {
                                                    form.choose(
                                                        "education", it
                                                    )
                                                }
                                            )
                                            RegOther(
                                                form, "education",
                                                language, options("education")
                                            )
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_islamic
                                                ),
                                                options(
                                                    "islamicQualification"
                                                ),
                                                form.selected(
                                                    "islamicQualification"
                                                ),
                                                language,
                                                {
                                                    form.choose(
                                                        "islamicQualification",
                                                        it
                                                    )
                                                }
                                            )
                                            RegOther(
                                                form,
                                                "islamicQualification",
                                                language,
                                                options(
                                                    "islamicQualification"
                                                )
                                            )
                                        } else {
                                            Surface(
                                                color = Color(0xFFEAF0FF),
                                                shape =
                                                    RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    if (language == "gu")
                                                        "3 વર્ષથી નાનાં બાળકો માટે શિક્ષણની વિગતો જરૂરી નથી."
                                                    else
                                                        "Education details are not required for children under age 3.",
                                                    color = Ink,
                                                    fontSize = 13.sp,
                                                    modifier =
                                                        Modifier.padding(13.dp)
                                                )
                                            }
                                        }

                                        if ((age ?: -1) >= 18) {
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_occupation
                                                ),
                                                options("occupation"),
                                                form.selected("occupation"),
                                                language,
                                                {
                                                    form.choose(
                                                        "occupation", it
                                                    )
                                                }
                                            )
                                            RegOther(
                                                form, "occupation",
                                                language,
                                                options("occupation")
                                            )
                                            if (
                                                form.selected("occupation") ==
                                                "Unemployed"
                                            ) {
                                                RegSelect(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_job
                                                    ),
                                                    RegistrationCatalog.yesNo,
                                                    form.selected("job"),
                                                    language,
                                                    {
                                                        form.choose(
                                                            "job", it
                                                        )
                                                    }
                                                )
                                            }
                                            RegSelect(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_income
                                                ),
                                                options("monthlyIncome"),
                                                form.selected(
                                                    "monthlyIncome"
                                                ),
                                                language,
                                                {
                                                    form.choose(
                                                        "monthlyIncome", it
                                                    )
                                                }
                                            )
                                        } else {
                                            Surface(
                                                color = Color(0xFFF0F4FC),
                                                shape =
                                                    RoundedCornerShape(12.dp)
                                            ) {
                                                Text(
                                                    if (language == "gu")
                                                        "18 વર્ષથી નાના સભ્યો માટે વ્યવસાય અને માસિક આવકના પ્રશ્નો પૂછવામાં આવતા નથી."
                                                    else
                                                        "Occupation and monthly income are not requested for minors.",
                                                    color = Ink,
                                                    fontSize = 13.sp,
                                                    modifier =
                                                        Modifier.padding(13.dp)
                                                )
                                            }
                                        }

                                        if (
                                            eligibleForDependents(
                                                form, age
                                            )
                                        ) {
                                            Text(
                                                if (language == "gu")
                                                    "તમારી કમાણી પર નિર્ભર પરિવારના સભ્યો"
                                                else
                                                    "Family members who depend on your income",
                                                color = Ink,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val countOptions = listOf(
                                                "0", "1", "2", "3",
                                                "4", "5", "6", "7+"
                                            ).map {
                                                RegOption(it, it, it)
                                            }
                                            RegSelect(
                                                if (language == "gu")
                                                    "તમારા પર નિર્ભર કેટલા સભ્યો છે?"
                                                else kmcStringResource(
                                                    LR.string.kmc_reg_dependent_count
                                                ),
                                                countOptions,
                                                form.selected(
                                                    "dependentCount"
                                                ),
                                                language,
                                                { count ->
                                                    form.choose(
                                                        "dependentCount",
                                                        count
                                                    )
                                                    val number =
                                                        if (count == "7+")
                                                            form.countExtra
                                                                .toIntOrNull()
                                                                ?.coerceIn(
                                                                    7, 20
                                                                ) ?: 7
                                                        else count
                                                            .toIntOrNull()
                                                            ?: 0
                                                    form.resizeDependents(
                                                        number
                                                    )
                                                }
                                            )
                                            if (form.selected(
                                                    "dependentCount"
                                                ) == "7+"
                                            ) {
                                                RegInput(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_dependent_count
                                                    ),
                                                    form.countExtra,
                                                    { raw ->
                                                        form.countExtra = raw
                                                        form.resizeDependents(
                                                            raw.toIntOrNull()
                                                                ?.coerceIn(
                                                                    7, 20
                                                                ) ?: 7
                                                        )
                                                    },
                                                    keyboard =
                                                        KeyboardType.Number,
                                                    digits = 2
                                                )
                                            }

                                            form.dependentIds.forEachIndexed {
                                                    index, dependentId ->
                                                Surface(
                                                    color =
                                                        Color(0xFFF7F9FF),
                                                    shape =
                                                        RoundedCornerShape(
                                                            14.dp
                                                        ),
                                                    border = BorderStroke(
                                                        1.dp, Border
                                                    )
                                                ) {
                                                    Column(
                                                        modifier =
                                                            Modifier.padding(
                                                                12.dp
                                                            ),
                                                        verticalArrangement =
                                                            Arrangement.spacedBy(
                                                                8.dp
                                                            )
                                                    ) {
                                                        RegSelect(
                                                            if (language == "gu") "તમારી સાથે સંબંધ" else "Relationship to you",
                                                            RegistrationCatalog.dependentRelations.filter { option ->
                                                                relationAllowedForRegistrant(form.selected("gender"), option.id) &&
                                                                    !form.isLocallyDeceasedDependent("", option.id)
                                                            },
                                                            form.dependentRelations.getOrElse(index) { "" },
                                                            language,
                                                            { actions.onDependentRelationChanged(index, it) }
                                                        )
                                                        RegLookup(
                                                            kmcStringResource(
                                                                LR.string.kmc_reg_dependent_id,
                                                                index + 1
                                                            ),
                                                            dependentId,
                                                            { next -> actions.onDependentIdChanged(index, next) },
                                                            {
                                                                fetchDependent(
                                                                    index,
                                                                    dependentId
                                                                )
                                                            },
                                                            lookupBusy
                                                        )

                                                        val relativePreview = form.localRelativeByRelation(
                                                            form.dependentRelations.getOrElse(index) { "" }
                                                        )?.takeIf { it.memberId.isBlank() ||
                                                            !it.memberId.matches(Regex("^[0-9]{8}$")) }
                                                        if (relativePreview != null) {
                                                            Text(
                                                                if (language == "gu")
                                                                    "પરિવારની વિગતોમાંથી: ${relativePreview.bilingual.display(language)} — 8 અંકનો સભ્ય ID જરૂરી છે"
                                                                else "From Family Details: ${relativePreview.bilingual.display(language)} — 8-digit Member ID required",
                                                                color = Ink,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        }

                                                        if (form.isLocallyDeceasedDependent(
                                                                dependentId,
                                                                form.dependentRelations.getOrElse(index) { "" }
                                                            )) {
                                                            Text(
                                                                kmcStringResource(LR.string.kmc_reg_deceased_dependent),
                                                                color = ErrorRed,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        }

                                                        if (form.localRelationConflict(
                                                                dependentId,
                                                                form.dependentRelations.getOrElse(index) { "" }
                                                            )) {
                                                            Text(
                                                                if (language == "gu")
                                                                    "સભ્ય ID અને પસંદ કરેલો સંબંધ મેળ ખાતા નથી"
                                                                else "Member ID does not match the selected relationship",
                                                                color = ErrorRed, fontSize = 12.sp
                                                            )
                                                        }
                                                        val status = if (form.isLocallyDeceasedDependent(
                                                            dependentId,
                                                            form.dependentRelations.getOrElse(index) { "" }
                                                        )) null else form.dependentStatus[dependentId]
                                                        if (status == "registered") {
                                                            Text(
                                                                if (language == "gu") "✓ નોંધાયેલ સભ્ય — ID: $dependentId"
                                                                else "✓ Registered — ID: $dependentId",
                                                                color = Green, fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                        if (status == "reference") {
                                                            Text(
                                                                if (language == "gu")
                                                                    "બીજા પરિવારની નોંધ — ઓળખ ચકાસાયેલી નથી"
                                                                else "Other family record — identity not verified",
                                                                color = Ink, fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        }
                                                        BilingualNameInput(
                                                            label = if (language == "gu") "આશ્રિતનું નામ" else "Dependent name",
                                                            value = form.dependentGivenNames.getOrNull(index).orEmpty(),
                                                            draft = form.bilingualFields["dependent:$index"],
                                                            language = language,
                                                            onOriginalChanged = {
                                                                actions.onBilingualTextChanged("dependent:$index", it)
                                                            },
                                                            onCounterpartChanged = {
                                                                actions.onBilingualCounterpartChanged("dependent:$index", it)
                                                            },
                                                            readOnlyOriginal = status == "registered"
                                                        )
                                                        BilingualNameInput(
                                                            label = if (language == "gu") "આશ્રિતની અટક" else "Dependent surname",
                                                            value = form.dependentSurname(index),
                                                            draft = form.bilingualFields["dependentSurname:$index"],
                                                            language = language,
                                                            onOriginalChanged = {
                                                                actions.onBilingualTextChanged("dependentSurname:$index", it)
                                                            },
                                                            onCounterpartChanged = {
                                                                actions.onBilingualCounterpartChanged("dependentSurname:$index", it)
                                                            },
                                                            readOnlyOriginal = status == "registered" || form.isChildDependent(index),
                                                            readOnlyCounterpart = form.isChildDependent(index)
                                                        )
                                                        if (status == "local") {
                                                            Text(
                                                                if (language == "gu")
                                                                    "આ જ ફોર્મની પરિવારની વિગતોમાંથી મેળવ્યું (સર્વર પર ચકાસાયેલ નથી)"
                                                                else "From Family Details on this form (not verified on server)",
                                                                color = Green, fontSize = 12.sp
                                                            )
                                                        } else if (status == "unverified" || status == "unregistered") {
                                                            Text(
                                                                if (language == "gu") "સભ્ય ID ચકાસાયેલ નથી"
                                                                else "Member ID not verified",
                                                                color = Muted, fontSize = 12.sp
                                                            )
                                                        }

                                                    }
                                                }
                                            }
                                            Text(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_dependent_hint
                                                ),
                                                color = Muted,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    RegSection(
                                        kmcStringResource(
                                            LR.string.kmc_reg_review
                                        ),
                                        kmcStringResource(
                                            LR.string.kmc_reg_review_hint
                                        )
                                    ) {
                                        val photo = remember(
                                            form.photoJpeg
                                        ) {
                                            form.photoJpeg?.let(
                                                ::decodeAvatar
                                            )
                                        }
                                        Surface(
                                            color = Color(0xFFEEF5FF),
                                            shape =
                                                RoundedCornerShape(14.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                verticalAlignment =
                                                    Alignment.CenterVertically,
                                                horizontalArrangement =
                                                    Arrangement.spacedBy(12.dp)
                                            ) {
                                                Surface(
                                                    modifier =
                                                        Modifier.size(58.dp),
                                                    shape = CircleShape,
                                                    color =
                                                        Color(0xFFDDE9FF)
                                                ) {
                                                    if (photo != null) {
                                                        Image(
                                                            bitmap =
                                                                photo.asImageBitmap(),
                                                            contentDescription =
                                                                null,
                                                            contentScale =
                                                                ContentScale.Crop
                                                        )
                                                    } else {
                                                        Box(
                                                            contentAlignment =
                                                                Alignment.Center
                                                        ) {
                                                            Text("👤")
                                                        }
                                                    }
                                                }
                                                Column {
                                                    Text(
                                                        "${localizedName("name", form.name)} ${localizedName("surname", form.surname)}".trim(),
                                                        color = Ink,
                                                        fontWeight =
                                                            FontWeight.Bold
                                                    )
                                                    Text(
                                                        if (age != null)
                                                            "${if (language == "gu") "ઉંમર" else "Age"}: $age"
                                                        else "—",
                                                        color = Blue
                                                    )
                                                }
                                            }
                                        }

                                        ReviewHeading(
                                            language,
                                            "Personal details",
                                            "વ્યક્તિગત વિગતો"
                                        )
                                        listOf(
                                            kmcStringResource(
                                                LR.string.kmc_reg_member_id
                                            ) to form.memberId,
                                            kmcStringResource(
                                                LR.string.kmc_reg_first_name
                                            ) to localizedName("name", form.name),
                                            kmcStringResource(
                                                LR.string.kmc_reg_surname
                                            ) to localizedName("surname", form.surname),
                                            kmcStringResource(
                                                LR.string.kmc_reg_dob
                                            ) to form.dob,
                                            (if (language == "gu")
                                                "આજની તારીખે ઉંમર"
                                            else "Age as of today") to
                                                    (age?.toString() ?: "—"),
                                            kmcStringResource(
                                                LR.string.kmc_reg_mobile
                                            ) to form.mobile,
                                            kmcStringResource(
                                                LR.string.kmc_reg_gender
                                            ) to displayChoice("gender"),
                                            kmcStringResource(
                                                LR.string.kmc_reg_blood
                                            ) to displayChoice("bloodGroup"),
                                            kmcStringResource(
                                                LR.string.kmc_reg_disability
                                            ) to displayChoice(
                                                "hasDisability"
                                            )
                                        ).forEach { (label, value) ->
                                            ReviewItem(label, value)
                                        }

                                        if ((age ?: 0) >= 18 &&
                                            form.selected("gender") == "Male" &&
                                            form.selected("bloodGroup") !=
                                            "Don't Know"
                                        ) {
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_donor
                                                ),
                                                displayChoice(
                                                    "contactForBloodDonation"
                                                )
                                            )
                                        }

                                        if (form.selected(
                                                "hasDisability"
                                            ) == "Yes"
                                        ) {
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_disability_type
                                                ),
                                                displayChoice(
                                                    "disabilityType"
                                                )
                                            )
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_disability_pct
                                                ),
                                                displayChoice(
                                                    "disabilityPercentage"
                                                )
                                            )
                                        }

                                        if ((age ?: 0) >= 18) {
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_marital
                                                ),
                                                displayChoice(
                                                    "maritalStatus"
                                                )
                                            )
                                            if (form.selected(
                                                    "interestedInMarriage"
                                                ).isNotBlank()
                                            ) {
                                                ReviewItem(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_marriage
                                                    ),
                                                    displayChoice(
                                                        "interestedInMarriage"
                                                    )
                                                )
                                            }
                                        }

                                        ReviewHeading(
                                            language,
                                            "Family details",
                                            "પરિવારની વિગતો"
                                        )
                                        listOf(
                                            kmcStringResource(
                                                LR.string.kmc_reg_father_id
                                            ) to form.fatherId,
                                            kmcStringResource(
                                                LR.string.kmc_reg_father_name
                                            ) to localizedName("fatherName", form.fatherName),
                                            kmcStringResource(
                                                LR.string.kmc_reg_father_alive
                                            ) to displayChoice("fatherAlive"),
                                            kmcStringResource(
                                                LR.string.kmc_reg_mother_id
                                            ) to form.motherId,
                                            kmcStringResource(
                                                LR.string.kmc_reg_mother_name
                                            ) to (form.familyBilingualName("Mother")?.display(language) ?: form.motherName),
                                            kmcStringResource(
                                                LR.string.kmc_reg_mother_alive
                                            ) to displayChoice("motherAlive")
                                        ).forEach { (label, value) ->
                                            ReviewItem(label, value)
                                        }
                                        ReviewItem(
                                            kmcStringResource(LR.string.kmc_reg_father_surname),
                                            form.familySurnameDraft()?.display(language)
                                                ?: form.effectiveFatherSurname()
                                        )
                                        ReviewItem(
                                            if (language == "gu") "માતાની અટક" else "Mother surname",
                                            form.familySurnameDraft()?.display(language)
                                                ?: form.effectiveFatherSurname()
                                        )

                                        if (form.selected("gender") == "Male" &&
                                            form.selected("maritalStatus") == "Married") {
                                            listOf(
                                                (if (language == "gu") "પત્નીનો સભ્ય ID" else "Wife Member ID") to form.wifeId,
                                                (if (language == "gu") "પત્નીનું નામ" else "Wife name") to localizedName("wifeName", form.wifeName),
                                                (if (language == "gu") "પત્નીની અટક" else "Wife surname") to localizedName("surname", form.surname)
                                            ).forEach { (label, value) -> ReviewItem(label, value) }
                                        }

                                        if (form.selected("gender") ==
                                            "Female" &&
                                            form.selected("maritalStatus") in
                                            setOf("Married", "Widowed")
                                        ) {
                                            listOf(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_husband_id
                                                ) to form.husbandId,
                                                kmcStringResource(
                                                    LR.string.kmc_reg_husband_name
                                                ) to localizedName("husbandName", form.husbandName),
                                                kmcStringResource(LR.string.kmc_reg_husband_surname) to
                                                    localizedName("husbandSurname", form.husbandSurname)
                                            ).forEach { (label, value) ->
                                                ReviewItem(label, value)
                                            }
                                        }

                                        if (form.selected("gender") ==
                                            "Female" &&
                                            form.selected(
                                                "interestedInMarriage"
                                            ) == "Yes"
                                        ) {
                                            if (form.selected(
                                                    "fatherAlive"
                                                ) == "Yes"
                                            ) {
                                                ReviewItem(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_father_mobile
                                                    ),
                                                    form.fatherMobile
                                                )
                                            } else if (form.selected(
                                                    "fatherAlive"
                                                ) == "No"
                                            ) {
                                                ReviewItem(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_brother_name
                                                    ),
                                                    localizedName("brotherName", form.brotherName)
                                                )
                                                ReviewItem(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_brother_mobile
                                                    ),
                                                    form.brotherMobile
                                                )
                                            }
                                        }

                                        ReviewHeading(
                                            language,
                                            "Community and location",
                                            "સમાજ અને સ્થળ"
                                        )
                                        listOf(
                                            kmcStringResource(
                                                LR.string.kmc_reg_district
                                            ) to if (language == "gu")
                                                "કચ્છ" else "Kutch",
                                            kmcStringResource(
                                                LR.string.kmc_reg_taluka
                                            ) to displayChoice("taluka"),
                                            kmcStringResource(
                                                LR.string.kmc_reg_village
                                            ) to displayChoice(
                                                "cityVillage",
                                                form.selected("taluka")
                                            ),
                                            kmcStringResource(
                                                LR.string.kmc_reg_samaj
                                            ) to displayChoice("samaj")
                                        ).forEach { (label, value) ->
                                            ReviewItem(label, value)
                                        }

                                        ReviewHeading(
                                            language,
                                            "Education and occupation",
                                            "શિક્ષણ અને વ્યવસાય"
                                        )

                                        if ((age ?: -1) >= 3) {
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_education
                                                ),
                                                displayChoice("education")
                                            )
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_islamic
                                                ),
                                                displayChoice(
                                                    "islamicQualification"
                                                )
                                            )
                                        }

                                        ReviewItem(
                                            kmcStringResource(
                                                LR.string.kmc_reg_occupation
                                            ),
                                            when {
                                                (age ?: -1) < 3 ->
                                                    if (language == "gu")
                                                        "નાનું બાળક"
                                                    else "Infant"
                                                (age ?: -1) < 18 ->
                                                    if (language == "gu")
                                                        "વિદ્યાર્થી"
                                                    else "Student"
                                                else ->
                                                    displayChoice(
                                                        "occupation"
                                                    )
                                            }
                                        )

                                        if ((age ?: -1) >= 18) {
                                            if (form.selected(
                                                    "occupation"
                                                ) == "Unemployed"
                                            ) {
                                                ReviewItem(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_job
                                                    ),
                                                    displayChoice("job")
                                                )
                                            }
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_income
                                                ),
                                                displayChoice(
                                                    "monthlyIncome"
                                                )
                                            )
                                        }

                                        if (eligibleForDependents(
                                                form, age
                                            )
                                        ) {
                                            ReviewHeading(
                                                language,
                                                "Family dependents",
                                                "તમારી કમાણી પર નિર્ભર પરિવારના સભ્યો"
                                            )
                                            ReviewItem(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_dependent_count
                                                ),
                                                form.dependentIds.size
                                                    .toString()
                                            )
                                            form.dependentIds.forEachIndexed {
                                                    index, id ->
                                                val name = form.dependentFullName(index)
                                                val registered =
                                                    form.dependentStatus[id] ==
                                                            "registered"

                                                val detail = buildString {
                                                    append("ID: $id")
                                                    append(" | ")
                                                    val relation = form.dependentRelations.getOrElse(index) { "" }
                                                    val relationLabel = RegistrationCatalog.dependentRelations
                                                        .firstOrNull { it.id == relation }?.label(language).orEmpty()
                                                    append(relationLabel)
                                                    append(" | ")
                                                    append(
                                                        form.dependentFullBilingual(index)?.display(language)
                                                            ?.ifBlank { "—" } ?: name.ifBlank { "—" }
                                                    )
                                                    append(" (")
                                                    append(
                                                        if (registered) {
                                                            if (
                                                                language == "gu"
                                                            ) "નોંધાયેલ"
                                                            else "Registered"
                                                        } else {
                                                            if (
                                                                language == "gu"
                                                            ) "ચકાસાયેલ નથી"
                                                            else "Not verified"
                                                        }
                                                    )
                                                    append(")")
                                                }
                                                ReviewItem(
                                                    kmcStringResource(
                                                        LR.string.kmc_reg_dependent_id,
                                                        index + 1
                                                    ),
                                                    detail
                                                )
                                            }
                                        }

                                        Surface(
                                            color = Color(0xFFEEF1FD),
                                            shape =
                                                RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_privacy
                                                ),
                                                color = Blue,
                                                fontSize = 12.sp,
                                                modifier =
                                                    Modifier.padding(12.dp)
                                            )
                                        }

                                        Spacer(Modifier.height(12.dp))
                                        Surface(
                                            color = Color(0xFFEEF1FD),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                if (language == "gu")
                                                    "આ નોંધણી સામાજિક માહિતી માટે છે. શરૂઆતનો પાસવર્ડ નોંધાયેલો મોબાઇલ નંબર રહેશે. પ્રથમ લૉગિન પર માત્ર એકવાર OTP દ્વારા મોબાઇલની ચકાસણી જરૂરી છે."
                                                else "Registration collects basic community data. Your registered mobile number is the initial password. One-time SMS OTP verification is required on your first login.",
                                                color = Blue,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }

                                        Row(
                                            verticalAlignment =
                                                Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = accepted,
                                                onCheckedChange = {
                                                    accepted = it
                                                }
                                            )
                                            Text(
                                                kmcStringResource(
                                                    LR.string.kmc_reg_review_terms
                                                ),
                                                color = Ink,
                                                fontSize = 13.sp,
                                                modifier =
                                                    Modifier.clickable {
                                                        accepted = !accepted
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (errorId != null) {
                        Text(
                            kmcStringResource(errorId!!),
                            color = ErrorRed,
                            fontSize = 13.sp
                        )
                    }
                    if (externalError != null) {
                        Text(
                            state.displayIssue.value?.text(language) ?: externalError.orEmpty(),
                            color = ErrorRed,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (!keyboardOpen) {
                    Surface(
                        color = White,
                        shadowElevation = 5.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = 10.dp
                                ),
                            horizontalArrangement =
                                Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    validationStep = -1
                                    if (step == 0) onBack()
                                    else step--
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1f),
                                shape =
                                    RoundedCornerShape(14.dp)
                            ) {
                                Text(
                                    kmcStringResource(
                                        LR.string.kmc_reg_back
                                    ),
                                    color = Blue
                                )
                            }
                            Button(
                                onClick = {
                                    if (step == 4) {
                                        submit()
                                    } else {
                                        val issue = firstError(
                                            step, form, age
                                        )
                                        if (issue != null) {
                                            validationStep = step
                                            errorId = issue
                                            flash(
                                                localizedContext.getString(
                                                    issue
                                                )
                                            )
                                        } else {
                                            validationStep = -1
                                            errorId = null
                                            step++
                                        }
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.weight(1.6f),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = Blue,
                                        contentColor = White
                                    ),
                                shape =
                                    RoundedCornerShape(14.dp)
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier =
                                            Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = White
                                    )
                                } else {
                                    Text(
                                        kmcStringResource(
                                            if (step == 4)
                                                LR.string.kmc_reg_submit
                                            else LR.string.kmc_reg_next
                                        ),
                                        color = White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (centerMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 30.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = if (messageSuccess)
                            Color(0xFF175E46)
                        else Color(0xFF702126),
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 14.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = 18.dp,
                                vertical = 15.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                if (messageSuccess) "✓" else "!",
                                color = White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (messageSuccess) centerMessage.orEmpty()
                                else state.displayIssue.value?.text(language) ?: centerMessage.orEmpty(),
                                color = White,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDobWheel) {
        RegDobWheel(
            current = form.dob,
            language = language,
            onDismiss = {
                showDobWheel = false
            },
            onSelected = {
                form.dob = it
                showDobWheel = false
            }
        )
    }

    if (showPhotoChoices) {
        ModalBottomSheet(
            onDismissRequest = {
                showPhotoChoices = false
            },
            containerColor = White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (language == "gu")
                        "પ્રોફાઇલ ફોટો"
                    else "Profile Photo",
                    fontSize = 20.sp,
                    color = Ink,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = {
                        showPhotoChoices = false
                        capturePhoto()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (language == "gu")
                            "📷 કેમેરાથી ફોટો લો"
                        else "📷 Take Photo",
                        color = Blue
                    )
                }
                OutlinedButton(
                    onClick = {
                        showPhotoChoices = false
                        onChoosePhoto()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (language == "gu")
                            "ગેલેરીમાંથી ફોટો પસંદ કરો"
                        else "Choose from Gallery",
                        color = Blue
                    )
                }
                if (form.photoJpeg != null) {
                    TextButton(
                        onClick = {
                            form.photoJpeg = null
                            showPhotoChoices = false
                        }
                    ) {
                        Text(
                            if (language == "gu")
                                "ફોટો દૂર કરો"
                            else "Remove Photo",
                            color = ErrorRed
                        )
                    }
                }
            }
        }
    }

    if (editingPhoto != null) {
        RegPhotoEditor(
            bitmap = editingPhoto!!,
            language = language,
            onCancel = {
                editingPhoto = null
            },
            onSave = { data ->
                if (data != null) {
                    form.photoJpeg = data
                    photoError = false
                } else {
                    photoError = true
                }
                editingPhoto = null
            }
        )
    }

    if (success != null) {
        val result = success!!
        AlertDialog(
            onDismissRequest = {},
            containerColor = White,
            title = {
                Text(
                    kmcStringResource(
                        LR.string.kmc_reg_success
                    ),
                    color = Blue,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        kmcStringResource(
                            LR.string.kmc_reg_success_details,
                            result.memberId
                        ),
                        color = Ink
                    )
                    if (!result.photoUploaded) {
                        Text(
                            kmcStringResource(
                                LR.string.kmc_reg_success_photo_warning
                            ),
                            color = ErrorRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onRegistered,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Blue
                    )
                ) {
                    Text(
                        kmcStringResource(
                            LR.string.kmc_reg_login
                        ),
                        color = White
                    )
                }
            }
        )
    }

}
