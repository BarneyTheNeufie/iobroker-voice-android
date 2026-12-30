plugins {
    id("com.android.application")
}

android {
    namespace = "de.barneytheneufie.iobrokervoice.watchface"
    compileSdk = 35
    enableKotlin = false

    defaultConfig {
        applicationId = "de.barneytheneufie.iobrokervoice.watchface"
        minSdk = 34
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    // Zwei Zifferblätter = zwei installierbare APKs
    flavorDimensions += "face"
    productFlavors {
        create("blau") {
            dimension = "face"
        }
        create("bunt") {
            dimension = "face"
            applicationIdSuffix = ".bunt"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}