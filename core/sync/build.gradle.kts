plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.kutchmuslim.enterprise.core.sync"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
    }
}

dependencies {
    implementation(project(":core:database"))

    implementation(libs.androidx.room.ktx)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
}