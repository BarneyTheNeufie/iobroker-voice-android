plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "de.barneytheneufie.iobrokervoice.tablet"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "de.barneytheneufie.iobrokervoice.tablet"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    // HTTP-Client für rest-api PATCH-Requests
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
