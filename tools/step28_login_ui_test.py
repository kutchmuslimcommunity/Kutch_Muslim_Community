#!/usr/bin/env python3
"""Focused non-Android regression checks for the Step 28 login UI separation."""
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[1]
AUTH=ROOT/'app/src/main/java/com/kutchmuslim/enterprise/features/auth'
SCREEN=(AUTH/'KmcLoginScreen.kt').read_text()
UI=(AUTH/'LoginUi.kt').read_text()
SUPPORT=(AUTH/'LoginSupportUi.kt').read_text()

class LoginUiSeparationTests(unittest.TestCase):
    def test_screen_public_navigation_contract(self):
        self.assertIn('fun KmcLoginScreen(', SCREEN)
        for callback in ('onSignedIn: (String) -> Unit', 'onRegister: () -> Unit',
                         'onForgotPassword: () -> Unit', 'onLanguageChange: (String) -> Unit'):
            self.assertIn(callback, SCREEN)

    def test_repo_and_otp_stay_in_screen(self):
        for token in ('MemberLoginRepository()', 'repository.signIn(',
                      'KmcFirstLoginOtpDialog(', 'KmcCensusActivationDialog(',
                      'MemberLoginResult.ActivationRequired'):
            self.assertIn(token, SCREEN)
            self.assertNotIn(token, UI)
            self.assertNotIn(token, SUPPORT)

    def test_ui_keeps_approved_visual_assets_and_labels(self):
        for token in ('R.drawable.kmc_login_logo', 'kmc_login_brand_name',
                      'kmc_login_sign_in', 'kmc_login_founder',
                      'kmc_login_member_hint', 'KmcLanguageButton(',
                      'BoxWithConstraints(', 'fillMaxSize()', 'imePadding()'):
            self.assertIn(token, UI)

    def test_form_events_are_screen_owned(self):
        for token in ('onMemberIdChange(it)', 'onPasswordChange(it)',
                      'onTogglePasswordVisibility()', 'onRememberMeChange(it)',
                      'onSignIn()', 'onLoginHelp()'):
            # onLoginHelp is passed as a click handler, not invoked directly.
            if token == 'onLoginHelp()':
                self.assertIn('onClick = onLoginHelp', UI)
            else:
                self.assertIn(token, UI)
        self.assertIn("memberId = entered.filter { it in '0'..'9' }.take(8)", SCREEN)
        self.assertIn('onSignIn = { signIn() }', SCREEN)

    def test_support_actions_are_only_callbacks_in_ui(self):
        for token in ('onEmail: () -> Unit', 'onCall: () -> Unit',
                      'onCopy: (String) -> Unit', 'onActivate: () -> Unit',
                      'onDismiss: () -> Unit'):
            self.assertIn(token, SUPPORT)
        for platform_call in ('Intent(', 'ClipboardManager', 'getSystemService(', 'Toast.makeText('):
            self.assertNotIn(platform_call, SUPPORT)
            self.assertIn(platform_call, SCREEN)

    def test_remember_me_still_never_saves_password(self):
        self.assertIn('putString("memberId", memberId)', SCREEN)
        self.assertNotIn('putString("password"', SCREEN)
        self.assertIn('password = ""', SCREEN)

    def test_language_switch_is_not_recreating_activity(self):
        self.assertIn('onLanguageChange("en")', UI)
        self.assertIn('onLanguageChange("gu")', UI)
        self.assertNotIn('recreate()', SCREEN + UI)

    def test_state_and_presentation_files_are_separate(self):
        self.assertNotIn('BoxWithConstraints(', SCREEN)
        self.assertNotIn('MemberLoginRepository', UI + SUPPORT)
        self.assertIn('LoginUi(', SCREEN)
        self.assertIn('LoginSupportUi(', SCREEN)

if __name__ == '__main__':
    unittest.main(verbosity=2)
