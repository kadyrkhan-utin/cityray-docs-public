// app/build.gradle.kts — рекомендуемые параметры под ГУ Geely Cityray (G426_J1)
// Android 11 / API 30, AAOS-гость, экран 1440x1920 (портрет), ABI arm64-v8a.

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.cityray"
    compileSdk = 30

    defaultConfig {
        applicationId = "com.example.cityray"
        minSdk = 28
        targetSdk = 30
        versionCode = 1
        versionName = "1.0"

        // Нативные библиотеки только под ARM64 (при необходимости добавьте armeabi-v7a)
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions { jvmTarget = "1.8" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.9.0")
    implementation("androidx.appcompat:appcompat:1.5.1")
}
