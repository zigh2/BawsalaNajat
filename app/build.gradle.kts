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
        versionCode = v.split(".").fold(0) { a, p -> a * 100 + p.toInt() }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    testImplementation("junit:junit:4.13.2")
}
