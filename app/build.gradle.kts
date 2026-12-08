plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

// Keystore tạo từ platform.pk8 + platform.x509.pem của bản build AOSP (xem platform/make_platform_keystore.sh).
val platformKeystore = rootProject.file("platform/platform.keystore")

android {
    namespace = "com.example.cardemo"
    compileSdk = 35

    // Thêm android.car.jar (nằm trong SDK: platforms/android-35/optional/) vào classpath khi biên dịch.
    // Lúc chạy, thư viện do hệ thống AAOS cung cấp (xem <uses-library> trong manifest).
    useLibrary("android.car")

    defaultConfig {
        applicationId = "com.example.cardemo"
        // Mặc định Android 15 (AAOS 15): dùng API Car mới (subscribePropertyEvents, AreaIdConfig…)
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (platformKeystore.exists()) {
            create("platform") {
                storeFile = platformKeystore
                storePassword = "android"
                keyAlias = "platform"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            // ISO/SAE 21434: bản phát hành được tối ưu & làm rối mã, không debuggable
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // ./gradlew assemblePlatform -> APK ký bằng platform key, dùng để cài làm system/privileged app.
        create("platform") {
            initWith(getByName("debug"))
            matchingFallbacks += "debug"
            signingConfigs.findByName("platform")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    // Hilt (DI)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Car App Library: template cho Android Auto + AAOS
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.automotive)

    // MediaBrowserServiceCompat / MediaSessionCompat / AudioFocusRequestCompat
    implementation(libs.androidx.media)
}
