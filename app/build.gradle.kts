
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

// Opt-in only: same debug signing and App Check provider for an in-place device test.
// Never distribute this test APK. The release variant retains Play Integrity.
val kmcStartupBenchmark = providers.gradleProperty("kmcStartupBenchmark")
    .map { it == "true" }.orElse(false)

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

        manifestPlaceholders["KMC_MAPS_API_KEY"] =
            providers.gradleProperty("KMC_MAPS_API_KEY").orNull.orEmpty()

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            if (kmcStartupBenchmark.get()) {
                isDebuggable = false
                optimization {
                    enable = true
                }
            }
        }
        release {
            optimization {
                enable = true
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

    implementation("com.google.firebase:firebase-appcheck-playintegrity")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")

    // Maps and Location
    implementation("com.google.maps.android:maps-compose:8.4.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Persistent Profile synchronization (network-constrained background work)
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // Navigation
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    // Install packaged ART profiles on supported devices; no authentication changes.
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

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

    // Material Icons - FIX
    implementation("androidx.compose.material:material-icons-extended")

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
