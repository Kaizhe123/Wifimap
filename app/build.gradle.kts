plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.kaizhe123.wifimap"
    compileSdk = 35
    val baseVersion = "0.6.0"
    val buildNumber = System.getenv("SIGNAL_MAP_BUILD_NUMBER") ?: "0"
    val stableKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
    if (!stableKeystorePath.isNullOrBlank()) {
        signingConfigs.create("stable") {
            storeFile = file(stableKeystorePath)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
        }
        buildTypes.getByName("debug").signingConfig = signingConfigs.getByName("stable")
    }
    defaultConfig {
        applicationId = "com.kaizhe123.wifimap"
        minSdk = 26
        targetSdk = 35
        versionCode = 600000 + buildNumber.toInt()
        versionName = "$baseVersion.$buildNumber"
        buildConfigField("long", "BUILD_RUN_NUMBER", "${buildNumber}L")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.core:core-ktx:1.15.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
