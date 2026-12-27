plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.momoandmimi.taxi"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.momoandmimi.taxi"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.0"
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val supabaseUrl = providers.gradleProperty("SUPABASE_URL").orNull ?: System.getenv("SUPABASE_URL") ?: "https://chthljozyemosoqyshpr.supabase.co"
val supabaseAnonKey = providers.gradleProperty("SUPABASE_ANON_KEY").orNull ?: System.getenv("SUPABASE_ANON_KEY") ?: "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6ImNodGhsam96eWVtb3NvcXlzaHByIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTgzMzY0NzAsImV4cCI6MjExMzkxMjQ3MH0.rrq_TcfajNkBUf-EMuzxXFRqAqE7h5JMsfQUc4xwl8Y"
val mapsApiKey = providers.gradleProperty("MAPS_API_KEY").orNull ?: System.getenv("MAPS_API_KEY") ?: ""
android.defaultConfig {
    manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
    buildConfigField("String", "SUPABASE_URL", buildConfigString(supabaseUrl))
    buildConfigField("String", "SUPABASE_ANON_KEY", buildConfigString(supabaseAnonKey))
    buildConfigField("String", "MAPS_API_KEY", buildConfigString(mapsApiKey))
}

val releaseStoreFile = System.getenv("RELEASE_STORE_FILE")
val releaseStorePassword = System.getenv("ANDROID_STORE_PASSWORD")
val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
val hasReleaseSigning = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword).all { !it.isNullOrBlank() }

android.buildTypes.getByName("release") {
    isMinifyEnabled = false
    if (hasReleaseSigning) {
        signingConfig = android.signingConfigs.maybeCreate("release").apply {
            storeFile = file(releaseStoreFile!!)
            storePassword = releaseStorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.android.gms:play-services-maps:20.1.0")
    implementation("androidx.core:core-ktx:1.15.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
// Firebase is activated only when the private google-services.json is supplied.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}
