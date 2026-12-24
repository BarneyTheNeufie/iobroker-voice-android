plugins {
    id("com.android.application")
}

android {
    namespace = "de.barneytheneufie.iobrokervoice.watchface"
    compileSdk = 35

    defaultConfig {
        applicationId = "de.barneytheneufie.iobrokervoice.watchface"
        minSdk = 34
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}