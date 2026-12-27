plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ybmir2.preview"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.ybmir2.preview"
        minSdk = 24
        targetSdk = 34
        versionCode = 3
        versionName = "0.0.3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        getByName("release") {
            // Produce an installable APK for direct device testing.
            // Replace with a persistent private release keystore before store distribution.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { testImplementation("junit:junit:4.13.2") }
