plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.kutchmuslim.enterprise.core.authentication"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
    }
}

dependencies {
    implementation(project(":core:common"))

    implementation(platform(libs.firebase.bom))

    implementation(libs.firebase.auth)
    implementation("com.google.firebase:firebase-appcheck")
    implementation(libs.firebase.firestore)
    implementation("com.google.firebase:firebase-storage")

    // Existing Firebase callable functions
    implementation("com.google.firebase:firebase-functions")

    // Kotlin coroutine Firebase task support
    implementation(
        "org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2"
    )

    testImplementation(libs.junit)
}