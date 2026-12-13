plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val v = rootProject.file("VERSION").readText().trim()
android {
    namespace = "app.bawsala"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.bawsala"
        minSdk = 26
        targetSdk = 35
        versionName = v
        ndk { abiFilters += "arm64-v8a" }
        versionCode = v.split(".").fold(0) { a, p -> a * 100 + p.toInt() }
    }
    System.getenv("KS_FILE")?.let { path ->
        signingConfigs.getByName("debug") {
            storeFile = file(path); storePassword = System.getenv("KS_PASS")
            keyAlias = "bawsala"; keyPassword = System.getenv("KS_PASS")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // المفتاح الثابت من الأسرار، وإلا مفتاح debug
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
}
