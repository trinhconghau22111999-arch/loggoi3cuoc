plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.goidien"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.goidien"
        minSdk = 29
        targetSdk = 34
        // Số phiên bản tăng theo số lần build trên GitHub
        versionCode = System.getenv("VERSION_CODE")?.toInt() ?: 1
        versionName = "1.$versionCode"
    }

    // Khoá ký cố định, lấy từ GitHub Secrets khi build
    signingConfigs {
        create("coDinh") {
            System.getenv("KEYSTORE_FILE")?.let { storeFile = file(it) }
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "xuongapp"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("coDinh")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.viewpager:viewpager:1.0.0")
}
