plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.bebo.dialer"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.bebo.dialo"
        minSdk = 29
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0"
    }
    signingConfigs {
        create("fixed") {
            storeFile = file("dialer.keystore")
            storePassword = "dialer123"
            keyAlias = "dialer"
            keyPassword = "dialer123"
        }
        create("upload") {
            storeFile = file("upload.jks")
            storePassword = System.getenv("SIGNING_SECRET") ?: ""
            keyAlias = "dialo"
            keyPassword = System.getenv("SIGNING_SECRET") ?: ""
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("fixed") }
        getByName("release") {
            // R8: drops unused code (mostly the thousands of unused icons) -> much smaller and faster app
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (System.getenv("SIGNING_SECRET") != null) signingConfig = signingConfigs.getByName("upload")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("com.google.zxing:core:3.5.3")  // QR codes, offline
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
}
