
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.kutchmuslim.enterprise.core.common"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        minSdk = 24
    }
}
