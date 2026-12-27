package com.kutchmuslim.enterprise.features.registration

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.kutchmuslim.enterprise.core.authentication.RegistrationOutcome
import com.kutchmuslim.enterprise.features.shared.KmcErrorNotice
import java.io.File

/** Screen state shared by the coordinator and the visual screen. */
internal class RegistrationScreenState(
    val step: MutableIntState,
    val busy: MutableState<Boolean>,
    val lookupBusy: MutableState<Boolean>,
    val errorId: MutableState<Int?>,
    val externalError: MutableState<String?>,
    val displayIssue: MutableState<KmcErrorNotice?>,
    val validationStep: MutableIntState,
    val accepted: MutableState<Boolean>,
    val success: MutableState<RegistrationOutcome?>,
    val showPhotoChoices: MutableState<Boolean>,
    val editingPhoto: MutableState<Bitmap?>,
    val photoError: MutableState<Boolean>,
    val showDobWheel: MutableState<Boolean>,
    val centerMessage: MutableState<String?>,
    val messageSuccess: MutableState<Boolean>,
    val cameraFile: MutableState<File?>
)

@Composable
internal fun rememberRegistrationScreenState(): RegistrationScreenState {
    // Navigation step survives activity recreation; transient operations do not.
    val step = rememberSaveable { mutableIntStateOf(0) }
    val busy = remember { mutableStateOf(false) }
    val lookupBusy = remember { mutableStateOf(false) }
    val errorId = remember { mutableStateOf<Int?>(null) }
    val externalError = remember { mutableStateOf<String?>(null) }
    val displayIssue = remember { mutableStateOf<KmcErrorNotice?>(null) }
    val validationStep = remember { mutableIntStateOf(-1) }
    val accepted = remember { mutableStateOf(false) }
    val success = remember { mutableStateOf<RegistrationOutcome?>(null) }
    val showPhotoChoices = remember { mutableStateOf(false) }
    val editingPhoto = remember { mutableStateOf<Bitmap?>(null) }
    val photoError = remember { mutableStateOf(false) }
    val showDobWheel = remember { mutableStateOf(false) }
    val centerMessage = remember { mutableStateOf<String?>(null) }
    val messageSuccess = remember { mutableStateOf(false) }
    val cameraFile = remember { mutableStateOf<File?>(null) }

    return remember(step) {
        RegistrationScreenState(
            step, busy, lookupBusy, errorId, externalError, displayIssue, validationStep,
            accepted, success, showPhotoChoices, editingPhoto, photoError,
            showDobWheel, centerMessage, messageSuccess, cameraFile
        )
    }
}

/** The only interface through which visual components request operations. */
internal data class RegistrationUiActions(
    val onBack: () -> Unit,
    val onRegistered: () -> Unit,
    val onLanguageChange: (String) -> Unit,
    val onChoosePhoto: () -> Unit,
    val onCapturePhoto: () -> Unit,
    val onFetchRelative: (String, String) -> Unit,
    val onFetchDependent: (Int, String) -> Unit,
    val onDependentRelationChanged: (Int, String) -> Unit,
    val onDependentIdChanged: (Int, String) -> Unit,
    val onSubmit: () -> Unit,
    val onFlash: (String, Boolean) -> Unit,
    val options: (String, String) -> List<RegOption>,
    val displayChoice: (String, String) -> String,
    val onBilingualTextChanged: (String, String) -> Unit,
    val onBilingualCounterpartChanged: (String, String) -> Unit
)
