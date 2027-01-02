import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}

val localMap = Properties().apply {
    val source = rootProject.file("local.properties")
    if (source.isFile) source.inputStream().use { load(it) }
}
fun mapString(name: String) = "\"" + localMap.getProperty(name, "").replace("\\", "\\\\").replace("\"", "\\\"") + "\""
fun settingString(name: String) = "\"" + (project.providers.gradleProperty(name).orNull
    ?: localMap.getProperty(name, "")).replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.everlogue.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.everlogue.app"
        minSdk = 26
        targetSdk = 35
        buildConfigField("String", "AMAP_JS_KEY", mapString("amap.js.key"))
        buildConfigField("String", "AMAP_JS_SECURITY_CODE", mapString("amap.js.securityCode"))
        // Optional team deployment defaults. Empty keeps the local USB mode.
        buildConfigField("String", "TEAM_ORIGIN", settingString("teamOrigin"))
        buildConfigField("String", "TEAM_CODE", settingString("teamCode"))
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = if (providers.gradleProperty("dynamicRoomAcceptance").orNull == "true")
            "com.everlogue.app.trip.DynamicRoomAcceptance" else "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    sourceSets {
        getByName("debug").assets.srcDir("../west-lake-team-specs-v0.1.1/fixtures/west_lake")
        getByName("test").resources.srcDir("../west-lake-team-specs-v0.1.1/fixtures/west_lake")
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
