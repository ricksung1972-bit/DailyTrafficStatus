
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.dailytrafficstatus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.dailytrafficstatus"
        minSdk = 23
        targetSdk = 28
        versionCode = 1
        versionName = "1.0"
    }

    // 统一 Java 编译版本为 17
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // 统一 Kotlin 编译版本为 17
    kotlinOptions {
        jvmTarget = "17"
    }
}
