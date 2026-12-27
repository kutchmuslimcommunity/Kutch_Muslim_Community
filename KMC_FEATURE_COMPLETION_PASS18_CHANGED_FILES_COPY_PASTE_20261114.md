# KMC Feature Completion Pass 18 — full changed source/config files

Baseline: Pass 17 complete project. **26** source/config files. All code below is full-file copy/paste, not diffs.
No production Firebase deploy performed.

## `.github/workflows/kmc-verification.yml`

```yaml
# Runs entirely against checked-in source and a disposable demo Firebase Emulator project.
# Never deploys to the live Firebase project and never accesses a production service key.
name: KMC Kotlin and Firebase verification

on:
  workflow_dispatch:
  push:
    branches: [main, 'kmc/**']
  pull_request:

permissions:
  contents: read

jobs:
  source-and-security:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: '22'
      - uses: actions/setup-python@v5
        with:
          python-version: '3.12'
      - name: Compose UI and login separation contract checks
        run: |
          python tools/verify_ui_separation.py
          python tools/step27_contract_test.py
          python tools/step28_login_ui_test.py
      - name: Node backend policy and syntax
        run: |
          npm --prefix functions test
          npm --prefix functions run check
      - name: Offline staging security rules checks
        run: npm --prefix security/staging/tests run test:offline
      - name: Step 22 revocation and CI regression checks
        run: node --test tools/step22_verification.test.cjs
      - name: Verify Android build toolchain configuration
        run: node --test tools/toolchain_consistency.test.cjs
      - name: Client Firestore access policy audit (strict release gate)
        run: |
          node --test tools/client_firestore_access.test.cjs
          node tools/audit_client_firestore_access.cjs --json > verification/ci_client_firestore_audit.json
          node tools/audit_client_firestore_access.cjs --strict
      - name: Publish staging client access audit
        uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-client-firestore-access-audit
          path: verification/ci_client_firestore_audit.json
          if-no-files-found: warn
      - name: Step 20 curated listing and publication contracts
        run: node --test tools/step20_contract.test.cjs
      - name: Feature completion source contracts
        run: node --test tools/step41_feature_completion_contract.test.cjs
      - name: Admin Desk staging/read-only source contracts
        run: node --test tools/feature_completion_pass2_contract.test.cjs
      - name: Two-person Admin role-management source contracts
        run: node --test tools/feature_completion_pass3_contract.test.cjs
      - name: Consent-based Safety staging source contracts
        run: node --test tools/feature_completion_pass4_contract.test.cjs
      - name: Consolidated Admin OTP and Safety push source contracts
        run: node --test tools/feature_completion_pass18_contract.test.cjs
      - name: Kotlin-to-Cloud-Functions contract
        # Fails until all referenced local functions exist and are exported.
        run: node tools/check_callable_contract.cjs
      - name: Collect callable contract report
        if: always()
        run: |
          mkdir -p verification
          node tools/check_callable_contract.cjs --json --report-only > verification/ci_callable_contract.json
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-callable-contract
          path: verification/ci_callable_contract.json

  firebase-emulator:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with:
          node-version: '22'
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - name: Install testing dependencies
        run: npm --prefix security/staging/tests install --no-audit --no-fund
      - name: Firestore and Storage Security Rules Emulator tests
        run: |
          set -o pipefail
          mkdir -p verification
          npm --prefix security/staging/tests run test:emulator 2>&1 | tee verification/ci_firebase_emulator.log
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-firebase-emulator-log
          path: verification/ci_firebase_emulator.log
          if-no-files-found: warn

  android-build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - uses: actions/setup-node@v4
        with:
          node-version: '22'
      - name: Preflight aligned Gradle and Android tools
        run: node --test tools/toolchain_consistency.test.cjs
      - uses: android-actions/setup-android@v3
      - uses: gradle/actions/setup-gradle@v4
      - name: Install Android API 37 SDK
        run: sdkmanager 'platforms;android-37' 'build-tools;36.0.0'
      - name: Assemble, test and bundle
        run: |
          set -o pipefail
          chmod +x gradlew
          mkdir -p verification
          ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:bundleRelease --no-daemon --stacktrace 2>&1 | tee verification/ci_android_build.log
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: kmc-android-build-log
          path: verification/ci_android_build.log
          if-no-files-found: warn
      - uses: actions/upload-artifact@v4
        if: success()
        with:
          name: kmc-unsigned-release-build
          path: |
            app/build/outputs/apk/debug/*.apk
            app/build/outputs/bundle/release/*.aab
          if-no-files-found: warn
```

---

## `app/build.gradle.kts`

```kotlin

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.kutchmuslim.enterprise"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kutchmuslim.enterprise"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        generateLocaleConfig = true
        localeFilters += listOf("en", "gu")
    }
}

dependencies {

    // Enterprise Core Modules
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:localization"))
    implementation(project(":core:navigation"))
    implementation(project(":core:database"))
    implementation(project(":core:sync"))
    implementation(project(":core:authentication"))

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    // Callable Firebase Functions inherited from Flutter require valid App Check tokens.
    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")

    // Navigation
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    // Android Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Unit Testing
    testImplementation(libs.junit)

    // Android Testing
    androidTestImplementation(
        platform(libs.androidx.compose.bom)
    )
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    // Debug Tools
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
```

---

## `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools">

    <!-- Required for authenticated Cloud Functions and short-lived approved photo downloads. -->
    <uses-permission android:name="android.permission.INTERNET" />
    <!-- Android 13+; optional and requested only after explicit Safety push opt-in. -->
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />

    <application
        android:name=".KmcApplication"
        android:allowBackup="false"
        android:dataExtractionRules="@xml/data_extraction_rules"
        android:fullBackupContent="@xml/backup_rules"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.MyApplication">
        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/kmc_registration_file_paths" />
        </provider>
        <service android:name=".features.safety.KmcSafetyMessagingService"
            android:exported="false">
            <intent-filter>
                <action android:name="com.google.firebase.MESSAGING_EVENT" />
            </intent-filter>
        </service>
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:label="@string/app_name"
            android:theme="@style/Theme.MyApplication"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />

                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>

</manifest>
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/KmcApplication.kt`

```kotlin
package com.kutchmuslim.enterprise

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appcheck.FirebaseAppCheck
import com.kutchmuslim.enterprise.core.authentication.RECOVERY_FIREBASE_APP_NAME
import com.kutchmuslim.enterprise.features.admin.ADMIN_OTP_FIREBASE_APP_NAME

/** Installed before authentication and callables: Flutter legacy functions enforce App Check. */
class KmcApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance())
        // Recovery uses a separate FirebaseAuth instance, never the main sign-in.
        // Install App Check on the named app before its callable is ever used.
        val recoveryApp = FirebaseApp.initializeApp(
            this,
            FirebaseApp.getInstance().options,
            RECOVERY_FIREBASE_APP_NAME
        )
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(recoveryApp))
        // Clear any abandoned recovery credential from a previous process.
        FirebaseAuth.getInstance(recoveryApp).signOut()
        // Admin OTP uses its own ephemeral phone-auth session. Never switch the main login.
        val adminOtpApp = FirebaseApp.initializeApp(
            this, FirebaseApp.getInstance().options, ADMIN_OTP_FIREBASE_APP_NAME
        )
        KmcAppCheckFactory.install(FirebaseAppCheck.getInstance(adminOtpApp))
        FirebaseAuth.getInstance(adminOtpApp).signOut()
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/admin/AdminOtpStepUpRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.admin

import android.app.Activity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import java.util.concurrent.TimeUnit

/** Separate FirebaseAuth for SMS OTP. Never sign the main app out or replace its UID. */
internal const val ADMIN_OTP_FIREBASE_APP_NAME = "kmc-admin-stepup-isolated"

internal object AdminOtpStepUpRepository {
    data class Challenge(val id: String, val action: String)
    data class Proof(val challengeId: String, val phoneIdToken: String) {
        fun payload() = mapOf("challengeId" to challengeId, "phoneIdToken" to phoneIdToken)
    }

    private val primaryAuth by lazy { FirebaseAuth.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance(FirebaseApp.getInstance(ADMIN_OTP_FIREBASE_APP_NAME)) }
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }

    fun begin(uid: String, action: String, onResult: (Challenge?) -> Unit) {
        if (primaryAuth.currentUser?.uid != uid || action !in setOf("propose", "decide")) {
            onResult(null); return
        }
        // The owner mobile must be a real linked Auth provider, not an editable UI field.
        if (!Regex("^\\+91[0-9]{10}$").matches(primaryAuth.currentUser?.phoneNumber.orEmpty())) {
            onResult(null); return
        }
        auth.signOut()
        functions.getHttpsCallable("beginAdminOtpStepUpV2").call(mapOf("action" to action))
            .addOnSuccessListener { result ->
                val value = result.data as? Map<*, *>
                val id = value?.get("challengeId") as? String
                onResult(if (primaryAuth.currentUser?.uid == uid && id != null &&
                    Regex("^[0-9a-f]{48}$").matches(id)) Challenge(id, action) else null)
            }.addOnFailureListener { onResult(null) }
    }

    fun sendCode(activity: Activity, uid: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks
    ): Boolean {
        val account = primaryAuth.currentUser ?: return false
        if (account.uid != uid || !Regex("^\\+91[0-9]{10}$").matches(account.phoneNumber.orEmpty()))
            return false
        auth.signOut()
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(account.phoneNumber!!)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
        return true
    }

    fun verify(uid: String, challenge: Challenge, credential: PhoneAuthCredential,
        onResult: (Proof?) -> Unit
    ) {
        val expected = primaryAuth.currentUser?.phoneNumber
        if (primaryAuth.currentUser?.uid != uid || expected == null) {
            cancel(); onResult(null); return
        }
        auth.signInWithCredential(credential)
            .addOnSuccessListener { signedIn ->
                val phoneUser = signedIn.user
                if (phoneUser?.uid != uid || phoneUser.phoneNumber != expected) {
                    cancel(); onResult(null)
                } else {
                    phoneUser.getIdToken(true)
                        .addOnSuccessListener { result ->
                            val token = result.token
                            val ok = primaryAuth.currentUser?.uid == uid &&
                                auth.currentUser?.uid == uid && token != null
                            onResult(if (ok) Proof(challenge.id, token!!) else null)
                            if (!ok) cancel()
                        }.addOnFailureListener { cancel(); onResult(null) }
                }
            }.addOnFailureListener { cancel(); onResult(null) }
    }

    fun cancel() { auth.signOut() }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/admin/AdminRoleRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.admin

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import java.util.UUID

/** Backend transport only. All authority checks live in staging Cloud Functions. */
internal object AdminRoleRepository {
    data class Proposal(
        val requestId: String, val kind: String, val memberId: String,
        val role: String, val level: String, val samaj: String,
        val taluka: String, val village: String
    )
    data class Page(val rows: List<Proposal>, val cursor: String?)
    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private fun current(uid: String) = FirebaseAuth.getInstance().currentUser?.uid == uid

    fun propose(uid: String, kind: String, memberId: String, role: String,
        level: String, samaj: String, taluka: String, village: String,
        proof: AdminOtpStepUpRepository.Proof,
        callback: (Boolean) -> Unit
    ) {
        if (!current(uid) || kind !in setOf("grant", "revoke") ||
            !Regex("[0-9]{8}").matches(memberId) || memberId == "10527658") {
            callback(false); return
        }
        val payload = mapOf("requestId" to UUID.randomUUID().toString(),
            "stepUp" to proof.payload(),
            "kind" to kind, "targetMemberId" to memberId, "role" to role,
            "scope" to mapOf("level" to level, "samaj" to samaj,
                "taluka" to taluka, "cityVillage" to village))
        functions.getHttpsCallable("proposeAdminRoleChangeV2").call(payload)
            .addOnSuccessListener { callback(current(uid)) }
            .addOnFailureListener { callback(false) }
    }

    fun pending(uid: String, cursor: String?, callback: (Page?, Boolean) -> Unit) {
        if (!current(uid)) { callback(null, false); return }
        val args = mutableMapOf<String, Any>("limit" to 10)
        if (!cursor.isNullOrBlank()) args["cursor"] = cursor
        functions.getHttpsCallable("listPendingAdminRoleChangesV2").call(args)
            .addOnSuccessListener { response ->
                if (!current(uid)) { callback(null, false); return@addOnSuccessListener }
                val map = response.data as? Map<*, *>
                val list = map?.get("records") as? List<*>
                if (list == null) { callback(null, false); return@addOnSuccessListener }
                val rows = list.mapNotNull { entry ->
                    val value = entry as? Map<*, *> ?: return@mapNotNull null
                    fun text(k: String) = value[k] as? String ?: ""
                    if (!Regex("[0-9]{8}").matches(text("targetMemberId")) ||
                        text("requestId").isBlank()) return@mapNotNull null
                    Proposal(text("requestId"), text("kind"), text("targetMemberId"),
                        text("role"), text("level"), text("samaj"),
                        text("taluka"), text("cityVillage"))
                }
                callback(Page(rows, map["cursor"] as? String), true)
            }.addOnFailureListener { callback(null, false) }
    }

    fun decide(uid: String, requestId: String, approve: Boolean,
        proof: AdminOtpStepUpRepository.Proof,
        callback: (Boolean, String) -> Unit
    ) {
        if (!current(uid) || requestId.isBlank()) { callback(false, ""); return }
        functions.getHttpsCallable("decideAdminRoleChangeV2")
            .call(mapOf("requestId" to requestId, "decision" to if (approve) "approve" else "reject",
                "stepUp" to proof.payload()))
            .addOnSuccessListener { result ->
                val response = result.data as? Map<*, *>
                callback(current(uid), response?.get("status") as? String ?: "")
            }.addOnFailureListener { callback(false, "") }
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/admin/KmcAdminRoleScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.admin

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import com.kutchmuslim.enterprise.features.shared.isGujarati
import com.kutchmuslim.enterprise.features.shared.bilingual

private fun Context.adminActivity(): Activity? {
    var current: Context = this
    while (true) {
        when (current) {
            is Activity -> return current
            is ContextWrapper -> current = current.baseContext
            else -> return null
        }
    }
}

/** State and OTP coordinator. The UI remains in AdminRoleUi.kt, Firebase in repositories. */
@Composable
internal fun KmcAdminRoleScreen(uid: String, me: AdminDeskRepository.Assignment,
    visible: List<AdminDeskRepository.Assignment>, onBack: () -> Unit, onHome: () -> Unit
) {
    val gu = isGujarati()
    val activity = LocalContext.current.adminActivity()
    var memberId by remember(uid) { mutableStateOf("") }
    var role by remember(uid, me) { mutableStateOf(if (me.role == "admin") "subadmin" else "admin") }
    var level by remember(uid, me) { mutableStateOf(me.level) }
    var samaj by remember(uid, me) { mutableStateOf(me.samaj) }
    var taluka by remember(uid, me) { mutableStateOf(me.taluka) }
    var village by remember(uid, me) { mutableStateOf(me.village) }
    var queue by remember(uid) { mutableStateOf(emptyList<AdminRoleRepository.Proposal>()) }
    var cursor by remember(uid) { mutableStateOf<String?>(null) }
    var busy by remember(uid) { mutableStateOf(false) }
    var loading by remember(uid) { mutableStateOf(false) }
    var failure by remember(uid) { mutableStateOf(false) }
    var notice by remember(uid) { mutableStateOf("") }
    var selected by remember(uid) { mutableStateOf<AdminRoleRepository.Proposal?>(null) }
    var generation by remember(uid) { mutableIntStateOf(0) }

    var challenge by remember(uid) { mutableStateOf<AdminOtpStepUpRepository.Challenge?>(null) }
    var verificationId by remember(uid) { mutableStateOf("") }
    var otp by remember(uid) { mutableStateOf("") }
    var otpBusy by remember(uid) { mutableStateOf(false) }
    var proofAction by remember(uid) {
        mutableStateOf<((AdminOtpStepUpRepository.Proof) -> Unit)?>(null)
    }
    var otpGeneration by remember(uid) { mutableIntStateOf(0) }

    fun dismissOtp() {
        otpGeneration++
        AdminOtpStepUpRepository.cancel()
        challenge = null
        verificationId = ""
        otp = ""
        otpBusy = false
        proofAction = null
        busy = false
    }
    DisposableEffect(uid) {
        onDispose { AdminOtpStepUpRepository.cancel() }
    }

    fun load(refresh: Boolean) {
        if (loading && !refresh) return
        if (refresh) { queue = emptyList(); cursor = null }
        val id = ++generation
        loading = true
        AdminRoleRepository.pending(uid, cursor) { page, ok ->
            if (id == generation) {
                loading = false; failure = !ok
                if (page != null) {
                    queue = (queue + page.rows).distinctBy { it.requestId }
                    cursor = page.cursor
                }
            }
        }
    }
    LaunchedEffect(uid) { load(true) }

    fun finishOtp(credential: PhoneAuthCredential) {
        val c = challenge ?: return
        if (otpBusy && verificationId.isNotEmpty()) return
        val seq = otpGeneration
        otpBusy = true
        AdminOtpStepUpRepository.verify(uid, c, credential) { proof ->
            if (seq != otpGeneration) return@verify
            val operation = proofAction
            dismissOtp()
            if (proof == null || operation == null) {
                notice = bilingual(gu, "OTP verification failed; start again.",
                    "OTP ચકાસણી નિષ્ફળ; ફરી શરૂ કરો.")
            } else {
                operation(proof)
            }
        }
    }

    fun startStepUp(action: String, after: (AdminOtpStepUpRepository.Proof) -> Unit) {
        if (busy || challenge != null) return
        if (activity == null) {
            notice = bilingual(gu, "Phone verification needs an Android activity.",
                "ફોન ચકાસણી માટે Android એક્ટિવિટી જરૂરી છે.")
            return
        }
        busy = true
        otpBusy = true
        notice = ""
        val seq = ++otpGeneration
        AdminOtpStepUpRepository.begin(uid, action) { created ->
            if (seq != otpGeneration) return@begin
            if (created == null) {
                dismissOtp()
                notice = bilingual(gu, "Link your verified phone to Firebase Auth and check staging access.",
                    "ચકાસાયેલ ફોન Firebase Auth સાથે જોડો અને સ્ટેજિંગ પ્રવેશ તપાસો.")
                return@begin
            }
            challenge = created
            proofAction = after
            try {
                val sent = AdminOtpStepUpRepository.sendCode(activity, uid,
                    object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                        override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
                            if (seq == otpGeneration) { verificationId = id; otpBusy = false }
                        }
                        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                            if (seq == otpGeneration) {
                                otpBusy = false
                                finishOtp(credential)
                            }
                        }
                        override fun onVerificationFailed(error: FirebaseException) {
                            if (seq == otpGeneration) {
                                dismissOtp()
                                notice = bilingual(gu, "Unable to send or verify OTP.",
                                    "OTP મોકલી અથવા ચકાસી શક્યા નથી.")
                            }
                        }
                    })
                if (!sent) {
                    dismissOtp()
                    notice = bilingual(gu, "Verified phone is unavailable.", "ચકાસાયેલ ફોન ઉપલબ્ધ નથી.")
                }
            } catch (_: Exception) {
                dismissOtp()
                notice = bilingual(gu, "Could not start phone verification.", "ફોન ચકાસણી શરૂ થઈ નથી.")
            }
        }
    }

    fun request(kind: String, target: AdminDeskRepository.Assignment? = null) {
        val chosenLevel = target?.level ?: level
        val chosenMember = target?.memberId ?: memberId
        val chosenRole = target?.role ?: role
        val chosenSamaj = target?.samaj ?: if (chosenLevel == "community") "" else samaj.trim()
        val chosenTaluka = target?.taluka ?: if (chosenLevel in setOf("community", "samaj")) "" else taluka.trim()
        val chosenVillage = target?.village ?: if (chosenLevel != "village") "" else village.trim()
        startStepUp("propose") { proof ->
            busy = true
            AdminRoleRepository.propose(uid, kind, chosenMember, chosenRole, chosenLevel,
                chosenSamaj, chosenTaluka, chosenVillage, proof) { ok ->
                busy = false
                notice = if (ok) bilingual(gu, "Submitted for independent approval", "સ્વતંત્ર મંજૂરી માટે મોકલ્યું")
                    else bilingual(gu, "Request rejected; refresh scope or OTP.", "વિનંતી નકારી; વિસ્તાર અથવા OTP ફરી તપાસો.")
                if (ok) { memberId = ""; load(true) }
            }
        }
    }

    AdminRoleUi(gu, me, visible, memberId, role, level, samaj, taluka, village,
        queue, cursor != null, busy, loading, failure, notice,
        onMemberId = { memberId = it.filter(Char::isDigit).take(8) },
        onRole = { role = it }, onLevel = { level = it },
        onSamaj = { samaj = it }, onTaluka = { taluka = it }, onVillage = { village = it },
        onGrant = { request("grant") }, onRevoke = { request("revoke", it) },
        onRefresh = { load(true) }, onMore = { load(false) },
        onReview = { selected = it },
        onBack = { dismissOtp(); onBack() }, onHome = { dismissOtp(); onHome() })

    selected?.let { p ->
        AdminRoleDecisionUi(gu, p, busy, onDismiss = { selected = null }) { approve ->
            selected = null
            startStepUp("decide") { proof ->
                busy = true
                AdminRoleRepository.decide(uid, p.requestId, approve, proof) { ok, status ->
                    busy = false
                    notice = if (ok) bilingual(gu, "Decision recorded: $status", "નિર્ણય નોંધાયો: $status")
                        else bilingual(gu, "Decision failed; refresh authorization and OTP.",
                            "નિર્ણય નિષ્ફળ; અધિકાર અને OTP ફરી તપાસો.")
                    if (ok) load(true)
                }
            }
        }
    }
    challenge?.let { _ ->
        AlertDialog(
            onDismissRequest = { if (!otpBusy) dismissOtp() },
            title = { Text(bilingual(gu, "Admin phone verification", "એડમિન ફોન ચકાસણી")) },
            text = {
                Column {
                    Text(bilingual(gu,
                        "Enter the SMS OTP for your verified linked phone. Each admin change needs a fresh OTP.",
                        "ચકાસાયેલ જોડાયેલા ફોનનો SMS OTP દાખલ કરો. દરેક એડમિન ફેરફાર માટે નવો OTP જરૂરી છે."))
                    OutlinedTextField(
                        value = otp, onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        label = { Text("OTP") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        enabled = !otpBusy
                    )
                    if (otpBusy) CircularProgressIndicator(Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = !otpBusy && otp.length == 6 && verificationId.isNotBlank(),
                    onClick = {
                        finishOtp(PhoneAuthProvider.getCredential(verificationId, otp))
                    }) { Text(bilingual(gu, "Verify & continue", "ચકાસો અને આગળ વધો")) }
            },
            dismissButton = {
                TextButton(enabled = !otpBusy, onClick = ::dismissOtp) {
                    Text(bilingual(gu, "Cancel", "રદ કરો"))
                }
            }
        )
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/KmcSafetyMessagingService.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.kutchmuslim.enterprise.MainActivity
import com.kutchmuslim.enterprise.R

/** Display only a generic push. Private safety details require an authenticated callable refresh. */
class KmcSafetyMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["screen"] != "safety") return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED) return
        val channel = "kmc_safety_updates"
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(channel,
                "KMC safety updates", NotificationManager.IMPORTANCE_HIGH))
        }
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val action = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("KMC safety update")
            .setContentText("Open KMC to check your private safety circle.")
            .setContentIntent(action).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(4001, notification)
    }

    override fun onNewToken(token: String) {
        // Do not silently opt in. The member must explicitly re-enable in Safety.
        super.onNewToken(token)
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/KmcSafetyScreen.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import com.google.firebase.auth.FirebaseAuth
import com.kutchmuslim.enterprise.features.shared.bilingual
import com.kutchmuslim.enterprise.features.shared.isGujarati

/** Screen state only. No direct Firestore operations, location tracking or notifications. */
@Composable
fun KmcSafetyScreen(verifiedUid: String, onBack: () -> Unit, onHome: () -> Unit) {
    val gu = isGujarati()
    val context = LocalContext.current
    var memberId by remember(verifiedUid) { mutableStateOf("") }
    var records by remember(verifiedUid) { mutableStateOf(emptyList<SafetyRepository.Relationship>()) }
    var loading by remember(verifiedUid) { mutableStateOf(false) }
    var busy by remember(verifiedUid) { mutableStateOf(false) }
    var failed by remember(verifiedUid) { mutableStateOf(false) }
    var truncated by remember(verifiedUid) { mutableStateOf(false) }
    var pushEnabled by remember(verifiedUid) { mutableStateOf(false) }
    var notice by remember(verifiedUid) { mutableStateOf("") }
    var signalConfirmation by remember { mutableStateOf<String?>(null) }
    var generation by remember(verifiedUid) { mutableIntStateOf(0) }

    fun refresh() {
        if (FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        val current = ++generation
        loading = true
        SafetyRepository.load(verifiedUid) { result ->
            if (current == generation && FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                loading = false
                failed = result == null
                if (result != null) {
                    records = result.relationships
                    truncated = result.truncated
                    pushEnabled = result.pushEnabled
                } else {
                    records = emptyList()
                }
            }
        }
    }
    fun mutate(block: ((Boolean) -> Unit) -> Unit) {
        if (busy || loading || FirebaseAuth.getInstance().currentUser?.uid != verifiedUid) return
        busy = true
        notice = ""
        block { ok ->
            if (FirebaseAuth.getInstance().currentUser?.uid == verifiedUid) {
                busy = false
                notice = if (ok) {
                    if (gu) "ખાનગી સ્ટેજિંગમાં નોંધાયું. સ્થિતિ જાણવા રિફ્રેશ કરો."
                    else "Recorded in private staging. Refresh to confirm current status."
                } else {
                    if (gu) "વિનંતી નિષ્ફળ. સક્રિયકરણ, અધિકાર અને નેટવર્ક તપાસો."
                    else "Request unsuccessful. Confirm activation, permissions and network."
                }
                if (ok) refresh()
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) mutate { done -> SafetyRepository.pushOptIn(verifiedUid, true, done) }
        else notice = bilingual(gu, "Notification permission not granted.", "સૂચનાની મંજૂરી આપવામાં આવી નથી.")
    }
    LaunchedEffect(verifiedUid) { refresh() }
    SafetyUi(
        gu = gu, targetMemberId = memberId, rows = records, busy = busy, loading = loading,
        failed = failed, truncated = truncated, notice = notice, pushEnabled = pushEnabled,
        onTargetChange = { memberId = it.filter(Char::isDigit).take(8) },
        onInvite = {
            val target = memberId
            mutate { done -> SafetyRepository.invite(verifiedUid, target) { ok ->
                if (ok) memberId = ""
                done(ok)
            } }
        },
        onDecide = { row, accepted -> mutate { done ->
            SafetyRepository.decide(verifiedUid, row.id, accepted, done)
        } },
        onRevoke = { row -> mutate { done -> SafetyRepository.revoke(verifiedUid, row.id, done) } },
        onSignal = { signalConfirmation = it }, onRefresh = ::refresh,
        onPushEnable = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else mutate { done -> SafetyRepository.pushOptIn(verifiedUid, true, done) }
        },
        onPushDisable = { mutate { done -> SafetyRepository.pushOptIn(verifiedUid, false, done) } },
        onBack = onBack, onHome = onHome
    )
    signalConfirmation?.let { kind ->
        AlertDialog(
            onDismissRequest = { if (!busy) signalConfirmation = null },
            title = { Text(bilingual(gu, "Confirm private status?", "ખાનગી સ્થિતિની પુષ્ટિ કરો?")) },
            text = { Text(bilingual(gu,
                "This records a private status in staging. HELP may send a generic push to approved watchers who opted in; delivery is not confirmed. It does not contact emergency services or send SMS. For immediate danger, call 112.",
                "આ સ્થિતિ ખાનગી સ્ટેજિંગમાં નોંધાશે. મદદની સ્થિતિમાં મંજૂર અને સંમતિ આપેલ વ્યક્તિને સામાન્ય પુશ સૂચના મોકલવાનો પ્રયાસ થશે; પહોંચવાની ખાતરી નથી. કટોકટી સેવાઓ અથવા SMS મોકલાતાં નથી. તાત્કાલિક જોખમમાં ૧૧૨ પર કૉલ કરો.")) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    signalConfirmation = null
                    mutate { done -> SafetyRepository.signal(verifiedUid, kind, done) }
                }) { Text(bilingual(gu, "Record status", "સ્થિતિ નોંધો")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { signalConfirmation = null }) {
                    Text(bilingual(gu, "Cancel", "રદ કરો"))
                }
            }
        )
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyRepository.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID

/** Network transport only. Safety membership and consent are authorized on the server. */
internal object SafetyRepository {
    data class Relationship(
        val id: String,
        val direction: String,
        val memberId: String,
        val status: String,
        val signal: String? = null
    )

    data class Snapshot(val relationships: List<Relationship>, val truncated: Boolean,
        val pushEnabled: Boolean)

    private val functions by lazy { FirebaseFunctions.getInstance("asia-south1") }
    private fun signedIn(uid: String) = uid.isNotBlank() &&
        FirebaseAuth.getInstance().currentUser?.uid == uid

    private fun invoke(uid: String, name: String, args: Map<String, Any>,
        callback: (Map<*, *>?) -> Unit) {
        if (!signedIn(uid)) { callback(null); return }
        val callable = when (name) {
            "listMySafetyTrackingV2" -> functions.getHttpsCallable("listMySafetyTrackingV2")
            "requestSafetyTrackingV2" -> functions.getHttpsCallable("requestSafetyTrackingV2")
            "decideSafetyTrackingV2" -> functions.getHttpsCallable("decideSafetyTrackingV2")
            "revokeSafetyTrackingV2" -> functions.getHttpsCallable("revokeSafetyTrackingV2")
            "publishSafetySignalV2" -> functions.getHttpsCallable("publishSafetySignalV2")
            "setSafetyPushOptInV2" -> functions.getHttpsCallable("setSafetyPushOptInV2")
            else -> { callback(null); return }
        }
        callable.call(args)
            .addOnSuccessListener { response ->
                callback(if (signedIn(uid)) response.data as? Map<*, *> else null)
            }
            .addOnFailureListener { callback(null) }
    }

    fun load(uid: String, done: (Snapshot?) -> Unit) {
        invoke(uid, "listMySafetyTrackingV2", emptyMap()) { data ->
            val rows = data?.get("relationships") as? List<*>
            if (rows == null) { done(null); return@invoke }
            done(Snapshot(rows.mapNotNull { item ->
                val row = item as? Map<*, *> ?: return@mapNotNull null
                val id = row["requestId"] as? String ?: return@mapNotNull null
                val memberId = row["memberId"] as? String ?: return@mapNotNull null
                val direction = row["direction"] as? String ?: return@mapNotNull null
                val status = row["status"] as? String ?: return@mapNotNull null
                if (!Regex("[0-9]{8}").matches(memberId) ||
                    !Regex("[a-fA-F0-9-]{36}").matches(id) ||
                    direction !in setOf("incoming", "outgoing") ||
                    status !in setOf("pending", "accepted", "rejected", "revoked", "expired"))
                    return@mapNotNull null
                Relationship(id, direction, memberId, status,
                    (row["signal"] as? String)?.takeIf { it in setOf("SAFE", "HELP") })
            }, data["truncated"] == true, data["pushEnabled"] == true))
        }
    }

    fun invite(uid: String, memberId: String, done: (Boolean) -> Unit) {
        if (!Regex("[0-9]{8}").matches(memberId)) { done(false); return }
        invoke(uid, "requestSafetyTrackingV2", mapOf(
            "requestId" to UUID.randomUUID().toString(), "targetMemberId" to memberId
        )) { done(it?.get("submitted") == true) }
    }

    fun decide(uid: String, id: String, accept: Boolean, done: (Boolean) -> Unit) {
        invoke(uid, "decideSafetyTrackingV2",
            mapOf("requestId" to id, "decision" to if (accept) "accept" else "reject")) {
            done(it?.get("status") == if (accept) "accepted" else "rejected")
        }
    }

    fun revoke(uid: String, id: String, done: (Boolean) -> Unit) {
        invoke(uid, "revokeSafetyTrackingV2", mapOf("requestId" to id)) {
            done(it?.get("revoked") == true)
        }
    }

    fun pushOptIn(uid: String, enabled: Boolean, done: (Boolean) -> Unit) {
        if (!enabled) {
            invoke(uid, "setSafetyPushOptInV2", mapOf("enabled" to false)) {
                done(it?.get("enabled") == false)
            }
            return
        }
        if (!signedIn(uid)) { done(false); return }
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                if (!signedIn(uid) || token.length !in 80..2048) { done(false); return@addOnSuccessListener }
                invoke(uid, "setSafetyPushOptInV2", mapOf("enabled" to true, "token" to token)) {
                    done(it?.get("enabled") == true)
                }
            }.addOnFailureListener { done(false) }
    }

    fun signal(uid: String, kind: String, done: (Boolean) -> Unit) {
        if (kind !in setOf("SAFE", "HELP")) { done(false); return }
        invoke(uid, "publishSafetySignalV2", mapOf("kind" to kind)) {
            done(it?.get("recorded") == true && it["deliveryConfirmed"] == false)
        }
    }
}
```

---

## `app/src/main/java/com/kutchmuslim/enterprise/features/safety/SafetyUi.kt`

```kotlin
package com.kutchmuslim.enterprise.features.safety

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kutchmuslim.enterprise.features.shared.*

/** Visual component: no Firebase calls, no background location, no automatic emergency dispatch. */
@Composable
internal fun SafetyUi(
    gu: Boolean,
    targetMemberId: String,
    rows: List<SafetyRepository.Relationship>,
    busy: Boolean,
    loading: Boolean,
    failed: Boolean,
    truncated: Boolean,
    notice: String,
    pushEnabled: Boolean,
    onTargetChange: (String) -> Unit,
    onInvite: () -> Unit,
    onDecide: (SafetyRepository.Relationship, Boolean) -> Unit,
    onRevoke: (SafetyRepository.Relationship) -> Unit,
    onSignal: (String) -> Unit,
    onRefresh: () -> Unit,
    onPushEnable: () -> Unit,
    onPushDisable: () -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit
) {
    val context = LocalContext.current
    MemberScreen("Safety & SOS", "સુરક્ષા અને એસઓએસ", onBack, onHome) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Panel {
                Heading(bilingual(gu, "Emergency help", "કટોકટીની મદદ"))
                Text(bilingual(gu,
                    "For an immediate emergency, call 112. This app does not contact the police, an ambulance or emergency responders.",
                    "તાત્કાલિક કટોકટીમાં ૧૧૨ પર કૉલ કરો. આ એપ પોલીસ, એમ્બ્યુલન્સ અથવા કટોકટી સેવાઓનો સંપર્ક કરતી નથી."),
                    color = KmcInk)
                ActionButton(bilingual(gu, "Call 112 (phone dialer)", "૧૧૨ પર કૉલ કરો (ફોન ડાયલર)"),
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }
                    })
            }
            Panel {
                Heading(bilingual(gu, "My private safety circle (staging beta)", "મારું ખાનગી સુરક્ષા વર્તુળ (સ્ટેજિંગ બીટા)"))
                Text(bilingual(gu,
                    "Invite by Member ID. The member must explicitly accept before you can view their safety status. Revoke access any time. No live location is collected.",
                    "સભ્ય IDથી આમંત્રણ આપો. તેમની સુરક્ષા સ્થિતિ જોતા પહેલાં સભ્યની સ્પષ્ટ મંજૂરી જરૂરી છે. પ્રવેશ ગમે ત્યારે બંધ કરી શકાય છે. લાઇવ લોકેશન લેવામાં આવતું નથી."),
                    color = KmcMuted)
                EntryField(bilingual(gu, "Member ID (8 digits)", "સભ્ય ID (૮ અંક)"),
                    targetMemberId, onTargetChange, max = 8, number = true)
                ActionButton(bilingual(gu, "Request tracking consent", "ટ્રેકિંગ માટે મંજૂરી માગો"),
                    onInvite, !busy && !loading && targetMemberId.length == 8)
            }
            Panel {
                Heading(bilingual(gu, "Manual safety status", "મેન્યુઅલ સુરક્ષા સ્થિતિ"))
                Text(bilingual(gu,
                    "A private HELP status may send a generic notification to approved watchers who opt in. FCM acceptance is not delivery; no SMS or emergency response is triggered.",
                    "ખાનગી મદદની સ્થિતિ માટે મંજૂર અને સંમતિ આપેલ વ્યક્તિને સામાન્ય સૂચના મોકલવાનો પ્રયાસ થઈ શકે. પુશ પહોંચવાની ખાતરી નથી; SMS અથવા કટોકટી સેવા સક્રિય થતી નથી."),
                    color = KmcMuted)
                ActionButton(bilingual(gu, "I'm safe", "હું સુરક્ષિત છું"),
                    onClick = { onSignal("SAFE") }, enabled = !busy && !loading)
                OutlinedButton(onClick = { onSignal("HELP") }, enabled = !busy && !loading,
                    modifier = Modifier.fillMaxWidth()) {
                    Text(bilingual(gu, "Record help request (not emergency dispatch)",
                        "મદદ માટે સ્થિતિ નોંધો (કટોકટી સેવા નથી)"))
                }
            }
            Panel {
                Heading(bilingual(gu, "Safety push notifications (optional)", "સુરક્ષા પુશ સૂચનાઓ (વૈકલ્પિક)"))
                Text(bilingual(gu,
                    "With your permission, you may receive generic alerts when someone you track records HELP. Your name, location and contact details are not included. Re-enable after 7 days. Not a substitute for 112.",
                    "તમારી સંમતિથી તમે ટ્રેક કરતા કોઈ વ્યક્તિ મદદ નોંધે ત્યારે સામાન્ય સૂચના મળી શકે. નામ, સ્થાન અથવા સંપર્કની વિગતો મોકલાતી નથી. ૭ દિવસ પછી ફરી ચાલુ કરો. ૧૧૨નો વિકલ્પ નથી."), color = KmcMuted)
                Detail(bilingual(gu, "Notification opt-in", "સૂચના સંમતિ"),
                    if (pushEnabled) bilingual(gu, "Enabled", "ચાલુ") else bilingual(gu, "Disabled", "બંધ"))
                if (pushEnabled) OutlinedButton(onClick = onPushDisable, enabled = !busy && !loading) {
                    Text(bilingual(gu, "Disable notifications", "સૂચનાઓ બંધ કરો"))
                } else OutlinedButton(onClick = onPushEnable, enabled = !busy && !loading) {
                    Text(bilingual(gu, "Enable notifications", "સૂચનાઓ ચાલુ કરો"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Heading(bilingual(gu, "Tracking consent", "ટ્રેકિંગ મંજૂરી"))
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRefresh, enabled = !busy && !loading) {
                    Text(bilingual(gu, "Refresh", "રિફ્રેશ"))
                }
            }
            if (loading) CircularProgressIndicator()
            if (failed) PageNotice(bilingual(gu,
                "Could not load safety records. Staging activation or network access may be unavailable.",
                "સુરક્ષા માહિતી લોડ થઈ નથી. સ્ટેજિંગ સક્રિયકરણ અથવા નેટવર્ક ઉપલબ્ધ ન હોઈ શકે."), onRefresh)
            if (notice.isNotEmpty()) Text(notice, color = KmcInk)
            if (truncated) Text(bilingual(gu,
                "Only the first 30 records per direction are shown.",
                "દરેક દિશામાં પ્રથમ ૩૦ નોંધો બતાવવામાં આવી છે."), color = KmcMuted)
            if (!loading && rows.isEmpty()) PageNotice(bilingual(gu,
                "No safety requests yet.", "હજી કોઈ સુરક્ષા વિનંતી નથી."))
            rows.forEach { row ->
                Panel {
                    Heading(if (row.direction == "incoming")
                        bilingual(gu, "Person requesting to track me", "મને ટ્રેક કરવા માંગતી વ્યક્તિ")
                        else bilingual(gu, "Person I requested to track", "જેમને ટ્રેક કરવા મેં મંજૂરી માગી છે"))
                    Detail(bilingual(gu, "Member ID", "સભ્ય ID"), row.memberId)
                    val status = when (row.status) {
                        "pending" -> bilingual(gu, "Awaiting consent", "મંજૂરી બાકી")
                        "accepted" -> bilingual(gu, "Accepted", "મંજૂર")
                        "rejected" -> bilingual(gu, "Rejected", "નામંજૂર")
                        "revoked" -> bilingual(gu, "Access revoked", "પ્રવેશ રદ")
                        else -> bilingual(gu, "Expired", "સમાપ્ત")
                    }
                    Detail(bilingual(gu, "Consent", "મંજૂરી"), status)
                    if (row.direction == "outgoing" && row.status == "accepted") {
                        row.signal?.let { kind ->
                            Detail(bilingual(gu, "Last status (expires after 12h)", "છેલ્લી સ્થિતિ (૧૨ કલાક પછી સમાપ્ત)"),
                                if (kind == "HELP") bilingual(gu, "Asked for help", "મદદ માંગી")
                                else bilingual(gu, "Safe", "સુરક્ષિત"))
                        }
                    }
                    if (row.direction == "incoming" && row.status == "pending") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !busy, onClick = { onDecide(row, true) }) {
                                Text(bilingual(gu, "Accept", "મંજૂર"))
                            }
                            OutlinedButton(enabled = !busy, onClick = { onDecide(row, false) }) {
                                Text(bilingual(gu, "Reject", "નામંજૂર"))
                            }
                        }
                    }
                    if (row.status in setOf("pending", "accepted")) {
                        OutlinedButton(enabled = !busy, onClick = { onRevoke(row) }) {
                            Text(bilingual(gu, "Withdraw / revoke", "પાછું લો / રદ કરો"))
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Safety - English")
@Composable
private fun EnglishPreview() = SafetyUi(false, "", emptyList(), false, false, false,
    false, "", false, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})

@Preview(showBackground = true, name = "Safety - Gujarati")
@Composable
private fun GujaratiPreview() = SafetyUi(true, "", emptyList(), false, false, false,
    false, "", false, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})
```

---

## `functions/admin_roles.js`

```javascript
"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, FieldPath} = require("firebase-admin/firestore");
const {activePrivacyOwner} = require("./member_privacy_policy");
const {createAdminStepUp} = require("./admin_step_up");
const {FOUNDER, adminStagingAllowed, authorizedAdmin} = require("./admin_desk_policy");
const {parseProposal, parseDecision, parseQueue, authorityCanManage,
  sameScope, projection} = require("./admin_roles_policy");

const AUTHORITY = "enterpriseAdminAuthorityV2";
const PROPOSALS = "enterpriseAdminProposalsV2";
const AUDIT = "enterpriseAdminAuditV2";
const RATE_LIMITS = "enterpriseAdminRequestLimitsV2";
const MAX_DAILY_PROPOSALS = 10;
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 60,
  maxInstances: 3, enforceAppCheck: true};

function error(code, message) {return new HttpsError(code, message);}
function stamp() {return new Date().toISOString();}
function baseAudit(row, action, uid) {
  return {requestId: row.requestId, kind: row.kind, action, actorUid: uid,
    proposerUid: row.proposerUid, targetUid: row.targetUid,
    targetMemberId: row.targetMemberId, role: row.role, scope: row.scope,
    timestamp: stamp()};
}
function equalTarget(a, b) {
  return !!a && a.memberId === b.targetMemberId && a.role === b.role &&
    sameScope(a, b.scope) && a.uid === b.targetUid;
}

function createAdminRoleCallables({db = getFirestore(), auth = getAuth(), otp = createAdminStepUp({db, auth})} = {}) {
  const roles = db.collection(AUTHORITY);
  const proposals = db.collection(PROPOSALS);
  const audits = db.collection(AUDIT);

  async function actorFor(uid) {
    if (!uid) throw error("unauthenticated", "Sign-in required.");
    const [user, profile, assignment] = await Promise.all([
      auth.getUser(uid).catch(() => null), db.collection("users").doc(uid).get(), roles.doc(uid).get()
    ]);
    if (!authorizedAdmin(uid, user, profile.data(), assignment.data()))
      throw error("permission-denied", "Active administrator authorization required.");
    return {uid, user, profile: profile.data(), role: assignment.data()};
  }

  async function findTarget(memberId) {
    const snap = await db.collection("users").where("memberId", "==", memberId).limit(2).get();
    if (snap.docs.length !== 1) throw error("failed-precondition", "Unique activated member not found.");
    const doc = snap.docs[0];
    const authUser = await auth.getUser(doc.id).catch(() => null);
    if (!activePrivacyOwner(doc.id, doc.data(), authUser) || doc.data().memberId !== memberId ||
        memberId === FOUNDER) throw error("failed-precondition", "Target account is not eligible.");
    return {uid: doc.id, user: authUser};
  }

  async function propose(request) {
    if (!adminStagingAllowed(process.env))
      throw error("failed-precondition", "Admin management is disabled outside staging.");
    const input = parseProposal(request.data);
    if (!input) throw error("invalid-argument", "Invalid appointment request.");
    const actor = await actorFor(request.auth?.uid);
    if (!authorityCanManage(actor.role, input.role, input.scope) ||
        actor.profile.memberId === input.targetMemberId)
      throw error("permission-denied", "Role or scope is outside your authority.");
    const verifiedOtp = await otp.prepareProof(actor.uid, "propose", request.data.stepUp, actor);
    const target = await findTarget(input.targetMemberId);
    const requestRef = proposals.doc(input.requestId);
    const targetRef = roles.doc(target.uid);
    const auditRef = audits.doc();
    const day = stamp().slice(0, 10);
    const rateRef = db.collection(RATE_LIMITS).doc(`${actor.uid}_${day}`);
    let replay = false;
    await db.runTransaction(async tx => {
      const [requestSnap, actorSnap, actorProfile, targetSnap, targetProfile, rateSnap] = await Promise.all([
        tx.get(requestRef), tx.get(roles.doc(actor.uid)),
        tx.get(db.collection("users").doc(actor.uid)), tx.get(targetRef),
        tx.get(db.collection("users").doc(target.uid)), tx.get(rateRef)
      ]);
      // Consume a one-use phone proof in the SAME transaction as the proposal.
      // Idempotent replay must not consume a second challenge.
      // Recheck the authoritative role and target identity inside the transaction.
      if (!authorizedAdmin(actor.uid, actor.user, actorProfile.data(), actorSnap.data()) ||
          !authorityCanManage(actorSnap.data(), input.role, input.scope) ||
          !activePrivacyOwner(target.uid, targetProfile.data(), target.user) ||
          targetProfile.data()?.memberId !== input.targetMemberId)
        throw error("permission-denied", "Authority changed; retry after refreshing.");
      const current = targetSnap.data();
      if (requestSnap.exists) {
        const old = requestSnap.data();
        if (old.proposerUid === actor.uid && old.targetUid === target.uid &&
            old.kind === input.kind && old.role === input.role &&
            old.targetMemberId === input.targetMemberId && sameScope(old.scope, input.scope)) {
          replay = true; return;
        }
        throw error("already-exists", "Request ID already used for a different action.");
      }
      await verifiedOtp.consume(tx, actorProfile.data());
      if ((rateSnap.data()?.count || 0) >= MAX_DAILY_PROPOSALS)
        throw error("resource-exhausted", "Daily administrator request limit reached.");
      if (input.kind === "grant") {
        if (current && !["revoked"].includes(current.status))
          throw error("failed-precondition", "Target already has an active or pending authority.");
      } else if (!current || current.status !== "active" ||
          !equalTarget(current, {targetUid: target.uid, targetMemberId: input.targetMemberId,
            role: input.role, scope: input.scope}) || current.protectedFounder) {
        throw error("failed-precondition", "The target role or scope has changed.");
      }
      const proposal = {...input, proposerUid: actor.uid, targetUid: target.uid,
        status: "pending", createdAt: stamp()};
      tx.create(requestRef, proposal);
      tx.create(auditRef, baseAudit(proposal, "proposed", actor.uid));
      tx.set(rateRef, {count:(rateSnap.data()?.count || 0) + 1,
        ownerUid:actor.uid, day, updatedAt:stamp()});
    });
    return {requestId: input.requestId, status: replay ? "existing" : "pending"};
  }

  async function list(request) {
    if (!adminStagingAllowed(process.env))
      throw error("failed-precondition", "Admin management is disabled outside staging.");
    const input = parseQueue(request.data);
    if (!input) throw error("invalid-argument", "Invalid queue request.");
    const actor = await actorFor(request.auth?.uid);
    if (actor.role.role === "subadmin") throw error("permission-denied", "Approver role required.");
    let query = proposals.where("status", "==", "pending").orderBy(FieldPath.documentId());
    if (input.cursor) query = query.startAfter(input.cursor);
    const snap = await query.limit(40).get();
    const result = [];
    let last = "";
    for (const doc of snap.docs) {
      last = doc.id;
      const row = doc.data();
      if (row.proposerUid === actor.uid || row.targetUid === actor.uid ||
          !authorityCanManage(actor.role, row.role, row.scope)) continue;
      result.push(projection(row));
      if (result.length === input.limit) break;
    }
    return {records: result, cursor: last && (result.length === input.limit ||
      snap.docs.length === 40) ? last : null};
  }

  async function decide(request) {
    if (!adminStagingAllowed(process.env))
      throw error("failed-precondition", "Admin management is disabled outside staging.");
    const input = parseDecision(request.data);
    if (!input) throw error("invalid-argument", "Invalid approval request.");
    const actor = await actorFor(request.auth?.uid);
    const verifiedOtp = await otp.prepareProof(actor.uid, "decide", request.data.stepUp, actor);
    const ref = proposals.doc(input.requestId);
    const initial = (await ref.get()).data();
    if (!initial) throw error("not-found", "No pending request.");
    if (initial.targetMemberId === FOUNDER || initial.targetUid === actor.uid ||
        initial.proposerUid === actor.uid ||
        !authorityCanManage(actor.role, initial.role, initial.scope))
      throw error("permission-denied", "Independent second approver required.");
    // Only a matching, eligible current account can receive privileges.
    const targetUser = await auth.getUser(initial.targetUid).catch(() => null);
    const targetProfile = (await db.collection("users").doc(initial.targetUid).get()).data();
    if (initial.kind === "grant" &&
        (!activePrivacyOwner(initial.targetUid, targetProfile, targetUser) ||
          targetProfile.memberId !== initial.targetMemberId))
      throw error("failed-precondition", "Target verification has changed.");
    const proposerUser = initial.proposerUid && initial.proposerUid !== actor.uid ?
      await auth.getUser(initial.proposerUid).catch(() => null) : null;
    let state = "";
    await db.runTransaction(async tx => {
      const [proposedSnap, actorSnap, actorProfileSnap, proposerSnap, proposerProfileSnap,
        targetSnap, targetProfileSnap] = await Promise.all([
        tx.get(ref), tx.get(roles.doc(actor.uid)),
        tx.get(db.collection("users").doc(actor.uid)),
        tx.get(roles.doc(initial.proposerUid)),
        tx.get(db.collection("users").doc(initial.proposerUid)),
        tx.get(roles.doc(initial.targetUid)),
        tx.get(db.collection("users").doc(initial.targetUid))
      ]);
      const p = proposedSnap.data();
      if (!p || p.targetMemberId === FOUNDER || p.proposerUid === actor.uid ||
          p.targetUid === actor.uid || !authorizedAdmin(actor.uid, actor.user, actorProfileSnap.data(), actorSnap.data()) ||
          !authorityCanManage(actorSnap.data(), p.role, p.scope))
        throw error("permission-denied", "Administrator or scope is no longer eligible.");
      if (p.targetUid !== initial.targetUid || p.kind !== initial.kind ||
          p.role !== initial.role || !sameScope(p.scope, initial.scope))
        throw error("aborted", "Request was modified.");
      if (p.status !== "pending") {
        if (p.status === "approved" && p.decidedBy === actor.uid && input.decision === "approve") {
          // External Auth provisioning retries must ALSO consume a new OTP.
          await verifiedOtp.consume(tx, actorProfileSnap.data());
          state = "retry"; return;
        }
        throw error("failed-precondition", "Request already decided.");
      }
      if (input.decision === "approve" &&
          (!authorizedAdmin(p.proposerUid, proposerUser, proposerProfileSnap.data(),
            proposerSnap.data()) || !authorityCanManage(proposerSnap.data(), p.role, p.scope)))
        throw error("failed-precondition", "Requestor no longer has authority.");
      if (p.kind === "grant") {
        if (targetSnap.exists && targetSnap.data().status !== "revoked")
          throw error("failed-precondition", "Target already has an appointment.");
        if (!activePrivacyOwner(p.targetUid, targetProfileSnap.data(), targetUser) ||
            targetProfileSnap.data()?.memberId !== p.targetMemberId)
          throw error("failed-precondition", "Target account changed.");
      } else if (!targetSnap.exists || targetSnap.data().status !== "active" ||
          !equalTarget(targetSnap.data(), p) || targetSnap.data().protectedFounder) {
        throw error("failed-precondition", "Target authority changed.");
      }
      await verifiedOtp.consume(tx, actorProfileSnap.data());
      const auditRef = audits.doc();
      tx.update(ref, {status: input.decision === "approve" ? "approved" : "rejected",
        decidedBy: actor.uid, decidedAt: stamp()});
      tx.create(auditRef, baseAudit(p, input.decision, actor.uid));
      if (input.decision === "approve") {
        if (p.kind === "grant") {
          tx.set(roles.doc(p.targetUid), {uid:p.targetUid, memberId:p.targetMemberId,
            role:p.role, ...p.scope, protectedFounder:false, status:"provisioning",
            pendingRequestId:p.requestId, updatedAt:stamp()});
        } else {
          // Backend denial takes effect before external Auth claim cleanup.
          tx.update(roles.doc(p.targetUid), {status:"revoked", updatedAt:stamp(),
            revokedBy:actor.uid, lastRequestId:p.requestId, claimCleanupPending:true});
        }
      }
      state = "decided";
    });
    if (input.decision === "reject") return {status:"rejected"};
    const p = (await ref.get()).data();
    const authorityRef = roles.doc(p.targetUid);
    const current = (await authorityRef.get()).data();
    if (p.kind === "grant") {
      if (current?.lastRequestId === p.requestId && current.status === "active")
        return {status:"active"};
      if (current?.pendingRequestId !== p.requestId || current.status !== "provisioning")
        throw error("failed-precondition", "Provisioning must be reconciled securely.");
      const freshUser = await auth.getUser(p.targetUid).catch(() => null);
      const freshProfile = (await db.collection("users").doc(p.targetUid).get()).data();
      if (!activePrivacyOwner(p.targetUid, freshProfile, freshUser) ||
          freshProfile.memberId !== p.targetMemberId)
        throw error("failed-precondition", "Target lost verified eligibility; provisioning stays inactive.");
      await auth.setCustomUserClaims(p.targetUid, {...(freshUser.customClaims || {}),
        communityAdminDeskV2:true});
      await db.runTransaction(async tx => {
        const [roleSnap, profileSnap, proposalSnap] = await Promise.all([
          tx.get(authorityRef), tx.get(db.collection("users").doc(p.targetUid)), tx.get(ref)
        ]);
        const r = roleSnap.data();
        if (!r || r.status !== "provisioning" || r.pendingRequestId !== p.requestId ||
            !activePrivacyOwner(p.targetUid, profileSnap.data(), freshUser) ||
            profileSnap.data()?.memberId !== p.targetMemberId || proposalSnap.data()?.status !== "approved")
          throw error("failed-precondition", "Target changed during activation.");
        tx.update(authorityRef, {status:"active", pendingRequestId:null,
          lastRequestId:p.requestId, updatedAt:stamp()});
        tx.create(audits.doc(), baseAudit(p, "activated", actor.uid));
      });
      return {status:"active"};
    }
    if (current?.status !== "revoked" || current.lastRequestId !== p.requestId)
      throw error("failed-precondition", "Revocation state changed.");
    const freshUser = await auth.getUser(p.targetUid).catch(() => null);
    if (freshUser) {
      const claims = {...(freshUser.customClaims || {})};
      delete claims.communityAdminDeskV2;
      try {await auth.setCustomUserClaims(p.targetUid, claims);}
      catch (_) {return {status:"revoked", claimCleanup:"pending"};}
    }
    await db.runTransaction(async tx => {
      const snap = await tx.get(authorityRef);
      if (snap.data()?.status === "revoked" && snap.data()?.lastRequestId === p.requestId) {
        tx.update(authorityRef, {claimCleanupPending:false, updatedAt:stamp()});
        tx.create(audits.doc(), baseAudit(p, "claim-cleanup-complete", actor.uid));
      }
    });
    return {status:"revoked", claimCleanup:"complete"};
  }

  return {propose: onCall(OPTIONS, propose), list: onCall(OPTIONS, list),
    decide: onCall(OPTIONS, decide)};
}

module.exports = {createAdminRoleCallables};
```

---

## `functions/admin_roles.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const policy = require("./admin_roles_policy");
const {FOUNDER} = require("./admin_desk_policy");

const U = {founder:"founder-uid-001", master:"master-uid-011", admin:"admin-uid-002",
  admin2:"admin-uid-020", sub:"subadmin-uid-003", user:"normal-uid-010"};
const M = {founder:FOUNDER, master:"23456780", admin:"23456781",admin2:"23456782",
  sub:"23456783",user:"23456784"};
const SC = {level:"taluka",samaj:"A",taluka:"Bhuj",cityVillage:""};
const VILLAGE = {level:"village",samaj:"A",taluka:"Bhuj",cityVillage:"Madhapar"};
const SCOPE_ALL = {level:"community",samaj:"",taluka:"",cityVillage:""};
const role = (uid, title, scope) => ({uid,memberId:M[Object.keys(U).find(k=>U[k]===uid)],
  role:title,...scope,protectedFounder:uid===U.founder,status:"active"});
const uuid = (n=1) => `bbbbbbbb-bbbb-4bbb-8bbb-${String(n).padStart(12,"0")}`;
const STEP_UP = {challengeId:"a".repeat(48),phoneIdToken:"t".repeat(200)};
const request = (n, kind, targetKey, title, scope) => ({requestId:uuid(n),kind,
  targetMemberId:M[targetKey],role:title,scope,stepUp:STEP_UP});

function mockApi() {
  class HttpsError extends Error {constructor(code,message) {super(message);this.code=code;}}
  const orig = Module._load;
  Module._load = function(id,parent,main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_,fn) => fn,HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("Inject auth");}};
    if (id === "firebase-admin/firestore") return {getFirestore:()=>{throw Error("Inject db");},
      FieldPath:{documentId:()=>"__name__"}};
    return orig.call(this,id,parent,main);
  };
  try {delete require.cache[require.resolve("./admin_roles")];return require("./admin_roles");}
  finally {Module._load=orig;}
}
const api=mockApi();

function fixture() {
  const docs=new Map();const accounts=new Map(); let autoId=0;
  const profile = (key) => ({uid:U[key],memberId:M[key],mobile:"9876543210",
    accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true});
  for (const key of Object.keys(U)) {
    docs.set(`users/${U[key]}`,profile(key));
    accounts.set(U[key],{uid:U[key],email:`${M[key]}@kutchmuslim.com`,
      phoneNumber:"+919876543210",disabled:false,customClaims:key==="user"?{}:{communityAdminDeskV2:true}});
  }
  const authorities={founder:role(U.founder,"master",SCOPE_ALL),master:role(U.master,"master",SC),
    admin:role(U.admin,"admin",SC),admin2:role(U.admin2,"admin",SC),
    sub:role(U.sub,"subadmin",VILLAGE)};
  Object.values(authorities).forEach(a=>docs.set(`enterpriseAdminAuthorityV2/${a.uid}`,a));
  const snapshot=(id)=>({id:id.split("/").at(-1),exists:docs.has(id),data:()=>docs.get(id)});
  const ref=(path)=>({path, id:path.split("/").at(-1),get:async()=>snapshot(path)});
  const query=(name,filters=[],after="",take=100)=>({
    where:(field,op,val)=> {assert.equal(op,"==");return query(name,[...filters,[field,val]],after,take);},
    orderBy:()=>query(name,filters,after,take),
    startAfter:v=>query(name,filters,v,take),limit:n=>query(name,filters,after,n),
    get:async()=>({docs:[...docs].filter(([path,row])=>path.startsWith(`${name}/`) &&
      path.slice(name.length+1)>after && filters.every(([key,val])=>row[key]===val))
      .sort(([x],[y])=>x.localeCompare(y)).slice(0,take).map(([p])=>snapshot(p))})
  });
  const db={collection:name=>({doc:id=>ref(`${name}/${id || `generated-${++autoId}`}`),
    where:(field,op,value)=>query(name).where(field,op,value)}),
  runTransaction:async fn=>{
    const writes=[]; const tx={get:async r=>snapshot(r.path),
      create:(r,row)=>writes.push(()=>{if(docs.has(r.path)) throw Error("exists");docs.set(r.path,{...row});}),
      set:(r,row)=>writes.push(()=>docs.set(r.path,{...row})),
      update:(r,patch)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...patch}))};
    const result=await fn(tx);for(const w of writes) w();return result;
  }};
  const auth={getUser:async uid=>{
    if(!accounts.has(uid))throw Error("unknown user");return {...accounts.get(uid)};
  },setCustomUserClaims:async(uid,claims)=>{
    if(auth.failNext){auth.failNext=false;throw Error("Transient Auth outage");}
    accounts.set(uid,{...accounts.get(uid),customClaims:claims});
  }};
  const otp={prepareProof:async()=>({consume:async()=>{}})};
  const callables=api.createAdminRoleCallables({db,auth,otp});
  const call=(name,key,data)=>callables[name]({auth:key?{uid:U[key]}:null,
    data:name==="decide"?{...data,stepUp:data.stepUp || STEP_UP}:data});
  return {docs,accounts,auth,call,profile};
}
const original=Object.fromEntries(["GCLOUD_PROJECT","KMC_ENABLE_ADMIN_DESK_V2",
  "KMC_ADMIN_STAGING_PROJECT_ID"].map(n=>[n,process.env[n]]));
process.env.GCLOUD_PROJECT="kmc-private-staging";
process.env.KMC_ADMIN_STAGING_PROJECT_ID="kmc-private-staging";
process.env.KMC_ENABLE_ADMIN_DESK_V2="true";
process.on("exit",()=>Object.entries(original).forEach(([k,v])=>v===undefined?
  delete process.env[k]:process.env[k]=v));

const fails=(promise,code)=>assert.rejects(promise,e=>e.code===code);
test("validators forbid founder, scope spoofing and injected keys",()=>{
  assert.equal(policy.parseProposal(request(1,"grant","user","subadmin",VILLAGE))?.kind,"grant");
  assert.equal(policy.parseProposal(request(1,"grant","founder","master",SCOPE_ALL)),null);
  assert.equal(policy.parseProposal({...request(1,"grant","user","subadmin",VILLAGE),uid:U.user}),null);
  assert.equal(policy.parseProposal(request(1,"grant","user","admin",{...SC,samaj:""})),null);
  assert.equal(policy.parseDecision({requestId:uuid(1),decision:"approve",force:true}),null);
  assert.equal(policy.parseQueue({limit:11}),null);
  assert.equal(policy.parseProposal({...request(1,"grant","user","subadmin",VILLAGE),stepUp:undefined}),null);
  assert.equal(policy.parseDecision({requestId:uuid(1),decision:"approve"}),null);
});
test("admin can propose only subadmin inside scope",async()=>{
  const {call}=fixture();
  await fails(call("propose","admin",request(1,"grant","user","master",SCOPE_ALL)),"permission-denied");
  await fails(call("propose","admin",request(1,"grant","user","subadmin",
    {...VILLAGE,taluka:"Mandvi"})),"permission-denied");
  await fails(call("propose","sub",request(1,"grant","user","subadmin",VILLAGE)),"permission-denied");
  const result=await call("propose","admin",request(1,"grant","user","subadmin",VILLAGE));
  assert.equal(result.status,"pending");
});
test("no anonymous, disabled, unverifiable or cross-scope appointments",async()=>{
  const f=fixture();const d=request(2,"grant","user","subadmin",VILLAGE);
  await fails(f.call("propose",null,d),"unauthenticated");
  f.accounts.set(U.admin,{...f.accounts.get(U.admin),disabled:true});
  await fails(f.call("propose","admin",d),"permission-denied");
  f.accounts.set(U.admin,{...f.accounts.get(U.admin),disabled:false});
  f.docs.set(`users/${U.user}`,{...f.profile("user"),phoneOwnershipVerified:false});
  await fails(f.call("propose","admin",d),"failed-precondition");
});
test("proposal replay is idempotent, changes with same request ID rejected",async()=>{
  const f=fixture();const d=request(3,"grant","user","subadmin",VILLAGE);
  assert.equal((await f.call("propose","admin",d)).status,"pending");
  assert.equal((await f.call("propose","admin",d)).status,"existing");
  await fails(f.call("propose","admin",{...d,kind:"revoke"}),"already-exists");
  assert.equal([...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length,1);
});
test("requestor cannot approve; independent approver activates and audits",async()=>{
  const f=fixture();const d=request(4,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  await fails(f.call("decide","admin",{requestId:d.requestId,decision:"approve"}),"permission-denied");
  await fails(f.call("decide","user",{requestId:d.requestId,decision:"approve"}),"permission-denied");
  const pending=await f.call("list","admin2",{limit:10});
  assert.equal(pending.records.length,1);
  assert.equal(JSON.stringify(pending).includes(U.user),false);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"})).status,"active");
  assert.equal(f.docs.get(`enterpriseAdminAuthorityV2/${U.user}`).status,"active");
  assert.equal(f.accounts.get(U.user).customClaims.communityAdminDeskV2,true);
  assert.equal([...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length,3);
});
test("rejection does not grant access; replay not approved twice",async()=>{
  const f=fixture();const d=request(5,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"reject"})).status,"rejected");
  assert.equal(f.docs.has(`enterpriseAdminAuthorityV2/${U.user}`),false);
  await fails(f.call("decide","master",{requestId:d.requestId,decision:"approve"}),"failed-precondition");
});
test("Auth outage leaves provisioning role inaccessible and retryable",async()=>{
  const f=fixture();const d=request(6,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);f.auth.failNext=true;
  await assert.rejects(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}));
  assert.equal(f.docs.get(`enterpriseAdminAuthorityV2/${U.user}`).status,"provisioning");
  assert.equal(f.accounts.get(U.user).customClaims.communityAdminDeskV2,undefined);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"})).status,"active");
});
test("revoke needs two people and immediately disables authority",async()=>{
  const f=fixture();const d=request(7,"revoke","sub","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"})).status,"revoked");
  assert.equal(f.docs.get(`enterpriseAdminAuthorityV2/${U.sub}`).status,"revoked");
  assert.equal(f.accounts.get(U.sub).customClaims.communityAdminDeskV2,undefined);
  await fails(f.call("list","sub",{limit:10}),"permission-denied");
});
test("failed Auth revocation still fails closed on server",async()=>{
  const f=fixture();const d=request(8,"revoke","sub","subadmin",VILLAGE);
  await f.call("propose","admin",d); f.auth.failNext=true;
  assert.deepEqual(await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),
    {status:"revoked",claimCleanup:"pending"});
  await fails(f.call("list","sub",{limit:10}),"permission-denied");
});
test("founder and self-approval protected even when profiles tampered",async()=>{
  const f=fixture();
  await fails(f.call("propose","master",request(9,"revoke","founder","master",SCOPE_ALL)),"invalid-argument");
  const d=request(10,"revoke","admin2","admin",SC);
  await f.call("propose","master",d);
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"permission-denied");
});
test("staging guard hard-disables live production regardless of feature flag",async()=>{
  const f=fixture();const old=process.env.GCLOUD_PROJECT;
  try {process.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
    await fails(f.call("propose","founder",request(11,"grant","user","subadmin",VILLAGE)),"failed-precondition");
    await fails(f.call("decide","founder",{requestId:uuid(11),decision:"approve"}),"failed-precondition");
  } finally {process.env.GCLOUD_PROJECT=old;}
});

test("daily server-side proposal budget blocks repeated account enumeration", async () => {
  const f = fixture();
  for (let n = 100; n < 110; n++) {
    assert.equal((await f.call("propose", "admin", request(n,"grant","user","subadmin",VILLAGE))).status,"pending");
  }
  await fails(f.call("propose", "admin", request(110,"grant","user","subadmin",VILLAGE)),
    "resource-exhausted");
  assert.equal((await f.call("propose", "admin", request(100,"grant","user","subadmin",VILLAGE))).status,"existing");
});
test("stale approver profile blocks approval even when the role document remains active", async () => {
  const f=fixture();const d=request(120,"grant","user","subadmin",VILLAGE);
  await f.call("propose", "admin", d);
  f.docs.set(`users/${U.admin2}`, {...f.profile("admin2"),suspended:true});
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"permission-denied");
  assert.equal(f.docs.get(`enterpriseAdminProposalsV2/${d.requestId}`).status,"pending");
});
test("stale target phone ownership blocks appointment before writing privileges", async () => {
  const f=fixture();const d=request(121,"grant","user","subadmin",VILLAGE);
  await f.call("propose", "admin", d);
  f.docs.set(`users/${U.user}`, {...f.profile("user"), phoneOwnershipVerified:false});
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"failed-precondition");
  assert.equal(f.docs.has(`enterpriseAdminAuthorityV2/${U.user}`),false);
});
test("replaying an activated approval is safe and does not append duplicate audits",async()=>{
  const f=fixture();const d=request(122,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"});
  const before=[...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length;
  assert.deepEqual(await f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),
    {status:"active"});
  assert.equal([...f.docs.keys()].filter(x=>x.startsWith("enterpriseAdminAuditV2/")).length,before);
});

test("revoked proposer cannot have stale requests approved later", async()=>{
  const f=fixture();const d=request(130,"grant","user","subadmin",VILLAGE);
  await f.call("propose","admin",d);
  f.docs.set(`enterpriseAdminAuthorityV2/${U.admin}`,
    {...f.docs.get(`enterpriseAdminAuthorityV2/${U.admin}`),status:"revoked"});
  await fails(f.call("decide","admin2",{requestId:d.requestId,decision:"approve"}),"failed-precondition");
  assert.equal(f.docs.has(`enterpriseAdminAuthorityV2/${U.user}`),false);
  assert.equal((await f.call("decide","admin2",{requestId:d.requestId,decision:"reject"})).status,"rejected");
});
```

---

## `functions/admin_roles_policy.js`

```javascript
"use strict";

const {FOUNDER, validScope, withinScope} = require("./admin_desk_policy");
const {parseStepUp} = require("./admin_step_up_policy");

const REQUEST_ID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MEMBER_ID = /^[0-9]{8}$/;
const ALLOWED_ROLES = new Set(["master", "admin", "subadmin"]);
const SCOPE_KEYS = ["level", "samaj", "taluka", "cityVillage"];

function exact(raw, names) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === names.length &&
    Object.keys(raw).every(key => names.includes(key));
}

function parseProposal(raw) {
  if (!exact(raw, ["requestId", "kind", "targetMemberId", "role", "scope", "stepUp"]) ||
    !parseStepUp(raw.stepUp) ||
    !REQUEST_ID.test(raw.requestId) || !["grant", "revoke"].includes(raw.kind) ||
    !MEMBER_ID.test(raw.targetMemberId) || raw.targetMemberId === FOUNDER ||
    !ALLOWED_ROLES.has(raw.role) || !exact(raw.scope, SCOPE_KEYS)) return null;
  const scope = Object.fromEntries(SCOPE_KEYS.map(key => [key, raw.scope[key]]));
  if (!validScope(scope)) return null;
  return {...raw, scope};
}

function parseDecision(raw) {
  if (!exact(raw, ["requestId", "decision", "stepUp"]) || !parseStepUp(raw.stepUp) ||
    !REQUEST_ID.test(raw.requestId) ||
    !["approve", "reject"].includes(raw.decision)) return null;
  return {...raw};
}

function parseQueue(raw) {
  if (!raw || typeof raw !== "object" || Array.isArray(raw) ||
    Object.keys(raw).some(key => !["cursor", "limit"].includes(key))) return null;
  const limit = raw.limit ?? 10;
  const cursor = raw.cursor ?? "";
  if (!Number.isInteger(limit) || limit < 1 || limit > 10 ||
    typeof cursor !== "string" || (cursor && !REQUEST_ID.test(cursor))) return null;
  return {limit, cursor};
}

function authorityCanManage(actor, role, scope) {
  if (!actor || actor.status !== "active" || !validScope(actor) ||
    !ALLOWED_ROLES.has(role) || !validScope(scope) || !withinScope(actor, scope)) return false;
  if (actor.role === "master") return true;
  return actor.role === "admin" && role === "subadmin";
}

function sameScope(a, b) {return SCOPE_KEYS.every(key => a?.[key] === b?.[key]);}

function projection(row) {
  return {requestId: row.requestId, kind: row.kind, status: row.status,
    targetMemberId: row.targetMemberId, role: row.role,
    level: row.scope.level, samaj: row.scope.samaj, taluka: row.scope.taluka,
    cityVillage: row.scope.cityVillage};
}

module.exports = {REQUEST_ID, parseProposal, parseDecision, parseQueue,
  authorityCanManage, sameScope, projection};
```

---

## `functions/admin_step_up.js`

```javascript
"use strict";

const {randomBytes} = require("node:crypto");
const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {adminStagingAllowed, authorizedAdmin} = require("./admin_desk_policy");
const P = require("./admin_step_up_policy");

const CHALLENGES = "enterpriseAdminOtpChallengesV2";
const LIMITS = "enterpriseAdminOtpLimitsV2";
const OPTIONS = {region: "asia-south1", enforceAppCheck: true,
  memory: "256MiB", timeoutSeconds: 30, maxInstances: 3};
function fail(code, message) {throw new HttpsError(code, message);}

// Use the Admin SDK, not a client-supplied "otpComplete" boolean.
// A separate FirebaseAuth phone sign-in must yield a token for the SAME UID
// as the password-authenticated admin. If the phone is not linked, fail closed.
function createAdminStepUp({db = getFirestore(), auth = getAuth(), env = process.env,
  now = () => Date.now(), newId = () => randomBytes(24).toString("hex")} = {}) {
  async function actor(uid) {
    if (!uid) fail("unauthenticated", "Sign in required.");
    const [user, profile, authority] = await Promise.all([
      auth.getUser(uid).catch(() => null), db.collection("users").doc(uid).get(),
      db.collection("enterpriseAdminAuthorityV2").doc(uid).get()
    ]);
    if (!authorizedAdmin(uid, user, profile.data(), authority.data()) ||
        authority.data()?.role === "subadmin" ||
        !/^\+91[0-9]{10}$/.test(user?.phoneNumber || "") ||
        user.phoneNumber !== `+91${profile.data()?.mobile}`)
      fail("permission-denied", "Verified, linked administrator phone required.");
    return {user, profile: profile.data()};
  }
  async function begin(request) {
    if (!adminStagingAllowed(env)) fail("failed-precondition", "Admin OTP disabled outside staging.");
    const data = P.parseBegin(request.data);
    if (!data) fail("invalid-argument", "Invalid OTP action.");
    const uid = request.auth?.uid;
    await actor(uid);
    const created = now();
    const challengeId = newId();
    const ref = db.collection(CHALLENGES).doc(challengeId);
    const limitRef = db.collection(LIMITS).doc(uid);
    await db.runTransaction(async tx => {
      const [challenge, limit] = await Promise.all([tx.get(ref), tx.get(limitRef)]);
      if (challenge.exists) fail("already-exists", "Challenge collision.");
      const row = limit.data() || {};
      const startMs = Number.isFinite(row.startMs) && created - row.startMs < 86400000 ? row.startMs : created;
      const count = startMs === row.startMs ? Number(row.count || 0) + 1 : 1;
      if (count > 20) fail("resource-exhausted", "Daily OTP attempts exhausted.");
      tx.set(limitRef, {ownerUid: uid, startMs, count,
        expireAt: Timestamp.fromMillis(startMs + 86400000)});
      tx.create(ref, {uid, action: data.action, status: "issued",
        createdAtMs: created, expiresAtMs: created + P.PROOF_LIFETIME_MS,
        expireAt: Timestamp.fromMillis(created + 86400000)});
    });
    return {challengeId, expiresInSeconds: 300};
  }
  async function prepareProof(uid, action, raw, account) {
    if (!adminStagingAllowed(env)) fail("failed-precondition", "Admin OTP disabled outside staging.");
    const parsed = P.parseStepUp(raw);
    if (!parsed) fail("unauthenticated", "Fresh phone OTP is required.");
    let token;
    try {token = await auth.verifyIdToken(parsed.phoneIdToken, true);}
    catch (_) {fail("unauthenticated", "Phone verification expired or invalid.");}
    const ref = db.collection(CHALLENGES).doc(parsed.challengeId);
    // The proof may be read outside the transaction for early rejection, but
    // the actual challenge is consumed INSIDE the role mutation transaction.
    const snapshot = await ref.get();
    if (!P.challengeActive(snapshot.data(), uid, action, now()) ||
        !P.verifiedPhoneProof({token, uid, authUser: account.user,
          profile: account.profile, createdAtMs: snapshot.data().createdAtMs, now: now()}))
      fail("permission-denied", "Phone OTP proof does not match this administrator and action.");
    return {async consume(tx, currentProfile = account.profile) {
      const check = (await tx.get(ref)).data();
      if (!P.challengeActive(check, uid, action, now()) ||
          !P.verifiedPhoneProof({token, uid, authUser: account.user,
            profile: currentProfile, createdAtMs: check.createdAtMs, now: now()}))
        fail("permission-denied", "OTP challenge expired or was already used.");
      tx.update(ref, {status: "consumed", consumedAtMs: now()});
    }};
  }
  return {begin: onCall(OPTIONS, begin), prepareProof};
}
module.exports = {createAdminStepUp, CHALLENGES, LIMITS};
```

---

## `functions/admin_step_up.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const uid = "admin-user-0010000";
const mobile = "9876543210";
const millis = 1_900_000_000_000;
const id = "a".repeat(48);
function load() {
  const old = Module._load;
  class HttpsError extends Error {constructor(code, message) {super(message);this.code=code;}}
  Module._load = function(name, parent, main) {
    if(name === "firebase-functions/v2/https")return {onCall:(_,fn)=>fn,HttpsError};
    if(name === "firebase-admin/auth")return {getAuth:()=>{throw Error("auth injected")}};
    if(name === "firebase-admin/firestore")return {getFirestore:()=>{throw Error("db injected")},
      Timestamp:{fromMillis:ms=>({ms})}};
    return old.call(this,name,parent,main);
  };
  try {delete require.cache[require.resolve("./admin_step_up")];return require("./admin_step_up");}
  finally {Module._load=old;}
}
const {createAdminStepUp} = load();
function setup() {
  const docs = new Map();const calls = [];
  const profile = {uid,memberId:"23456789",mobile,accountStatus:"active",
    accountActivated:true,phoneOwnershipVerified:true};
  const user = {uid,email:"23456789@kutchmuslim.com",disabled:false,phoneNumber:`+91${mobile}`,
    customClaims:{communityAdminDeskV2:true}};
  docs.set(`users/${uid}`,profile);
  docs.set(`enterpriseAdminAuthorityV2/${uid}`,{uid,memberId:"23456789",
    role:"admin",level:"taluka",samaj:"A",taluka:"Bhuj",cityVillage:"",status:"active"});
  const snap=p=>({exists:docs.has(p),data:()=>docs.get(p)});
  const ref=p=>({path:p,get:async()=>snap(p)});
  const db={collection:name=>({doc:key=>ref(`${name}/${key}`)}),
    runTransaction:async fn=>{const writes=[];const tx={get:async r=>snap(r.path),
      set:(r,data)=>writes.push(()=>docs.set(r.path,data)),
      create:(r,data)=>writes.push(()=>docs.set(r.path,data)),
      update:(r,patch)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...patch}))};
      const result=await fn(tx);writes.forEach(w=>w());return result;}};
  const auth={getUser:async()=>user,verifyIdToken:async token=>{
    if(token.startsWith("invalid"))throw Error("invalid");
    return {uid,phone_number:user.phoneNumber,auth_time:Math.floor((millis+1000)/1000),
      firebase:{sign_in_provider:"phone"}};
  }};
  const env={GCLOUD_PROJECT:"isolated-stage",KMC_ADMIN_STAGING_PROJECT_ID:"isolated-stage",
    KMC_ENABLE_ADMIN_DESK_V2:"true"};
  const service=createAdminStepUp({db,auth,env,now:()=>millis+2000,newId:()=>id});
  return {service,docs,env,user,profile,calls};
}
const fails = (promise,code)=>assert.rejects(promise,e=>e.code===code);
test("only authorized admin receives short-lived action-bound challenge",async()=>{
  const f=setup();
  const result=await f.service.begin({auth:{uid},data:{action:"propose"}});
  assert.equal(result.challengeId,id);
  assert.equal(f.docs.get(`enterpriseAdminOtpChallengesV2/${id}`).status,"issued");
  await fails(f.service.begin({auth:{uid},data:{action:"delete"}}),"invalid-argument");
  f.user.disabled=true;
  await fails(f.service.begin({auth:{uid},data:{action:"decide"}}),"permission-denied");
});
test("one-use OTP proof is consumed inside same Firestore transaction",async()=>{
  const f=setup();await f.service.begin({auth:{uid},data:{action:"propose"}});
  const stepUp={challengeId:id,phoneIdToken:"t".repeat(200)};
  const proof=await f.service.prepareProof(uid,"propose",stepUp,{user:f.user,profile:f.profile});
  const tx={get:async r=>({data:()=>f.docs.get(r.path)}),
    update:(r,patch)=>f.docs.set(r.path,{...f.docs.get(r.path),...patch})};
  await proof.consume(tx,f.profile);
  assert.equal(f.docs.get(`enterpriseAdminOtpChallengesV2/${id}`).status,"consumed");
  await fails(proof.consume(tx,f.profile),"permission-denied");
});
test("OTP action, linked phone, account eligibility and challenge status fail closed",async()=>{
  const f=setup();await f.service.begin({auth:{uid},data:{action:"propose"}});
  const raw={challengeId:id,phoneIdToken:"t".repeat(200)};
  await fails(f.service.prepareProof(uid,"decide",raw,{user:f.user,profile:f.profile}),"permission-denied");
  await fails(f.service.prepareProof(uid,"propose",raw,{user:f.user,
    profile:{...f.profile,mobile:"9999999999"}}),"permission-denied");
  await fails(f.service.prepareProof(uid,"propose",{...raw,phoneIdToken:"invalid"+"t".repeat(200)},
    {user:f.user,profile:f.profile}),"unauthenticated");
});
test("production gate blocks challenge creation and OTP preparation",async()=>{
  const f=setup();f.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  f.env.KMC_ADMIN_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  await fails(f.service.begin({auth:{uid},data:{action:"propose"}}),"failed-precondition");
  await fails(f.service.prepareProof(uid,"propose",{challengeId:id,phoneIdToken:"t".repeat(200)},
    {user:f.user,profile:f.profile}),"failed-precondition");
});
```

---

## `functions/admin_step_up_policy.js`

```javascript
"use strict";

// A fresh Firebase Phone Auth session is REQUIRED for every admin write.
// The proof must come from a separate, phone-authenticated FirebaseAuth instance.
const CHALLENGE_ID = /^[a-f0-9]{48}$/;
const PROOF_LIFETIME_MS = 5 * 60 * 1000;
const ACTIONS = new Set(["propose", "decide"]);

function parseBegin(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 1 && ACTIONS.has(raw.action) ? {action: raw.action} : null;
}
function parseStepUp(raw) {
  return raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === 2 && CHALLENGE_ID.test(raw.challengeId) &&
    typeof raw.phoneIdToken === "string" && raw.phoneIdToken.length >= 100 &&
    raw.phoneIdToken.length <= 8192 ? raw : null;
}
function verifiedPhoneProof({token, uid, authUser, profile, createdAtMs, now = Date.now()}) {
  const seconds = token?.auth_time;
  const verified = token?.phone_number;
  return typeof uid === "string" && !!authUser && !!profile &&
    token.uid === uid && authUser.uid === uid && !authUser.disabled &&
    profile.accountStatus === "active" && profile.accountActivated === true &&
    profile.phoneOwnershipVerified === true &&
    token.firebase?.sign_in_provider === "phone" &&
    typeof verified === "string" && /^\+91[0-9]{10}$/.test(verified) &&
    verified === authUser.phoneNumber && verified === `+91${profile.mobile}` &&
    Number.isInteger(seconds) && Number.isFinite(createdAtMs) &&
    createdAtMs <= now && now - createdAtMs <= PROOF_LIFETIME_MS &&
    seconds * 1000 <= now + 5000 && now - seconds * 1000 <= PROOF_LIFETIME_MS &&
    seconds * 1000 >= createdAtMs - 5000;
}
function challengeActive(row, uid, action, now = Date.now()) {
  return !!row && row.status === "issued" && row.uid === uid &&
    row.action === action && Number.isFinite(row.createdAtMs) &&
    Number.isFinite(row.expiresAtMs) && row.createdAtMs <= now &&
    row.expiresAtMs > now && row.expiresAtMs - row.createdAtMs <= PROOF_LIFETIME_MS;
}
module.exports = {CHALLENGE_ID, PROOF_LIFETIME_MS, parseBegin, parseStepUp,
  verifiedPhoneProof, challengeActive};
```

---

## `functions/admin_step_up_policy.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const P = require("./admin_step_up_policy");
const now=Date.now();
const u="admin-uid-0000123";
const id="a".repeat(48);
const proof={challengeId:id,phoneIdToken:"x".repeat(250)};
const account={uid:u,disabled:false,phoneNumber:"+919876543210"};
const profile={mobile:"9876543210",accountStatus:"active",accountActivated:true,phoneOwnershipVerified:true};
const token={uid:u,phone_number:account.phoneNumber,auth_time:Math.floor((now-1000)/1000),firebase:{sign_in_provider:"phone"}};
const session={uid:u,action:"propose",status:"issued",createdAtMs:now-2000,expiresAtMs:now+120000};
test("only strict admin-OTP begin/action shapes are accepted",()=>{
  assert.deepEqual(P.parseBegin({action:"propose"}),{action:"propose"});
  assert.deepEqual(P.parseBegin({action:"decide"}),{action:"decide"});
  for(const val of [{action:"approve"},{action:"decide",uid:u},[],{},null])assert.equal(P.parseBegin(val),null);
});
test("challenge and phone-id token cannot be bypassed or injected",()=>{
  assert.deepEqual(P.parseStepUp(proof),proof);
  for(const val of [null,{}, {challengeId:id,phoneIdToken:""},
    {...proof,verified:true},{...proof,challengeId:"a"},{...proof,phoneIdToken:"x".repeat(9000)}])
    assert.equal(P.parseStepUp(val),null);
});
test("challenge expiry, action/uid and replay fail closed",()=>{
  assert.equal(P.challengeActive(session,u,"propose",now),true);
  assert.equal(P.challengeActive({...session,status:"consumed"},u,"propose",now),false);
  assert.equal(P.challengeActive(session,"other","propose",now),false);
  assert.equal(P.challengeActive(session,u,"decide",now),false);
  assert.equal(P.challengeActive({...session,expiresAtMs:now},u,"propose",now),false);
  assert.equal(P.challengeActive({...session,expiresAtMs:now+999999},u,"propose",now),false);
});
test("OTP proves same Firebase uid, verified phone and recent provider authentication",()=>{
  const args={token,uid:u,authUser:account,profile,createdAtMs:session.createdAtMs,now};
  assert.equal(P.verifiedPhoneProof(args),true);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,uid:"attacker"}}),false);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,firebase:{sign_in_provider:"password"}}}),false);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,phone_number:"+919999999999"}}),false);
  assert.equal(P.verifiedPhoneProof({...args,profile:{...profile,phoneOwnershipVerified:false}}),false);
  assert.equal(P.verifiedPhoneProof({...args,authUser:{...account,disabled:true}}),false);
  assert.equal(P.verifiedPhoneProof({...args,createdAtMs:now+1000}),false);
  assert.equal(P.verifiedPhoneProof({...args,createdAtMs:now-300001}),false);
  assert.equal(P.verifiedPhoneProof({...args,token:{...token,auth_time:Math.floor((now-600000)/1000)}}),false);
});
```

---

## `functions/index.js`

```javascript

"use strict";

const { randomBytes, createHmac } = require("node:crypto");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const logger = require("firebase-functions/logger");
const recoveryPolicy = require("./password_recovery_policy");

const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

initializeApp();

// Step 31: bilingual text suggestions, strictly staging-only and App-Check protected.
exports.suggestCommunityBilingualTextV2 = require("./bilingual_translation").createBilingualSuggestionCallable();

// Step 36: reviewed, bilingual Masjid/Madresa directory and staging-only change requests.
exports.listCommunityInstitutionsV2 = require("./institutions").createListInstitutionsCallable();
exports.submitInstitutionChangeV2 = require("./institutions").createSubmitInstitutionChangeCallable();
exports.reviewInstitutionChangeV2 = require("./institutions").createReviewInstitutionChangeCallable();
exports.listPendingInstitutionChangesV2 = require("./institutions").createListPendingInstitutionChangesCallable();
exports.listMyInstitutionChangesV2 = require("./institutions").createListMyInstitutionChangesCallable();
exports.getMyInstitutionContactConsentV2 = require("./institutions").createGetMyInstitutionContactConsentCallable();
exports.setMyInstitutionContactConsentV2 = require("./institutions").createSetMyInstitutionContactConsentCallable();

// Feature completion Pass 2: read-only, scoped Admin Desk (isolated staging only).
exports.listMyScopedAdminsV2 = require("./admin_desk").createAdminDeskListCallable();

// Feature completion Pass 3: two-person, transaction-backed role management.
exports.beginAdminOtpStepUpV2 = require("./admin_step_up").createAdminStepUp().begin;
const adminRoleManagement = require("./admin_roles").createAdminRoleCallables();
exports.proposeAdminRoleChangeV2 = adminRoleManagement.propose;
exports.listPendingAdminRoleChangesV2 = adminRoleManagement.list;
exports.decideAdminRoleChangeV2 = adminRoleManagement.decide;

// Feature completion Pass 4: consent-based Safety signal beta, STAGING ONLY.
const safety = require("./safety").createSafetyCallables();
exports.requestSafetyTrackingV2 = safety.request;
exports.decideSafetyTrackingV2 = safety.decide;
exports.revokeSafetyTrackingV2 = safety.revoke;
exports.listMySafetyTrackingV2 = safety.list;
exports.publishSafetySignalV2 = safety.publish;
exports.setSafetyPushOptInV2 = safety.pushOptIn;

// Step 25: owner-only feedback submission and paginated ticket history.
exports.submitMyFeedbackV2 = require("./member_feedback").createSubmitFeedbackCallable();
exports.listMyFeedbackV2 = require("./member_feedback").createListMyFeedbackCallable();

// Step 20: staging-only, allowlisted registration catalogs and approved
// Help/Jobs projections. No direct Android reads of private source datasets.
exports.listCommunityRegistrationCatalogV2 = require("./registration_catalog_directory").createListRegistrationCatalogCallable();
exports.listCommunityPublicListingsV2 = require("./public_listings").createListPublicListingsCallable();
exports.requestCommunityAmbulanceV2 = require("./public_listings").createAmbulanceBookingCallable();

// Step 16: staging-only, consent- and scope-controlled community polling.
exports.listPolls = require("./polls").createListPollsCallable();
exports.getPollResults = require("./polls").createGetPollResultsCallable();
exports.votePoll = require("./polls").createVotePollCallable();
exports.createCommunityPollV2 = require("./polls").createPublishPollCallable();
exports.closeCommunityPollV2 = require("./polls").createClosePollCallable();

// Step 21: scoped publication reviewers, audited decisions and atomic
// approved Home/Jobs projections. Disabled outside an isolated staging project.
exports.listPendingCommunityPublicationsV2 = require("./publication_review").createListPendingPublicationsCallable();
exports.reviewCommunityPublicationV2 = require("./publication_review").createReviewPublicationCallable();

// Step 20: owner-authorized, pending-review publication operations.
exports.submitCommunityPublicationV2 = require("./community_publication").createSubmitPublicationCallable();
exports.listMyCommunitySubmissionsV2 = require("./community_publication").createListMySubmissionsCallable();
exports.deleteCommunityPublicationV2 = require("./community_publication").createRemovePublicationCallable();
exports.attachCommunityPublicationPhotoV2 = require("./community_publication").createAttachPublicationPhotoCallable();

// Step 10: isolated staging-only, privacy-reviewed member lookup and leadership list.
exports.lookupCommunityMemberV2 = require("./member_directory").createMemberReferenceLookupCallable();
exports.listCommunityLeadershipV2 = require("./member_directory").createLeadershipDirectoryCallable();

// Step 11: staging-only privacy controls, consent-based Family Tree and
// two-person, scoped approval for official leadership publication.
exports.setMemberPrivacyConsentV2 = require("./member_privacy").createMemberPrivacyCallable();
// Step 12: server-authorized, eligibility-checked Profile quick preferences.
exports.setMyQuickPreferenceV2 = require("./member_preferences").createQuickPreferenceCallable();
// Step 13: single atomic, server-validated main and private specialized save.
exports.saveMyProfileV2 = require("./profile_save").createSaveMyProfileCallable();
// Step 14: owner-validated private CV/photo metadata and explicit matrimonial visibility.
exports.updateMyPrivateSpecializedMediaV2 = require("./specialized_writes").createPrivateMediaCallable();
exports.setMyMatrimonialVisibilityV2 = require("./specialized_writes").createMatrimonialVisibilityCallable();
exports.getMyFamilyTreeV2 = require("./family_tree").createMyFamilyTreeCallable();
exports.proposeLeadershipAppointmentV2 = require("./leadership_publication").createProposeLeadershipCallable();
exports.approveLeadershipAppointmentV2 = require("./leadership_publication").createApproveLeadershipCallable();
exports.revokeLeadershipAppointmentV2 = require("./leadership_publication").createRevokeLeadershipCallable();

// Disabled by default in member_activation.js until staging rules and backfill pass.
exports.activateExistingMemberV2 = require("./member_activation").createMemberActivationCallable();
exports.getMemberSignInStatusV2 = require("./member_sign_in_status").createMemberSignInStatusCallable();

// Staging-only census intake and reviewer-controlled approval; OFF unless the
// project ID and explicit environment gate match the isolated staging project.
exports.submitCensusIntakeV2 = require("./census_registration").createCensusSubmissionCallable();
exports.approveCensusIntakeV2 = require("./census_registration").createCensusApprovalCallable();
// STAGING ONLY: approved census member phone OTP -> one existing phone UID.
exports.activateApprovedCensusMemberV2 = require("./census_member_activation").createCensusMemberActivationCallable();

const db = getFirestore();
const RECOVERY_KEY = defineSecret("KMC_RECOVERY_KEY");

const REGION = "asia-south1";
const SESSION_MS = 10 * 60 * 1000;
const RATE_WINDOW_MS = 15 * 60 * 1000;

// Safety lock. Keep false until the backend, database
// permissions, and Android integration are tested.
const ENABLE_PASSWORD_UPDATES = false;

// Password reset through the normal screen is prohibited
// for the protected Founder account.
const PROTECTED_FOUNDER_ID = "10527658";

const MEMBER_ID_PATTERN = /^[0-9]{8}$/;
const MOBILE_PATTERN = /^[0-9]{10}$/;
const SESSION_PATTERN = /^[a-f0-9]{64}$/i;

const SESSION_COLLECTION = "enterpriseRecoverySessionsV2";
const RATE_COLLECTION = "enterpriseRecoveryLimitsV2";

const OPTIONS = {
  region: REGION,
  memory: "256MiB",
  timeoutSeconds: 30,
  maxInstances: 5,
  secrets: [RECOVERY_KEY],

  // Enable App Check enforcement before production use,
  // after installing App Check in the Android application.
  enforceAppCheck: true
};

function hash(value) {
  const key = RECOVERY_KEY.value();

  if (!key || key.length < 32) {
    throw new Error("Recovery signing key is not configured.");
  }

  return createHmac("sha256", key)
    .update(value, "utf8")
    .digest("hex");
}

function sessionReference(token) {
  return db
    .collection(SESSION_COLLECTION)
    .doc(hash(`session:${token}`));
}

function invalidRecovery() {
  return new HttpsError(
    "permission-denied",
    "Recovery details could not be verified."
  );
}

function validDateOfBirth(value) {
  return recoveryPolicy.validDateOfBirth(value);
}

async function checkAndRecordRateLimits(request, memberId, mobile) {
  const ip = String(request.rawRequest?.ip || "unknown");

  const limits = [
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`member:${memberId}`)
      ),
      max: 5
    },
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`mobile:${mobile}`)
      ),
      max: 5
    },
    {
      ref: db.collection(RATE_COLLECTION).doc(
        hash(`ip:${ip}`)
      ),
      max: 25
    }
  ];

  const now = Date.now();

  await db.runTransaction(async (transaction) => {
    const snapshots = [];

    // Firestore transactions read before writing.
    for (const item of limits) {
      snapshots.push(await transaction.get(item.ref));
    }

    const updates = [];

    for (let i = 0; i < limits.length; i++) {
      const previous = snapshots[i].data() || {};

      const windowStart = Number(previous.windowStartMs || 0);

      const currentCount =
        now - windowStart < RATE_WINDOW_MS
          ? Number(previous.count || 0)
          : 0;

      if (currentCount >= limits[i].max) {
        throw new HttpsError(
          "resource-exhausted",
          "Too many recovery attempts. Please try later."
        );
      }

      updates.push({
        ref: limits[i].ref,
        count: currentCount + 1,
        windowStartMs:
          currentCount === 0 ? now : windowStart
      });
    }

    for (const update of updates) {
      transaction.set(
        update.ref,
        {
          count: update.count,
          windowStartMs: update.windowStartMs,
          expireAt: Timestamp.fromMillis(
            update.windowStartMs + RATE_WINDOW_MS
          )
        },
        { merge: true }
      );
    }
  });
}

// STEP 1
// Validate member details and create an opaque,
// short-lived recovery session.
//
// The client supplies the mobile number.
// The function never discloses the registered number.

exports.beginMemberPasswordRecoveryV2 = onCall(
  OPTIONS,
  async (request) => {
    // No recovery sessions, rate writes, or Auth reads in production.
    if (!recoveryPolicy.recoveryStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Recovery is unavailable outside approved staging.");
    }
    const parsed = recoveryPolicy.parseBegin(request.data);
    if (!parsed) {
      throw new HttpsError("invalid-argument", "Enter valid recovery details.");
    }
    const {memberId, dob, mobile} = parsed;

    await checkAndRecordRateLimits(
      request,
      memberId,
      mobile
    );

    const token = randomBytes(32).toString("hex");
    let eligible = false;
    let memberUid = null;

    // Never allow ordinary recovery for the Founder.
    if (memberId !== PROTECTED_FOUNDER_ID) {
      const users = await db
        .collection("users")
        .where("memberId", "==", memberId)
        .limit(2)
        .get();

      // Require exactly one matching member.
      if (users.size === 1) {
        const document = users.docs[0];
        const profile = document.data() || {};

        const storedDob = String(profile.dob || "").trim();
        const storedMobile = String(
          profile.mobile || ""
        ).trim();

        if (storedDob === dob && storedMobile === mobile) {
          try {
            const authUser = await getAuth().getUser(document.id);
            if (recoveryPolicy.eligibleAccount({
              uid: document.id, memberId, dob, mobile, profile, authUser
            })) {
              eligible = true;
              memberUid = document.id;
            }
          } catch (error) {
            // Do not reveal whether a member's account exists or is linked.
            logger.warn("Recovery Auth lookup failed", {
              code: String(error.code || "unknown")
            });
          }
        }
      }
    }

    if (eligible && memberUid) {
      const now = Date.now();

      await sessionReference(token).create({
        uid: memberUid,
        memberHash: hash(`member:${memberId}`),
        dobHash: hash(`dob:${dob}`),
        phoneHash: hash(`phone:+91${mobile}`),
        status: "ready",
        failedAttempts: 0,
        createdAt: Timestamp.fromMillis(now),
        createdAtMs: now,
        expiresAt: Timestamp.fromMillis(now + SESSION_MS),
        expiresAtMs: now + SESSION_MS
      });
    }

    // Always return the same response shape, including
    // when details do not match an account.
    // An invalid recovery token has no session document.
    return {
      sessionId: token,
      expiresInSeconds: 600
    };
  }
);

// PASS 6: read-only OTP/session preflight. The client must use this gate
// before showing New Password; it never grants ordinary application access.
exports.checkMemberRecoveryProofV2 = onCall(
  OPTIONS,
  async (request) => {
    if (!recoveryPolicy.recoveryStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Recovery is unavailable outside approved staging.");
    }
    const data = recoveryPolicy.parseProof(request.data);
    if (!data || !recoveryPolicy.freshPhoneProof(request.auth)) {
      throw invalidRecovery();
    }
    const snap = await sessionReference(data.sessionId).get();
    if (!snap.exists) throw invalidRecovery();
    const session = snap.data() || {};
    if (session.status !== "ready" || !session.uid ||
        !recoveryPolicy.proofMatchesSession(request.auth, session) ||
        Number(session.expiresAtMs || 0) <= Date.now()) {
      throw invalidRecovery();
    }
    const profileSnap = await db.collection("users").doc(session.uid).get();
    if (!profileSnap.exists) throw invalidRecovery();
    let authUser;
    try {
      authUser = await getAuth().getUser(session.uid);
    } catch (_) {
      throw invalidRecovery();
    }
    if (!recoveryPolicy.eligibleRecoveryProof({
      auth: request.auth, session, profile: profileSnap.data() || {}, authUser, hash
    })) {
      throw invalidRecovery();
    }
    return {verified: true};
  }
);

// STEP 2
// Require Firebase-verified phone ownership, validate
// the server-side session, and update only the linked
// member account.
//
// Real password updates are disabled by the safety lock
// at the top of this file until end-to-end testing.

exports.completeMemberPasswordRecoveryV2 = onCall(
  OPTIONS,
  async (request) => {
    if (!recoveryPolicy.recoveryStagingAllowed(process.env)) {
      throw new HttpsError("failed-precondition", "Recovery is unavailable outside approved staging.");
    }
    // Remains explicitly locked until Firebase Emulator, authenticated-phone,
    // transaction-race and Android device integration are independently verified.
    if (!ENABLE_PASSWORD_UPDATES) {
      throw new HttpsError("failed-precondition", "Password updates are not enabled yet.");
    }

    const auth = request.auth;
    if (!recoveryPolicy.freshPhoneProof(auth)) {
      throw new HttpsError("unauthenticated", "A recent phone verification is required.");
    }
    const data = recoveryPolicy.parseComplete(request.data);
    if (!data) {
      throw new HttpsError("invalid-argument", "Invalid recovery request.");
    }
    const token = data.sessionId;
    const newPassword = data.newPassword;

    const verifiedPhone = auth.token.phone_number;
    const sessionRef = sessionReference(token);

    // Claim the session atomically so it cannot be
    // used twice, even with simultaneous requests.
    const targetUid = await db.runTransaction(
      async (transaction) => {
        const sessionSnapshot =
          await transaction.get(sessionRef);

        if (!sessionSnapshot.exists) {
          throw invalidRecovery();
        }

        const session = sessionSnapshot.data() || {};

        if (
          session.status !== "ready" ||
          !session.uid ||
          !recoveryPolicy.proofMatchesSession(auth, session) ||
          Number(session.expiresAtMs || 0) <= Date.now()
        ) {
          throw invalidRecovery();
        }

        const profileRef = db
          .collection("users")
          .doc(session.uid);

        const profileSnapshot =
          await transaction.get(profileRef);

        if (!profileSnapshot.exists) {
          throw invalidRecovery();
        }

        const profile = profileSnapshot.data() || {};

        const currentMemberId =
          String(profile.memberId || "").trim();

        const currentDob =
          String(profile.dob || "").trim();

        const currentMobile =
          String(profile.mobile || "").trim();

        if (
          currentMemberId === PROTECTED_FOUNDER_ID ||
          !MEMBER_ID_PATTERN.test(currentMemberId) ||
          !validDateOfBirth(currentDob) ||
          !MOBILE_PATTERN.test(currentMobile) ||
          profile.disabled === true ||
          profile.suspended === true ||
          profile.accountStatus !== "active" ||
          profile.accountActivated !== true ||
          profile.phoneOwnershipVerified !== true ||
          !recoveryPolicy.validNewPassword(newPassword, currentMemberId, currentMobile) ||
          session.memberHash !==
            hash(`member:${currentMemberId}`) ||
          session.dobHash !== hash(`dob:${currentDob}`) ||
          session.phoneHash !==
            hash(`phone:+91${currentMobile}`) ||
          session.phoneHash !==
            hash(`phone:${verifiedPhone}`)
        ) {
          throw invalidRecovery();
        }

        transaction.update(sessionRef, {
          status: "used",
          usedAt: Timestamp.now()
        });

        return session.uid;
      }
    );

    try {
      const user = await getAuth().getUser(targetUid);

      if (user.disabled || user.uid !== auth.uid ||
          user.phoneNumber !== verifiedPhone) {
        throw new Error("Account is no longer owned by the verified phone.");
      }

      await getAuth().updateUser(targetUid, {
        password: newPassword
      });

      await getAuth().revokeRefreshTokens(targetUid);

      return { success: true };

    } catch (error) {
      // Do not expose user IDs, passwords, phone numbers
      // or recovery tokens in logs.
      logger.error("Enterprise password recovery failed", {
        code: String(error.code || "internal")
      });

      throw new HttpsError(
        "internal",
        "Password update could not be completed."
      );
    }
  }
);

// Privacy-filtered native specialized-profile directory.
Object.assign(exports, require("./specialized_directory"));
// Consent-controlled contact requests and temporary approved photo access.
Object.assign(exports, require("./specialized_contact"));

// Enterprise Community Statistics V2 (coexists with the Flutter callable).
Object.assign(exports, require("./community_statistics"));
```

---

## `functions/package.json`

```json
{
  "name": "kmc-enterprise-recovery",
  "version": "1.0.0",
  "private": true,
  "description": "Kutch Muslim Community Enterprise Password Recovery",
  "main": "index.js",
  "engines": {
    "node": "22"
  },
  "scripts": {
    "check": "node --check index.js && node --check specialized_directory.js && node --check specialized_directory_policy.js && node --check specialized_projection.js && node --check specialized_contact_policy.js && node --check specialized_contact.js && node --check community_statistics_policy.js && node --check community_statistics.js && node --check backfill_community_statistics_v2.js && node --check member_activation.js && node --check member_activation_policy.js && node --check audit_member_id_claims_v2.js && node --check member_sign_in_status.js && node --check member_sign_in_policy.js && node --check census_registration_policy.js && node --check census_registration.js && node --check community_statistics_sources.js && node --check census_member_activation_policy.js && node --check census_member_activation.js && node --check member_directory_policy.js && node --check member_directory.js && node --check member_privacy.js && node --check member_privacy_policy.js && node --check family_tree.js && node --check family_tree_policy.js && node --check leadership_publication.js && node --check leadership_publication_policy.js && node --check member_preferences.js && node --check member_preferences_policy.js && node --check profile_save_policy.js && node --check profile_save.js && node --check specialized_writes.js && node --check specialized_write_policy.js && node --check polls_policy.js && node --check polls.js && node --check polls_callable.test.js && node --check registration_catalog_directory.js && node --check public_listing_policy.js && node --check public_listings.js && node --check registration_catalog_directory_policy.js && node --check community_publication_policy.js && node --check community_publication.js && node --check publication_review_policy.js && node --check publication_review.js && node --check publication_review_callable.test.js && node --check census_member_activation_callable.test.js && node --check member_feedback_policy.js && node --check member_feedback.js && node --check member_feedback_callable.test.js && node --check bilingual_translation_policy.js && node --check bilingual_translation.js && node --check bilingual_translation_policy.test.js && node --check bilingual_translation_callable.test.js && node --check profile_bilingual_save.test.js && node --check profile_bilingual_callable.test.js && node --check publication_bilingual_policy.js && node --check publication_bilingual_policy.test.js && node --check bilingual_entry_policy.js && node --check step35_bilingual_workflows.test.js && node --check institution_policy.js && node --check institutions.js && node --check institution_policy.test.js && node --check institutions_callable.test.js && node --check institution_review_queue.test.js && node --check institution_history_consent.test.js && node --check admin_desk_policy.js && node --check admin_desk.js && node --check admin_desk.test.js && node --check admin_roles_policy.js && node --check admin_roles.js && node --check admin_roles.test.js && node --check admin_step_up_policy.js && node --check admin_step_up.js && node --check admin_step_up_policy.test.js && node --check admin_step_up.test.js && node --check safety_policy.js && node --check safety.js && node --check safety.test.js && node --check password_recovery_policy.js && node --check password_recovery_policy.test.js && node --check specialized_contact_pagination.test.js && node --check specialized_contact_reissue.test.js && node --check specialized_contact_revocation.test.js",
    "test": "node --test specialized_directory_policy.test.js specialized_projection.test.js specialized_contact_policy.test.js community_statistics_policy.test.js member_activation_policy.test.js member_sign_in_policy.test.js census_registration_policy.test.js community_statistics_sources.test.js census_member_activation_policy.test.js member_directory_policy.test.js member_privacy_policy.test.js family_tree_policy.test.js leadership_publication_policy.test.js member_preferences_policy.test.js profile_save_policy.test.js specialized_write_policy.test.js polls_policy.test.js polls_callable.test.js registration_catalog_directory.test.js public_listing_policy.test.js community_publication_policy.test.js publication_review_policy.test.js publication_review_callable.test.js census_member_activation_callable.test.js member_feedback_policy.test.js member_feedback_callable.test.js bilingual_translation_policy.test.js bilingual_translation_callable.test.js profile_bilingual_save.test.js profile_bilingual_callable.test.js publication_bilingual_policy.test.js step35_bilingual_workflows.test.js institution_policy.test.js institutions_callable.test.js institution_review_queue.test.js institution_history_consent.test.js admin_desk.test.js admin_roles.test.js admin_step_up_policy.test.js admin_step_up.test.js safety.test.js password_recovery_policy.test.js specialized_contact_pagination.test.js specialized_contact_reissue.test.js specialized_contact_revocation.test.js"
  },
  "dependencies": {
    "firebase-admin": "14.5.0",
    "firebase-functions": "7.4.0"
  }
}
```

---

## `functions/safety.js`

```javascript
"use strict";

const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {getAuth} = require("firebase-admin/auth");
const {getFirestore, Timestamp} = require("firebase-admin/firestore");
const {getMessaging} = require("firebase-admin/messaging");
const {activePrivacyOwner} = require("./member_privacy_policy");
const P = require("./safety_policy");

const REL = "enterpriseSafetyRelationshipsV2";
const SIGNAL = "enterpriseSafetySignalsV2";
const SIGNAL_AUDIT = "enterpriseSafetySignalAuditV2";
const PUSH_DEVICES = "enterpriseSafetyPushDevicesV2";
const BUDGET = "enterpriseSafetyLimitsV2";
const OPTIONS = {region: "asia-south1", memory: "256MiB", timeoutSeconds: 30,
  maxInstances: 5, enforceAppCheck: true};
function fail(code, reason) {throw new HttpsError(code, reason);}
function enabled(env) {
  if (!P.safetyStagingAllowed(env)) fail("failed-precondition", "Safety is unavailable outside approved staging.");
}
async function active(uid, db, auth) {
  if (!uid) fail("unauthenticated", "Sign in required.");
  const [profile, user] = await Promise.all([
    db.collection("users").doc(uid).get(), auth.getUser(uid).catch(() => null)
  ]);
  if (!activePrivacyOwner(uid, profile.data(), user))
    fail("permission-denied", "Verified, activated membership required.");
  return profile.data();
}
async function consumeBudget(db, uid, type, max, windowMs, now) {
  const ref = db.collection(BUDGET).doc(`${type}_${uid}`);
  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    const previous = snap.data() || {};
    const start = Number.isFinite(previous.startMs) && now - previous.startMs < windowMs ? previous.startMs : now;
    const count = start === previous.startMs ? (previous.count || 0) + 1 : 1;
    if (count > max) fail("resource-exhausted", "Safety request limit reached.");
    tx.set(ref, {startMs: start, count, expireAt: Timestamp.fromMillis(start + windowMs)});
  });
}
function createSafetyCallables({db = getFirestore(), auth = getAuth(),
  messaging = getMessaging(), env = process.env, clock = () => Date.now()} = {}) {
  const call = handler => onCall(OPTIONS, async request => {
    enabled(env);
    return handler(request);
  });
  const request = call(async request => {
    const payload = P.parseRequest(request.data);
    if (!payload) fail("invalid-argument", "Invalid tracking request.");
    const uid = request.auth?.uid;
    const requester = await active(uid, db, auth);
    if (requester.memberId === payload.targetMemberId)
      fail("invalid-argument", "Cannot track yourself.");
    const [claim, registry] = await Promise.all([
      db.collection("enterpriseMemberIdClaimsV2").doc(payload.targetMemberId).get(),
      db.collection("enterpriseCensusMembersV2").doc(payload.targetMemberId).get()
    ]);
    const targetUid = claim.data()?.uid;
    if (!targetUid || targetUid !== registry.data()?.uid || targetUid === uid)
      fail("failed-precondition", "Tracking invitation could not be delivered.");
    const target = await active(targetUid, db, auth).catch(() => null);
    if (target?.memberId !== payload.targetMemberId)
      fail("failed-precondition", "Tracking invitation could not be delivered.");
    // Bound both inbox abuse and repeat requests even when callers rotate UUIDs.
    const [inbox, existing] = await Promise.all([
      db.collection(REL).where("targetUid", "==", targetUid).limit(P.MAX_RELATIONSHIPS).get(),
      db.collection(REL).where("requesterUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get()
    ]);
    if (inbox.docs.length >= P.MAX_RELATIONSHIPS ||
        existing.docs.some(doc => doc.data()?.targetUid === targetUid &&
          ["pending", "accepted"].includes(doc.data()?.status)))
      fail("resource-exhausted", "Safety invitation not available for this member.");
    const now = clock();
    await consumeBudget(db, uid, "invite", 10, 24 * 60 * 60 * 1000, now);
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      if ((await tx.get(ref)).exists) fail("already-exists", "Duplicate invitation ID.");
      tx.create(ref, {requestId: payload.requestId, requesterUid: uid,
        targetUid, requesterMemberId: requester.memberId, targetMemberId: target.memberId,
        status: "pending", createdAtMs: now, expiresAtMs: now + P.REQUEST_LIFETIME_MS,
        expireAt: Timestamp.fromMillis(now + P.REQUEST_LIFETIME_MS + 30 * 24 * 60 * 60 * 1000)});
    });
    return {submitted: true};
  });
  const decide = call(async request => {
    const payload = P.parseDecision(request.data);
    if (!payload) fail("invalid-argument", "Invalid decision.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const now = clock();
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      const row = (await tx.get(ref)).data();
      if (!row || row.targetUid !== uid) fail("permission-denied", "Only invited member may decide.");
      if (row.status !== "pending" || now > row.expiresAtMs)
        fail("failed-precondition", "Invitation is no longer pending.");
      tx.update(ref, {status: payload.decision === "accept" ? "accepted" : "rejected",
        decidedAtMs: now, approvedAtMs: payload.decision === "accept" ? now : null});
    });
    return {status: payload.decision === "accept" ? "accepted" : "rejected"};
  });
  const revoke = call(async request => {
    const payload = P.parseRevoke(request.data);
    if (!payload) fail("invalid-argument", "Invalid request ID.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const ref = db.collection(REL).doc(payload.requestId);
    await db.runTransaction(async tx => {
      const row = (await tx.get(ref)).data();
      if (!row || (row.targetUid !== uid && row.requesterUid !== uid))
        fail("permission-denied", "Not your relationship.");
      if (row.status === "revoked") return;
      tx.update(ref, {status: "revoked", revokedAtMs: clock()});
    });
    return {revoked: true};
  });
  const list = call(async request => {
    if (!P.parseEmpty(request.data)) fail("invalid-argument", "Invalid list request.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const [incoming, outgoing] = await Promise.all([
      db.collection(REL).where("targetUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get(),
      db.collection(REL).where("requesterUid", "==", uid).limit(P.MAX_RELATIONSHIPS).get()
    ]);
    const now = clock();
    const dedup = new Map();
    for (const doc of [...incoming.docs, ...outgoing.docs]) {
      const row = doc.data();
      if (row && row.requestId === doc.id && (row.targetUid === uid || row.requesterUid === uid))
        dedup.set(doc.id, P.publicRelation(row, uid, now));
    }
    // Only active, consented watchers may see the latest signal. Each watched
    // member is reverified on every read so a suspended account is hidden.
    const records = [...dedup.values()].slice(0, 2 * P.MAX_RELATIONSHIPS);
    const withSignals = await Promise.all(records.map(async row => {
      if (row.direction !== "outgoing" || row.status !== "accepted") return row;
      const relation = outgoing.docs.find(d => d.id === row.requestId)?.data();
      if (!P.canReadSignal(relation, uid, relation?.targetUid, now)) return row;
      const checked = await active(relation.targetUid, db, auth).catch(() => null);
      if (!checked || checked.memberId !== row.memberId) return row;
      const signal = (await db.collection(SIGNAL).doc(relation.targetUid).get()).data();
      return P.freshSignal(signal, relation.targetUid, now) &&
        signal.atMs >= relation.approvedAtMs ?
        {...row, signal: signal.kind, signalAtMs: signal.atMs} : row;
    }));
    const device = (await db.collection(PUSH_DEVICES).doc(uid).get()).data();
    const pushEnabled = device?.ownerUid === uid && device.enabled === true &&
      Number(device.expiresAtMs || 0) > now;
    return {relationships: withSignals, pushEnabled, truncated: incoming.docs.length === P.MAX_RELATIONSHIPS ||
      outgoing.docs.length === P.MAX_RELATIONSHIPS};
  });
  // Explicit opt-in. The Admin SDK stores one short-lived device token per account.
  // Disabling removes the token; clients cannot read this collection directly.
  const pushOptIn = call(async request => {
    const input = P.parsePushOptIn(request.data);
    if (!input) fail("invalid-argument", "Invalid notification consent.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const ref = db.collection(PUSH_DEVICES).doc(uid);
    if (!input.enabled) {
      await ref.delete();
      return {enabled: false};
    }
    const now = clock();
    await consumeBudget(db, uid, "push", 10, 24 * 60 * 60 * 1000, now);
    await ref.set({ownerUid: uid, token: input.token, enabled: true,
      enrolledAtMs: now, expiresAtMs: now + 7 * 24 * 60 * 60 * 1000,
      expireAt: Timestamp.fromMillis(now + 7 * 24 * 60 * 60 * 1000)});
    return {enabled: true};
  });
  const publish = call(async request => {
    const payload = P.parseSignal(request.data);
    if (!payload) fail("invalid-argument", "Invalid signal.");
    const uid = request.auth?.uid;
    await active(uid, db, auth);
    const now = clock();
    const rows = await db.collection(REL).where("targetUid", "==", uid)
      .limit(P.MAX_RELATIONSHIPS).get();
    const approved = rows.docs.filter(doc => P.canReadSignal(
      doc.data(), doc.data()?.requesterUid, uid, now));
    const currentWatchers = await Promise.all(approved.map(async doc =>
      active(doc.data().requesterUid, db, auth).then(() => true).catch(() => false)));
    const watcherUids = approved.filter((_, i) => currentWatchers[i])
      .map(doc => doc.data().requesterUid);
    const count = watcherUids.length;
    if (!count) fail("failed-precondition", "You have no approved watchers.");
    await consumeBudget(db, uid, "signal", 10, 60 * 60 * 1000, now);
    const event = db.collection(SIGNAL_AUDIT).doc();
    await db.runTransaction(async tx => {
      tx.set(db.collection(SIGNAL).doc(uid), {ownerUid: uid, kind: payload.kind,
        atMs: now, expireAt: Timestamp.fromMillis(now + P.SIGNAL_LIFETIME_MS)});
      tx.create(event, {ownerUid: uid, kind: payload.kind, atMs: now,
        expireAt: Timestamp.fromMillis(now + 30 * 24 * 60 * 60 * 1000)});
    });
    // Staging beta: a HELP signal may send a generic FCM notification to
    // explicitly opted-in *approved* watchers. The payload includes NO name,
    // member ID, position or private status. FCM acceptance is not delivery.
    let pushAcceptedCount = 0;
    if (payload.kind === "HELP") {
      try {
        const devices = await Promise.all(watcherUids.map(watcherUid =>
          db.collection(PUSH_DEVICES).doc(watcherUid).get()));
        const tokens = [...new Set(devices.map((doc, i) => {
          const device = doc.data();
          return device?.ownerUid === watcherUids[i] && device.enabled === true &&
            device.expiresAtMs > now && P.validPushToken(device.token) ? device.token : null;
        }).filter(Boolean))];
        if (tokens.length) {
          const result = await messaging.sendEachForMulticast({tokens,
            notification: {title: "KMC safety update", body: "Open KMC to check your private safety circle."},
            data: {screen: "safety"}, android: {priority: "high"}});
          pushAcceptedCount = Math.min(tokens.length, Number(result.successCount || 0));
        }
      } catch (_) {
        // Fail open for recording the private signal, never claim push delivery.
        pushAcceptedCount = 0;
      }
    }
    return {recorded: true, watcherCount: count, pushAcceptedCount,
      deliveryConfirmed: false};
  });
  return {request, decide, revoke, list, publish, pushOptIn};
}
module.exports = {createSafetyCallables};
```

---

## `functions/safety.test.js`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const Module = require("node:module");
const P = require("./safety_policy");
const UID = {a:"activated-user-00001", b:"activated-user-00002", c:"activated-user-00003"};
const MID = {a:"34567890", b:"34567891", c:"34567892"};
const UUID = n => `eeeeeeee-eeee-4eee-8eee-${String(n).padStart(12, "0")}`;
const NOW = 1_900_000_000_000;
function mockApi() {
  const old = Module._load;
  class HttpsError extends Error {constructor(code, message) {super(message); this.code = code;}}
  Module._load = function(id, parent, main) {
    if (id === "firebase-functions/v2/https") return {onCall: (_, handler) => handler, HttpsError};
    if (id === "firebase-admin/auth") return {getAuth: () => {throw Error("inject auth")}};
    if (id === "firebase-admin/messaging") return {getMessaging: () => {throw Error("inject messaging")}};
    if (id === "firebase-admin/firestore") return {getFirestore: () => {throw Error("inject db")},
      Timestamp: {fromMillis: ms => ({ms})}};
    return old.call(this, id, parent, main);
  };
  try {delete require.cache[require.resolve("./safety")]; return require("./safety");}
  finally {Module._load = old;}
}
const api = mockApi();
function setup(time = NOW) {
  let now = time;
  const docs = new Map();
  const accounts = new Map(); let nextId = 0;
  for (const [key, uid] of Object.entries(UID)) {
    const memberId = MID[key];
    docs.set(`users/${uid}`, {uid, memberId, mobile:"9876543210",
      accountStatus:"active", accountActivated:true, phoneOwnershipVerified:true});
    docs.set(`enterpriseMemberIdClaimsV2/${memberId}`, {uid});
    docs.set(`enterpriseCensusMembersV2/${memberId}`, {uid});
    accounts.set(uid, {uid, email:`${memberId}@kutchmuslim.com`,
      phoneNumber:"+919876543210", disabled:false});
  }
  const snap = path => ({id:path.split("/").at(-1),exists:docs.has(path),data:()=>docs.get(path)});
  const ref = path => ({path,id:path.split("/").at(-1),get:async()=>snap(path),
    set:async row=>{docs.set(path,{...row});},delete:async()=>{docs.delete(path);}});
  const query = (name, filters=[], max=200) => ({
    where:(key,op,value)=>{assert.equal(op,"==");return query(name,[...filters,[key,value]],max);},
    limit:n=>query(name,filters,n),
    get:async()=>({docs:[...docs].filter(([path,row]) => path.startsWith(`${name}/`) &&
      filters.every(([k,v])=>row?.[k]===v))
      .sort(([a],[b])=>a.localeCompare(b)).slice(0,max).map(([path])=>({...snap(path)}))})
  });
  const db = {collection:name=>({doc:id=>ref(`${name}/${id || `auto-${++nextId}`}`),
    where:(key,op,value)=>query(name).where(key,op,value)}),
  runTransaction: async fn => {
    const writes=[];
    const tx = {get:async r=>snap(r.path),
      create:(r,row)=>writes.push(()=>{if (docs.has(r.path))throw Error("exists"); docs.set(r.path,{...row});}),
      set:(r,row)=>writes.push(()=>docs.set(r.path,{...row})),
      update:(r,changes)=>writes.push(()=>docs.set(r.path,{...docs.get(r.path),...changes}))};
    const result=await fn(tx); writes.forEach(w=>w());return result;
  }};
  const auth = {getUser:async uid=>{if(!accounts.has(uid))throw Error("missing");return accounts.get(uid);}};
  const env = {GCLOUD_PROJECT:"private-test-staging", KMC_SAFETY_STAGING_PROJECT_ID:"private-test-staging",
    KMC_ENABLE_SAFETY_V2:"true"};
  const sent=[];
  const messaging={sendEachForMulticast:async payload=>{sent.push(payload);return {successCount:payload.tokens.length};}};
  const callables = api.createSafetyCallables({db,auth,messaging,env,clock:()=>now});
  const call = (type, member, data={}) => callables[type]({auth:member?{uid:UID[member]}:null,data});
  const invite = (requester="a", target="b", id=UUID(1)) =>
    call("request",requester,{requestId:id,targetMemberId:MID[target]});
  return {docs,accounts,env,call,invite,sent,advance:delta=>{now+=delta;}};
}
const rejects = (promise, code) => assert.rejects(promise, err=>err.code===code);

test("safety policy rejects production and mismatched staging environment",()=>{
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"kutchmuslimcommunity-12f45",
    KMC_ENABLE_SAFETY_V2:"true",KMC_SAFETY_STAGING_PROJECT_ID:"kutchmuslimcommunity-12f45"}),false);
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"other",KMC_ENABLE_SAFETY_V2:"true",
    KMC_SAFETY_STAGING_PROJECT_ID:"private"}),false);
  assert.equal(P.safetyStagingAllowed({GCLOUD_PROJECT:"private",KMC_ENABLE_SAFETY_V2:"true",
    KMC_SAFETY_STAGING_PROJECT_ID:"private"}),true);
});
test("payloads must use exact allowlisted fields",()=>{
  assert.equal(P.parseRequest({requestId:UUID(1),targetMemberId:MID.b,uid:"other"}),null);
  assert.equal(P.parseDecision({requestId:UUID(1),decision:"approve"}),null);
  assert.equal(P.parseRevoke({requestId:"not-uuid"}),null);
  assert.equal(P.parseSignal({kind:"HELP",latitude:12}),null);
  assert.equal(P.parseEmpty({uid:"evil"}),null);
});
test("unauthenticated and nonactivated accounts cannot request or list",async()=>{
  const f=setup();
  await rejects(f.call("list",null),"unauthenticated");
  f.docs.set(`users/${UID.a}`,{...f.docs.get(`users/${UID.a}`),accountActivated:false});
  await rejects(f.invite(),"permission-denied");
  await rejects(f.call("list","a"),"permission-denied");
});
test("invitation cannot be self targeted or sent to census-only account",async()=>{
  const f=setup();
  await rejects(f.invite("a","a"),"invalid-argument");
  f.docs.delete(`enterpriseMemberIdClaimsV2/${MID.b}`);
  await rejects(f.invite(),"failed-precondition");
});
test("requester can invite, only invited target can approve; no auto opt-in",async()=>{
  const f=setup();
  assert.deepEqual(await f.invite(),{submitted:true});
  const before=await f.call("list","a");
  assert.equal(before.relationships[0].status,"pending");
  assert.equal(before.relationships[0].signal,undefined);
  await rejects(f.call("decide","a",{requestId:UUID(1),decision:"accept"}),"permission-denied");
  assert.equal((await f.call("decide","b",{requestId:UUID(1),decision:"accept"})).status,"accepted");
  assert.equal((await f.call("list","a")).relationships[0].status,"accepted");
});
test("unrelated account cannot reject or revoke another member's consent",async()=>{
  const f=setup(); await f.invite();
  await rejects(f.call("decide","c",{requestId:UUID(1),decision:"reject"}),"permission-denied");
  await rejects(f.call("revoke","c",{requestId:UUID(1)}),"permission-denied");
});
test("rejected request cannot be approved later",async()=>{
  const f=setup(); await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"reject"});
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("replay ID and forged extra input are rejected",async()=>{
  const f=setup(); await f.invite();
  await rejects(f.invite("a","b",UUID(2)),"resource-exhausted");
  await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.invite(),"already-exists");
  await rejects(f.call("request","a",{requestId:UUID(2),targetMemberId:MID.b,
    approved:true}),"invalid-argument");
});
test("pending consent expires and late acceptance fails",async()=>{
  const f=setup();await f.invite();
  f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(1)}`,{
    ...f.docs.get(`enterpriseSafetyRelationshipsV2/${UUID(1)}`),expiresAtMs:NOW-1});
  assert.equal((await f.call("list","b")).relationships[0].status,"expired");
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("manual HELP status requires consent, no emergency delivery claimed",async()=>{
  const f=setup();
  await rejects(f.call("publish","b",{kind:"HELP"}),"failed-precondition");
  await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  const result=await f.call("publish","b",{kind:"HELP"});
  assert.equal(result.recorded,true);
  assert.equal(result.deliveryConfirmed,false);
  assert.equal(result.watcherCount,1);
  assert.equal((await f.call("list","a")).relationships[0].signal,"HELP");
  assert.equal((await f.call("list","c")).relationships.length,0);
});
test("watcher cannot read a status after either side revokes",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  await f.call("revoke","b",{requestId:UUID(1)});
  assert.equal((await f.call("list","a")).relationships[0].signal,undefined);
  assert.equal((await f.call("list","a")).relationships[0].status,"revoked");
});
test("withdrawal by watcher is allowed but reapproval fails",async()=>{
  const f=setup();await f.invite();await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.call("decide","b",{requestId:UUID(1),decision:"accept"}),"failed-precondition");
});
test("disabled watched member is not exposed by stale approved consent",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  f.accounts.set(UID.b,{...f.accounts.get(UID.b),disabled:true});
  assert.equal((await f.call("list","a")).relationships[0].signal,undefined);
});
test("rate limiting bounds invitation and signal frequency",async()=>{
  const f=setup();
  for (let i=1;i<=10;i++) {
    await f.invite("a","b",UUID(i));
    await f.call("revoke","a",{requestId:UUID(i)});
  }
  await rejects(f.invite("a","b",UUID(11)),"resource-exhausted");
  await f.invite("c","b",UUID(20));
  await f.call("decide","b",{requestId:UUID(20),decision:"accept"});
  for (let i=0;i<10;i++) await f.call("publish","b",{kind:"SAFE"});
  await rejects(f.call("publish","b",{kind:"HELP"}),"resource-exhausted");
});
test("safety cannot be used in live project even when enabled",async()=>{
  const f=setup();f.env.GCLOUD_PROJECT="kutchmuslimcommunity-12f45";
  f.env.KMC_SAFETY_STAGING_PROJECT_ID="kutchmuslimcommunity-12f45";
  await rejects(f.call("list","a"),"failed-precondition");
});

test("new watchers cannot read status recorded before their consent",async()=>{
  const f=setup(); await f.invite();
  await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("publish","b",{kind:"HELP"});
  f.advance(2000);
  await f.invite("c","b",UUID(2));
  await f.call("decide","b",{requestId:UUID(2),decision:"accept"});
  assert.equal((await f.call("list","a")).relationships[0].signal,"HELP");
  assert.equal((await f.call("list","c")).relationships[0].signal,undefined);
});
test("the target inbox has a finite capacity",async()=>{
  const f=setup();
  for(let i=1;i<=P.MAX_RELATIONSHIPS;i++) {
    f.docs.set(`enterpriseSafetyRelationshipsV2/${UUID(i)}`,
      {requestId:UUID(i),targetUid:UID.b,requesterUid:`other-${i}`,status:"pending"});
  }
  await rejects(f.invite("a","b",UUID(100)),"resource-exhausted");
});

test("notification opt-in requires server validated tokens and verified account",async()=>{
  const f=setup();
  await rejects(f.call("pushOptIn","a",{enabled:true,token:"short"}),"invalid-argument");
  await rejects(f.call("pushOptIn","a",{enabled:true,token:"a".repeat(120),uid:UID.c}),"invalid-argument");
  assert.equal((await f.call("pushOptIn","a",{enabled:true,token:"a".repeat(120)})).enabled,true);
  assert.equal((await f.call("list","a")).pushEnabled,true);
  f.accounts.set(UID.a,{...f.accounts.get(UID.a),disabled:true});
  await rejects(f.call("pushOptIn","a",{enabled:false}),"permission-denied");
  f.accounts.set(UID.a,{...f.accounts.get(UID.a),disabled:false});
  assert.equal((await f.call("pushOptIn","a",{enabled:false})).enabled,false);
  assert.equal((await f.call("list","a")).pushEnabled,false);
});
test("HELP sends only generic FCM notification to opted-in approved active watcher",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"T".repeat(120)});
  await f.call("pushOptIn","c",{enabled:true,token:"U".repeat(120)});
  const result=await f.call("publish","b",{kind:"HELP"});
  assert.equal(result.recorded,true);
  assert.equal(result.deliveryConfirmed,false);
  assert.equal(result.pushAcceptedCount,1);
  assert.equal(f.sent.length,1);
  assert.deepEqual(f.sent[0].tokens,["T".repeat(120)]);
  const notification=f.sent[0].notification;
  assert.equal(/345678|987654|HELP/.test(JSON.stringify(notification)),false);
  await f.call("revoke","a",{requestId:UUID(1)});
  await rejects(f.call("publish","b",{kind:"HELP"}),"failed-precondition");
  assert.equal(f.sent.length,1);
});
test("SAFE never sends push even when eligible watcher opted in",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"A".repeat(120)});
  const result=await f.call("publish","b",{kind:"SAFE"});
  assert.equal(result.pushAcceptedCount,0);
  assert.equal(f.sent.length,0);
});
test("expired push registration never receives notification",async()=>{
  const f=setup();await f.invite();await f.call("decide","b",{requestId:UUID(1),decision:"accept"});
  await f.call("pushOptIn","a",{enabled:true,token:"T".repeat(120)});
  f.advance(8*24*60*60*1000);
  const response=await f.call("publish","b",{kind:"HELP"});
  assert.equal(response.pushAcceptedCount,0);
  assert.equal(f.sent.length,0);
});
```

---

## `functions/safety_policy.js`

```javascript
"use strict";

// Safety relationships are opt-in. The watcher requests; the person being watched
// decides. Nobody, including admins, may approve consent on another user's behalf.
const MEMBER_ID = /^[0-9]{8}$/;
const UUID = /^[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}$/i;
const MAX_RELATIONSHIPS = 30;
const REQUEST_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000;
const SIGNAL_LIFETIME_MS = 12 * 60 * 60 * 1000;

function safetyStagingAllowed(env) {
  const id = env.GCLOUD_PROJECT || env.GOOGLE_CLOUD_PROJECT;
  return !!id && id !== "kutchmuslimcommunity-12f45" &&
    env.KMC_ENABLE_SAFETY_V2 === "true" && env.KMC_SAFETY_STAGING_PROJECT_ID === id;
}
function exact(raw, fields) {
  return !!raw && typeof raw === "object" && !Array.isArray(raw) &&
    Object.keys(raw).length === fields.length &&
    fields.every(key => Object.prototype.hasOwnProperty.call(raw, key));
}
function parseRequest(raw) {
  if (!exact(raw, ["requestId", "targetMemberId"]) ||
      !UUID.test(raw.requestId) || !MEMBER_ID.test(raw.targetMemberId)) return null;
  return {requestId: raw.requestId.toLowerCase(), targetMemberId: raw.targetMemberId};
}
function parseDecision(raw) {
  if (!exact(raw, ["requestId", "decision"]) || !UUID.test(raw.requestId) ||
    !["accept", "reject"].includes(raw.decision)) return null;
  return {requestId: raw.requestId.toLowerCase(), decision: raw.decision};
}
function parseRevoke(raw) {
  return exact(raw, ["requestId"]) && UUID.test(raw.requestId) ?
    {requestId: raw.requestId.toLowerCase()} : null;
}
function parseSignal(raw) {
  return exact(raw, ["kind"]) && ["SAFE", "HELP"].includes(raw.kind) ?
    {kind: raw.kind} : null;
}
function parseEmpty(raw) {return exact(raw || {}, []) ? {} : null;}
function validPushToken(token) {
  return typeof token === "string" && token.length >= 80 && token.length <= 2048 &&
    /^[A-Za-z0-9_:\-]+$/.test(token);
}
function parsePushOptIn(raw) {
  if (exact(raw, ["enabled"]) && raw.enabled === false) return {enabled:false};
  if (exact(raw, ["enabled", "token"]) && raw.enabled === true &&
      validPushToken(raw.token)) return {enabled:true, token:raw.token};
  return null;
}
function canReadSignal(relation, watcherUid, targetUid, now) {
  return relation?.requesterUid === watcherUid && relation?.targetUid === targetUid &&
    relation.status === "accepted" && relation?.approvedAtMs > 0 &&
    Number.isFinite(relation.approvedAtMs) && relation.approvedAtMs <= now;
}
function freshSignal(signal, ownerUid, now) {
  return signal?.ownerUid === ownerUid && ["SAFE", "HELP"].includes(signal.kind) &&
    Number.isFinite(signal.atMs) && signal.atMs <= now &&
    now - signal.atMs <= SIGNAL_LIFETIME_MS;
}
function publicRelation(record, uid, now) {
  const incoming = record.targetUid === uid;
  const otherId = incoming ? record.requesterMemberId : record.targetMemberId;
  return {requestId: record.requestId, direction: incoming ? "incoming" : "outgoing",
    memberId: otherId,
    status: record.status === "pending" && now > record.expiresAtMs ? "expired" : record.status};
}
module.exports = {MEMBER_ID, UUID, MAX_RELATIONSHIPS, REQUEST_LIFETIME_MS,
  SIGNAL_LIFETIME_MS, safetyStagingAllowed, parseRequest, parseDecision,
  parseRevoke, parseSignal, parseEmpty, parsePushOptIn, validPushToken, canReadSignal, freshSignal, publicRelation};
```

---

## `security/staging/firestore.rules`

```text
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // COMPLETE, ISOLATED STAGING RULESET — NEVER merge fragments into live rules.
    // Firebase Admin SDK bypasses client rules; privileged callables must still
    // authenticate/authorize every caller and be protected by IAM/App Check.

    function signedIn() {
      return request.auth != null;
    }

    function activeProfile(profile) {
      return profile.get('accountStatus', '') == 'active'
        && profile.get('accountActivated', false) == true
        && profile.get('phoneOwnershipVerified', false) == true
        && profile.get('suspended', false) != true
        && profile.get('disabled', false) != true
        && profile.get('mobile', '') is string
        // Phone OTP activation tokens have phone_number. Later email/password
        // sessions may carry email rather than phone_number. Both are bound
        // to the same already-activated Firebase UID and server-owned profile.
        && (request.auth.token.get('phone_number', '') == '+91' + profile.get('mobile', '')
          || request.auth.token.get('email', '') == profile.get('memberId', '') + '@kutchmuslim.com');
    }

    function activeOwner(uid) {
      return signedIn() && request.auth.uid == uid
        && exists(/databases/$(database)/documents/users/$(uid))
        && activeProfile(get(/databases/$(database)/documents/users/$(uid)).data);
    }

    function activeMember() {
      return signedIn() && activeOwner(request.auth.uid);
    }

    function selfEditOnly() {
      return request.resource.data.diff(resource.data).affectedKeys().hasOnly([
        // Identity, consent, discovery and statistics edits need server checks.
        'bio', 'profilePhotoUrl', 'updatedAt'
      ]);
    }

    match /users/{uid} {
      // A Phone Auth UID alone is not an active community account.
      // NOTE: encrypted/PIN-protected data require a separate solution;
      // a guessed mobile-number password is still a high-risk credential.
      allow get: if activeOwner(uid);
      allow list, create, delete: if false;
      allow update: if activeOwner(uid) && selfEditOnly()
        && request.resource.data.get('bio', '') is string
        && request.resource.data.get('bio', '').size() <= 2000;

      match /specializedProfiles/{type} {
        // All specialized records are PRIVATE. Search uses a server-generated
        // allowlisted projection, not a client query of these documents.
        allow get, list: if activeOwner(uid);
        // ALL mutations are server-controlled. Profile Save, attachment
        // metadata and Matrimonial visibility use separately authorized
        // callables. Owner-only reads remain permitted.
        allow create, update, delete: if false;
      }
    }

    match /news/{id} {
      // Client queries must include whereEqualTo('status','Approved').
      // Firestore rules do not filter out pending records automatically.
      allow get, list: if activeMember() && resource.data.status == 'Approved';
      allow create, update, delete: if false;
    }

    match /feedback_tickets/{id} {
      // Server-owned identity, assignee, replies and status. A client must not
      // forge moderator routing, member details, or admin responses.
      // submitMyFeedbackV2/listMyFeedbackV2 expose only owner-approved fields.
      allow read, write: if false;
    }
    match /enterpriseMemberFeedbackLimitsV2/{uid} { allow read, write: if false; }


    // Admin SDK/Cloud Functions ONLY. Client-created submissions are NEVER
    // accepted; unauthenticated intake is restricted to the callable.
    // Server-approved opt-in leadership projections + lookup throttling state.
    // Step 11: all consent changes and appointment approvals are server-owned.
    match /enterpriseMemberPrivacyAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberPreferenceAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMemberProfileAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSpecializedMediaAuditV2/{id} { allow read, write: if false; }
    match /enterpriseMatrimonialVisibilityAuditV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipAppointmentsV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseLeadershipPublicationAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicLeadershipV2/{id} { allow read, write: if false; }
    match /enterpriseMemberDirectoryRateLimitsV2/{id} { allow read, write: if false; }
    // Step 16: poll publishing scopes, poll identities, ballots, aggregates and
    // rate budgets are server-owned. No client may enumerate vote/identity docs.
    match /enterpriseCommunityPollsV2/{pollId} {
      allow read, write: if false;
      match /votes/{uid} { allow read, write: if false; }
      match /voteShards/{shard} { allow read, write: if false; }
    }
    match /enterprisePollPublisherScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePollPublishingAuditV2/{id} { allow read, write: if false; }
    match /enterprisePollRequestLimitsV2/{uid} { allow read, write: if false; }
    match /enterpriseCensusSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusMembersV2/{id} { allow read, write: if false; }
    match /enterpriseMemberIdClaimsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusSubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseCensusReviewAuditV2/{id} { allow read, write: if false; }
    match /enterpriseCensusActivationAuditV2/{id} { allow read, write: if false; }
    match /enterpriseRecoverySessionsV2/{id} { allow read, write: if false; }
    match /enterpriseRecoveryLimitsV2/{id} { allow read, write: if false; }
    match /enterprise_specialized_directory/{id} { allow read, write: if false; }
    // Contact grants and quotas are private; only authorized callables expose them.
    match /enterprise_contact_requests/{id} { allow read, write: if false; }
    // Stable pair pointer is transaction-owned; clients never see UID links.
    match /enterprise_contact_pairs/{id} { allow read, write: if false; }
    match /enterprise_contact_request_limits/{id} { allow read, write: if false; }
    // Defensive legacy collection guard.
    match /enterprise_specialized_contact_requests/{id} { allow read, write: if false; }
    match /community_statistics_member_index_v2/{id} { allow read, write: if false; }
    match /community_statistics_rollups_v2/{id}/shards/{shard} { allow read, write: if false; }
    match /community_statistics_config_v2/{id} { allow read, write: if false; }

    // Step 20: moderated public listings, booking requests and catalogs are
    // Admin SDK-only. Only allowlisted Cloud Functions return approved fields.
    match /enterpriseCommunitySubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseCommunitySubmissionLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicationReviewerScopesV2/{uid} { allow read, write: if false; }
    match /enterprisePublicationReviewAuditV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingRateLimitsV2/{id} { allow read, write: if false; }
    match /enterprisePublicListingsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestsV2/{id} { allow read, write: if false; }
    match /enterpriseAmbulanceRequestLimitsV2/{id} { allow read, write: if false; }
    // Step 36: private moderation and audit documents. Legacy institution
    // collections stay closed; authorized callables serve approved projections.
    match /enterpriseInstitutionSubmissionsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewerScopesV2/{id} { allow read, write: if false; }
    match /enterpriseInstitutionReviewAuditV2/{id} { allow read, write: if false; }
    match /masjids/{id} { allow read, write: if false; }
    match /madresas/{id} { allow read, write: if false; }
    // Step 41: reviewed Trusts are returned only by authenticated, allowlisted callables.
    match /trusts/{id} { allow read, write: if false; }
    match /registration_catalogs/{id} { allow read, write: if false; }
    match /catalogs/{id} { allow read, write: if false; }

    // Administration source is backend-only. No mobile client can self-appoint.
    match /enterpriseAdminAuthorityV2/{uid} { allow read, write: if false; }
    match /enterpriseAdminProposalsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminAuditV2/{id} { allow read, write: if false; }
    match /enterpriseAdminRequestLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseAdminOtpChallengesV2/{id} { allow read, write: if false; }
    match /enterpriseAdminOtpLimitsV2/{id} { allow read, write: if false; }

    // Safety consent and check-in signals: only callable APIs perform authorization.
    // Do not expose UID pairs, emergency status, or tracking relationships through Firestore.
    match /enterpriseSafetyRelationshipsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetySignalAuditV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyLimitsV2/{id} { allow read, write: if false; }
    match /enterpriseSafetyPushDevicesV2/{id} { allow read, write: if false; }

    // All other collections (including old public directories and admin_roles)
    // remain closed until explicit, privacy-reviewed contracts are implemented.
    match /{document=**} { allow read, write: if false; }
  }
}
```

---

## `tools/feature_completion_pass18_contract.test.cjs`

```javascript
"use strict";
const {test}=require("node:test");
const assert=require("node:assert/strict");
const fs=require("node:fs");
const path=require("node:path");
const root=path.resolve(__dirname,"..");
const read=p=>fs.readFileSync(path.join(root,p),"utf8");
const java="app/src/main/java/com/kutchmuslim/enterprise/";
test("Admin write operations require strict one-time phone auth proof",()=>{
  const backend=read("functions/admin_roles.js");
  const policy=read("functions/admin_roles_policy.js");
  const stepup=read("functions/admin_step_up.js");
  assert.match(policy,/parseStepUp\(raw\.stepUp\)/);
  assert.match(backend,/otp\.prepareProof\(actor\.uid, "propose"/);
  assert.match(backend,/otp\.prepareProof\(actor\.uid, "decide"/);
  assert.equal((backend.match(/await verifiedOtp\.consume\(tx, /g)||[]).length,3);
  assert.match(stepup,/verifyIdToken\(parsed\.phoneIdToken, true\)/);
  assert.match(stepup,/adminStagingAllowed/);
  assert.match(stepup,/P\.challengeActive\(check, uid, action, now\(\)\)/);
});
test("Android admin OTP cannot replace primary auth and uses linked phone only",()=>{
  const repo=read(java+"features/admin/AdminOtpStepUpRepository.kt");
  const controller=read(java+"features/admin/KmcAdminRoleScreen.kt");
  const init=read(java+"KmcApplication.kt");
  assert.match(repo,/ADMIN_OTP_FIREBASE_APP_NAME/);
  assert.match(repo,/auth\.signInWithCredential/);
  assert.match(repo,/phoneUser\?\.uid != uid/);
  assert.match(repo,/phoneUser\.phoneNumber != expected/);
  assert.doesNotMatch(repo,/primaryAuth\.signOut\(/);
  assert.match(init,/FirebaseAppCheck\.getInstance\(adminOtpApp\)/);
  assert.match(controller,/AdminOtpStepUpRepository\.begin/);
  assert.match(controller,/AdminOtpStepUpRepository\.verify/);
});
test("Safety push is opt-in, generic and never emergency delivery",()=>{
  const backend=read("functions/safety.js");
  const ui=read(java+"features/safety/SafetyUi.kt");
  const service=read(java+"features/safety/KmcSafetyMessagingService.kt");
  assert.match(backend,/payload\.kind === "HELP"/);
  assert.match(backend,/sendEachForMulticast/);
  assert.match(backend,/deliveryConfirmed: false/);
  assert.match(backend,/P\.validPushToken/);
  assert.match(ui,/onPushDisable/);
  assert.match(ui,/not emergency dispatch/);
  assert.doesNotMatch(service,/message\.data\["phone"\]|message\.data\["uid"\]/);
  assert.match(service,/POST_NOTIFICATIONS/);
});
test("private backend collections and callables are accounted for",()=>{
  const rules=read("security/staging/firestore.rules");
  const index=read("functions/index.js");
  for(const coll of ["enterpriseAdminOtpChallengesV2","enterpriseAdminOtpLimitsV2",
    "enterpriseSafetyPushDevicesV2"])
    assert.match(rules,new RegExp(`match /${coll}/\\{id\\} \\{ allow read, write: if false; \\}`));
  for(const name of ["beginAdminOtpStepUpV2","setSafetyPushOptInV2"])
    assert.match(index,new RegExp(`exports\\.${name}`));
});
```

---

## `tools/feature_completion_pass4_contract.test.cjs`

```javascript
"use strict";
const {test} = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const root = path.resolve(__dirname, "..");
const read = file => fs.readFileSync(path.join(root,file), "utf8");
const base = "app/src/main/java/com/kutchmuslim/enterprise/features/safety/";

test("Safety button is wired to authorized member navigation",()=>{
  const home = read("app/src/main/java/com/kutchmuslim/enterprise/features/home/KmcHomeScreen.kt");
  const nav = read("app/src/main/java/com/kutchmuslim/enterprise/app/navigation/KmcNavigation.kt");
  assert.match(home,/onClick = \{ onFeature\("safety"\) \}/);
  assert.match(nav,/"safety" -> KmcSafetyScreen\(uid, goBack, home\)/);
  assert.match(nav,/import com\.kutchmuslim\.enterprise\.features\.safety\.KmcSafetyScreen/);
});
test("Safety presentation, controller and Firebase transport are separated",()=>{
  const ui = read(base + "SafetyUi.kt");
  const control = read(base + "KmcSafetyScreen.kt");
  const repository = read(base + "SafetyRepository.kt");
  assert.match(ui,/Safety - English/);
  assert.match(ui,/Safety - Gujarati/);
  assert.match(ui,/not emergency dispatch/);
  assert.doesNotMatch(ui,/FirebaseAuth|FirebaseFunctions|FirebaseFirestore|getHttpsCallable/);
  assert.doesNotMatch(repository,/@Composable|Modifier|AlertDialog|LocationManager/);
  assert.match(control,/SafetyRepository\.decide/);
  assert.match(control,/SafetyRepository\.revoke/);
  assert.match(control,/SafetyRepository\.signal/);
});
test("Server limits Safety to staging, App Check and allowlisted calls",()=>{
  const policy=read("functions/safety_policy.js");
  const api=read("functions/safety.js");
  assert.match(policy,/id !== "kutchmuslimcommunity-12f45"/);
  assert.match(policy,/KMC_SAFETY_STAGING_PROJECT_ID === id/);
  assert.match(api,/enforceAppCheck: true/);
  assert.match(api,/activePrivacyOwner/);
  assert.match(api,/consumeBudget/);
  assert.match(api,/row\.targetUid !== uid/);
  assert.match(api,/signal\.atMs >= relation\.approvedAtMs/);
  assert.match(api,/deliveryConfirmed: false/);
  // Pass 18 opt-in staging FCM is now allowed, but it must remain generic.
  assert.match(api,/sendEachForMulticast/);
  assert.match(api,/watcherUids/);
  assert.match(api,/device\?\.ownerUid === watcherUids\[i\]/);
  assert.match(api,/deliveryConfirmed: false/);
  assert.doesNotMatch(api,/sendToDevice|notification:\s*\{[^}]*memberId/);
});
test("Private Safety collections are all closed to direct Firestore access",()=>{
  const rules=read("security/staging/firestore.rules");
  for(const coll of ["enterpriseSafetyRelationshipsV2", "enterpriseSafetySignalsV2",
    "enterpriseSafetySignalAuditV2", "enterpriseSafetyLimitsV2",
    "enterpriseSafetyPushDevicesV2"])
    assert.ok(rules.includes(`match /${coll}/{id} { allow read, write: if false; }`));
});
test("Safety callables are exported, tested and bilingual coverage is honest",()=>{
  const exports=read("functions/index.js");
  const repository=read(base+"SafetyRepository.kt");
  for(const name of ["requestSafetyTrackingV2", "decideSafetyTrackingV2",
    "revokeSafetyTrackingV2", "listMySafetyTrackingV2", "publishSafetySignalV2",
    "setSafetyPushOptInV2"]) {
    assert.match(exports, new RegExp(`exports\\.${name}`));
    assert.ok(repository.includes(`"${name}"`));
  }
  assert.ok(read("functions/package.json").includes("safety.test.js"));
  const safety=JSON.parse(read("tools/ui_bilingual_coverage.json")).screens.find(row=>row.id==="safety");
  assert.equal(safety.uiSeparated,true);
  assert.equal(safety.bilingualView,true);
  assert.equal(safety.bilingualEntry,"partial");
  assert.match(safety.remaining,/GPS location/);
  assert.match(read(".github/workflows/kmc-verification.yml"),/feature_completion_pass4_contract\.test\.cjs/);
});
```

---
