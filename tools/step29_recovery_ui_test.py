#!/usr/bin/env python3
"""Step 29 source-contract checks. Not a substitute for Android compilation."""
from pathlib import Path
import re
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
AUTH = ROOT / 'app/src/main/java/com/kutchmuslim/enterprise/features/auth'
CONTROLLER = (AUTH / 'KmcPasswordRecoveryScreen.kt').read_text(encoding='utf-8')
UI = (AUTH / 'RecoveryUi.kt').read_text(encoding='utf-8')
STATE = (AUTH / 'RecoveryUiState.kt').read_text(encoding='utf-8')

class RecoveryUiSeparationTests(unittest.TestCase):
    def test_public_navigation_contract_unchanged(self):
        self.assertIn('fun KmcPasswordRecoveryScreen(', CONTROLLER)
        self.assertIn('onBack: () -> Unit', CONTROLLER)
        self.assertIn('onCompleted: () -> Unit', CONTROLLER)

    def test_ui_is_backend_and_platform_free(self):
        for forbidden in ('import com.google.firebase', 'PasswordRecoveryRepository',
                          'PhoneAuthProvider', 'PhoneAuthCredential', 'FirebaseAuth',
                          'SystemClock', 'Toast.', 'Intent(', 'getSystemService(',
                          'sendOtp(', 'updatePassword(', 'startRecovery()',
                          'repository.', 'scope.launch', 'onCompleted()'):
            self.assertNotIn(forbidden, UI, forbidden)
        self.assertIn('internal fun RecoveryUi(', UI)
        self.assertIn('state: RecoveryUiState', UI)

    def test_ui_previews_are_static_and_bilingual(self):
        self.assertEqual(UI.count('@Preview('), 3)
        self.assertIn('LocalKmcLanguage provides "en"', UI)
        self.assertIn('LocalKmcLanguage provides "gu"', UI)
        for stage in ('Details', 'Otp', 'NewPassword'):
            self.assertIn('RecoveryStage.' + stage, UI)

    def test_recovery_logic_stays_in_controller(self):
        for token in ('PasswordRecoveryRepository()', 'repository.initiateRecovery(',
                      'repository.sendOtp(', 'repository.verifyOtp(',
                      'repository.verifyAutomaticCredential(', 'repository.updatePassword(',
                      'repository.cancelRecovery()', 'PhoneAuthProvider.OnVerificationStateChangedCallbacks()',
                      'SystemClock.elapsedRealtime()', 'onCompleted()'):
            self.assertIn(token, CONTROLLER, token)
        for forbidden in ('OutlinedTextField', 'Button(', 'Brush.linearGradient', 'IconButton', 'TextButton'):
            self.assertNotIn(forbidden, CONTROLLER, forbidden)

    def test_callbacks_preserve_controller_validation(self):
        for bound, name, length in [('memberId','onMemberIdChange',8),
                                    ('dobDigits','onDobChange',8),
                                    ('mobile','onMobileChange',10),
                                    ('otp','onOtpChange',6)]:
            self.assertIn(name + ' = { entered ->', CONTROLLER)
            self.assertIn(f"{bound} = entered.filter {{ it in '0'..'9' }}.take({length})", CONTROLLER)
            self.assertIn('onValueChange = '+name, UI)
        for name in ('onNewPasswordChange', 'onConfirmPasswordChange',
                     'onTogglePasswordVisibility', 'onStartOver', 'onResendOtp',
                     'onPrimaryAction', 'onClose'):
            self.assertIn(name + ' =', CONTROLLER)
            self.assertIn('on'+name[2:] + ':', UI)
        self.assertIn('onClick = onPrimaryAction', UI)

    def test_error_handling_and_expiry_remain_screen_owned(self):
        for token in ('recoveryErrorResource(', 'recoveryDiagnosticCode(',
                      'expiresAt', 'resendAt', 'while (', 'LaunchedEffect(',
                      'resetFlow()', 'latestPhoneSession', 'alive.set(false)'):
            self.assertIn(token, CONTROLLER)
        self.assertNotIn('recoveryErrorResource', UI)
        self.assertNotIn('expiresAt = ', UI)

    def test_visual_styling_and_strings_preserved(self):
        for token in ('0xFF3F51B5', '0xFF5E35B1', '0xFF283593',
                      '0xFF7B1113', 'R.drawable.ic_kmc_back', 'RecoveryDobTransformation',
                      'PasswordVisualTransformation()', 'OutlinedTextFieldDefaults.colors(',
                      'imePadding()', 'verticalScroll(rememberScrollState())'):
            self.assertIn(token, UI, token)
        # Review all localized resource references in the source archive's original layout.
        old_archive=Path('/mnt/data/KMC_Step28_COMPLETE_NATIVE_SOURCE_20261113.zip')
        if old_archive.exists():
            with zipfile.ZipFile(old_archive) as z:
                old=z.read('Kutch_Muslim_Community/app/src/main/java/com/kutchmuslim/enterprise/features/auth/KmcPasswordRecoveryScreen.kt').decode()
            # Except the success toast (which always belonged to the controller), all UI strings remain.
            required=set(re.findall(r'LocalizedR\.string\.(\w+)',old)) - set(re.findall(r'LocalizedR\.string\.(\w+)',CONTROLLER))
            self.assertFalse(required - set(re.findall(r'LocalizedR\.string\.(\w+)',UI)))

    def test_state_is_framework_free(self):
        self.assertNotIn('import ', STATE)
        self.assertIn('data class RecoveryUiState(', STATE)
        for field in ('maskedMobile', 'autoCodeAvailable', 'remainingSeconds',
                      'resendSeconds', 'errorId', 'errorCode'):
            self.assertIn('val '+field+':', STATE)

if __name__ == '__main__':
    unittest.main(verbosity=2)
